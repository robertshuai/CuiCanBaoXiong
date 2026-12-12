from __future__ import annotations

import asyncio
import json
import secrets
import time
from dataclasses import dataclass, field
from pathlib import Path
from typing import Any, Dict, List, Optional, Set, Tuple

from aiohttp import WSMsgType, web

from .rules import GameState, RuleRejected, apply_action, choose_ai_action, load_default_deck, new_match

PROTOCOL_VERSION = 1
MAX_FRAME_BYTES = 64 * 1024
ALPHABET = "23456789ABCDEFGHJKLMNPQRSTUVWXYZ"


@dataclass
class SeatSlot:
    seat: int
    occupied: bool = False
    connected: bool = False
    player_name: str = ""
    is_ai: bool = False
    ai_difficulty: Optional[str] = None
    reconnect_token: Optional[str] = None
    ws: Optional[web.WebSocketResponse] = None
    disconnect_deadline_ms: Optional[int] = None
    grace_task: Optional[asyncio.Task[Any]] = None

    def __post_init__(self) -> None:
        if not self.player_name:
            self.player_name = f"玩家{self.seat + 1}"

    def clear(self) -> None:
        if self.grace_task:
            self.grace_task.cancel()
        self.grace_task = None
        self.occupied = False
        self.connected = False
        self.player_name = f"玩家{self.seat + 1}"
        self.is_ai = False
        self.ai_difficulty = None
        self.reconnect_token = None
        self.ws = None
        self.disconnect_deadline_ms = None

    def to_status(self) -> Dict[str, Any]:
        return {
            "seat": self.seat,
            "occupied": self.occupied,
            "connected": self.connected,
            "playerName": self.player_name,
            "isAi": self.is_ai,
            "aiDifficulty": self.ai_difficulty,
            "disconnectDeadlineMs": self.disconnect_deadline_ms,
        }


@dataclass
class Room:
    room_id: str
    join_code: str
    max_players: int = 4
    is_public: bool = True
    host_seat: int = 0
    lock: asyncio.Lock = field(default_factory=asyncio.Lock)
    seats: List[SeatSlot] = field(default_factory=lambda: [SeatSlot(i) for i in range(6)])
    active_player_count: int = 0
    game_state: Optional[GameState] = None
    processed_action_ids: Set[str] = field(default_factory=set)
    rematch_votes: Set[int] = field(default_factory=set)
    ai_task: Optional[asyncio.Task[Any]] = None
    closed: bool = False

    def visible_seats(self) -> List[SeatSlot]:
        cnt = self.active_player_count if self.game_state is not None else self.max_players
        return self.seats[:cnt]

    def seat_statuses(self) -> List[Dict[str, Any]]:
        return [s.to_status() for s in self.visible_seats()]

    def occupied_count(self) -> int:
        return sum(1 for s in self.seats[: self.max_players] if s.occupied)

    def is_full(self) -> bool:
        return self.occupied_count() >= self.max_players

    def all_humans_connected(self) -> bool:
        return all(s.connected for s in self.visible_seats() if s.occupied and not s.is_ai)

    def has_connected_human(self) -> bool:
        return any(s.connected for s in self.visible_seats() if s.occupied and not s.is_ai)

    def can_start(self) -> bool:
        return (
            self.game_state is None
            and 2 <= self.occupied_count() <= self.max_players
            and self.has_connected_human()
            and self.all_humans_connected()
        )


class GemGuildHub:
    def __init__(
        self,
        disconnect_grace_sec: float = 120.0,
        ai_delay_sec: float = 0.7,
        starting_seat_override: Optional[int] = None,
    ) -> None:
        self.disconnect_grace_sec = disconnect_grace_sec
        self.ai_delay_sec = ai_delay_sec
        self.starting_seat_override = starting_seat_override
        self.bundle = load_default_deck()
        self.rooms: Dict[str, Room] = {}
        self.bindings: Dict[web.WebSocketResponse, List[Any]] = {}  # ws -> [room_id, seat]

    async def handle_ws(self, request: web.Request) -> web.WebSocketResponse:
        ws = web.WebSocketResponse(max_msg_size=MAX_FRAME_BYTES, heartbeat=15.0)
        await ws.prepare(request)
        try:
            async for msg in ws:
                if msg.type != WSMsgType.TEXT:
                    continue
                if len(msg.data.encode("utf-8")) > MAX_FRAME_BYTES:
                    await self._send(ws, {"type": "reject", "code": "FRAME_TOO_LARGE", "message": "消息超出 64 KiB 限制"})
                    continue
                try:
                    data = json.loads(msg.data)
                    if not isinstance(data, dict):
                        raise ValueError("Not an object")
                except Exception:
                    await self._send(ws, {"type": "reject", "code": "BAD_JSON", "message": "消息格式错误"})
                    continue

                if data.get("protocolVersion") != PROTOCOL_VERSION:
                    await self._send(
                        ws,
                        {
                            "type": "reject",
                            "code": "UNSUPPORTED_PROTOCOL",
                            "message": f"协议版本不兼容（需要 v{PROTOCOL_VERSION}）",
                        },
                    )
                    continue

                await self._dispatch(ws, data)
        finally:
            await self._handle_disconnect(ws)
        return ws

    async def _dispatch(self, ws: web.WebSocketResponse, msg: Dict[str, Any]) -> None:
        mtype = msg.get("type")
        if mtype == "ping":
            await self._send(ws, {"type": "pong", "timestamp": msg.get("timestamp", 0)})
        elif mtype == "list_rooms":
            rooms_list = [
                {
                    "roomId": r.room_id,
                    "hostName": r.seats[0].player_name,
                    "playerCount": r.active_player_count if r.game_state else r.occupied_count(),
                    "maxPlayers": r.active_player_count if r.game_state else r.max_players,
                    "isPublic": r.is_public,
                    "status": (
                        "已结束"
                        if (r.game_state and r.game_state.status == "FINISHED")
                        else ("对局中" if r.game_state else ("已满员" if r.is_full() else "等待加入"))
                    ),
                }
                for r in self.rooms.values()
                if not r.closed
            ]
            await self._send(ws, {"type": "room_list", "rooms": rooms_list})
        elif mtype == "create_room":
            await self._create_room(ws, msg)
        elif mtype == "update_room_config":
            await self._update_room_config(ws, msg)
        elif mtype == "add_ai":
            await self._add_ai(ws, msg)
        elif mtype == "remove_seat":
            await self._remove_seat(ws, msg)
        elif mtype == "join":
            await self._join_room(ws, msg)
        elif mtype == "rejoin":
            await self._rejoin_room(ws, msg)
        elif mtype == "start_game":
            await self._start_game(ws)
        elif mtype == "action":
            await self._action(ws, msg)
        elif mtype == "rematch":
            await self._rematch(ws, msg)
        elif mtype == "leave":
            await self._leave(ws)
        else:
            await self._send(ws, {"type": "reject", "code": "UNKNOWN_MESSAGE", "message": "未知消息类型"})

    async def _create_room(self, ws: web.WebSocketResponse, msg: Dict[str, Any]) -> None:
        if ws in self.bindings:
            await self._send(ws, {"type": "reject", "code": "ALREADY_IN_ROOM", "message": "你已在房间中"})
            return
        max_p = max(2, min(6, int(msg.get("maxPlayers", 4))))
        is_pub = bool(msg.get("isPublic", True))
        room_id = self._gen_code(4)
        join_code = self._gen_code(6)
        room = Room(room_id=room_id, join_code=join_code, max_players=max_p, is_public=is_pub)
        token = secrets.token_hex(16)
        name = str(msg.get("playerName", "玩家1")).strip()[:16] or "玩家1"

        async with room.lock:
            slot = room.seats[0]
            slot.occupied = True
            slot.connected = True
            slot.player_name = name
            slot.reconnect_token = token
            slot.ws = ws
            self.rooms[room_id] = room
            self.bindings[ws] = [room_id, 0]
            await self._send(
                ws,
                {
                    "type": "room_created",
                    "roomId": room_id,
                    "joinCode": join_code,
                    "seat": 0,
                    "reconnectToken": token,
                    "seats": room.seat_statuses(),
                    "maxPlayers": room.max_players,
                    "isPublic": room.is_public,
                    "canStart": room.can_start(),
                },
            )

    async def _update_room_config(self, ws: web.WebSocketResponse, msg: Dict[str, Any]) -> None:
        binding = self.bindings.get(ws)
        if not binding:
            return
        room = self.rooms.get(binding[0])
        if not room:
            return
        async with room.lock:
            if room.game_state is not None or binding[1] != room.host_seat:
                return
            self._compact_lobby_seats(room)
            new_max = max(2, min(6, int(msg.get("maxPlayers", room.max_players))))
            cur_occ = sum(1 for s in room.seats if s.occupied)
            if new_max < cur_occ:
                await self._send(ws, {"type": "reject", "code": "TOO_MANY_PLAYERS", "message": f"当前已有 {cur_occ} 位玩家/AI，请先移除多余座位"})
                return
            room.max_players = new_max
            room.is_public = bool(msg.get("isPublic", room.is_public))
            await self._broadcast_lobby(room, except_seat=None)

    async def _add_ai(self, ws: web.WebSocketResponse, msg: Dict[str, Any]) -> None:
        binding = self.bindings.get(ws)
        if not binding:
            return
        room = self.rooms.get(binding[0])
        if not room:
            return
        async with room.lock:
            if room.game_state is not None or binding[1] != room.host_seat:
                return
            open_slot = next((s for s in room.seats[: room.max_players] if not s.occupied), None)
            if open_slot is None:
                await self._send(ws, {"type": "reject", "code": "ROOM_FULL", "message": "房间座位已满"})
                return
            diff = "HARD" if msg.get("difficulty") == "HARD" else "NORMAL"
            normal_names = ("憨憨棕熊", "贪吃蜜熊", "打盹团子", "迷糊雪熊", "好奇小熊", "圆滚浣熊")
            hard_names = ("精算熊猫", "极光熊王", "星冕白熊", "铁掌宗师", "幻瞳熊爵", "金冕熊皇")
            pool = hard_names if diff == "HARD" else normal_names
            open_slot.occupied = True
            open_slot.connected = True
            open_slot.is_ai = True
            open_slot.ai_difficulty = diff
            open_slot.player_name = pool[open_slot.seat % len(pool)]
            await self._broadcast_lobby(room, except_seat=None)

    async def _remove_seat(self, ws: web.WebSocketResponse, msg: Dict[str, Any]) -> None:
        binding = self.bindings.get(ws)
        if not binding:
            return
        room = self.rooms.get(binding[0])
        if not room:
            return
        async with room.lock:
            if room.game_state is not None or binding[1] != room.host_seat:
                return
            target = int(msg.get("targetSeat", -1))
            if target <= 0 or target >= room.max_players:
                return
            slot = room.seats[target]
            if not slot.occupied:
                return
            if slot.ws:
                self.bindings.pop(slot.ws, None)
                await self._send(slot.ws, {"type": "room_closed", "roomId": room.room_id, "reason": "你已被房主移出房间"})
            slot.clear()
            self._compact_lobby_seats(room)
            await self._broadcast_lobby(room, except_seat=None)

    async def _join_room(self, ws: web.WebSocketResponse, msg: Dict[str, Any]) -> None:
        room_id = str(msg.get("roomId", "")).strip().upper()
        if ws in self.bindings:
            await self._send(ws, {"type": "reject", "code": "ALREADY_IN_ROOM", "message": "你已在房间中", "roomId": room_id})
            return
        room = self.rooms.get(room_id)
        if not room or room.closed:
            await self._send(ws, {"type": "reject", "code": "ROOM_NOT_FOUND", "message": "房间不存在或已关闭", "roomId": room_id})
            return
        async with room.lock:
            if room.closed or room.game_state is not None:
                await self._send(ws, {"type": "reject", "code": "ROOM_CLOSED", "message": "房间不可加入", "roomId": room_id})
                return
            code_in = str(msg.get("joinCode", "")).strip()
            code_ok = True if (room.is_public and not code_in) else (room.join_code.upper() == code_in.upper())
            if not code_ok:
                await self._send(ws, {"type": "reject", "code": "INVALID_JOIN_CODE", "message": "加入码错误", "roomId": room_id})
                return
            open_slot = next((s for s in room.seats[: room.max_players] if not s.occupied), None)
            if open_slot is None:
                await self._send(ws, {"type": "reject", "code": "ROOM_FULL", "message": "房间已满", "roomId": room_id})
                return
            token = secrets.token_hex(16)
            name = str(msg.get("playerName", f"玩家{open_slot.seat + 1}")).strip()[:16] or f"玩家{open_slot.seat + 1}"
            open_slot.occupied = True
            open_slot.connected = True
            open_slot.is_ai = False
            open_slot.ai_difficulty = None
            open_slot.player_name = name
            open_slot.reconnect_token = token
            open_slot.ws = ws
            open_slot.disconnect_deadline_ms = None
            self.bindings[ws] = [room_id, open_slot.seat]

            await self._send(
                ws,
                {
                    "type": "join_accepted",
                    "roomId": room_id,
                    "seat": open_slot.seat,
                    "reconnectToken": token,
                    "seats": room.seat_statuses(),
                    "maxPlayers": room.max_players,
                    "isPublic": room.is_public,
                    "canStart": room.can_start(),
                },
            )
            await self._broadcast_lobby(room, except_seat=open_slot.seat)

    async def _rejoin_room(self, ws: web.WebSocketResponse, msg: Dict[str, Any]) -> None:
        room_id = str(msg.get("roomId", "")).strip().upper()
        room = self.rooms.get(room_id)
        if not room or room.closed:
            await self._send(ws, {"type": "reject", "code": "ROOM_NOT_FOUND", "message": "房间不存在或已关闭", "roomId": room_id})
            return
        async with room.lock:
            token = str(msg.get("reconnectToken", ""))
            slot = next(
                (s for s in room.visible_seats() if s.occupied and not s.is_ai and s.reconnect_token and s.reconnect_token == token),
                None,
            )
            if slot is None:
                await self._send(ws, {"type": "reject", "code": "INVALID_TOKEN", "message": "恢复令牌无效或已过期", "roomId": room_id})
                return
            if slot.grace_task:
                slot.grace_task.cancel()
                slot.grace_task = None
            if slot.ws and slot.ws is not ws:
                self.bindings.pop(slot.ws, None)
                await slot.ws.close()
            slot.ws = ws
            slot.connected = True
            slot.disconnect_deadline_ms = None
            self.bindings[ws] = [room_id, slot.seat]

            await self._send(
                ws,
                {
                    "type": "join_accepted",
                    "roomId": room_id,
                    "seat": slot.seat,
                    "reconnectToken": slot.reconnect_token,
                    "seats": room.seat_statuses(),
                    "maxPlayers": room.max_players,
                    "isPublic": room.is_public,
                    "canStart": room.can_start(),
                },
            )
            if room.game_state:
                await self._broadcast_snapshots(room)
                self._schedule_ai_if_needed(room)
            else:
                await self._broadcast_lobby(room, except_seat=None)

    async def _start_game(self, ws: web.WebSocketResponse) -> None:
        binding = self.bindings.get(ws)
        if not binding:
            return
        room = self.rooms.get(binding[0])
        if not room:
            return
        async with room.lock:
            if not room.can_start():
                await self._send(ws, {"type": "reject", "code": "CANNOT_START", "message": "至少需要 2 位玩家（可含 AI）且所有真人在线", "roomId": room.room_id})
                return
            self._compact_lobby_seats(room)
            state = self._start_new_match(room)
            statuses = room.seat_statuses()
            for slot in room.visible_seats():
                if slot.ws:
                    await self._send(
                        slot.ws,
                        {
                            "type": "start_game",
                            "roomId": room.room_id,
                            "matchId": state.match_id,
                            "snapshot": state.to_player_view(slot.seat),
                            "seats": statuses,
                        },
                    )
            self._schedule_ai_if_needed(room)

    async def _action(self, ws: web.WebSocketResponse, msg: Dict[str, Any]) -> None:
        action_id = msg.get("actionId")
        binding = self.bindings.get(ws)
        if not binding:
            return
        room_id, seat = binding[0], binding[1]
        room = self.rooms.get(room_id)
        if not room:
            return
        async with room.lock:
            state = room.game_state
            if not state:
                await self._send(ws, {"type": "reject", "code": "MATCH_NOT_STARTED", "message": "对局尚未开始", "roomId": room_id, "actionId": action_id})
                return
            if not room.all_humans_connected():
                await self._send(ws, {"type": "reject", "code": "OPPONENT_DISCONNECTED", "message": "有玩家断线中，暂停操作", "roomId": room_id, "actionId": action_id})
                return
            if msg.get("matchId") != state.match_id:
                await self._send(ws, {"type": "reject", "code": "STALE_MATCH", "message": "该动作属于旧对局", "roomId": room_id, "actionId": action_id})
                return
            if action_id in room.processed_action_ids:
                await self._send(
                    ws,
                    {
                        "type": "snapshot",
                        "roomId": room_id,
                        "snapshot": state.to_player_view(seat),
                        "seats": room.seat_statuses(),
                        "rematchVotes": sorted(room.rematch_votes),
                    },
                )
                return
            if msg.get("expectedRevision") != state.revision:
                await self._send(ws, {"type": "reject", "code": "STALE_REVISION", "message": "棋盘版本已更新，已同步最新状态", "roomId": room_id, "actionId": action_id})
                await self._send(
                    ws,
                    {
                        "type": "snapshot",
                        "roomId": room_id,
                        "snapshot": state.to_player_view(seat),
                        "seats": room.seat_statuses(),
                        "rematchVotes": sorted(room.rematch_votes),
                    },
                )
                return
            try:
                apply_action(state, seat, msg.get("action") or {})
                if isinstance(action_id, str):
                    room.processed_action_ids.add(action_id)
                await self._broadcast_snapshots(room)
                self._schedule_ai_if_needed(room)
            except RuleRejected as err:
                await self._send(ws, {"type": "reject", "code": err.code, "message": err.message, "roomId": room_id, "actionId": action_id})

    async def _rematch(self, ws: web.WebSocketResponse, msg: Dict[str, Any]) -> None:
        binding = self.bindings.get(ws)
        if not binding:
            return
        room_id, seat = binding[0], binding[1]
        room = self.rooms.get(room_id)
        if not room:
            return
        async with room.lock:
            state = room.game_state
            if not state or state.status != "FINISHED" or msg.get("matchId") != state.match_id:
                return
            room.rematch_votes.add(seat)
            for s in room.visible_seats():
                if s.occupied and s.is_ai:
                    room.rematch_votes.add(s.seat)
            if len(room.rematch_votes) >= room.active_player_count and room.all_humans_connected():
                next_state = self._start_new_match(room)
                statuses = room.seat_statuses()
                for slot in room.visible_seats():
                    if slot.ws:
                        await self._send(
                            slot.ws,
                            {
                                "type": "start_game",
                                "roomId": room_id,
                                "matchId": next_state.match_id,
                                "snapshot": next_state.to_player_view(slot.seat),
                                "seats": statuses,
                            },
                        )
                self._schedule_ai_if_needed(room)
            else:
                await self._broadcast_snapshots(room)

    async def _leave(self, ws: web.WebSocketResponse) -> None:
        binding = self.bindings.pop(ws, None)
        if not binding:
            return
        room_id, seat = binding[0], binding[1]
        room = self.rooms.get(room_id)
        if not room:
            return
        async with room.lock:
            slot = room.seats[seat]
            leaver = slot.player_name
            if slot.grace_task:
                slot.grace_task.cancel()
            slot.ws = None
            slot.connected = False
            if room.game_state is not None:
                await self._close_room(room, f"玩家 {leaver} 已主动离开对局")
            else:
                slot.clear()
                self._compact_lobby_seats(room)
                if not room.has_connected_human():
                    await self._close_room(room, "所有真人玩家已离开")
                else:
                    await self._broadcast_lobby(room, except_seat=None)

    async def _handle_disconnect(self, ws: web.WebSocketResponse) -> None:
        binding = self.bindings.pop(ws, None)
        if not binding:
            return
        room_id, seat = binding[0], binding[1]
        room = self.rooms.get(room_id)
        if not room:
            return
        async with room.lock:
            if room.closed:
                return
            slot = room.seats[seat]
            if slot.ws is not ws:
                return
            slot.ws = None
            slot.connected = False
            if room.ai_task:
                room.ai_task.cancel()
            if room.game_state is None:
                slot.clear()
                self._compact_lobby_seats(room)
                if not room.has_connected_human():
                    await self._close_room(room, "房间已无真人玩家")
                else:
                    await self._broadcast_lobby(room, except_seat=None)
                return

            slot.disconnect_deadline_ms = int((time.time() + self.disconnect_grace_sec) * 1000)
            await self._broadcast_snapshots(room)
            if slot.grace_task:
                slot.grace_task.cancel()

            async def grace_timeout() -> None:
                await asyncio.sleep(self.disconnect_grace_sec)
                async with room.lock:
                    if not room.closed and not slot.connected:
                        await self._close_room(room, f"玩家 {slot.player_name} 断线超时，对局中止")

            slot.grace_task = asyncio.create_task(grace_timeout())

    def _compact_lobby_seats(self, room: Room) -> None:
        occ = [s for s in room.seats if s.occupied]
        fresh: List[SeatSlot] = []
        for idx in range(6):
            if idx < len(occ):
                moved = occ[idx]
                moved.seat = idx
                if moved.is_ai:
                    diff_label = "进阶" if moved.ai_difficulty == "HARD" else "普通"
                    moved.player_name = f"AI·{diff_label}{idx + 1}"
                if moved.ws and moved.ws in self.bindings:
                    self.bindings[moved.ws][1] = idx
                fresh.append(moved)
            else:
                fresh.append(SeatSlot(idx))
        room.seats = fresh

    def _start_new_match(self, room: Room) -> GameState:
        if room.ai_task:
            room.ai_task.cancel()
        room.processed_action_ids.clear()
        room.rematch_votes.clear()
        active = [s for s in room.seats[: room.max_players] if s.occupied]
        room.active_player_count = len(active)
        names = [s.player_name for s in active]
        match_id = f"M-{secrets.token_hex(6)}"
        seed = secrets.randbits(63)
        state = new_match(
            match_id=match_id,
            seed=seed,
            bundle=self.bundle,
            starting_seat_override=self.starting_seat_override,
            player_count=room.active_player_count,
            player_names=names,
        )
        room.game_state = state
        return state

    def _schedule_ai_if_needed(self, room: Room) -> None:
        if room.ai_task:
            room.ai_task.cancel()
        state = room.game_state
        if not state or room.closed or state.status != "IN_PROGRESS" or not room.all_humans_connected():
            return
        slot = room.seats[state.current_seat]
        if not slot.occupied or not slot.is_ai:
            return

        async def run_ai() -> None:
            await asyncio.sleep(self.ai_delay_sec)
            async with room.lock:
                cur = room.game_state
                if not cur or room.closed or cur.status != "IN_PROGRESS" or not room.all_humans_connected():
                    return
                cur_slot = room.seats[cur.current_seat]
                if not cur_slot.occupied or not cur_slot.is_ai:
                    return
                act = choose_ai_action(cur, cur.current_seat, cur_slot.ai_difficulty or "NORMAL")
                try:
                    apply_action(cur, cur.current_seat, act)
                    await self._broadcast_snapshots(room)
                    self._schedule_ai_if_needed(room)
                except RuleRejected:
                    pass

        room.ai_task = asyncio.create_task(run_ai())

    async def _close_room(self, room: Room, reason: str) -> None:
        if room.closed:
            return
        room.closed = True
        if room.ai_task:
            room.ai_task.cancel()
        for slot in room.seats:
            if slot.grace_task:
                slot.grace_task.cancel()
            if slot.ws:
                self.bindings.pop(slot.ws, None)
                await self._send(slot.ws, {"type": "room_closed", "roomId": room.room_id, "reason": reason})
            slot.ws = None
        self.rooms.pop(room.room_id, None)

    async def _broadcast_lobby(self, room: Room, except_seat: Optional[int]) -> None:
        payload = {
            "type": "lobby_updated",
            "roomId": room.room_id,
            "seats": room.seat_statuses(),
            "maxPlayers": room.max_players,
            "isPublic": room.is_public,
            "canStart": room.can_start(),
            "rematchVotes": sorted(room.rematch_votes),
        }
        for slot in room.seats:
            if slot.seat != except_seat and slot.ws:
                await self._send(slot.ws, payload)

    async def _broadcast_snapshots(self, room: Room) -> None:
        if not room.game_state:
            return
        statuses = room.seat_statuses()
        votes = sorted(room.rematch_votes)
        for slot in room.visible_seats():
            if slot.ws:
                await self._send(
                    slot.ws,
                    {
                        "type": "snapshot",
                        "roomId": room.room_id,
                        "snapshot": room.game_state.to_player_view(slot.seat),
                        "seats": statuses,
                        "rematchVotes": votes,
                    },
                )

    async def _send(self, ws: web.WebSocketResponse, payload: Dict[str, Any]) -> None:
        if not ws.closed:
            await ws.send_str(json.dumps(payload, ensure_ascii=False))

    def _gen_code(self, length: int) -> str:
        return "".join(secrets.choice(ALPHABET) for _ in range(length))


def create_app(
    disconnect_grace_sec: float = 120.0,
    ai_delay_sec: float = 0.7,
    starting_seat_override: Optional[int] = None,
) -> web.Application:
    hub = GemGuildHub(
        disconnect_grace_sec=disconnect_grace_sec,
        ai_delay_sec=ai_delay_sec,
        starting_seat_override=starting_seat_override,
    )
    web_dir = Path(__file__).resolve().parent / "web"

    async def index(_request: web.Request) -> web.FileResponse:
        return web.FileResponse(web_dir / "index.html")

    app = web.Application()
    app["hub"] = hub
    app.router.add_get("/ws", hub.handle_ws)
    app.router.add_get("/", index)
    app.router.add_static("/", web_dir)
    return app

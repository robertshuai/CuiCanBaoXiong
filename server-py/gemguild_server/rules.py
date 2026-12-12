from __future__ import annotations

import json
import random
from dataclasses import dataclass, field
from pathlib import Path
from typing import Any, Dict, List, Optional, Tuple

GEM_COLORS = ("CRIMSON", "AZURE", "EMERALD", "VIOLET", "PEARL")
TOKEN_TYPES = ("CRIMSON", "AZURE", "EMERALD", "VIOLET", "PEARL", "GOLD")
GEM_DISPLAY = {
    "CRIMSON": "绯莓晶",
    "AZURE": "冰海晶",
    "EMERALD": "翠竹晶",
    "VIOLET": "星紫晶",
    "PEARL": "霜月晶",
    "GOLD": "蜜珀金",
}
TIER_DISPLAY = {
    1: "1级·采掘熊洞",
    2: "2级·宝熊工坊",
    3: "3级·皇室熊殿",
}
GEM_SHAPE = {
    "CRIMSON": "◆",
    "AZURE": "●",
    "EMERALD": "▲",
    "VIOLET": "⬡",
    "PEARL": "■",
    "GOLD": "★",
}

TARGET_POINTS = 15
MAX_TOKENS = 10
MAX_RESERVED = 3
MAX_LOG_ENTRIES = 16
EXPECTED_TIER_COUNTS = {1: 40, 2: 30, 3: 20}


def config_for_player_count(player_count: int) -> Tuple[int, int, int, int]:
    """Returns (gem_supply, gold_supply, patron_count, market_slots)."""
    if player_count == 2:
        return 4, 5, 3, 4
    if player_count == 3:
        return 5, 5, 4, 4
    if player_count == 4:
        return 7, 5, 5, 4
    if player_count == 5:
        return 8, 6, 6, 5
    if player_count == 6:
        return 10, 7, 7, 5
    raise ValueError(f"Supported player_count is 2..6, got {player_count}")


def load_default_deck() -> Tuple[List[Dict[str, Any]], List[Dict[str, Any]]]:
    deck_dir = Path(__file__).resolve().parent / "deck"
    cards = json.loads((deck_dir / "cards_v1.json").read_text(encoding="utf-8"))
    patrons = json.loads((deck_dir / "patrons_v1.json").read_text(encoding="utf-8"))
    validate_deck(cards, patrons)
    return cards, patrons


def validate_deck(cards: List[Dict[str, Any]], patrons: List[Dict[str, Any]]) -> None:
    expected_total = sum(EXPECTED_TIER_COUNTS.values())
    if len(cards) != expected_total:
        raise ValueError(f"Expected {expected_total} cards, got {len(cards)}")
    card_ids = set()
    for c in cards:
        cid = c.get("id", "")
        if not cid or cid in card_ids:
            raise ValueError(f"Invalid or duplicate card ID: {cid}")
        card_ids.add(cid)
        if c.get("tier") not in (1, 2, 3):
            raise ValueError(f"Invalid tier for {cid}")
        if c.get("bonus") not in GEM_COLORS:
            raise ValueError(f"Invalid bonus color for {cid}")
        if c.get("points", -1) < 0:
            raise ValueError(f"Negative points for {cid}")
        cost = c.get("cost", {})
        if not cost or any(k not in GEM_COLORS or v < 0 for k, v in cost.items()) or sum(cost.values()) <= 0:
            raise ValueError(f"Invalid cost for {cid}")

    for tier, tier_total in EXPECTED_TIER_COUNTS.items():
        t_cards = [c for c in cards if c["tier"] == tier]
        if len(t_cards) != tier_total:
            raise ValueError(f"Tier {tier} must have {tier_total} cards")
        per_color = tier_total // len(GEM_COLORS)
        for color in GEM_COLORS:
            if sum(1 for c in t_cards if c["bonus"] == color) != per_color:
                raise ValueError(f"Tier {tier} color {color} must have {per_color} cards")

    if len(patrons) != 10:
        raise ValueError(f"Expected 10 patrons, got {len(patrons)}")
    patron_ids = set()
    for p in patrons:
        pid = p.get("id", "")
        if not pid or pid in patron_ids:
            raise ValueError(f"Invalid or duplicate patron ID: {pid}")
        patron_ids.add(pid)
        if p.get("points", 0) <= 0:
            raise ValueError(f"Invalid points for patron {pid}")
        req = p.get("requirement", {})
        if not req or any(k not in GEM_COLORS or v <= 0 for k, v in req.items()):
            raise ValueError(f"Invalid requirement for patron {pid}")


@dataclass
class PlayerState:
    seat: int
    name: str = ""
    tokens: Dict[str, int] = field(default_factory=lambda: {t: 0 for t in TOKEN_TYPES})
    discounts: Dict[str, int] = field(default_factory=lambda: {c: 0 for c in GEM_COLORS})
    purchased_count: int = 0
    points: int = 0
    reserved: List[Dict[str, Any]] = field(default_factory=list)
    patrons: List[Dict[str, Any]] = field(default_factory=list)

    def __post_init__(self) -> None:
        if not self.name:
            self.name = f"座位 {self.seat + 1}"

    def total_tokens(self) -> int:
        return sum(self.tokens.values())


@dataclass
class GameState:
    match_id: str
    revision: int
    seed: int
    player_count: int
    market_slots: int
    starting_seat: int
    current_seat: int
    round: int
    supply: Dict[str, int]
    decks: Dict[int, List[Dict[str, Any]]]
    market: Dict[int, List[Optional[Dict[str, Any]]]]
    patrons: List[Dict[str, Any]]
    players: List[PlayerState]
    pending_phase: str = "NONE"
    eligible_patron_ids: List[str] = field(default_factory=list)
    final_round_triggered: bool = False
    consecutive_passes: int = 0
    status: str = "IN_PROGRESS"
    winner_seat: Optional[int] = None
    winner_seats: List[int] = field(default_factory=list)
    end_reason: Optional[str] = None
    last_action_summary: Optional[str] = None
    action_log: List[str] = field(default_factory=list)

    def to_player_view(self, viewer_seat: int) -> Dict[str, Any]:
        self_p = self.players[viewer_seat]
        opponents = []
        for offset in range(1, self.player_count):
            opp_seat = (viewer_seat + offset) % self.player_count
            opp_p = self.players[opp_seat]
            opponents.append(
                {
                    "seat": opp_p.seat,
                    "name": opp_p.name,
                    "tokens": dict(opp_p.tokens),
                    "discounts": dict(opp_p.discounts),
                    "purchasedCount": opp_p.purchased_count,
                    "points": opp_p.points,
                    "reservedCount": len(opp_p.reserved),
                    "patrons": list(opp_p.patrons),
                }
            )
        eligible = (
            [p for p in self.patrons if p["id"] in self.eligible_patron_ids]
            if self.pending_phase == "SELECT_PATRON" and self.current_seat == viewer_seat
            else []
        )
        return {
            "matchId": self.match_id,
            "revision": self.revision,
            "playerCount": self.player_count,
            "marketSlots": self.market_slots,
            "viewerSeat": viewer_seat,
            "startingSeat": self.starting_seat,
            "currentSeat": self.current_seat,
            "round": self.round,
            "pendingPhase": self.pending_phase,
            "eligiblePatrons": eligible,
            "supply": dict(self.supply),
            "deckCounts": {str(t): len(self.decks[t]) for t in (1, 2, 3)},
            "market": {str(t): list(self.market[t]) for t in (1, 2, 3)},
            "patrons": list(self.patrons),
            "self": {
                "seat": self_p.seat,
                "name": self_p.name,
                "tokens": dict(self_p.tokens),
                "discounts": dict(self_p.discounts),
                "purchasedCount": self_p.purchased_count,
                "points": self_p.points,
                "reserved": list(self_p.reserved),
                "patrons": list(self_p.patrons),
            },
            "opponents": opponents,
            "finalRoundTriggered": self.final_round_triggered,
            "status": self.status,
            "winnerSeat": self.winner_seat,
            "winnerSeats": list(self.winner_seats),
            "endReason": self.end_reason,
            "lastActionSummary": self.last_action_summary,
            "actionLog": list(self.action_log),
        }


class RuleRejected(Exception):
    def __init__(self, code: str, message: str):
        super().__init__(message)
        self.code = code
        self.message = message


def new_match(
    match_id: str,
    seed: int,
    bundle: Optional[Tuple[List[Dict[str, Any]], List[Dict[str, Any]]]] = None,
    starting_seat_override: Optional[int] = None,
    player_count: int = 2,
    player_names: Optional[List[str]] = None,
) -> GameState:
    cards, patrons = bundle if bundle is not None else load_default_deck()
    gem_supply, gold_supply, patron_count, market_slots = config_for_player_count(player_count)
    rng = random.Random(seed)
    starting_seat = starting_seat_override if starting_seat_override is not None else rng.randrange(player_count)

    decks: Dict[int, List[Dict[str, Any]]] = {}
    market: Dict[int, List[Optional[Dict[str, Any]]]] = {}
    for tier in (1, 2, 3):
        tier_cards = [c for c in cards if c["tier"] == tier]
        rng.shuffle(tier_cards)
        market[tier] = list(tier_cards[:market_slots])
        decks[tier] = list(tier_cards[market_slots:])

    patron_pool = list(patrons)
    rng.shuffle(patron_pool)
    chosen_patrons = patron_pool[:patron_count]

    supply = {t: (gold_supply if t == "GOLD" else gem_supply) for t in TOKEN_TYPES}
    names = player_names or []
    players = [
        PlayerState(seat=i, name=(names[i].strip() if i < len(names) and names[i].strip() else f"座位 {i + 1}"))
        for i in range(player_count)
    ]
    start_msg = f"对局开始（{player_count}人局），【{players[starting_seat].name}】先手"
    return GameState(
        match_id=match_id,
        revision=1,
        seed=seed,
        player_count=player_count,
        market_slots=market_slots,
        starting_seat=starting_seat,
        current_seat=starting_seat,
        round=1,
        supply=supply,
        decks=decks,
        market=market,
        patrons=chosen_patrons,
        players=players,
        last_action_summary=start_msg,
        action_log=[start_msg],
    )


def calculate_payment(player: PlayerState, card: Dict[str, Any]) -> Tuple[Dict[str, int], int, int, bool]:
    """Returns (spent_gems, spent_gold, shortfall, affordable)."""
    spent_gems: Dict[str, int] = {}
    gold_needed = 0
    for color, raw_cost in card["cost"].items():
        discount = player.discounts.get(color, 0)
        net = max(0, raw_cost - discount)
        avail = player.tokens.get(color, 0)
        paid = min(net, avail)
        if paid > 0:
            spent_gems[color] = paid
        gold_needed += net - paid
    avail_gold = player.tokens.get("GOLD", 0)
    shortfall = max(0, gold_needed - avail_gold)
    return spent_gems, min(gold_needed, avail_gold), shortfall, shortfall == 0


def has_any_legal_main_action(state: GameState, seat: int) -> bool:
    if state.status != "IN_PROGRESS" or state.pending_phase != "NONE":
        return False
    player = state.players[seat]
    if any(state.supply.get(c, 0) > 0 for c in GEM_COLORS):
        return True
    if len(player.reserved) < MAX_RESERVED:
        if any(card is not None for slots in state.market.values() for card in slots):
            return True
        if any(len(d) > 0 for d in state.decks.values()):
            return True
    for slots in state.market.values():
        for card in slots:
            if card is not None and calculate_payment(player, card)[3]:
                return True
    return any(calculate_payment(player, card)[3] for card in player.reserved)


def _append_log(state: GameState, entry: str) -> None:
    state.action_log.append(f"R{state.round} {entry}")
    if len(state.action_log) > MAX_LOG_ENTRIES:
        state.action_log = state.action_log[-MAX_LOG_ENTRIES:]


def apply_action(state: GameState, seat: int, action: Dict[str, Any]) -> GameState:
    if state.status != "IN_PROGRESS":
        raise RuleRejected("MATCH_FINISHED", "对局已结束")
    if not (0 <= seat < state.player_count):
        raise RuleRejected("INVALID_SEAT", "无效座位")
    if seat != state.current_seat:
        raise RuleRejected("NOT_YOUR_TURN", "还没轮到你的回合")

    if state.pending_phase == "DISCARD_TOKENS":
        return _handle_discard(state, seat, action)
    if state.pending_phase == "SELECT_PATRON":
        return _handle_select_patron(state, seat, action)
    return _handle_main_action(state, seat, action)


def _handle_discard(state: GameState, seat: int, action: Dict[str, Any]) -> GameState:
    if action.get("type") != "discard_tokens":
        raise RuleRejected("PENDING_DISCARD", "请先退还多余宝石至 10 枚以内")
    player = state.players[seat]
    tokens_map: Dict[str, int] = action.get("tokens", {})
    excess = player.total_tokens() - MAX_TOKENS
    if sum(tokens_map.values()) != excess:
        raise RuleRejected("INVALID_DISCARD_COUNT", f"需要恰好退还 {excess} 枚宝石")
    for tok, amt in tokens_map.items():
        if tok not in TOKEN_TYPES or amt < 0:
            raise RuleRejected("NEGATIVE_TOKEN", "退还数量无效")
        if amt > player.tokens.get(tok, 0):
            raise RuleRejected("INSUFFICIENT_TOKEN", f"持有的 {GEM_DISPLAY.get(tok, tok)} 不足")

    for tok, amt in tokens_map.items():
        if amt > 0:
            player.tokens[tok] -= amt
            state.supply[tok] += amt
    state.pending_phase = "NONE"
    summary = f"【{player.name}】退还了 {excess} 枚宝石"
    state.last_action_summary = summary
    _append_log(state, summary)
    return _resolve_patrons_and_advance(state, seat)


def _handle_select_patron(state: GameState, seat: int, action: Dict[str, Any]) -> GameState:
    if action.get("type") != "select_patron":
        raise RuleRejected("PENDING_PATRON", "请先选择一位宝熊贵宾")
    patron_id = action.get("patronId")
    if patron_id not in state.eligible_patron_ids:
        raise RuleRejected("INVALID_PATRON", "该宝熊贵宾不在可选列表中")
    patron = next((p for p in state.patrons if p["id"] == patron_id), None)
    if patron is None:
        raise RuleRejected("PATRON_NOT_FOUND", "找不到指定宝熊贵宾")
    _grant_patron(state, seat, patron, standalone=True)
    return _advance_turn_or_finish(state)


def _handle_main_action(state: GameState, seat: int, action: Dict[str, Any]) -> GameState:
    player = state.players[seat]
    atype = action.get("type")

    if atype == "take_3_different":
        colors = list(dict.fromkeys(action.get("colors", [])))
        if any(c not in GEM_COLORS or state.supply.get(c, 0) <= 0 for c in colors):
            raise RuleRejected("SUPPLY_EMPTY", "所选颜色库存不足")
        avail_count = sum(1 for c in GEM_COLORS if state.supply.get(c, 0) > 0)
        if avail_count == 0:
            raise RuleRejected("NO_GEMS_AVAILABLE", "公共区已无可用宝石")
        expected = min(3, avail_count)
        if len(colors) != expected:
            msg = "必须选择 3 种不同颜色" if avail_count >= 3 else f"库存不足 3 种，必须拿尽可用的 {expected} 种颜色"
            raise RuleRejected("INVALID_TAKE_COUNT", msg)
        for c in colors:
            state.supply[c] -= 1
            player.tokens[c] += 1
        state.consecutive_passes = 0
        summary = f"【{player.name}】拿取了 {' '.join(GEM_SHAPE[c] + GEM_DISPLAY[c] for c in colors)}"
        state.last_action_summary = summary
        _append_log(state, summary)
        return _finish_main_action(state, seat)

    if atype == "take_2_same":
        color = action.get("color")
        if color not in GEM_COLORS or state.supply.get(color, 0) < 4:
            raise RuleRejected("NEED_4_TO_TAKE_2", "拿取同色 2 枚要求该色库存至少 4 枚")
        state.supply[color] -= 2
        player.tokens[color] += 2
        state.consecutive_passes = 0
        summary = f"【{player.name}】拿取了 2 枚 {GEM_SHAPE[color]}{GEM_DISPLAY[color]}"
        state.last_action_summary = summary
        _append_log(state, summary)
        return _finish_main_action(state, seat)

    if atype == "reserve_public":
        if len(player.reserved) >= MAX_RESERVED:
            raise RuleRejected("RESERVE_LIMIT", f"最多只能预留 {MAX_RESERVED} 张牌")
        tier = action.get("tier")
        slot = action.get("slotIndex")
        if tier not in (1, 2, 3) or not isinstance(slot, int) or not (0 <= slot < state.market_slots):
            raise RuleRejected("INVALID_SLOT", "无效的牌位")
        card = state.market[tier][slot]
        if card is None:
            raise RuleRejected("EMPTY_SLOT", "该牌位为空")
        state.market[tier][slot] = state.decks[tier].pop(0) if state.decks[tier] else None
        gained_gold = 1 if state.supply.get("GOLD", 0) > 0 else 0
        if gained_gold:
            state.supply["GOLD"] -= 1
            player.tokens["GOLD"] += 1
        player.reserved.append(card)
        state.consecutive_passes = 0
        summary = f"【{player.name}】预留了「{card['title']}」" + ("（+1蜜珀金）" if gained_gold else "")
        state.last_action_summary = summary
        _append_log(state, summary)
        return _finish_main_action(state, seat)

    if atype == "reserve_deck_top":
        if len(player.reserved) >= MAX_RESERVED:
            raise RuleRejected("RESERVE_LIMIT", f"最多只能预留 {MAX_RESERVED} 张牌")
        tier = action.get("tier")
        if tier not in (1, 2, 3):
            raise RuleRejected("INVALID_TIER", "无效等级")
        if not state.decks[tier]:
            raise RuleRejected("DECK_EMPTY", "该等级牌堆已空")
        card = state.decks[tier].pop(0)
        gained_gold = 1 if state.supply.get("GOLD", 0) > 0 else 0
        if gained_gold:
            state.supply["GOLD"] -= 1
            player.tokens["GOLD"] += 1
        player.reserved.append(card)
        state.consecutive_passes = 0
        summary = f"【{player.name}】盲留了 {TIER_DISPLAY.get(tier, f'{tier}级')} 牌顶" + ("（+1蜜珀金）" if gained_gold else "")
        state.last_action_summary = summary
        _append_log(state, summary)
        return _finish_main_action(state, seat)

    if atype == "buy_public":
        tier = action.get("tier")
        slot = action.get("slotIndex")
        if tier not in (1, 2, 3) or not isinstance(slot, int) or not (0 <= slot < state.market_slots):
            raise RuleRejected("INVALID_SLOT", "无效的牌位")
        card = state.market[tier][slot]
        if card is None:
            raise RuleRejected("EMPTY_SLOT", "该牌位为空")
        spent_gems, spent_gold, _short, affordable = calculate_payment(player, card)
        if not affordable:
            raise RuleRejected("INSUFFICIENT_FUNDS", "宝晶与蜜珀金不足以购买该牌")
        state.market[tier][slot] = state.decks[tier].pop(0) if state.decks[tier] else None
        _apply_purchase(state, player, card, spent_gems, spent_gold)
        state.consecutive_passes = 0
        summary = f"【{player.name}】购买了「{card['title']}」(+{card['points']}分 {GEM_SHAPE[card['bonus']]})"
        state.last_action_summary = summary
        _append_log(state, summary)
        return _finish_main_action(state, seat)

    if atype == "buy_reserved":
        card_id = action.get("cardId")
        idx = next((i for i, c in enumerate(player.reserved) if c["id"] == card_id), -1)
        if idx < 0:
            raise RuleRejected("RESERVED_NOT_FOUND", "你的预留区没有这张牌")
        card = player.reserved[idx]
        spent_gems, spent_gold, _short, affordable = calculate_payment(player, card)
        if not affordable:
            raise RuleRejected("INSUFFICIENT_FUNDS", "宝晶与蜜珀金不足以购买该预留牌")
        player.reserved.pop(idx)
        _apply_purchase(state, player, card, spent_gems, spent_gold)
        state.consecutive_passes = 0
        summary = f"【{player.name}】购入预留牌「{card['title']}」(+{card['points']}分 {GEM_SHAPE[card['bonus']]})"
        state.last_action_summary = summary
        _append_log(state, summary)
        return _finish_main_action(state, seat)

    if atype == "pass_turn":
        if has_any_legal_main_action(state, seat):
            raise RuleRejected("PASS_NOT_ALLOWED", "仍有合法主动作可执行，不能跳过")
        state.consecutive_passes += 1
        summary = f"【{player.name}】无合法动作，跳过回合"
        state.last_action_summary = summary
        _append_log(state, summary)
        if state.consecutive_passes >= state.player_count:
            state.revision += 1
            return _finalize_match(state, "STALEMATE_PASS")
        return _advance_turn_or_finish(state)

    raise RuleRejected("WRONG_PHASE", "无效或非当前阶段的动作")


def _apply_purchase(
    state: GameState,
    player: PlayerState,
    card: Dict[str, Any],
    spent_gems: Dict[str, int],
    spent_gold: int,
) -> None:
    for color, amt in spent_gems.items():
        if amt > 0:
            player.tokens[color] -= amt
            state.supply[color] += amt
    if spent_gold > 0:
        player.tokens["GOLD"] -= spent_gold
        state.supply["GOLD"] += spent_gold
    player.discounts[card["bonus"]] += 1
    player.purchased_count += 1
    player.points += card["points"]


def _finish_main_action(state: GameState, seat: int) -> GameState:
    if state.players[seat].total_tokens() > MAX_TOKENS:
        state.revision += 1
        state.pending_phase = "DISCARD_TOKENS"
        return state
    return _resolve_patrons_and_advance(state, seat)


def _resolve_patrons_and_advance(state: GameState, seat: int) -> GameState:
    player = state.players[seat]
    eligible = [
        p
        for p in state.patrons
        if all(player.discounts.get(c, 0) >= req for c, req in p["requirement"].items())
    ]
    if not eligible:
        return _advance_turn_or_finish(state)
    if len(eligible) == 1:
        _grant_patron(state, seat, eligible[0], standalone=False)
        return _advance_turn_or_finish(state)
    state.revision += 1
    state.pending_phase = "SELECT_PATRON"
    state.eligible_patron_ids = [p["id"] for p in eligible]
    return state


def _grant_patron(state: GameState, seat: int, patron: Dict[str, Any], standalone: bool) -> None:
    player = state.players[seat]
    player.points += patron["points"]
    player.patrons.append(patron)
    state.patrons = [p for p in state.patrons if p["id"] != patron["id"]]
    state.pending_phase = "NONE"
    state.eligible_patron_ids = []
    msg = f"【{player.name}】赢得宝熊贵宾「{patron['name']}」青睐(+{patron['points']}分)"
    if standalone:
        state.last_action_summary = msg
    else:
        prefix = f"{state.last_action_summary}；" if state.last_action_summary else ""
        state.last_action_summary = f"{prefix}赢得贵宾「{patron['name']}」(+{patron['points']}分)"
    _append_log(state, msg)


def _advance_turn_or_finish(state: GameState) -> GameState:
    final_triggered = state.final_round_triggered or any(p.points >= TARGET_POINTS for p in state.players)
    next_seat = (state.current_seat + 1) % state.player_count
    finishing_round = next_seat == state.starting_seat
    state.revision += 1
    state.final_round_triggered = final_triggered
    if final_triggered and finishing_round:
        return _finalize_match(state, "TARGET_SCORE_REACHED")
    if finishing_round:
        state.round += 1
    state.current_seat = next_seat
    state.pending_phase = "NONE"
    state.eligible_patron_ids = []
    return state


def _finalize_match(state: GameState, reason: str) -> GameState:
    max_pts = max(p.points for p in state.players)
    top = [p for p in state.players if p.points == max_pts]
    min_purch = min(p.purchased_count for p in top)
    winners = [p.seat for p in top if p.purchased_count == min_purch]
    single = winners[0] if len(winners) == 1 else None

    state.status = "FINISHED"
    state.pending_phase = "NONE"
    state.eligible_patron_ids = []
    state.winner_seat = single
    state.winner_seats = winners
    state.end_reason = reason
    summary = (
        f"【{state.players[single].name}】获胜！（{max_pts} 分）"
        if single is not None
        else f"平局！{'、'.join('【' + state.players[s].name + '】' for s in winners)} 并列第一（{max_pts} 分）"
    )
    state.last_action_summary = summary
    _append_log(state, summary)
    return state


def choose_ai_action(state: GameState, seat: int, difficulty: str = "NORMAL") -> Dict[str, Any]:
    player = state.players[seat]
    if state.pending_phase == "DISCARD_TOKENS":
        need = max(0, player.total_tokens() - MAX_TOKENS)
        demand = _color_demand(state, player, top_n=3 if difficulty == "HARD" else 1)
        order = sorted(TOKEN_TYPES, key=lambda t: 999.0 if t == "GOLD" else demand.get(t, 0.0))
        disc: Dict[str, int] = {}
        for tok in order:
            if need <= 0:
                break
            take = min(player.tokens.get(tok, 0), need)
            if take > 0:
                disc[tok] = take
                need -= take
        return {"type": "discard_tokens", "tokens": disc}

    if state.pending_phase == "SELECT_PATRON":
        return {"type": "select_patron", "patronId": state.eligible_patron_ids[0]}

    pub_cards = [
        (tier, idx, c)
        for tier in (3, 2, 1)
        for idx, c in enumerate(state.market[tier])
        if c is not None
    ]

    # Buy check
    buy_opts: List[Tuple[float, Dict[str, Any]]] = []
    for c in player.reserved:
        if calculate_payment(player, c)[3]:
            score = _score_card(state, player, c, 0) if difficulty == "HARD" else (c["points"] * 10 - sum(c["cost"].values()))
            buy_opts.append((score, {"type": "buy_reserved", "cardId": c["id"]}))
    for tier, idx, c in pub_cards:
        if calculate_payment(player, c)[3]:
            score = _score_card(state, player, c, 0) if difficulty == "HARD" else (c["points"] * 10 - sum(c["cost"].values()))
            buy_opts.append((score, {"type": "buy_public", "tier": tier, "slotIndex": idx}))
    if buy_opts:
        buy_opts.sort(key=lambda x: x[0], reverse=True)
        return buy_opts[0][1]

    # Hard tactical reserve
    if difficulty == "HARD" and len(player.reserved) < MAX_RESERVED and state.supply.get("GOLD", 0) > 0 and player.total_tokens() <= 9:
        close_high = [
            (tier, idx, c)
            for tier, idx, c in pub_cards
            if c["points"] >= 3 and 1 <= calculate_payment(player, c)[2] <= 2
        ]
        if close_high:
            best = max(close_high, key=lambda x: _score_card(state, player, x[2], calculate_payment(player, x[2])[2]))
            return {"type": "reserve_public", "tier": best[0], "slotIndex": best[1]}

    demand = _color_demand(state, player, top_n=3)
    avail = sorted([c for c in GEM_COLORS if state.supply.get(c, 0) > 0], key=lambda c: demand.get(c, 0.0), reverse=True)
    if avail:
        top = avail[0]
        if state.supply.get(top, 0) >= 4 and demand.get(top, 0.0) >= 2.2 and player.total_tokens() <= 8:
            return {"type": "take_2_same", "color": top}
        return {"type": "take_3_different", "colors": avail[:3]}

    if len(player.reserved) < MAX_RESERVED:
        if pub_cards:
            return {"type": "reserve_public", "tier": pub_cards[0][0], "slotIndex": pub_cards[0][1]}
        for tier in (2, 1, 3):
            if state.decks[tier]:
                return {"type": "reserve_deck_top", "tier": tier}
    return {"type": "pass_turn"}


def _score_card(state: GameState, player: PlayerState, card: Dict[str, Any], shortfall: int) -> float:
    patron_gain = 0
    for p in state.patrons:
        if all((player.discounts.get(c, 0) + (1 if c == card["bonus"] else 0)) >= req for c, req in p["requirement"].items()):
            patron_gain = max(patron_gain, p["points"])
    if player.points + card["points"] + patron_gain >= TARGET_POINTS:
        return 1000.0 + card["points"] - shortfall * 10.0
    align = sum(1.5 for p in state.patrons if p["requirement"].get(card["bonus"], 0) > player.discounts.get(card["bonus"], 0))
    engine = 2.6 if sum(player.discounts.values()) < 7 else 1.0
    net_cost = sum(max(0, raw - player.discounts.get(c, 0)) for c, raw in card["cost"].items())
    return card["points"] * 3.4 + patron_gain * 3.5 + align + engine - net_cost * 0.45 - shortfall * 1.8


def _color_demand(state: GameState, player: PlayerState, top_n: int) -> Dict[str, float]:
    all_cards = list(player.reserved) + [c for tier in (3, 2, 1) for c in state.market[tier] if c is not None]
    scored = sorted(
        [(c, _score_card(state, player, c, calculate_payment(player, c)[2])) for c in all_cards],
        key=lambda x: x[1],
        reverse=True,
    )[: max(1, top_n)]
    demand = {c: 0.1 for c in GEM_COLORS}
    for idx, (card, _) in enumerate(scored):
        w = 1.0 / (idx + 1)
        for col, raw in card["cost"].items():
            missing = max(0, raw - player.discounts.get(col, 0) - player.tokens.get(col, 0))
            if missing > 0:
                demand[col] += missing * w
    return demand

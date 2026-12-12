package io.github.robertshuai.gemguild.lan

import io.github.robertshuai.gemguild.core.AiBot
import io.github.robertshuai.gemguild.core.AiDifficulty
import io.github.robertshuai.gemguild.core.ApplyResult
import io.github.robertshuai.gemguild.core.DeckLoader
import io.github.robertshuai.gemguild.core.GameState
import io.github.robertshuai.gemguild.core.MatchStatus
import io.github.robertshuai.gemguild.core.Rules
import io.ktor.server.application.Application
import io.ktor.server.application.install
import io.ktor.server.cio.CIO
import io.ktor.server.engine.ApplicationEngine
import io.ktor.server.engine.embeddedServer
import io.ktor.server.routing.routing
import io.ktor.server.websocket.DefaultWebSocketServerSession
import io.ktor.server.websocket.WebSockets
import io.ktor.server.websocket.pingPeriod
import io.ktor.server.websocket.timeout
import io.ktor.server.websocket.webSocket
import io.ktor.websocket.CloseReason
import io.ktor.websocket.Frame
import io.ktor.websocket.close
import io.ktor.websocket.readText
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.encodeToString
import java.security.SecureRandom
import java.time.Duration
import java.util.concurrent.ConcurrentHashMap

class GameServer(
    private val host: String = "0.0.0.0",
    private val port: Int = 0,
    val multiRoom: Boolean = false,
    private val disconnectGraceMs: Long = 120_000L,
    private val aiTurnDelayMs: Long = 700L,
    private val startingSeatOverride: Int? = null,
    private val webContentInstaller: (Application.() -> Unit)? = null
) {
    companion object {
        private val NORMAL_AI_NAMES = listOf("憨憨棕熊", "贪吃蜜熊", "打盹团子", "迷糊雪熊", "好奇小熊", "圆滚浣熊")
        private val HARD_AI_NAMES = listOf("精算熊猫", "极光熊王", "星冕白熊", "铁掌宗师", "幻瞳熊爵", "金冕熊皇")

        fun bearAiName(difficulty: AiDifficulty, seat: Int): String {
            val pool = if (difficulty == AiDifficulty.HARD) HARD_AI_NAMES else NORMAL_AI_NAMES
            return pool[seat % pool.size]
        }
    }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val random = SecureRandom()
    private val bundle by lazy { DeckLoader.loadDefault() }

    private data class SeatSlot(
        var seat: Int,
        var occupied: Boolean = false,
        var connected: Boolean = false,
        var playerName: String = "玩家${seat + 1}",
        var isAi: Boolean = false,
        var aiDifficulty: AiDifficulty? = null,
        var reconnectToken: String? = null,
        var session: DefaultWebSocketServerSession? = null,
        var disconnectDeadlineMs: Long? = null,
        var graceJob: Job? = null
    ) {
        fun clear() {
            graceJob?.cancel()
            graceJob = null
            occupied = false
            connected = false
            playerName = "玩家${seat + 1}"
            isAi = false
            aiDifficulty = null
            reconnectToken = null
            session = null
            disconnectDeadlineMs = null
        }

        fun toStatus() = SeatStatus(
            seat = seat,
            occupied = occupied,
            connected = connected,
            playerName = playerName,
            isAi = isAi,
            aiDifficulty = aiDifficulty,
            disconnectDeadlineMs = disconnectDeadlineMs
        )
    }

    private class Room(
        val roomId: String,
        val joinCode: String,
        var maxPlayers: Int,
        var isPublic: Boolean,
        val hostSeat: Int = 0
    ) {
        val mutex = Mutex()
        val seats = MutableList(6) { SeatSlot(it) }
        var activePlayerCount: Int = 0
        var gameState: GameState? = null
        val processedActionIds = LinkedHashSet<String>()
        val rematchVotes = mutableSetOf<Int>()
        var aiJob: Job? = null
        var closed: Boolean = false

        fun visibleSeats(): List<SeatSlot> {
            val count = if (gameState != null) activePlayerCount else maxPlayers
            return seats.take(count)
        }

        fun seatStatuses(): List<SeatStatus> = visibleSeats().map { it.toStatus() }

        fun occupiedCount(): Int = seats.take(maxPlayers).count { it.occupied }

        fun isFull(): Boolean = occupiedCount() >= maxPlayers

        fun allHumansConnected(): Boolean =
            visibleSeats().filter { it.occupied && !it.isAi }.all { it.connected }

        fun hasConnectedHuman(): Boolean =
            visibleSeats().any { it.occupied && !it.isAi && it.connected }

        fun canStart(): Boolean =
            gameState == null && occupiedCount() in 2..maxPlayers && hasConnectedHuman() && allHumansConnected()
    }

    private data class SessionBinding(val roomId: String, var seat: Int)

    private val rooms = ConcurrentHashMap<String, Room>()
    private val sessionBindings = ConcurrentHashMap<DefaultWebSocketServerSession, SessionBinding>()
    private var engine: ApplicationEngine? = null

    fun start() {
        if (engine != null) return
        engine = embeddedServer(CIO, host = host, port = port) {
            install(WebSockets) {
                pingPeriod = Duration.ofSeconds(15)
                timeout = Duration.ofSeconds(30)
                maxFrameSize = ProtocolConfig.MAX_FRAME_BYTES
                masking = false
            }
            routing {
                webSocket("/ws") {
                    handleConnection(this)
                }
            }
            webContentInstaller?.invoke(this)
        }.start(wait = false)
    }

    suspend fun actualPort(): Int {
        val eng = engine ?: error("Server not started")
        return eng.resolvedConnectors().first().port
    }

    fun stop() {
        rooms.values.forEach { room ->
            room.closed = true
            room.aiJob?.cancel()
            room.seats.forEach { slot -> slot.graceJob?.cancel() }
        }
        rooms.clear()
        sessionBindings.clear()
        engine?.stop(200, 500)
        engine = null
        scope.cancel()
    }

    private suspend fun handleConnection(session: DefaultWebSocketServerSession) {
        try {
            for (frame in session.incoming) {
                if (frame !is Frame.Text) continue
                val text = frame.readText()
                if (text.toByteArray(Charsets.UTF_8).size > ProtocolConfig.MAX_FRAME_BYTES) {
                    sendTo(session, ServerMessage.Reject("FRAME_TOO_LARGE", "消息超出 64 KiB 限制"))
                    continue
                }
                val msg = try {
                    ProtocolConfig.json.decodeFromString<ClientMessage>(text)
                } catch (_: Exception) {
                    sendTo(session, ServerMessage.Reject("BAD_JSON", "消息格式错误"))
                    continue
                }
                if (msg.protocolVersion != ProtocolConfig.PROTOCOL_VERSION) {
                    sendTo(
                        session,
                        ServerMessage.Reject(
                            "UNSUPPORTED_PROTOCOL",
                            "协议版本不兼容（需要 v${ProtocolConfig.PROTOCOL_VERSION}）"
                        )
                    )
                    continue
                }
                dispatchMessage(session, msg)
            }
        } finally {
            handleDisconnect(session)
        }
    }

    private suspend fun dispatchMessage(session: DefaultWebSocketServerSession, msg: ClientMessage) {
        when (msg) {
            is ClientMessage.Ping -> sendTo(session, ServerMessage.Pong(msg.timestamp))
            is ClientMessage.ListRooms -> {
                val list = rooms.values.filter { !it.closed }.map { room ->
                    RoomSummary(
                        roomId = room.roomId,
                        hostName = room.seats[0].playerName,
                        playerCount = if (room.gameState != null) room.activePlayerCount else room.occupiedCount(),
                        maxPlayers = if (room.gameState != null) room.activePlayerCount else room.maxPlayers,
                        isPublic = room.isPublic,
                        status = when {
                            room.gameState?.status == MatchStatus.FINISHED -> "已结束"
                            room.gameState != null -> "对局中"
                            room.isFull() -> "已满员"
                            else -> "等待加入"
                        }
                    )
                }
                sendTo(session, ServerMessage.RoomList(list))
            }
            is ClientMessage.CreateRoom -> handleCreateRoom(session, msg)
            is ClientMessage.UpdateRoomConfig -> handleUpdateRoomConfig(session, msg)
            is ClientMessage.AddAi -> handleAddAi(session, msg)
            is ClientMessage.RemoveSeat -> handleRemoveSeat(session, msg)
            is ClientMessage.Join -> handleJoin(session, msg)
            is ClientMessage.Rejoin -> handleRejoin(session, msg)
            is ClientMessage.StartGame -> handleStartGame(session)
            is ClientMessage.Action -> handleAction(session, msg)
            is ClientMessage.Rematch -> handleRematch(session, msg)
            is ClientMessage.Leave -> handleLeave(session)
        }
    }

    private suspend fun handleCreateRoom(session: DefaultWebSocketServerSession, msg: ClientMessage.CreateRoom) {
        if (sessionBindings.containsKey(session)) {
            sendTo(session, ServerMessage.Reject("ALREADY_IN_ROOM", "你已在房间中"))
            return
        }
        if (!multiRoom && rooms.isNotEmpty()) {
            sendTo(session, ServerMessage.Reject("HOST_SINGLE_ROOM", "手机房主仅支持单个房间"))
            return
        }
        val maxP = msg.maxPlayers.coerceIn(2, 6)
        val roomId = generateRoomId()
        val joinCode = generateJoinCode()
        val room = Room(roomId = roomId, joinCode = joinCode, maxPlayers = maxP, isPublic = msg.isPublic)
        val token = generateToken()
        val name = msg.playerName.trim().ifBlank { "玩家1" }.take(16)

        room.mutex.withLock {
            val slot = room.seats[0]
            slot.occupied = true
            slot.connected = true
            slot.playerName = name
            slot.reconnectToken = token
            slot.session = session
            rooms[roomId] = room
            sessionBindings[session] = SessionBinding(roomId, 0)
            sendTo(
                session,
                ServerMessage.RoomCreated(
                    roomId = roomId,
                    joinCode = joinCode,
                    seat = 0,
                    reconnectToken = token,
                    seats = room.seatStatuses(),
                    maxPlayers = room.maxPlayers,
                    isPublic = room.isPublic,
                    canStart = room.canStart()
                )
            )
        }
    }

    private suspend fun handleUpdateRoomConfig(session: DefaultWebSocketServerSession, msg: ClientMessage.UpdateRoomConfig) {
        val binding = sessionBindings[session] ?: return
        val room = rooms[binding.roomId] ?: return
        room.mutex.withLock {
            if (room.gameState != null) {
                sendTo(session, ServerMessage.Reject("MATCH_ALREADY_STARTED", "对局开始后不可修改房间配置", roomId = room.roomId))
                return
            }
            if (binding.seat != room.hostSeat) {
                sendTo(session, ServerMessage.Reject("ONLY_HOST", "仅房主可修改房间设置", roomId = room.roomId))
                return
            }
            val newMax = msg.maxPlayers.coerceIn(2, 6)
            compactLobbySeatsLocked(room)
            val currentOccupied = room.seats.count { it.occupied }
            if (newMax < currentOccupied) {
                sendTo(session, ServerMessage.Reject("TOO_MANY_PLAYERS", "当前已有 $currentOccupied 位玩家/AI，请先移除多余座位", roomId = room.roomId))
                return
            }
            room.maxPlayers = newMax
            room.isPublic = msg.isPublic
            broadcastLobby(room, exceptSeat = null)
        }
    }

    private suspend fun handleAddAi(session: DefaultWebSocketServerSession, msg: ClientMessage.AddAi) {
        val binding = sessionBindings[session] ?: return
        val room = rooms[binding.roomId] ?: return
        room.mutex.withLock {
            if (room.gameState != null) {
                sendTo(session, ServerMessage.Reject("MATCH_ALREADY_STARTED", "对局已开始，无法添加 AI", roomId = room.roomId))
                return
            }
            if (binding.seat != room.hostSeat) {
                sendTo(session, ServerMessage.Reject("ONLY_HOST", "仅房主可添加 AI", roomId = room.roomId))
                return
            }
            val openSlot = room.seats.take(room.maxPlayers).firstOrNull { !it.occupied }
            if (openSlot == null) {
                sendTo(session, ServerMessage.Reject("ROOM_FULL", "房间座位已满（上限 ${room.maxPlayers} 人）", roomId = room.roomId))
                return
            }
            openSlot.occupied = true
            openSlot.connected = true
            openSlot.isAi = true
            openSlot.aiDifficulty = msg.difficulty
            openSlot.playerName = bearAiName(msg.difficulty, openSlot.seat)
            broadcastLobby(room, exceptSeat = null)
        }
    }

    private suspend fun handleRemoveSeat(session: DefaultWebSocketServerSession, msg: ClientMessage.RemoveSeat) {
        val binding = sessionBindings[session] ?: return
        val room = rooms[binding.roomId] ?: return
        room.mutex.withLock {
            if (room.gameState != null) {
                sendTo(session, ServerMessage.Reject("MATCH_ALREADY_STARTED", "对局已开始，无法移除座位", roomId = room.roomId))
                return
            }
            if (binding.seat != room.hostSeat) {
                sendTo(session, ServerMessage.Reject("ONLY_HOST", "仅房主可移除座位", roomId = room.roomId))
                return
            }
            if (msg.targetSeat == room.hostSeat || msg.targetSeat !in 0 until room.maxPlayers) {
                sendTo(session, ServerMessage.Reject("INVALID_TARGET_SEAT", "无法移除房主座位", roomId = room.roomId))
                return
            }
            val slot = room.seats[msg.targetSeat]
            if (!slot.occupied) return
            slot.session?.let { kickedSession ->
                sessionBindings.remove(kickedSession)
                sendTo(kickedSession, ServerMessage.RoomClosed(room.roomId, "你已被房主移出房间"))
            }
            slot.clear()
            compactLobbySeatsLocked(room)
            broadcastLobby(room, exceptSeat = null)
        }
    }

    private suspend fun handleJoin(session: DefaultWebSocketServerSession, msg: ClientMessage.Join) {
        if (sessionBindings.containsKey(session)) {
            sendTo(session, ServerMessage.Reject("ALREADY_IN_ROOM", "你已在房间中", roomId = msg.roomId))
            return
        }
        val room = rooms[msg.roomId.uppercase()] ?: rooms[msg.roomId]
        if (room == null || room.closed) {
            sendTo(session, ServerMessage.Reject("ROOM_NOT_FOUND", "房间不存在或已关闭", roomId = msg.roomId))
            return
        }
        room.mutex.withLock {
            if (room.closed) {
                sendTo(session, ServerMessage.Reject("ROOM_CLOSED", "房间已关闭", roomId = room.roomId))
                return
            }
            if (room.gameState != null) {
                sendTo(session, ServerMessage.Reject("MATCH_ALREADY_STARTED", "该房间对局已开始", roomId = room.roomId))
                return
            }
            val codeInput = msg.joinCode.trim()
            val codeOk = if (room.isPublic && codeInput.isEmpty()) {
                true
            } else {
                room.joinCode.equals(codeInput, ignoreCase = true)
            }
            if (!codeOk) {
                val errMsg = if (!room.isPublic && codeInput.isEmpty()) "该房间为私密房，请输入加入码" else "加入码错误"
                sendTo(session, ServerMessage.Reject("INVALID_JOIN_CODE", errMsg, roomId = room.roomId))
                return
            }
            val openSlot = room.seats.take(room.maxPlayers).firstOrNull { !it.occupied }
            if (openSlot == null) {
                sendTo(session, ServerMessage.Reject("ROOM_FULL", "房间已满", roomId = room.roomId))
                return
            }
            val token = generateToken()
            val name = msg.playerName.trim().ifBlank { "玩家${openSlot.seat + 1}" }.take(16)
            openSlot.occupied = true
            openSlot.connected = true
            openSlot.isAi = false
            openSlot.aiDifficulty = null
            openSlot.playerName = name
            openSlot.reconnectToken = token
            openSlot.session = session
            openSlot.disconnectDeadlineMs = null
            sessionBindings[session] = SessionBinding(room.roomId, openSlot.seat)

            sendTo(
                session,
                ServerMessage.JoinAccepted(
                    roomId = room.roomId,
                    seat = openSlot.seat,
                    reconnectToken = token,
                    seats = room.seatStatuses(),
                    maxPlayers = room.maxPlayers,
                    isPublic = room.isPublic,
                    canStart = room.canStart()
                )
            )
            broadcastLobby(room, exceptSeat = openSlot.seat)
        }
    }

    private suspend fun handleRejoin(session: DefaultWebSocketServerSession, msg: ClientMessage.Rejoin) {
        val room = rooms[msg.roomId.uppercase()] ?: rooms[msg.roomId]
        if (room == null || room.closed) {
            sendTo(session, ServerMessage.Reject("ROOM_NOT_FOUND", "房间不存在或已关闭", roomId = msg.roomId))
            return
        }
        room.mutex.withLock {
            if (room.closed) {
                sendTo(session, ServerMessage.Reject("ROOM_CLOSED", "房间已关闭", roomId = room.roomId))
                return
            }
            val slot = room.visibleSeats().firstOrNull {
                it.occupied && !it.isAi && it.reconnectToken != null && it.reconnectToken == msg.reconnectToken
            }
            if (slot == null) {
                sendTo(session, ServerMessage.Reject("INVALID_TOKEN", "恢复令牌无效或已过期", roomId = room.roomId))
                return
            }
            slot.graceJob?.cancel()
            slot.graceJob = null
            slot.session?.let { oldSession ->
                sessionBindings.remove(oldSession)
                runCatching { oldSession.close(CloseReason(CloseReason.Codes.NORMAL, "Replaced by rejoin")) }
            }
            slot.session = session
            slot.connected = true
            slot.disconnectDeadlineMs = null
            sessionBindings[session] = SessionBinding(room.roomId, slot.seat)

            sendTo(
                session,
                ServerMessage.JoinAccepted(
                    roomId = room.roomId,
                    seat = slot.seat,
                    reconnectToken = slot.reconnectToken!!,
                    seats = room.seatStatuses(),
                    maxPlayers = room.maxPlayers,
                    isPublic = room.isPublic,
                    canStart = room.canStart()
                )
            )
            val state = room.gameState
            if (state != null) {
                broadcastSnapshots(room, state)
                scheduleAiIfNeededLocked(room)
            } else {
                broadcastLobby(room, exceptSeat = null)
            }
        }
    }

    private suspend fun handleStartGame(session: DefaultWebSocketServerSession) {
        val binding = sessionBindings[session] ?: run {
            sendTo(session, ServerMessage.Reject("NOT_IN_ROOM", "未加入任何房间"))
            return
        }
        val room = rooms[binding.roomId] ?: return
        room.mutex.withLock {
            if (!multiRoom && binding.seat != room.hostSeat) {
                sendTo(session, ServerMessage.Reject("ONLY_HOST_CAN_START", "只有房主可以开始对局", roomId = room.roomId))
                return
            }
            if (!room.canStart()) {
                sendTo(session, ServerMessage.Reject("CANNOT_START", "至少需要 2 位玩家（可含 AI）且所有真人在线才能开始", roomId = room.roomId))
                return
            }
            compactLobbySeatsLocked(room)
            val state = startNewMatchInRoomLocked(room)
            val statuses = room.seatStatuses()
            room.visibleSeats().forEach { slot ->
                slot.session?.let { s ->
                    sendTo(
                        s,
                        ServerMessage.StartGame(
                            roomId = room.roomId,
                            matchId = state.matchId,
                            snapshot = state.toPlayerView(slot.seat),
                            seats = statuses
                        )
                    )
                }
            }
            scheduleAiIfNeededLocked(room)
        }
    }

    private suspend fun handleAction(session: DefaultWebSocketServerSession, msg: ClientMessage.Action) {
        val binding = sessionBindings[session] ?: run {
            sendTo(session, ServerMessage.Reject("NOT_IN_ROOM", "未加入任何房间", actionId = msg.actionId))
            return
        }
        val room = rooms[binding.roomId] ?: return
        room.mutex.withLock {
            val state = room.gameState
            if (state == null) {
                sendTo(session, ServerMessage.Reject("MATCH_NOT_STARTED", "对局尚未开始", roomId = room.roomId, actionId = msg.actionId))
                return
            }
            if (!room.allHumansConnected()) {
                sendTo(session, ServerMessage.Reject("OPPONENT_DISCONNECTED", "有玩家断线中，暂停操作", roomId = room.roomId, actionId = msg.actionId))
                return
            }
            if (msg.matchId != state.matchId) {
                sendTo(session, ServerMessage.Reject("STALE_MATCH", "该动作属于旧对局", roomId = room.roomId, actionId = msg.actionId))
                return
            }
            if (msg.actionId in room.processedActionIds) {
                sendTo(
                    session,
                    ServerMessage.Snapshot(
                        roomId = room.roomId,
                        snapshot = state.toPlayerView(binding.seat),
                        seats = room.seatStatuses(),
                        rematchVotes = room.rematchVotes.toList()
                    )
                )
                return
            }
            if (msg.expectedRevision != state.revision) {
                sendTo(session, ServerMessage.Reject("STALE_REVISION", "棋盘版本已更新，已同步最新状态", roomId = room.roomId, actionId = msg.actionId))
                sendTo(
                    session,
                    ServerMessage.Snapshot(
                        roomId = room.roomId,
                        snapshot = state.toPlayerView(binding.seat),
                        seats = room.seatStatuses(),
                        rematchVotes = room.rematchVotes.toList()
                    )
                )
                return
            }
            when (val result = Rules.apply(state, binding.seat, msg.action)) {
                is ApplyResult.Rejected -> {
                    sendTo(session, ServerMessage.Reject(result.code, result.message, roomId = room.roomId, actionId = msg.actionId))
                }
                is ApplyResult.Success -> {
                    room.processedActionIds.add(msg.actionId)
                    room.gameState = result.state
                    broadcastSnapshots(room, result.state)
                    scheduleAiIfNeededLocked(room)
                }
            }
        }
    }

    private suspend fun handleRematch(session: DefaultWebSocketServerSession, msg: ClientMessage.Rematch) {
        val binding = sessionBindings[session] ?: return
        val room = rooms[binding.roomId] ?: return
        room.mutex.withLock {
            val state = room.gameState ?: return
            if (state.status != MatchStatus.FINISHED) {
                sendTo(session, ServerMessage.Reject("MATCH_NOT_FINISHED", "当前对局尚未结束", roomId = room.roomId))
                return
            }
            if (msg.matchId != state.matchId) {
                sendTo(session, ServerMessage.Reject("STALE_MATCH", "旧对局无法投票再来一局", roomId = room.roomId))
                return
            }
            room.rematchVotes.add(binding.seat)
            // AI seats auto-agree to rematch
            room.visibleSeats().filter { it.occupied && it.isAi }.forEach { room.rematchVotes.add(it.seat) }

            if (room.rematchVotes.size >= room.activePlayerCount && room.allHumansConnected()) {
                val nextMatch = startNewMatchInRoomLocked(room)
                val statuses = room.seatStatuses()
                room.visibleSeats().forEach { slot ->
                    slot.session?.let { s ->
                        sendTo(
                            s,
                            ServerMessage.StartGame(
                                roomId = room.roomId,
                                matchId = nextMatch.matchId,
                                snapshot = nextMatch.toPlayerView(slot.seat),
                                seats = statuses
                            )
                        )
                    }
                }
                scheduleAiIfNeededLocked(room)
            } else {
                broadcastSnapshots(room, state)
            }
        }
    }

    private suspend fun handleLeave(session: DefaultWebSocketServerSession) {
        val binding = sessionBindings.remove(session) ?: return
        val room = rooms[binding.roomId] ?: return
        room.mutex.withLock {
            val slot = room.seats[binding.seat]
            val leaverName = slot.playerName
            slot.graceJob?.cancel()
            slot.session = null
            slot.connected = false

            if (!multiRoom && binding.seat == room.hostSeat) {
                closeRoom(room, "房主已离开，房间关闭")
            } else if (room.gameState != null) {
                closeRoom(room, "玩家 $leaverName 已主动离开对局")
            } else {
                slot.clear()
                compactLobbySeatsLocked(room)
                if (!room.hasConnectedHuman()) {
                    closeRoom(room, "所有真人玩家已离开")
                } else {
                    broadcastLobby(room, exceptSeat = null)
                }
            }
        }
    }

    private suspend fun handleDisconnect(session: DefaultWebSocketServerSession) {
        val binding = sessionBindings.remove(session) ?: return
        val room = rooms[binding.roomId] ?: return
        room.mutex.withLock {
            if (room.closed) return
            val slot = room.seats[binding.seat]
            if (slot.session != session) return
            slot.session = null
            slot.connected = false
            room.aiJob?.cancel()

            if (!multiRoom && binding.seat == room.hostSeat) {
                closeRoom(room, "房主已断开连接，房间关闭")
                return
            }

            if (room.gameState == null) {
                slot.clear()
                compactLobbySeatsLocked(room)
                if (!room.hasConnectedHuman()) {
                    closeRoom(room, "房间已无真人玩家")
                } else {
                    broadcastLobby(room, exceptSeat = null)
                }
                return
            }

            val deadline = System.currentTimeMillis() + disconnectGraceMs
            slot.disconnectDeadlineMs = deadline
            broadcastSnapshots(room, room.gameState!!)

            slot.graceJob?.cancel()
            slot.graceJob = scope.launch {
                delay(disconnectGraceMs)
                room.mutex.withLock {
                    if (!room.closed && !slot.connected) {
                        closeRoom(room, "玩家 ${slot.playerName} 断线超时，对局中止")
                    }
                }
            }
        }
    }

    private fun compactLobbySeatsLocked(room: Room) {
        val occupiedSlots = room.seats.filter { it.occupied }
        val fresh = MutableList(6) { idx ->
            if (idx < occupiedSlots.size) {
                val moved = occupiedSlots[idx]
                moved.seat = idx
                if (moved.isAi) {
                    val diff = moved.aiDifficulty ?: AiDifficulty.NORMAL
                    moved.playerName = "AI·${diff.displayName}${idx + 1}"
                }
                moved.session?.let { s ->
                    sessionBindings[s]?.seat = idx
                }
                moved
            } else {
                SeatSlot(idx)
            }
        }
        room.seats.clear()
        room.seats.addAll(fresh)
    }

    private fun startNewMatchInRoomLocked(room: Room): GameState {
        room.aiJob?.cancel()
        room.processedActionIds.clear()
        room.rematchVotes.clear()
        val activeSlots = room.seats.take(room.maxPlayers).filter { it.occupied }
        room.activePlayerCount = activeSlots.size
        val names = activeSlots.map { it.playerName }
        val matchId = "M-" + generateToken().take(12)
        val seed = random.nextLong()
        val state = Rules.newMatch(
            matchId = matchId,
            seed = seed,
            bundle = bundle,
            startingSeatOverride = startingSeatOverride,
            playerCount = room.activePlayerCount,
            playerNames = names
        )
        room.gameState = state
        return state
    }

    private fun scheduleAiIfNeededLocked(room: Room) {
        room.aiJob?.cancel()
        val state = room.gameState ?: return
        if (room.closed || state.status != MatchStatus.IN_PROGRESS || !room.allHumansConnected()) return
        val currentSlot = room.seats.getOrNull(state.currentSeat) ?: return
        if (!currentSlot.occupied || !currentSlot.isAi) return

        room.aiJob = scope.launch {
            delay(aiTurnDelayMs)
            room.mutex.withLock {
                val curState = room.gameState ?: return@withLock
                if (room.closed || curState.status != MatchStatus.IN_PROGRESS || !room.allHumansConnected()) return@withLock
                val slot = room.seats.getOrNull(curState.currentSeat) ?: return@withLock
                if (!slot.occupied || !slot.isAi) return@withLock

                val action = AiBot.chooseAction(curState, curState.currentSeat, slot.aiDifficulty ?: AiDifficulty.NORMAL)
                when (val res = Rules.apply(curState, curState.currentSeat, action)) {
                    is ApplyResult.Success -> {
                        room.gameState = res.state
                        broadcastSnapshots(room, res.state)
                        scheduleAiIfNeededLocked(room)
                    }
                    is ApplyResult.Rejected -> Unit
                }
            }
        }
    }

    private suspend fun closeRoom(room: Room, reason: String) {
        if (room.closed) return
        room.closed = true
        room.aiJob?.cancel()
        room.seats.forEach { slot ->
            slot.graceJob?.cancel()
            slot.session?.let { s ->
                sessionBindings.remove(s)
                sendTo(s, ServerMessage.RoomClosed(room.roomId, reason))
            }
            slot.session = null
        }
        rooms.remove(room.roomId)
    }

    private suspend fun broadcastLobby(room: Room, exceptSeat: Int?) {
        val msg = ServerMessage.LobbyUpdated(
            roomId = room.roomId,
            seats = room.seatStatuses(),
            maxPlayers = room.maxPlayers,
            isPublic = room.isPublic,
            canStart = room.canStart(),
            rematchVotes = room.rematchVotes.toList()
        )
        room.seats.forEach { slot ->
            if (slot.seat != exceptSeat) {
                slot.session?.let { sendTo(it, msg) }
            }
        }
    }

    private suspend fun broadcastSnapshots(room: Room, state: GameState) {
        val statuses = room.seatStatuses()
        val votes = room.rematchVotes.toList()
        room.visibleSeats().forEach { slot ->
            slot.session?.let { s ->
                sendTo(
                    s,
                    ServerMessage.Snapshot(
                        roomId = room.roomId,
                        snapshot = state.toPlayerView(slot.seat),
                        seats = statuses,
                        rematchVotes = votes
                    )
                )
            }
        }
    }

    private suspend fun sendTo(session: DefaultWebSocketServerSession, message: ServerMessage) {
        runCatching {
            val encoded = ProtocolConfig.json.encodeToString(message)
            session.send(Frame.Text(encoded))
        }
    }

    private fun generateRoomId(): String {
        val chars = "23456789ABCDEFGHJKLMNPQRSTUVWXYZ"
        return (1..4).map { chars[random.nextInt(chars.length)] }.joinToString("")
    }

    private fun generateJoinCode(): String {
        val chars = "23456789ABCDEFGHJKLMNPQRSTUVWXYZ"
        return (1..6).map { chars[random.nextInt(chars.length)] }.joinToString("")
    }

    private fun generateToken(): String {
        val bytes = ByteArray(16)
        random.nextBytes(bytes)
        return bytes.joinToString("") { "%02x".format(it) }
    }
}

package io.github.robertshuai.gemguild

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.github.robertshuai.gemguild.core.AiDifficulty
import io.github.robertshuai.gemguild.core.GemColor
import io.github.robertshuai.gemguild.core.PlayerAction
import io.github.robertshuai.gemguild.core.PlayerView
import io.github.robertshuai.gemguild.lan.ClientMessage
import io.github.robertshuai.gemguild.lan.ConnectionState
import io.github.robertshuai.gemguild.lan.GameClient
import io.github.robertshuai.gemguild.lan.GameServer
import io.github.robertshuai.gemguild.lan.RoomSummary
import io.github.robertshuai.gemguild.lan.SeatStatus
import io.github.robertshuai.gemguild.lan.ServerMessage
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.UUID

enum class AppScreen {
    HOME,
    LOBBY,
    JOIN,
    BOARD,
    RULES
}

data class GemGuildUiState(
    val screen: AppScreen = AppScreen.HOME,
    val isLocalHost: Boolean = false,
    val hostIpCandidates: List<IpCandidate> = emptyList(),
    val selectedHostIp: String = "",
    val hostPort: Int = 0,
    val serverAddressInput: String = "",
    val roomIdInput: String = "",
    val joinCodeInput: String = "",
    val playerNameInput: String = "寻宝小熊",
    val maxPlayersInput: Int = 4,
    val isPublicInput: Boolean = true,
    val connectionState: ConnectionState = ConnectionState.DISCONNECTED,
    val roomId: String? = null,
    val joinCode: String? = null,
    val roomMaxPlayers: Int = 4,
    val roomIsPublic: Boolean = true,
    val seat: Int? = null,
    val reconnectToken: String? = null,
    val seats: List<SeatStatus> = emptyList(),
    val canStart: Boolean = false,
    val availableRooms: List<RoomSummary> = emptyList(),
    val snapshot: PlayerView? = null,
    val rematchVotes: List<Int> = emptyList(),
    val selectedGems: List<GemColor> = emptyList(),
    val statusMessage: String? = null,
    val errorMessage: String? = null,
    val isReconnecting: Boolean = false
)

class GemGuildViewModel : ViewModel() {
    private val _uiState = MutableStateFlow(GemGuildUiState())
    val uiState: StateFlow<GemGuildUiState> = _uiState.asStateFlow()

    private var localServer: GameServer? = null
    private var client: GameClient? = null
    private var messageJob: Job? = null
    private var connJob: Job? = null
    private var reconnectJob: Job? = null
    private var activeWsUrl: String? = null
    private var deliberateDisconnect: Boolean = false

    fun openJoinScreen() {
        _uiState.update { it.copy(screen = AppScreen.JOIN, errorMessage = null, statusMessage = null) }
    }

    fun openRulesScreen() {
        _uiState.update { it.copy(screen = AppScreen.RULES, errorMessage = null) }
    }

    fun backToHome() {
        _uiState.update { it.copy(screen = AppScreen.HOME, errorMessage = null, statusMessage = null) }
    }

    fun updateInputs(
        serverAddress: String? = null,
        roomId: String? = null,
        joinCode: String? = null,
        playerName: String? = null,
        maxPlayers: Int? = null,
        isPublic: Boolean? = null
    ) {
        _uiState.update {
            it.copy(
                serverAddressInput = serverAddress ?: it.serverAddressInput,
                roomIdInput = roomId ?: it.roomIdInput,
                joinCodeInput = joinCode ?: it.joinCodeInput,
                playerNameInput = playerName ?: it.playerNameInput,
                maxPlayersInput = maxPlayers?.coerceIn(2, 6) ?: it.maxPlayersInput,
                isPublicInput = isPublic ?: it.isPublicInput
            )
        }
    }

    fun applyQrPayload(raw: String) {
        val parsed = QrUtils.parseJoinPayload(raw)
        if (parsed == null) {
            _uiState.update { it.copy(errorMessage = "无法识别该二维码格式") }
            return
        }
        _uiState.update {
            it.copy(
                serverAddressInput = parsed.wsUrl,
                roomIdInput = parsed.roomId.ifBlank { it.roomIdInput },
                joinCodeInput = parsed.joinCode.ifBlank { it.joinCodeInput },
                errorMessage = null,
                statusMessage = "已识别二维码信息"
            )
        }
    }

    fun selectHostIp(ip: String) {
        _uiState.update { it.copy(selectedHostIp = ip) }
    }

    fun refreshHostIps() {
        val ips = NetworkInterfacesHelper.listLocalIpv4Candidates()
        _uiState.update { state ->
            val currentStillValid = ips.any { it.address == state.selectedHostIp }
            state.copy(
                hostIpCandidates = ips,
                selectedHostIp = if (currentStillValid) state.selectedHostIp else (ips.firstOrNull()?.address ?: "")
            )
        }
    }

    fun startLocalHostRoom() {
        viewModelScope.launch {
            stopEverything()
            deliberateDisconnect = false
            try {
                val server = GameServer(host = "0.0.0.0", port = 0, multiRoom = false)
                server.start()
                val port = server.actualPort()
                localServer = server

                val ips = NetworkInterfacesHelper.listLocalIpv4Candidates()
                val defaultIp = ips.firstOrNull()?.address ?: "127.0.0.1"
                val localWs = "ws://127.0.0.1:$port/ws"
                activeWsUrl = localWs

                val cur = _uiState.value
                _uiState.update {
                    it.copy(
                        isLocalHost = true,
                        hostIpCandidates = ips,
                        selectedHostIp = defaultIp,
                        hostPort = port,
                        errorMessage = null,
                        statusMessage = "正在启动本机房间服务..."
                    )
                }

                val c = createAndAttachClient()
                c.connect(localWs)
                c.send(
                    ClientMessage.CreateRoom(
                        playerName = cur.playerNameInput,
                        maxPlayers = cur.maxPlayersInput,
                        isPublic = cur.isPublicInput
                    )
                )
            } catch (e: Exception) {
                stopEverything()
                _uiState.update { it.copy(errorMessage = "启动本机房间失败：${e.message ?: "未知错误"}") }
            }
        }
    }

    fun createRemoteRoom() {
        val state = _uiState.value
        val wsUrl = normalizeWsUrl(state.serverAddressInput) ?: run {
            _uiState.update { it.copy(errorMessage = "请输入有效的服务端地址（如 192.168.1.10:8080）") }
            return
        }
        viewModelScope.launch {
            stopEverything()
            deliberateDisconnect = false
            activeWsUrl = wsUrl
            try {
                val c = createAndAttachClient()
                c.connect(wsUrl)
                _uiState.update { it.copy(isLocalHost = false, errorMessage = null) }
                c.send(
                    ClientMessage.CreateRoom(
                        playerName = state.playerNameInput,
                        maxPlayers = state.maxPlayersInput,
                        isPublic = state.isPublicInput
                    )
                )
            } catch (e: Exception) {
                _uiState.update { it.copy(errorMessage = "连接服务端失败：${e.message ?: "请检查网络与地址"}") }
            }
        }
    }

    fun listRemoteRooms() {
        val rawAddr = _uiState.value.serverAddressInput
        val wsUrl = normalizeWsUrl(rawAddr) ?: run {
            _uiState.update { it.copy(errorMessage = "请输入有效的服务端地址（如 192.168.1.10:8080）") }
            return
        }
        viewModelScope.launch {
            stopEverything()
            deliberateDisconnect = false
            activeWsUrl = wsUrl
            try {
                val c = createAndAttachClient()
                c.connect(wsUrl)
                c.send(ClientMessage.ListRooms())
            } catch (e: Exception) {
                _uiState.update { it.copy(errorMessage = "获取房间列表失败：${e.message ?: "请检查网络"}") }
            }
        }
    }

    fun quickJoinPublicRoom(targetRoomId: String) {
        val state = _uiState.value
        val wsUrl = normalizeWsUrl(state.serverAddressInput) ?: run {
            _uiState.update { it.copy(errorMessage = "请输入有效的服务端地址") }
            return
        }
        viewModelScope.launch {
            stopEverything()
            deliberateDisconnect = false
            activeWsUrl = wsUrl
            try {
                val c = createAndAttachClient()
                c.connect(wsUrl)
                _uiState.update { it.copy(isLocalHost = false, errorMessage = null) }
                c.send(
                    ClientMessage.Join(
                        roomId = targetRoomId,
                        joinCode = "",
                        playerName = state.playerNameInput
                    )
                )
            } catch (e: Exception) {
                _uiState.update { it.copy(errorMessage = "加入失败：${e.message ?: "请检查网络"}") }
            }
        }
    }

    fun joinRoom() {
        val state = _uiState.value
        val wsUrl = normalizeWsUrl(state.serverAddressInput) ?: run {
            _uiState.update { it.copy(errorMessage = "请输入有效的房主/服务端地址") }
            return
        }
        val roomId = state.roomIdInput.trim()
        val joinCode = state.joinCodeInput.trim()
        if (roomId.isBlank()) {
            _uiState.update { it.copy(errorMessage = "请填写房间号") }
            return
        }
        viewModelScope.launch {
            stopEverything()
            deliberateDisconnect = false
            activeWsUrl = wsUrl
            try {
                val c = createAndAttachClient()
                c.connect(wsUrl)
                _uiState.update { it.copy(isLocalHost = false, errorMessage = null) }
                c.send(
                    ClientMessage.Join(
                        roomId = roomId,
                        joinCode = joinCode,
                        playerName = state.playerNameInput
                    )
                )
            } catch (e: Exception) {
                _uiState.update { it.copy(errorMessage = "连接失败：${e.message ?: "请确认在同一局域网或热点下"}") }
            }
        }
    }

    fun updateRoomConfig(maxPlayers: Int, isPublic: Boolean) {
        val roomId = _uiState.value.roomId ?: return
        viewModelScope.launch {
            runCatching {
                client?.send(
                    ClientMessage.UpdateRoomConfig(
                        roomId = roomId,
                        maxPlayers = maxPlayers.coerceIn(2, 6),
                        isPublic = isPublic
                    )
                )
            }
        }
    }

    fun addAi(difficulty: AiDifficulty) {
        val roomId = _uiState.value.roomId ?: return
        viewModelScope.launch {
            runCatching { client?.send(ClientMessage.AddAi(roomId = roomId, difficulty = difficulty)) }
        }
    }

    fun removeSeat(targetSeat: Int) {
        val roomId = _uiState.value.roomId ?: return
        viewModelScope.launch {
            runCatching { client?.send(ClientMessage.RemoveSeat(roomId = roomId, targetSeat = targetSeat)) }
        }
    }

    fun manualReconnect() {
        val state = _uiState.value
        val wsUrl = activeWsUrl ?: normalizeWsUrl(state.serverAddressInput) ?: return
        val roomId = state.roomId ?: return
        val token = state.reconnectToken ?: return
        viewModelScope.launch {
            try {
                _uiState.update { it.copy(isReconnecting = true, errorMessage = null) }
                val c = createAndAttachClient()
                c.connect(wsUrl)
                c.send(ClientMessage.Rejoin(roomId = roomId, reconnectToken = token))
            } catch (e: Exception) {
                _uiState.update { it.copy(isReconnecting = false, errorMessage = "重连失败：${e.message ?: "请稍后再试"}") }
            }
        }
    }

    fun startGame() {
        val roomId = _uiState.value.roomId ?: return
        viewModelScope.launch {
            runCatching { client?.send(ClientMessage.StartGame(roomId = roomId)) }
                .onFailure { _uiState.update { s -> s.copy(errorMessage = "开始失败：${it.message}") } }
        }
    }

    fun toggleGemSelection(color: GemColor) {
        val snap = _uiState.value.snapshot ?: return
        val sel = _uiState.value.selectedGems
        val countSame = sel.count { it == color }
        val supplyCount = snap.supply[color.toTokenType()] ?: 0
        val next = when {
            sel.size == 1 && sel[0] == color && supplyCount >= 4 -> listOf(color, color)
            countSame > 0 -> sel.filter { it != color }
            sel.size == 2 && sel[0] == sel[1] -> listOf(color)
            sel.size < 3 -> sel + color
            else -> sel
        }
        _uiState.update { it.copy(selectedGems = next) }
    }

    fun clearGemSelection() {
        _uiState.update { it.copy(selectedGems = emptyList()) }
    }

    fun confirmGemSelection() {
        val sel = _uiState.value.selectedGems
        if (sel.size == 2 && sel[0] == sel[1]) {
            submitAction(PlayerAction.Take2Same(sel[0]))
        } else if (sel.isNotEmpty()) {
            submitAction(PlayerAction.Take3Different(sel.toSet()))
        }
    }

    fun submitAction(action: PlayerAction) {
        val state = _uiState.value
        val roomId = state.roomId ?: return
        val snap = state.snapshot ?: return
        viewModelScope.launch {
            runCatching {
                client?.send(
                    ClientMessage.Action(
                        roomId = roomId,
                        matchId = snap.matchId,
                        actionId = UUID.randomUUID().toString(),
                        expectedRevision = snap.revision,
                        action = action
                    )
                )
            }.onFailure {
                _uiState.update { s -> s.copy(errorMessage = "发送动作失败：连接已断开") }
            }
        }
    }

    fun voteRematch() {
        val state = _uiState.value
        val roomId = state.roomId ?: return
        val matchId = state.snapshot?.matchId ?: return
        viewModelScope.launch {
            runCatching { client?.send(ClientMessage.Rematch(roomId = roomId, matchId = matchId)) }
        }
    }

    fun leaveRoom() {
        if (deliberateDisconnect) return
        val state = _uiState.value
        deliberateDisconnect = true
        viewModelScope.launch {
            state.roomId?.let { roomId ->
                runCatching { client?.send(ClientMessage.Leave(roomId = roomId)) }
            }
            stopEverything()
            _uiState.update {
                GemGuildUiState(
                    screen = if (state.isLocalHost) AppScreen.HOME else AppScreen.JOIN,
                    playerNameInput = it.playerNameInput,
                    serverAddressInput = it.serverAddressInput,
                    roomIdInput = it.roomIdInput,
                    joinCodeInput = it.joinCodeInput,
                    maxPlayersInput = it.maxPlayersInput,
                    isPublicInput = it.isPublicInput,
                    availableRooms = it.availableRooms
                )
            }
        }
    }

    fun clearError() {
        _uiState.update { it.copy(errorMessage = null, statusMessage = null) }
    }

    private fun createAndAttachClient(): GameClient {
        messageJob?.cancel()
        connJob?.cancel()
        client?.close()

        val newClient = GameClient()
        client = newClient

        connJob = viewModelScope.launch {
            newClient.connectionState.collect { conn ->
                _uiState.update { it.copy(connectionState = conn) }
                if (conn == ConnectionState.DISCONNECTED && !deliberateDisconnect) {
                    val s = _uiState.value
                    if (!s.isLocalHost && s.roomId != null && s.reconnectToken != null && s.snapshot != null) {
                        scheduleAutoReconnect()
                    }
                }
            }
        }

        messageJob = viewModelScope.launch {
            newClient.messages.collect { msg ->
                handleServerMessage(msg)
            }
        }
        return newClient
    }

    private fun scheduleAutoReconnect() {
        if (reconnectJob?.isActive == true) return
        reconnectJob = viewModelScope.launch {
            _uiState.update { it.copy(isReconnecting = true) }
            repeat(8) {
                delay(2000)
                val s = _uiState.value
                if (deliberateDisconnect || s.connectionState == ConnectionState.CONNECTED || s.roomId == null || s.reconnectToken == null) {
                    _uiState.update { it.copy(isReconnecting = false) }
                    return@launch
                }
                val wsUrl = activeWsUrl ?: return@repeat
                runCatching {
                    val c = createAndAttachClient()
                    c.connect(wsUrl)
                    c.send(ClientMessage.Rejoin(roomId = s.roomId, reconnectToken = s.reconnectToken))
                    _uiState.update { it.copy(isReconnecting = false) }
                    return@launch
                }
            }
            _uiState.update { it.copy(isReconnecting = false) }
        }
    }

    private fun handleServerMessage(msg: ServerMessage) {
        when (msg) {
            is ServerMessage.RoomCreated -> {
                _uiState.update {
                    it.copy(
                        screen = AppScreen.LOBBY,
                        roomId = msg.roomId,
                        joinCode = msg.joinCode,
                        roomMaxPlayers = msg.maxPlayers,
                        roomIsPublic = msg.isPublic,
                        seat = msg.seat,
                        reconnectToken = msg.reconnectToken,
                        seats = msg.seats,
                        canStart = msg.canStart,
                        statusMessage = null,
                        errorMessage = null
                    )
                }
            }
            is ServerMessage.RoomList -> {
                _uiState.update { it.copy(availableRooms = msg.rooms, errorMessage = null) }
            }
            is ServerMessage.JoinAccepted -> {
                _uiState.update {
                    it.copy(
                        screen = if (it.snapshot != null) AppScreen.BOARD else AppScreen.LOBBY,
                        roomId = msg.roomId,
                        roomMaxPlayers = msg.maxPlayers,
                        roomIsPublic = msg.isPublic,
                        seat = msg.seat,
                        reconnectToken = msg.reconnectToken,
                        seats = msg.seats,
                        canStart = msg.canStart,
                        isReconnecting = false,
                        errorMessage = null
                    )
                }
            }
            is ServerMessage.LobbyUpdated -> {
                _uiState.update {
                    it.copy(
                        seats = msg.seats,
                        roomMaxPlayers = msg.maxPlayers,
                        roomIsPublic = msg.isPublic,
                        canStart = msg.canStart,
                        rematchVotes = msg.rematchVotes
                    )
                }
            }
            is ServerMessage.StartGame -> {
                _uiState.update {
                    it.copy(
                        screen = AppScreen.BOARD,
                        seat = msg.snapshot.viewerSeat,
                        snapshot = msg.snapshot,
                        seats = msg.seats,
                        rematchVotes = emptyList(),
                        selectedGems = emptyList(),
                        errorMessage = null
                    )
                }
            }
            is ServerMessage.Snapshot -> {
                _uiState.update {
                    it.copy(
                        screen = AppScreen.BOARD,
                        seat = msg.snapshot.viewerSeat,
                        snapshot = msg.snapshot,
                        seats = msg.seats,
                        rematchVotes = msg.rematchVotes,
                        selectedGems = emptyList()
                    )
                }
            }
            is ServerMessage.Reject -> {
                _uiState.update { it.copy(errorMessage = msg.message) }
            }
            is ServerMessage.RoomClosed -> {
                deliberateDisconnect = true
                viewModelScope.launch { stopEverything() }
                _uiState.update {
                    GemGuildUiState(
                        screen = AppScreen.HOME,
                        playerNameInput = it.playerNameInput,
                        serverAddressInput = it.serverAddressInput,
                        maxPlayersInput = it.maxPlayersInput,
                        isPublicInput = it.isPublicInput,
                        errorMessage = msg.reason
                    )
                }
            }
            is ServerMessage.Pong -> Unit
        }
    }

    private suspend fun stopEverything() {
        reconnectJob?.cancel()
        reconnectJob = null
        messageJob?.cancel()
        messageJob = null
        connJob?.cancel()
        connJob = null
        client?.close()
        client = null
        localServer?.stop()
        localServer = null
    }

    private fun normalizeWsUrl(raw: String): String? {
        val trimmed = raw.trim()
        if (trimmed.isBlank()) return null
        if (trimmed.startsWith("ws://") || trimmed.startsWith("wss://")) {
            return if (trimmed.endsWith("/ws")) trimmed else "$trimmed/ws".replace("//ws", "/ws")
        }
        if (trimmed.startsWith("http://") || trimmed.startsWith("https://")) {
            val wsBase = trimmed.replaceFirst("http", "ws").trimEnd('/')
            return if (wsBase.endsWith("/ws")) wsBase else "$wsBase/ws"
        }
        val cleaned = trimmed.trimEnd('/')
        return if (cleaned.contains(":")) "ws://$cleaned/ws" else "ws://$cleaned:8080/ws"
    }

    override fun onCleared() {
        deliberateDisconnect = true
        messageJob?.cancel()
        connJob?.cancel()
        reconnectJob?.cancel()
        client?.close()
        localServer?.stop()
        super.onCleared()
    }
}

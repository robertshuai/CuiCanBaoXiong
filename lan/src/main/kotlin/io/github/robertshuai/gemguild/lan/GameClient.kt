package io.github.robertshuai.gemguild.lan

import io.ktor.client.HttpClient
import io.ktor.client.engine.cio.CIO
import io.ktor.client.plugins.websocket.DefaultClientWebSocketSession
import io.ktor.client.plugins.websocket.WebSockets
import io.ktor.client.plugins.websocket.webSocketSession
import io.ktor.websocket.Frame
import io.ktor.websocket.close
import io.ktor.websocket.readText
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.serialization.encodeToString

enum class ConnectionState {
    DISCONNECTED,
    CONNECTING,
    CONNECTED
}

class GameClient {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val httpClient = HttpClient(CIO) {
        install(WebSockets) {
            maxFrameSize = ProtocolConfig.MAX_FRAME_BYTES
        }
    }

    private var clientWsSession: DefaultClientWebSocketSession? = null
    private var readerJob: Job? = null

    private val _connectionState = MutableStateFlow(ConnectionState.DISCONNECTED)
    val connectionState: StateFlow<ConnectionState> = _connectionState.asStateFlow()

    private val _messages = MutableSharedFlow<ServerMessage>(extraBufferCapacity = 64)
    val messages: SharedFlow<ServerMessage> = _messages.asSharedFlow()

    suspend fun connect(wsUrl: String) {
        disconnect()
        _connectionState.value = ConnectionState.CONNECTING
        try {
            val ws = httpClient.webSocketSession(wsUrl)
            clientWsSession = ws
            _connectionState.value = ConnectionState.CONNECTED
            readerJob = scope.launch {
                try {
                    for (frame in ws.incoming) {
                        if (frame is Frame.Text) {
                            val text = frame.readText()
                            val parsed = runCatching {
                                ProtocolConfig.json.decodeFromString<ServerMessage>(text)
                            }.getOrNull()
                            if (parsed != null) {
                                _messages.emit(parsed)
                            }
                        }
                    }
                } finally {
                    _connectionState.value = ConnectionState.DISCONNECTED
                }
            }
        } catch (e: Exception) {
            _connectionState.value = ConnectionState.DISCONNECTED
            throw e
        }
    }

    suspend fun send(message: ClientMessage) {
        val ws = clientWsSession ?: error("Not connected")
        val text = ProtocolConfig.json.encodeToString(message)
        ws.send(Frame.Text(text))
    }

    suspend fun disconnect() {
        readerJob?.cancel()
        readerJob = null
        runCatching { clientWsSession?.close() }
        clientWsSession = null
        _connectionState.value = ConnectionState.DISCONNECTED
    }

    fun close() {
        scope.launch {
            disconnect()
            httpClient.close()
        }
        scope.cancel()
    }
}

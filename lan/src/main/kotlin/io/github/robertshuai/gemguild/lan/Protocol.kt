package io.github.robertshuai.gemguild.lan

import io.github.robertshuai.gemguild.core.AiDifficulty
import io.github.robertshuai.gemguild.core.PlayerAction
import io.github.robertshuai.gemguild.core.PlayerView
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

object ProtocolConfig {
    const val PROTOCOL_VERSION = 1
    const val MAX_FRAME_BYTES = 64L * 1024L

    val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
        classDiscriminator = "type"
    }
}

@Serializable
data class SeatStatus(
    val seat: Int,
    val occupied: Boolean,
    val connected: Boolean,
    val playerName: String,
    val isAi: Boolean = false,
    val aiDifficulty: AiDifficulty? = null,
    val disconnectDeadlineMs: Long? = null
)

@Serializable
data class RoomSummary(
    val roomId: String,
    val hostName: String = "",
    val playerCount: Int,
    val maxPlayers: Int = 4,
    val isPublic: Boolean = true,
    val status: String
)

@Serializable
sealed interface ClientMessage {
    val protocolVersion: Int

    @Serializable
    @SerialName("create_room")
    data class CreateRoom(
        override val protocolVersion: Int = ProtocolConfig.PROTOCOL_VERSION,
        val playerName: String = "寻宝小熊",
        val maxPlayers: Int = 4,
        val isPublic: Boolean = true
    ) : ClientMessage

    @Serializable
    @SerialName("update_room_config")
    data class UpdateRoomConfig(
        override val protocolVersion: Int = ProtocolConfig.PROTOCOL_VERSION,
        val roomId: String,
        val maxPlayers: Int,
        val isPublic: Boolean
    ) : ClientMessage

    @Serializable
    @SerialName("add_ai")
    data class AddAi(
        override val protocolVersion: Int = ProtocolConfig.PROTOCOL_VERSION,
        val roomId: String,
        val difficulty: AiDifficulty = AiDifficulty.NORMAL
    ) : ClientMessage

    @Serializable
    @SerialName("remove_seat")
    data class RemoveSeat(
        override val protocolVersion: Int = ProtocolConfig.PROTOCOL_VERSION,
        val roomId: String,
        val targetSeat: Int
    ) : ClientMessage

    @Serializable
    @SerialName("list_rooms")
    data class ListRooms(
        override val protocolVersion: Int = ProtocolConfig.PROTOCOL_VERSION
    ) : ClientMessage

    @Serializable
    @SerialName("join")
    data class Join(
        override val protocolVersion: Int = ProtocolConfig.PROTOCOL_VERSION,
        val roomId: String,
        val joinCode: String = "",
        val playerName: String = "玩家2"
    ) : ClientMessage

    @Serializable
    @SerialName("rejoin")
    data class Rejoin(
        override val protocolVersion: Int = ProtocolConfig.PROTOCOL_VERSION,
        val roomId: String,
        val reconnectToken: String
    ) : ClientMessage

    @Serializable
    @SerialName("start_game")
    data class StartGame(
        override val protocolVersion: Int = ProtocolConfig.PROTOCOL_VERSION,
        val roomId: String
    ) : ClientMessage

    @Serializable
    @SerialName("action")
    data class Action(
        override val protocolVersion: Int = ProtocolConfig.PROTOCOL_VERSION,
        val roomId: String,
        val matchId: String,
        val actionId: String,
        val expectedRevision: Long,
        val action: PlayerAction
    ) : ClientMessage

    @Serializable
    @SerialName("rematch")
    data class Rematch(
        override val protocolVersion: Int = ProtocolConfig.PROTOCOL_VERSION,
        val roomId: String,
        val matchId: String
    ) : ClientMessage

    @Serializable
    @SerialName("leave")
    data class Leave(
        override val protocolVersion: Int = ProtocolConfig.PROTOCOL_VERSION,
        val roomId: String
    ) : ClientMessage

    @Serializable
    @SerialName("ping")
    data class Ping(
        override val protocolVersion: Int = ProtocolConfig.PROTOCOL_VERSION,
        val timestamp: Long = 0L
    ) : ClientMessage
}

@Serializable
sealed interface ServerMessage {
    @Serializable
    @SerialName("room_created")
    data class RoomCreated(
        val roomId: String,
        val joinCode: String,
        val seat: Int,
        val reconnectToken: String,
        val seats: List<SeatStatus>,
        val maxPlayers: Int = 4,
        val isPublic: Boolean = true,
        val canStart: Boolean = false
    ) : ServerMessage

    @Serializable
    @SerialName("room_list")
    data class RoomList(
        val rooms: List<RoomSummary>
    ) : ServerMessage

    @Serializable
    @SerialName("join_accepted")
    data class JoinAccepted(
        val roomId: String,
        val seat: Int,
        val reconnectToken: String,
        val seats: List<SeatStatus>,
        val maxPlayers: Int = 4,
        val isPublic: Boolean = true,
        val canStart: Boolean
    ) : ServerMessage

    @Serializable
    @SerialName("lobby_updated")
    data class LobbyUpdated(
        val roomId: String,
        val seats: List<SeatStatus>,
        val maxPlayers: Int = 4,
        val isPublic: Boolean = true,
        val canStart: Boolean,
        val rematchVotes: List<Int> = emptyList()
    ) : ServerMessage

    @Serializable
    @SerialName("start_game")
    data class StartGame(
        val roomId: String,
        val matchId: String,
        val snapshot: PlayerView,
        val seats: List<SeatStatus>
    ) : ServerMessage

    @Serializable
    @SerialName("snapshot")
    data class Snapshot(
        val roomId: String,
        val snapshot: PlayerView,
        val seats: List<SeatStatus>,
        val rematchVotes: List<Int> = emptyList()
    ) : ServerMessage

    @Serializable
    @SerialName("reject")
    data class Reject(
        val code: String,
        val message: String,
        val roomId: String? = null,
        val actionId: String? = null
    ) : ServerMessage

    @Serializable
    @SerialName("pong")
    data class Pong(
        val timestamp: Long
    ) : ServerMessage

    @Serializable
    @SerialName("room_closed")
    data class RoomClosed(
        val roomId: String,
        val reason: String
    ) : ServerMessage
}

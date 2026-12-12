package io.github.robertshuai.gemguild.lan

import io.github.robertshuai.gemguild.core.AiDifficulty
import io.github.robertshuai.gemguild.core.GemColor
import io.github.robertshuai.gemguild.core.PlayerAction
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.filterIsInstance
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class LanIntegrationTest {

    @Test
    fun `full lan lifecycle with wrong code, duplicate action, stale revision, and rejoin`() = runBlocking {
        val server = GameServer(
            host = "127.0.0.1",
            port = 0,
            multiRoom = true,
            disconnectGraceMs = 5_000L,
            aiTurnDelayMs = 20L,
            startingSeatOverride = 0
        )
        server.start()
        val port = server.actualPort()
        val wsUrl = "ws://127.0.0.1:$port/ws"

        val c0 = GameClient()
        val c1 = GameClient()
        val cBad = GameClient()
        try {
            c0.connect(wsUrl)
            c1.connect(wsUrl)
            cBad.connect(wsUrl)

            val createdDeferred = async { c0.messages.filterIsInstance<ServerMessage.RoomCreated>().first() }
            c0.send(ClientMessage.CreateRoom(playerName = "房主", maxPlayers = 2, isPublic = false))
            val created = withTimeout(3000) { createdDeferred.await() }
            assertEquals(0, created.seat)

            // Wrong join code on private room
            val badJoinDeferred = async { cBad.messages.filterIsInstance<ServerMessage.Reject>().first() }
            cBad.send(ClientMessage.Join(roomId = created.roomId, joinCode = "WRONG1", playerName = "路人"))
            val badJoin = withTimeout(3000) { badJoinDeferred.await() }
            assertEquals("INVALID_JOIN_CODE", badJoin.code)

            // Valid join
            val joinDeferred = async { c1.messages.filterIsInstance<ServerMessage.JoinAccepted>().first() }
            c1.send(ClientMessage.Join(roomId = created.roomId, joinCode = created.joinCode, playerName = "客机"))
            val joined = withTimeout(3000) { joinDeferred.await() }
            assertEquals(1, joined.seat)

            // Start game
            val s0Def = async { c0.messages.filterIsInstance<ServerMessage.StartGame>().first() }
            val s1Def = async { c1.messages.filterIsInstance<ServerMessage.StartGame>().first() }
            c0.send(ClientMessage.StartGame(roomId = created.roomId))
            val s0 = withTimeout(3000) { s0Def.await() }
            val s1 = withTimeout(3000) { s1Def.await() }
            assertEquals(0, s0.snapshot.viewerSeat)
            assertEquals(1, s1.snapshot.viewerSeat)

            // Out-of-turn action by seat 1
            val ootDef = async { c1.messages.filterIsInstance<ServerMessage.Reject>().first() }
            c1.send(
                ClientMessage.Action(
                    roomId = created.roomId,
                    matchId = s1.matchId,
                    actionId = "act-oot",
                    expectedRevision = s1.snapshot.revision,
                    action = PlayerAction.Take2Same(GemColor.CRIMSON)
                )
            )
            val oot = withTimeout(3000) { ootDef.await() }
            assertEquals("NOT_YOUR_TURN", oot.code)

            // Seat 0 reserves a public card -> check redaction in seat 1 snapshot
            val snap0Def = async { c0.messages.filterIsInstance<ServerMessage.Snapshot>().first() }
            val snap1Def = async { c1.messages.filterIsInstance<ServerMessage.Snapshot>().first() }
            c0.send(
                ClientMessage.Action(
                    roomId = created.roomId,
                    matchId = s0.matchId,
                    actionId = "act-1",
                    expectedRevision = s0.snapshot.revision,
                    action = PlayerAction.ReservePublic(1, 0)
                )
            )
            val snap0 = withTimeout(3000) { snap0Def.await() }
            val snap1 = withTimeout(3000) { snap1Def.await() }
            assertEquals(1, snap0.snapshot.self.reserved.size)
            assertEquals(1, snap1.snapshot.opponents.first().reservedCount)
            assertEquals(0, snap1.snapshot.self.reserved.size)

            // Duplicate actionId is idempotent
            val dupDef = async { c0.messages.filterIsInstance<ServerMessage.Snapshot>().first() }
            c0.send(
                ClientMessage.Action(
                    roomId = created.roomId,
                    matchId = s0.matchId,
                    actionId = "act-1",
                    expectedRevision = s0.snapshot.revision,
                    action = PlayerAction.ReservePublic(1, 0)
                )
            )
            val dupSnap = withTimeout(3000) { dupDef.await() }
            assertEquals(snap0.snapshot.revision, dupSnap.snapshot.revision)

            // Stale expectedRevision rejected
            val staleDef = async { c1.messages.filterIsInstance<ServerMessage.Reject>().first() }
            c1.send(
                ClientMessage.Action(
                    roomId = created.roomId,
                    matchId = s1.matchId,
                    actionId = "act-stale",
                    expectedRevision = 1L,
                    action = PlayerAction.Take2Same(GemColor.CRIMSON)
                )
            )
            val stale = withTimeout(3000) { staleDef.await() }
            assertEquals("STALE_REVISION", stale.code)

            // Disconnect c1 and rejoin with token
            c1.disconnect()
            val c1Reconnected = GameClient()
            try {
                c1Reconnected.connect(wsUrl)
                val rejoinDef = async { c1Reconnected.messages.filterIsInstance<ServerMessage.JoinAccepted>().first() }
                val rejoinSnapDef = async { c1Reconnected.messages.filterIsInstance<ServerMessage.Snapshot>().first() }
                c1Reconnected.send(ClientMessage.Rejoin(roomId = created.roomId, reconnectToken = joined.reconnectToken))
                val rejoined = withTimeout(3000) { rejoinDef.await() }
                val rejoinedSnap = withTimeout(3000) { rejoinSnapDef.await() }
                assertEquals(1, rejoined.seat)
                assertEquals(snap1.snapshot.revision, rejoinedSnap.snapshot.revision)
            } finally {
                c1Reconnected.close()
            }
        } finally {
            c0.close()
            c1.close()
            cBad.close()
            server.stop()
        }
    }

    @Test
    fun `public one-click join and 4-player AI turns advance back to human`() = runBlocking {
        val server = GameServer(
            host = "127.0.0.1",
            port = 0,
            multiRoom = true,
            aiTurnDelayMs = 20L,
            startingSeatOverride = 0
        )
        server.start()
        val wsUrl = "ws://127.0.0.1:${server.actualPort()}/ws"

        val c0 = GameClient()
        val c1 = GameClient()
        try {
            c0.connect(wsUrl)
            c1.connect(wsUrl)

            val createdDef = async { c0.messages.filterIsInstance<ServerMessage.RoomCreated>().first() }
            c0.send(ClientMessage.CreateRoom(playerName = "房主", maxPlayers = 4, isPublic = true))
            val created = withTimeout(3000) { createdDef.await() }

            // Public one-click join without joinCode!
            val joinDef = async { c1.messages.filterIsInstance<ServerMessage.JoinAccepted>().first() }
            c1.send(ClientMessage.Join(roomId = created.roomId, joinCode = "", playerName = "朋友"))
            val joined = withTimeout(3000) { joinDef.await() }
            assertEquals(1, joined.seat)

            // Add 2 AI seats (NORMAL and HARD) -> 4 players total
            c0.send(ClientMessage.AddAi(roomId = created.roomId, difficulty = AiDifficulty.NORMAL))
            c0.send(ClientMessage.AddAi(roomId = created.roomId, difficulty = AiDifficulty.HARD))

            val start0Def = async { c0.messages.filterIsInstance<ServerMessage.StartGame>().first() }
            val start1Def = async { c1.messages.filterIsInstance<ServerMessage.StartGame>().first() }
            c0.send(ClientMessage.StartGame(roomId = created.roomId))
            val s0 = withTimeout(3000) { start0Def.await() }
            val s1 = withTimeout(3000) { start1Def.await() }
            assertEquals(4, s0.snapshot.playerCount)

            // Seat 0 acts -> Seat 1 acts -> AI Seat 2 and AI Seat 3 should act automatically -> turn returns to Seat 0 in round 2!
            val seat1TurnDef = async {
                c1.messages.filterIsInstance<ServerMessage.Snapshot>()
                    .filter { it.snapshot.currentSeat == 1 }
                    .first()
            }
            c0.send(
                ClientMessage.Action(
                    roomId = created.roomId,
                    matchId = s0.matchId,
                    actionId = "h0-1",
                    expectedRevision = s0.snapshot.revision,
                    action = PlayerAction.Take2Same(GemColor.CRIMSON)
                )
            )
            val s1Turn = withTimeout(3000) { seat1TurnDef.await() }

            val backToSeat0Round2Def = async {
                c0.messages.filterIsInstance<ServerMessage.Snapshot>()
                    .filter { it.snapshot.currentSeat == 0 && it.snapshot.round == 2 }
                    .first()
            }
            c1.send(
                ClientMessage.Action(
                    roomId = created.roomId,
                    matchId = s1.matchId,
                    actionId = "h1-1",
                    expectedRevision = s1Turn.snapshot.revision,
                    action = PlayerAction.Take2Same(GemColor.AZURE)
                )
            )
            val round2Snap = withTimeout(4000) { backToSeat0Round2Def.await() }
            assertEquals(2, round2Snap.snapshot.round)
            assertTrue(round2Snap.snapshot.actionLog.size >= 4)
        } finally {
            c0.close()
            c1.close()
            server.stop()
        }
    }

    @Test
    fun `disconnect timeout closes room`() = runBlocking {
        val server = GameServer(host = "127.0.0.1", port = 0, multiRoom = false, disconnectGraceMs = 400L)
        server.start()
        val port = server.actualPort()
        val wsUrl = "ws://127.0.0.1:$port/ws"

        val c0 = GameClient()
        val c1 = GameClient()
        try {
            c0.connect(wsUrl)
            c1.connect(wsUrl)
            val createdDef = async { c0.messages.filterIsInstance<ServerMessage.RoomCreated>().first() }
            c0.send(ClientMessage.CreateRoom(isPublic = false))
            val created = withTimeout(3000) { createdDef.await() }

            val joinDef = async { c1.messages.filterIsInstance<ServerMessage.JoinAccepted>().first() }
            c1.send(ClientMessage.Join(roomId = created.roomId, joinCode = created.joinCode))
            withTimeout(3000) { joinDef.await() }

            val startDef = async { c0.messages.filterIsInstance<ServerMessage.StartGame>().first() }
            c0.send(ClientMessage.StartGame(roomId = created.roomId))
            withTimeout(3000) { startDef.await() }

            val closedDef = async { c0.messages.filterIsInstance<ServerMessage.RoomClosed>().first() }
            c1.disconnect()
            val closed = withTimeout(3000) { closedDef.await() }
            assertTrue(closed.reason.contains("断线超时"))
        } finally {
            c0.close()
            c1.close()
            server.stop()
        }
    }
}

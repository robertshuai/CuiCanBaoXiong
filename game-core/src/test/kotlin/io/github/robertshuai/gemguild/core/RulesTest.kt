package io.github.robertshuai.gemguild.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

class RulesTest {

    @Test
    fun `default deck loads 90 symmetric cards and 10 patrons`() {
        val bundle = DeckLoader.loadDefault()
        assertEquals(90, bundle.cards.size)
        assertEquals(10, bundle.patrons.size)
    }

    @Test
    fun `validator rejects duplicate card ids and negative costs`() {
        val bundle = DeckLoader.loadDefault()
        val dupCards = bundle.cards.toMutableList().apply {
            set(1, bundle.cards[0])
        }
        assertFailsWith<IllegalArgumentException> {
            DeckValidator.validate(dupCards, bundle.patrons)
        }

        val negCards = bundle.cards.toMutableList().apply {
            set(0, bundle.cards[0].copy(cost = mapOf(GemColor.AZURE to -1)))
        }
        assertFailsWith<IllegalArgumentException> {
            DeckValidator.validate(negCards, bundle.patrons)
        }
    }

    @Test
    fun `scaling config scales properly from 2 to 6 players`() {
        val s2 = Rules.newMatch("p2", seed = 1L, playerCount = 2)
        assertEquals(4, s2.supply[TokenType.CRIMSON])
        assertEquals(5, s2.supply[TokenType.GOLD])
        assertEquals(3, s2.patrons.size)
        assertEquals(4, s2.market[1]!!.size)

        val s4 = Rules.newMatch("p4", seed = 1L, playerCount = 4)
        assertEquals(7, s4.supply[TokenType.CRIMSON])
        assertEquals(5, s4.patrons.size)
        assertEquals(4, s4.market[1]!!.size)

        val s6 = Rules.newMatch("p6", seed = 1L, playerCount = 6)
        assertEquals(10, s6.supply[TokenType.CRIMSON])
        assertEquals(7, s6.supply[TokenType.GOLD])
        assertEquals(7, s6.patrons.size)
        assertEquals(5, s6.market[1]!!.size)
        assertEquals(6, s6.players.size)
    }

    @Test
    fun `take 2 same requires at least 4 in supply`() {
        val state = Rules.newMatch("m1", seed = 42L, startingSeatOverride = 0)
        val ok = Rules.apply(state, 0, PlayerAction.Take2Same(GemColor.CRIMSON))
        assertIs<ApplyResult.Success>(ok)
        assertEquals(2, ok.state.supply[TokenType.CRIMSON])

        val rejected = Rules.apply(ok.state, 1, PlayerAction.Take2Same(GemColor.CRIMSON))
        assertIs<ApplyResult.Rejected>(rejected)
        assertEquals("NEED_4_TO_TAKE_2", rejected.code)
    }

    @Test
    fun `take 3 different adapts when fewer than 3 colors available`() {
        val base = Rules.newMatch("m2", seed = 42L, startingSeatOverride = 0)
        val scarceSupply = base.supply.toMutableMap().apply {
            put(TokenType.CRIMSON, 0)
            put(TokenType.AZURE, 0)
            put(TokenType.EMERALD, 0)
            put(TokenType.VIOLET, 2)
            put(TokenType.PEARL, 1)
        }
        val state = base.copy(supply = scarceSupply)

        val tooFew = Rules.apply(state, 0, PlayerAction.Take3Different(setOf(GemColor.VIOLET)))
        assertIs<ApplyResult.Rejected>(tooFew)

        val validAll = Rules.apply(state, 0, PlayerAction.Take3Different(setOf(GemColor.VIOLET, GemColor.PEARL)))
        assertIs<ApplyResult.Success>(validAll)
        assertEquals(1, validAll.state.supply[TokenType.VIOLET])
        assertEquals(0, validAll.state.supply[TokenType.PEARL])
    }

    @Test
    fun `reserve succeeds even when gold is 0 and enforces max 3`() {
        val base = Rules.newMatch("m3", seed = 42L, startingSeatOverride = 0)
        val noGold = base.copy(supply = base.supply.toMutableMap().apply { put(TokenType.GOLD, 0) })

        val r1 = Rules.apply(noGold, 0, PlayerAction.ReservePublic(1, 0))
        assertIs<ApplyResult.Success>(r1)
        assertEquals(1, r1.state.players[0].reserved.size)
        assertEquals(0, r1.state.players[0].tokens[TokenType.GOLD])

        var s = r1.state.copy(currentSeat = 0)
        s = (Rules.apply(s, 0, PlayerAction.ReservePublic(1, 1)) as ApplyResult.Success).state.copy(currentSeat = 0)
        s = (Rules.apply(s, 0, PlayerAction.ReserveDeckTop(1)) as ApplyResult.Success).state.copy(currentSeat = 0)
        assertEquals(3, s.players[0].reserved.size)

        val fourth = Rules.apply(s, 0, PlayerAction.ReservePublic(1, 2))
        assertIs<ApplyResult.Rejected>(fourth)
        assertEquals("RESERVE_LIMIT", fourth.code)
    }

    @Test
    fun `exceeding 10 tokens triggers pending discard before turn passes`() {
        val base = Rules.newMatch("m4", seed = 42L, startingSeatOverride = 0)
        val almostFull = base.players[0].copy(
            tokens = mapOf(
                TokenType.CRIMSON to 3,
                TokenType.AZURE to 3,
                TokenType.EMERALD to 3,
                TokenType.VIOLET to 0,
                TokenType.PEARL to 0,
                TokenType.GOLD to 0
            )
        )
        val state = base.copy(players = listOf(almostFull, base.players[1]))
        val res = Rules.apply(
            state,
            0,
            PlayerAction.Take3Different(setOf(GemColor.CRIMSON, GemColor.AZURE, GemColor.VIOLET))
        )
        assertIs<ApplyResult.Success>(res)
        assertEquals(PendingPhase.DISCARD_TOKENS, res.state.pendingPhase)
        assertEquals(0, res.state.currentSeat)

        assertIs<ApplyResult.Rejected>(Rules.apply(res.state, 1, PlayerAction.Take2Same(GemColor.PEARL)))

        val afterDiscard = Rules.apply(
            res.state,
            0,
            PlayerAction.DiscardTokens(mapOf(TokenType.CRIMSON to 1, TokenType.AZURE to 1))
        )
        assertIs<ApplyResult.Success>(afterDiscard)
        assertEquals(PendingPhase.NONE, afterDiscard.state.pendingPhase)
        assertEquals(1, afterDiscard.state.currentSeat)
        assertEquals(10, afterDiscard.state.players[0].totalTokens())
    }

    @Test
    fun `multiple eligible patrons require selection and allow only one`() {
        val bundle = DeckLoader.loadDefault()
        val p0 = bundle.patrons.first { it.id == "P-08" } // EMERALD 4, VIOLET 4
        val p1 = bundle.patrons.first { it.id == "P-09" } // VIOLET 4, PEARL 4
        val p2 = bundle.patrons.first { it.id == "P-06" } // CRIMSON 4, AZURE 4
        val base = Rules.newMatch("m5", seed = 42L, bundle = bundle, startingSeatOverride = 0)

        val cheapCard = Card("TEST-V", 1, GemColor.VIOLET, 1, mapOf(GemColor.PEARL to 1), "试炼晶")
        val state = base.copy(
            patrons = listOf(p0, p1, p2),
            market = base.market.toMutableMap().apply {
                put(1, listOf(cheapCard, null, null, null))
            },
            players = listOf(
                base.players[0].copy(
                    discounts = mapOf(
                        GemColor.CRIMSON to 0,
                        GemColor.AZURE to 0,
                        GemColor.EMERALD to 4,
                        GemColor.VIOLET to 3,
                        GemColor.PEARL to 4
                    ),
                    tokens = TokenType.entries.associateWith { if (it == TokenType.PEARL) 0 else 0 }
                ),
                base.players[1]
            )
        )

        val bought = Rules.apply(state, 0, PlayerAction.BuyPublic(1, 0))
        assertIs<ApplyResult.Success>(bought)
        assertEquals(PendingPhase.SELECT_PATRON, bought.state.pendingPhase)
        assertEquals(setOf("P-08", "P-09"), bought.state.eligiblePatronIds.toSet())
        assertEquals(0, bought.state.currentSeat)

        val selected = Rules.apply(bought.state, 0, PlayerAction.SelectPatron("P-08"))
        assertIs<ApplyResult.Success>(selected)
        assertEquals(PendingPhase.NONE, selected.state.pendingPhase)
        assertEquals(1, selected.state.players[0].patrons.size)
        assertEquals("P-08", selected.state.players[0].patrons.first().id)
        assertEquals(4, selected.state.players[0].points)
        assertEquals(1, selected.state.currentSeat)
    }

    @Test
    fun `final round finishes evenly across 3 players and breaks ties by fewer purchased cards`() {
        val base = Rules.newMatch("m6", seed = 42L, startingSeatOverride = 0, playerCount = 3)
        val highCard = Card("WIN-1", 3, GemColor.CRIMSON, 15, mapOf(GemColor.PEARL to 1), "终章")
        val tieCard = Card("WIN-2", 3, GemColor.AZURE, 15, mapOf(GemColor.PEARL to 1), "对等")

        val state = base.copy(
            market = base.market.toMutableMap().apply {
                put(1, listOf(highCard, tieCard, null, null))
            },
            players = listOf(
                base.players[0].copy(
                    purchasedCount = 4,
                    tokens = TokenType.entries.associateWith { if (it == TokenType.PEARL) 1 else 0 }
                ),
                base.players[1].copy(
                    purchasedCount = 2,
                    tokens = TokenType.entries.associateWith { if (it == TokenType.PEARL) 1 else 0 }
                ),
                base.players[2]
            )
        )

        val afterP0 = (Rules.apply(state, 0, PlayerAction.BuyPublic(1, 0)) as ApplyResult.Success).state
        assertEquals(MatchStatus.IN_PROGRESS, afterP0.status)
        assertTrue(afterP0.finalRoundTriggered)
        assertEquals(1, afterP0.currentSeat)

        val afterP1 = (Rules.apply(afterP0, 1, PlayerAction.BuyPublic(1, 1)) as ApplyResult.Success).state
        assertEquals(MatchStatus.IN_PROGRESS, afterP1.status)
        assertEquals(2, afterP1.currentSeat)

        val afterP2 = (Rules.apply(afterP1, 2, PlayerAction.Take2Same(GemColor.CRIMSON)) as ApplyResult.Success).state
        assertEquals(MatchStatus.FINISHED, afterP2.status)
        assertEquals(1, afterP2.winnerSeat)
        assertEquals(listOf(1), afterP2.winnerSeats)
    }

    @Test
    fun `player view hides opponent reserved cards across multi-player seats`() {
        val base = Rules.newMatch("m7", seed = 999L, startingSeatOverride = 0, playerCount = 4)
        val afterReserve = (Rules.apply(base, 0, PlayerAction.ReservePublic(2, 0)) as ApplyResult.Success).state
        val viewForSeat2 = afterReserve.toPlayerView(2)
        val viewForSeat0 = afterReserve.toPlayerView(0)

        assertEquals(1, viewForSeat0.self.reserved.size)
        assertEquals(3, viewForSeat2.opponents.size)
        val seat0InOpponents = viewForSeat2.opponents.first { it.seat == 0 }
        assertEquals(1, seat0InOpponents.reservedCount)
        assertNull(viewForSeat2.winnerSeat)
    }

    @Test
    fun `6-player mixed AI match plays to completion without stalling`() {
        var state = Rules.newMatch(
            "ai-6p",
            seed = 20261211L,
            startingSeatOverride = 0,
            playerCount = 6,
            playerNames = listOf("玩家1", "AI·普通2", "AI·进阶3", "AI·普通4", "AI·进阶5", "AI·进阶6")
        )
        var steps = 0
        while (state.status == MatchStatus.IN_PROGRESS && steps < 800) {
            steps++
            val seat = state.currentSeat
            val diff = if (seat % 2 == 0) AiDifficulty.HARD else AiDifficulty.NORMAL
            val action = AiBot.chooseAction(state, seat, diff)
            val result = Rules.apply(state, seat, action)
            assertIs<ApplyResult.Success>(result, "AI failed at step $steps seat $seat with $action")
            state = result.state
        }
        assertEquals(MatchStatus.FINISHED, state.status)
        assertFalse(state.actionLog.isEmpty())
    }
}

package io.github.robertshuai.gemguild.core

import kotlinx.serialization.Serializable

@Serializable
enum class PendingPhase {
    NONE,
    DISCARD_TOKENS,
    SELECT_PATRON
}

@Serializable
enum class MatchStatus {
    IN_PROGRESS,
    FINISHED
}

@Serializable
enum class EndReason {
    TARGET_SCORE_REACHED,
    STALEMATE_PASS
}

@Serializable
data class PlayerState(
    val seat: Int,
    val name: String = "座位 ${seat + 1}",
    val tokens: Map<TokenType, Int> = TokenType.entries.associateWith { 0 },
    val discounts: Map<GemColor, Int> = GemColor.entries.associateWith { 0 },
    val purchasedCount: Int = 0,
    val points: Int = 0,
    val reserved: List<Card> = emptyList(),
    val patrons: List<Patron> = emptyList()
) {
    fun totalTokens(): Int = tokens.values.sum()
}

@Serializable
data class GameState(
    val matchId: String,
    val revision: Long,
    val seed: Long,
    val playerCount: Int = 2,
    val marketSlots: Int = 4,
    val startingSeat: Int,
    val currentSeat: Int,
    val round: Int,
    val pendingPhase: PendingPhase = PendingPhase.NONE,
    val eligiblePatronIds: List<String> = emptyList(),
    val supply: Map<TokenType, Int>,
    val decks: Map<Int, List<Card>>,
    val market: Map<Int, List<Card?>>,
    val patrons: List<Patron>,
    val players: List<PlayerState>,
    val finalRoundTriggered: Boolean = false,
    val consecutivePasses: Int = 0,
    val status: MatchStatus = MatchStatus.IN_PROGRESS,
    val winnerSeat: Int? = null,
    val winnerSeats: List<Int> = emptyList(),
    val endReason: EndReason? = null,
    val lastActionSummary: String? = null,
    val actionLog: List<String> = emptyList()
) {
    fun toPlayerView(viewerSeat: Int): PlayerView {
        require(viewerSeat in 0 until playerCount) { "Invalid seat: $viewerSeat" }
        val self = players[viewerSeat]
        val opponents = (1 until playerCount).map { offset ->
            val oppSeat = (viewerSeat + offset) % playerCount
            val opp = players[oppSeat]
            OpponentPlayerView(
                seat = opp.seat,
                name = opp.name,
                tokens = opp.tokens,
                discounts = opp.discounts,
                purchasedCount = opp.purchasedCount,
                points = opp.points,
                reservedCount = opp.reserved.size,
                patrons = opp.patrons
            )
        }
        val eligiblePatrons = if (pendingPhase == PendingPhase.SELECT_PATRON && currentSeat == viewerSeat) {
            patrons.filter { it.id in eligiblePatronIds }
        } else {
            emptyList()
        }
        return PlayerView(
            matchId = matchId,
            revision = revision,
            playerCount = playerCount,
            marketSlots = marketSlots,
            viewerSeat = viewerSeat,
            startingSeat = startingSeat,
            currentSeat = currentSeat,
            round = round,
            pendingPhase = pendingPhase,
            eligiblePatrons = eligiblePatrons,
            supply = supply,
            deckCounts = decks.mapValues { it.value.size },
            market = market,
            patrons = patrons,
            self = SelfPlayerView(
                seat = self.seat,
                name = self.name,
                tokens = self.tokens,
                discounts = self.discounts,
                purchasedCount = self.purchasedCount,
                points = self.points,
                reserved = self.reserved,
                patrons = self.patrons
            ),
            opponents = opponents,
            finalRoundTriggered = finalRoundTriggered,
            status = status,
            winnerSeat = winnerSeat,
            winnerSeats = winnerSeats,
            endReason = endReason,
            lastActionSummary = lastActionSummary,
            actionLog = actionLog
        )
    }
}

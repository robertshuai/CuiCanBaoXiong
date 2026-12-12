package io.github.robertshuai.gemguild.core

import kotlinx.serialization.Serializable

@Serializable
data class SelfPlayerView(
    val seat: Int,
    val name: String = "座位 ${seat + 1}",
    val tokens: Map<TokenType, Int>,
    val discounts: Map<GemColor, Int>,
    val purchasedCount: Int,
    val points: Int,
    val reserved: List<Card>,
    val patrons: List<Patron>
) {
    fun totalTokens(): Int = tokens.values.sum()
}

@Serializable
data class OpponentPlayerView(
    val seat: Int,
    val name: String = "座位 ${seat + 1}",
    val tokens: Map<TokenType, Int>,
    val discounts: Map<GemColor, Int>,
    val purchasedCount: Int,
    val points: Int,
    val reservedCount: Int,
    val patrons: List<Patron>
) {
    fun totalTokens(): Int = tokens.values.sum()
}

@Serializable
data class PlayerView(
    val matchId: String,
    val revision: Long,
    val playerCount: Int = 2,
    val marketSlots: Int = 4,
    val viewerSeat: Int,
    val startingSeat: Int,
    val currentSeat: Int,
    val round: Int,
    val pendingPhase: PendingPhase,
    val eligiblePatrons: List<Patron>,
    val supply: Map<TokenType, Int>,
    val deckCounts: Map<Int, Int>,
    val market: Map<Int, List<Card?>>,
    val patrons: List<Patron>,
    val self: SelfPlayerView,
    val opponents: List<OpponentPlayerView>,
    val finalRoundTriggered: Boolean,
    val status: MatchStatus,
    val winnerSeat: Int?,
    val winnerSeats: List<Int> = emptyList(),
    val endReason: EndReason?,
    val lastActionSummary: String?,
    val actionLog: List<String> = emptyList()
)

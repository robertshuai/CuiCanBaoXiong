package io.github.robertshuai.gemguild.core

import kotlinx.serialization.Serializable

@Serializable
enum class AiDifficulty(val displayName: String) {
    NORMAL("见习熊"),
    HARD("熊大师")
}

@Serializable
data class Card(
    val id: String,
    val tier: Int,
    val bonus: GemColor,
    val points: Int,
    val cost: Map<GemColor, Int>,
    val title: String
)

@Serializable
data class Patron(
    val id: String,
    val name: String,
    val points: Int,
    val requirement: Map<GemColor, Int>,
    val title: String = ""
)

@Serializable
data class PaymentBreakdown(
    val spentGems: Map<GemColor, Int>,
    val spentGold: Int,
    val shortfall: Int,
    val affordable: Boolean
)

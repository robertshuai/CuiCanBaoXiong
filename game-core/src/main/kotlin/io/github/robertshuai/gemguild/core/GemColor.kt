package io.github.robertshuai.gemguild.core

import kotlinx.serialization.Serializable

@Serializable
enum class GemColor(
    val displayName: String,
    val shortLabel: String,
    val shapeSymbol: String
) {
    CRIMSON("绯莓晶", "莓", "◆"),
    AZURE("冰海晶", "海", "●"),
    EMERALD("翠竹晶", "竹", "▲"),
    VIOLET("星紫晶", "星", "⬡"),
    PEARL("霜月晶", "月", "■");

    fun toTokenType(): TokenType = when (this) {
        CRIMSON -> TokenType.CRIMSON
        AZURE -> TokenType.AZURE
        EMERALD -> TokenType.EMERALD
        VIOLET -> TokenType.VIOLET
        PEARL -> TokenType.PEARL
    }
}

@Serializable
enum class TokenType(
    val displayName: String,
    val shortLabel: String,
    val shapeSymbol: String
) {
    CRIMSON("绯莓晶", "莓", "◆"),
    AZURE("冰海晶", "海", "●"),
    EMERALD("翠竹晶", "竹", "▲"),
    VIOLET("星紫晶", "星", "⬡"),
    PEARL("霜月晶", "月", "■"),
    GOLD("蜜珀金", "蜜", "★");

    fun toGemColorOrNull(): GemColor? = when (this) {
        CRIMSON -> GemColor.CRIMSON
        AZURE -> GemColor.AZURE
        EMERALD -> GemColor.EMERALD
        VIOLET -> GemColor.VIOLET
        PEARL -> GemColor.PEARL
        GOLD -> null
    }
}

fun tierDisplayName(tier: Int): String = when (tier) {
    1 -> "1级·采掘熊洞"
    2 -> "2级·宝熊工坊"
    3 -> "3级·皇室熊殿"
    else -> "${tier}级牌堆"
}

package io.github.robertshuai.gemguild.core

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
sealed interface PlayerAction {
    @Serializable
    @SerialName("take_3_different")
    data class Take3Different(val colors: Set<GemColor>) : PlayerAction

    @Serializable
    @SerialName("take_2_same")
    data class Take2Same(val color: GemColor) : PlayerAction

    @Serializable
    @SerialName("reserve_public")
    data class ReservePublic(val tier: Int, val slotIndex: Int) : PlayerAction

    @Serializable
    @SerialName("reserve_deck_top")
    data class ReserveDeckTop(val tier: Int) : PlayerAction

    @Serializable
    @SerialName("buy_public")
    data class BuyPublic(val tier: Int, val slotIndex: Int) : PlayerAction

    @Serializable
    @SerialName("buy_reserved")
    data class BuyReserved(val cardId: String) : PlayerAction

    @Serializable
    @SerialName("discard_tokens")
    data class DiscardTokens(val tokens: Map<TokenType, Int>) : PlayerAction

    @Serializable
    @SerialName("select_patron")
    data class SelectPatron(val patronId: String) : PlayerAction

    @Serializable
    @SerialName("pass_turn")
    data object PassTurn : PlayerAction
}

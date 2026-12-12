package io.github.robertshuai.gemguild.core

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

@Serializable
data class DeckBundle(
    val cards: List<Card>,
    val patrons: List<Patron>
)

object DeckValidator {
    private val expectedTierCounts = mapOf(1 to 40, 2 to 30, 3 to 20)

    fun validate(cards: List<Card>, patrons: List<Patron>) {
        val expectedTotal = expectedTierCounts.values.sum()
        require(cards.size == expectedTotal) { "Expected $expectedTotal cards, got ${cards.size}" }
        val cardIds = mutableSetOf<String>()
        cards.forEach { card ->
            require(card.id.isNotBlank()) { "Card ID must not be blank" }
            require(cardIds.add(card.id)) { "Duplicate card ID: ${card.id}" }
            require(card.tier in 1..3) { "Invalid card tier ${card.tier} for ${card.id}" }
            require(card.points >= 0) { "Negative points ${card.points} for ${card.id}" }
            require(card.cost.isNotEmpty()) { "Card ${card.id} must have non-empty cost" }
            card.cost.forEach { (color, amount) ->
                require(amount >= 0) { "Negative cost $amount for $color in ${card.id}" }
            }
            require(card.cost.values.sum() > 0) { "Card ${card.id} total cost must be > 0" }
        }
        for ((tier, tierTotal) in expectedTierCounts) {
            val tierCards = cards.filter { it.tier == tier }
            require(tierCards.size == tierTotal) { "Tier $tier must have $tierTotal cards, got ${tierCards.size}" }
            val perColor = tierTotal / GemColor.entries.size
            for (color in GemColor.entries) {
                val count = tierCards.count { it.bonus == color }
                require(count == perColor) { "Tier $tier color $color must have $perColor cards, got $count" }
            }
        }

        require(patrons.size == 10) { "Expected 10 patrons, got ${patrons.size}" }
        val patronIds = mutableSetOf<String>()
        patrons.forEach { patron ->
            require(patron.id.isNotBlank()) { "Patron ID must not be blank" }
            require(patronIds.add(patron.id)) { "Duplicate patron ID: ${patron.id}" }
            require(patron.points > 0) { "Patron ${patron.id} points must be > 0" }
            require(patron.requirement.isNotEmpty()) { "Patron ${patron.id} must have requirement" }
            patron.requirement.forEach { (color, amount) ->
                require(amount > 0) { "Patron ${patron.id} requirement for $color must be > 0" }
            }
        }
    }
}

object DeckLoader {
    private val json = Json { ignoreUnknownKeys = false }

    fun loadFromJson(cardsJson: String, patronsJson: String): DeckBundle {
        val cards = json.decodeFromString<List<Card>>(cardsJson)
        val patrons = json.decodeFromString<List<Patron>>(patronsJson)
        DeckValidator.validate(cards, patrons)
        return DeckBundle(cards, patrons)
    }

    fun loadDefault(): DeckBundle {
        val cardsStream = DeckLoader::class.java.getResourceAsStream("/deck/cards_v1.json")
            ?: error("Missing /deck/cards_v1.json resource")
        val patronsStream = DeckLoader::class.java.getResourceAsStream("/deck/patrons_v1.json")
            ?: error("Missing /deck/patrons_v1.json resource")
        val cardsJson = cardsStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
        val patronsJson = patronsStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
        return loadFromJson(cardsJson, patronsJson)
    }
}

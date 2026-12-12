package io.github.robertshuai.gemguild.core

object AiBot {

    fun chooseAction(state: GameState, seat: Int, difficulty: AiDifficulty): PlayerAction {
        val player = state.players[seat]
        when (state.pendingPhase) {
            PendingPhase.DISCARD_TOKENS -> return chooseDiscard(state, player, difficulty)
            PendingPhase.SELECT_PATRON -> return PlayerAction.SelectPatron(state.eligiblePatronIds.first())
            PendingPhase.NONE -> Unit
        }

        val candidate = when (difficulty) {
            AiDifficulty.NORMAL -> chooseNormalMainAction(state, player)
            AiDifficulty.HARD -> chooseHardMainAction(state, player)
        }
        if (Rules.apply(state, seat, candidate) is ApplyResult.Success) {
            return candidate
        }
        return fallbackLegalAction(state, seat)
    }

    private fun chooseDiscard(state: GameState, player: PlayerState, difficulty: AiDifficulty): PlayerAction {
        var need = (player.totalTokens() - Rules.MAX_TOKENS).coerceAtLeast(0)
        if (need == 0) return PlayerAction.DiscardTokens(emptyMap())

        val colorDemand = computeColorDemand(state, player, topN = if (difficulty == AiDifficulty.HARD) 3 else 1)
        val sortedTokens = TokenType.entries.sortedBy { token ->
            if (token == TokenType.GOLD) 999.0 // Never discard Gold unless forced
            else colorDemand[token.toGemColorOrNull()] ?: 0.0
        }

        val discard = mutableMapOf<TokenType, Int>()
        for (token in sortedTokens) {
            if (need <= 0) break
            val owned = player.tokens[token] ?: 0
            val take = minOf(owned, need)
            if (take > 0) {
                discard[token] = take
                need -= take
            }
        }
        return PlayerAction.DiscardTokens(discard)
    }

    private fun chooseNormalMainAction(state: GameState, player: PlayerState): PlayerAction {
        // 1. Buy affordable reserved or public card (prefer points, then lower tier)
        val affordableReserved = player.reserved
            .filter { Rules.calculatePayment(player, it).affordable }
            .maxWithOrNull(compareBy<Card> { it.points }.thenBy { -it.cost.values.sum() })
        val affordablePublic = allPublicCards(state)
            .filter { (_, _, c) -> Rules.calculatePayment(player, c).affordable }
            .maxWithOrNull(compareBy<Triple<Int, Int, Card>> { it.third.points }.thenBy { -it.third.cost.values.sum() })

        if (affordableReserved != null && (affordablePublic == null || affordableReserved.points >= affordablePublic.third.points)) {
            return PlayerAction.BuyReserved(affordableReserved.id)
        }
        if (affordablePublic != null) {
            return PlayerAction.BuyPublic(affordablePublic.first, affordablePublic.second)
        }

        // 2. Take gems toward closest cards
        val demand = computeColorDemand(state, player, topN = 4)
        val availableColors = GemColor.entries
            .filter { (state.supply[it.toTokenType()] ?: 0) > 0 }
            .sortedByDescending { demand[it] ?: 0.0 }

        if (availableColors.isNotEmpty()) {
            val topColor = availableColors.first()
            if ((state.supply[topColor.toTokenType()] ?: 0) >= 4 && (demand[topColor] ?: 0.0) >= 2.0 && player.totalTokens() <= 8) {
                return PlayerAction.Take2Same(topColor)
            }
            return PlayerAction.Take3Different(availableColors.take(3).toSet())
        }

        // 3. Reserve if possible
        if (player.reserved.size < Rules.MAX_RESERVED) {
            val pub = allPublicCards(state).firstOrNull()
            if (pub != null) return PlayerAction.ReservePublic(pub.first, pub.second)
            for (tier in 1..3) {
                if (state.decks[tier].orEmpty().isNotEmpty()) return PlayerAction.ReserveDeckTop(tier)
            }
        }
        return PlayerAction.PassTurn
    }

    private fun chooseHardMainAction(state: GameState, player: PlayerState): PlayerAction {
        // 1. Evaluate all affordable purchases with strategic score (immediate win, patron unlock, engine discount)
        data class BuyOption(val action: PlayerAction, val card: Card, val score: Double)

        val buyOptions = mutableListOf<BuyOption>()
        player.reserved.forEach { card ->
            if (Rules.calculatePayment(player, card).affordable) {
                buyOptions.add(BuyOption(PlayerAction.BuyReserved(card.id), card, scoreCardForHardAi(state, player, card, shortfall = 0)))
            }
        }
        allPublicCards(state).forEach { (tier, slot, card) ->
            if (Rules.calculatePayment(player, card).affordable) {
                buyOptions.add(BuyOption(PlayerAction.BuyPublic(tier, slot), card, scoreCardForHardAi(state, player, card, shortfall = 0)))
            }
        }
        val bestBuy = buyOptions.maxByOrNull { it.score }
        if (bestBuy != null) {
            return bestBuy.action
        }

        // 2. Tactical reserve: if gold > 0 and reserved < 3 and there's a high-point card with shortfall <= 2 (or winning card!)
        val goldLeft = state.supply[TokenType.GOLD] ?: 0
        if (player.reserved.size < Rules.MAX_RESERVED && goldLeft > 0 && player.totalTokens() <= 9) {
            val reserveTarget = allPublicCards(state)
                .filter { (_, _, c) -> c.points >= 3 && Rules.calculatePayment(player, c).shortfall in 1..2 }
                .maxByOrNull { (_, _, c) -> scoreCardForHardAi(state, player, c, Rules.calculatePayment(player, c).shortfall) }
            if (reserveTarget != null) {
                return PlayerAction.ReservePublic(reserveTarget.first, reserveTarget.second)
            }
        }

        // 3. Smart gem taking toward top 3 target cards
        val demand = computeColorDemand(state, player, topN = 3)
        val availableColors = GemColor.entries
            .filter { (state.supply[it.toTokenType()] ?: 0) > 0 }
            .sortedByDescending { demand[it] ?: 0.0 }

        if (availableColors.isNotEmpty()) {
            val top = availableColors.first()
            val secondDemand = availableColors.getOrNull(1)?.let { demand[it] ?: 0.0 } ?: 0.0
            val topDemand = demand[top] ?: 0.0
            if ((state.supply[top.toTokenType()] ?: 0) >= 4 && topDemand >= 2.2 && topDemand > secondDemand * 1.4 && player.totalTokens() <= 8) {
                return PlayerAction.Take2Same(top)
            }
            return PlayerAction.Take3Different(availableColors.take(3).toSet())
        }

        // 4. Fallback reserve
        if (player.reserved.size < Rules.MAX_RESERVED) {
            val bestPub = allPublicCards(state)
                .maxByOrNull { (_, _, c) -> scoreCardForHardAi(state, player, c, Rules.calculatePayment(player, c).shortfall) }
            if (bestPub != null) return PlayerAction.ReservePublic(bestPub.first, bestPub.second)
            for (tier in 2 downTo 1) {
                if (state.decks[tier].orEmpty().isNotEmpty()) return PlayerAction.ReserveDeckTop(tier)
            }
        }
        return PlayerAction.PassTurn
    }

    private fun scoreCardForHardAi(state: GameState, player: PlayerState, card: Card, shortfall: Int): Double {
        val patronGain = state.patrons.filter { patron ->
            patron.requirement.all { (c, req) ->
                val disc = (player.discounts[c] ?: 0) + if (c == card.bonus) 1 else 0
                disc >= req
            }
        }.maxOfOrNull { it.points } ?: 0

        if (player.points + card.points + patronGain >= Rules.TARGET_POINTS) {
            return 1000.0 + card.points - shortfall * 10.0
        }

        val patronAlignment = state.patrons.sumOf { patron ->
            val req = patron.requirement[card.bonus] ?: 0
            val cur = player.discounts[card.bonus] ?: 0
            if (req > cur) 1.5 else 0.0
        }
        val totalDiscounts = player.discounts.values.sum()
        val engineBonus = if (totalDiscounts < 7) 2.6 else 1.0
        val netGemCost = card.cost.entries.sumOf { (c, raw) -> (raw - (player.discounts[c] ?: 0)).coerceAtLeast(0) }

        return card.points * 3.4 + patronGain * 3.5 + patronAlignment + engineBonus - netGemCost * 0.45 - shortfall * 1.8
    }

    private fun computeColorDemand(state: GameState, player: PlayerState, topN: Int): Map<GemColor, Double> {
        val candidates = (player.reserved + allPublicCards(state).map { it.third })
            .map { card ->
                val pay = Rules.calculatePayment(player, card)
                card to scoreCardForHardAi(state, player, card, pay.shortfall)
            }
            .sortedByDescending { it.second }
            .take(topN.coerceAtLeast(1))

        val demand = GemColor.entries.associateWith { 0.1 }.toMutableMap()
        candidates.forEachIndexed { idx, (card, _) ->
            val weight = 1.0 / (idx + 1)
            for ((color, raw) in card.cost) {
                val owned = (player.discounts[color] ?: 0) + (player.tokens[color.toTokenType()] ?: 0)
                val missing = (raw - owned).coerceAtLeast(0)
                if (missing > 0) {
                    demand[color] = (demand[color] ?: 0.0) + missing * weight
                }
            }
        }
        return demand
    }

    private fun allPublicCards(state: GameState): List<Triple<Int, Int, Card>> {
        val list = mutableListOf<Triple<Int, Int, Card>>()
        for (tier in 3 downTo 1) {
            state.market[tier].orEmpty().forEachIndexed { idx, card ->
                if (card != null) list.add(Triple(tier, idx, card))
            }
        }
        return list
    }

    private fun fallbackLegalAction(state: GameState, seat: Int): PlayerAction {
        val player = state.players[seat]
        val available = GemColor.entries.filter { (state.supply[it.toTokenType()] ?: 0) > 0 }
        if (available.isNotEmpty()) {
            return PlayerAction.Take3Different(available.take(3).toSet())
        }
        for ((tier, slot, card) in allPublicCards(state)) {
            if (Rules.calculatePayment(player, card).affordable) return PlayerAction.BuyPublic(tier, slot)
        }
        for (card in player.reserved) {
            if (Rules.calculatePayment(player, card).affordable) return PlayerAction.BuyReserved(card.id)
        }
        if (player.reserved.size < Rules.MAX_RESERVED) {
            val pub = allPublicCards(state).firstOrNull()
            if (pub != null) return PlayerAction.ReservePublic(pub.first, pub.second)
            for (tier in 1..3) {
                if (state.decks[tier].orEmpty().isNotEmpty()) return PlayerAction.ReserveDeckTop(tier)
            }
        }
        return PlayerAction.PassTurn
    }
}

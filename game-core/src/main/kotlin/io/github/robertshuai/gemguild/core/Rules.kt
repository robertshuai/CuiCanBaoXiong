package io.github.robertshuai.gemguild.core

import kotlin.random.Random

data class MatchScalingConfig(
    val playerCount: Int,
    val gemSupply: Int,
    val goldSupply: Int,
    val patronCount: Int,
    val marketSlots: Int
)

sealed interface ApplyResult {
    data class Success(val state: GameState) : ApplyResult
    data class Rejected(val code: String, val message: String) : ApplyResult
}

object Rules {
    const val TARGET_POINTS = 15
    const val MAX_TOKENS = 10
    const val MAX_RESERVED = 3
    const val MAX_LOG_ENTRIES = 16

    fun configForPlayerCount(playerCount: Int): MatchScalingConfig {
        require(playerCount in 2..6) { "Supported playerCount is 2..6, got $playerCount" }
        return when (playerCount) {
            2 -> MatchScalingConfig(2, gemSupply = 4, goldSupply = 5, patronCount = 3, marketSlots = 4)
            3 -> MatchScalingConfig(3, gemSupply = 5, goldSupply = 5, patronCount = 4, marketSlots = 4)
            4 -> MatchScalingConfig(4, gemSupply = 7, goldSupply = 5, patronCount = 5, marketSlots = 4)
            5 -> MatchScalingConfig(5, gemSupply = 8, goldSupply = 6, patronCount = 6, marketSlots = 5)
            6 -> MatchScalingConfig(6, gemSupply = 10, goldSupply = 7, patronCount = 7, marketSlots = 5)
            else -> error("Unreachable")
        }
    }

    fun newMatch(
        matchId: String,
        seed: Long,
        bundle: DeckBundle = DeckLoader.loadDefault(),
        startingSeatOverride: Int? = null,
        playerCount: Int = 2,
        playerNames: List<String> = emptyList()
    ): GameState {
        DeckValidator.validate(bundle.cards, bundle.patrons)
        val cfg = configForPlayerCount(playerCount)
        val rng = Random(seed)
        val startingSeat = startingSeatOverride?.also {
            require(it in 0 until playerCount) { "Invalid startingSeatOverride: $it" }
        } ?: rng.nextInt(playerCount)

        val decks = mutableMapOf<Int, List<Card>>()
        val market = mutableMapOf<Int, List<Card?>>()
        for (tier in 1..3) {
            val shuffled = bundle.cards.filter { it.tier == tier }.shuffled(rng)
            market[tier] = shuffled.take(cfg.marketSlots)
            decks[tier] = shuffled.drop(cfg.marketSlots)
        }

        val chosenPatrons = bundle.patrons.shuffled(rng).take(cfg.patronCount)
        val initialSupply = TokenType.entries.associateWith { token ->
            if (token == TokenType.GOLD) cfg.goldSupply else cfg.gemSupply
        }

        val players = (0 until playerCount).map { seat ->
            val label = playerNames.getOrNull(seat)?.trim()?.takeIf { it.isNotEmpty() } ?: "座位 ${seat + 1}"
            PlayerState(seat = seat, name = label)
        }
        val startMsg = "对局开始（${playerCount}人局），【${players[startingSeat].name}】先手"

        return GameState(
            matchId = matchId,
            revision = 1L,
            seed = seed,
            playerCount = playerCount,
            marketSlots = cfg.marketSlots,
            startingSeat = startingSeat,
            currentSeat = startingSeat,
            round = 1,
            pendingPhase = PendingPhase.NONE,
            eligiblePatronIds = emptyList(),
            supply = initialSupply,
            decks = decks,
            market = market,
            patrons = chosenPatrons,
            players = players,
            finalRoundTriggered = false,
            consecutivePasses = 0,
            status = MatchStatus.IN_PROGRESS,
            winnerSeat = null,
            winnerSeats = emptyList(),
            endReason = null,
            lastActionSummary = startMsg,
            actionLog = listOf(startMsg)
        )
    }

    fun calculatePayment(player: PlayerState, card: Card): PaymentBreakdown {
        val spentGems = mutableMapOf<GemColor, Int>()
        var goldNeeded = 0
        for ((color, rawCost) in card.cost) {
            val discount = player.discounts[color] ?: 0
            val netCost = (rawCost - discount).coerceAtLeast(0)
            val available = player.tokens[color.toTokenType()] ?: 0
            val paidWithGem = minOf(netCost, available)
            if (paidWithGem > 0) {
                spentGems[color] = paidWithGem
            }
            goldNeeded += (netCost - paidWithGem)
        }
        val availableGold = player.tokens[TokenType.GOLD] ?: 0
        val shortfall = (goldNeeded - availableGold).coerceAtLeast(0)
        return PaymentBreakdown(
            spentGems = spentGems,
            spentGold = minOf(goldNeeded, availableGold),
            shortfall = shortfall,
            affordable = shortfall == 0
        )
    }

    fun calculatePayment(player: SelfPlayerView, card: Card): PaymentBreakdown {
        return calculatePayment(
            PlayerState(
                seat = player.seat,
                name = player.name,
                tokens = player.tokens,
                discounts = player.discounts,
                purchasedCount = player.purchasedCount,
                points = player.points,
                reserved = player.reserved,
                patrons = player.patrons
            ),
            card
        )
    }

    fun hasAnyLegalMainAction(state: GameState, seat: Int): Boolean {
        if (state.status != MatchStatus.IN_PROGRESS || state.pendingPhase != PendingPhase.NONE) return false
        val player = state.players[seat]
        val availableColors = GemColor.entries.filter { (state.supply[it.toTokenType()] ?: 0) > 0 }
        if (availableColors.isNotEmpty()) return true
        if (player.reserved.size < MAX_RESERVED) {
            val hasPublic = state.market.values.any { slots -> slots.any { it != null } }
            val hasDeck = state.decks.values.any { it.isNotEmpty() }
            if (hasPublic || hasDeck) return true
        }
        val canBuyPublic = state.market.values.any { slots ->
            slots.any { card -> card != null && calculatePayment(player, card).affordable }
        }
        if (canBuyPublic) return true
        return player.reserved.any { card -> calculatePayment(player, card).affordable }
    }

    fun apply(state: GameState, seat: Int, action: PlayerAction): ApplyResult {
        if (state.status != MatchStatus.IN_PROGRESS) {
            return ApplyResult.Rejected("MATCH_FINISHED", "对局已结束")
        }
        if (seat !in 0 until state.playerCount) {
            return ApplyResult.Rejected("INVALID_SEAT", "无效座位")
        }
        if (seat != state.currentSeat) {
            return ApplyResult.Rejected("NOT_YOUR_TURN", "还没轮到你的回合")
        }

        return when (state.pendingPhase) {
            PendingPhase.DISCARD_TOKENS -> handlePendingDiscard(state, seat, action)
            PendingPhase.SELECT_PATRON -> handlePendingPatron(state, seat, action)
            PendingPhase.NONE -> handleMainAction(state, seat, action)
        }
    }

    private fun appendLog(state: GameState, entry: String): List<String> {
        return (state.actionLog + "R${state.round} $entry").takeLast(MAX_LOG_ENTRIES)
    }

    private fun handlePendingDiscard(state: GameState, seat: Int, action: PlayerAction): ApplyResult {
        if (action !is PlayerAction.DiscardTokens) {
            return ApplyResult.Rejected("PENDING_DISCARD", "请先退还多余宝石至 10 枚以内")
        }
        val player = state.players[seat]
        val totalReturn = action.tokens.values.sum()
        val excess = player.totalTokens() - MAX_TOKENS
        if (totalReturn != excess) {
            return ApplyResult.Rejected("INVALID_DISCARD_COUNT", "需要恰好退还 $excess 枚宝石")
        }
        for ((token, amount) in action.tokens) {
            if (amount < 0) {
                return ApplyResult.Rejected("NEGATIVE_TOKEN", "退还数量不能为负")
            }
            val owned = player.tokens[token] ?: 0
            if (amount > owned) {
                return ApplyResult.Rejected("INSUFFICIENT_TOKEN", "持有的 ${token.displayName} 不足")
            }
        }
        val newPlayerTokens = player.tokens.toMutableMap()
        val newSupply = state.supply.toMutableMap()
        for ((token, amount) in action.tokens) {
            if (amount > 0) {
                newPlayerTokens[token] = (newPlayerTokens[token] ?: 0) - amount
                newSupply[token] = (newSupply[token] ?: 0) + amount
            }
        }
        val updatedPlayer = player.copy(tokens = newPlayerTokens)
        val updatedPlayers = state.players.toMutableList().apply { set(seat, updatedPlayer) }
        val summary = "【${player.name}】退还了 $excess 枚宝石"
        val nextState = state.copy(
            supply = newSupply,
            players = updatedPlayers,
            pendingPhase = PendingPhase.NONE,
            lastActionSummary = summary,
            actionLog = appendLog(state, summary)
        )
        return ApplyResult.Success(resolvePatronsAndAdvance(nextState, seat))
    }

    private fun handlePendingPatron(state: GameState, seat: Int, action: PlayerAction): ApplyResult {
        if (action !is PlayerAction.SelectPatron) {
            return ApplyResult.Rejected("PENDING_PATRON", "请先选择一位宝熊贵宾")
        }
        if (action.patronId !in state.eligiblePatronIds) {
            return ApplyResult.Rejected("INVALID_PATRON", "该宝熊贵宾不在可选列表中")
        }
        val patron = state.patrons.firstOrNull { it.id == action.patronId }
            ?: return ApplyResult.Rejected("PATRON_NOT_FOUND", "找不到指定宝熊贵宾")

        val nextState = grantPatron(state, seat, patron, standaloneLog = true)
        return ApplyResult.Success(advanceTurnOrFinish(nextState))
    }

    private fun handleMainAction(state: GameState, seat: Int, action: PlayerAction): ApplyResult {
        val player = state.players[seat]
        return when (action) {
            is PlayerAction.Take3Different -> {
                if (action.colors.any { (state.supply[it.toTokenType()] ?: 0) <= 0 }) {
                    return ApplyResult.Rejected("SUPPLY_EMPTY", "所选颜色库存不足")
                }
                val availableColorsCount = GemColor.entries.count { (state.supply[it.toTokenType()] ?: 0) > 0 }
                if (availableColorsCount == 0) {
                    return ApplyResult.Rejected("NO_GEMS_AVAILABLE", "公共区已无可用宝石")
                }
                val expectedCount = minOf(3, availableColorsCount)
                if (action.colors.size != expectedCount) {
                    return ApplyResult.Rejected(
                        "INVALID_TAKE_COUNT",
                        if (availableColorsCount >= 3) "必须选择 3 种不同颜色" else "库存不足 3 种，必须拿尽可用的 $expectedCount 种颜色"
                    )
                }
                val newSupply = state.supply.toMutableMap()
                val newTokens = player.tokens.toMutableMap()
                action.colors.forEach { color ->
                    val token = color.toTokenType()
                    newSupply[token] = (newSupply[token] ?: 0) - 1
                    newTokens[token] = (newTokens[token] ?: 0) + 1
                }
                val updatedPlayers = state.players.toMutableList().apply {
                    set(seat, player.copy(tokens = newTokens))
                }
                val symbols = action.colors.joinToString(" ") { "${it.shapeSymbol}${it.displayName}" }
                val summary = "【${player.name}】拿取了 $symbols"
                val next = state.copy(
                    supply = newSupply,
                    players = updatedPlayers,
                    consecutivePasses = 0,
                    lastActionSummary = summary,
                    actionLog = appendLog(state, summary)
                )
                ApplyResult.Success(finishMainAction(next, seat))
            }

            is PlayerAction.Take2Same -> {
                val token = action.color.toTokenType()
                val available = state.supply[token] ?: 0
                if (available < 4) {
                    return ApplyResult.Rejected("NEED_4_TO_TAKE_2", "拿取同色 2 枚要求该色库存至少 4 枚")
                }
                val newSupply = state.supply.toMutableMap().apply { put(token, available - 2) }
                val newTokens = player.tokens.toMutableMap().apply { put(token, (get(token) ?: 0) + 2) }
                val updatedPlayers = state.players.toMutableList().apply {
                    set(seat, player.copy(tokens = newTokens))
                }
                val summary = "【${player.name}】拿取了 2 枚 ${action.color.shapeSymbol}${action.color.displayName}"
                val next = state.copy(
                    supply = newSupply,
                    players = updatedPlayers,
                    consecutivePasses = 0,
                    lastActionSummary = summary,
                    actionLog = appendLog(state, summary)
                )
                ApplyResult.Success(finishMainAction(next, seat))
            }

            is PlayerAction.ReservePublic -> {
                if (player.reserved.size >= MAX_RESERVED) {
                    return ApplyResult.Rejected("RESERVE_LIMIT", "最多只能预留 $MAX_RESERVED 张牌")
                }
                if (action.tier !in 1..3 || action.slotIndex !in 0 until state.marketSlots) {
                    return ApplyResult.Rejected("INVALID_SLOT", "无效的牌位")
                }
                val tierSlots = state.market[action.tier]?.toMutableList()
                    ?: return ApplyResult.Rejected("INVALID_TIER", "无效等级")
                val card = tierSlots[action.slotIndex]
                    ?: return ApplyResult.Rejected("EMPTY_SLOT", "该牌位为空")

                val (refillCard, remainingDeck) = drawFromDeck(state.decks[action.tier].orEmpty())
                tierSlots[action.slotIndex] = refillCard

                val newDecks = state.decks.toMutableMap().apply { put(action.tier, remainingDeck) }
                val newMarket = state.market.toMutableMap().apply { put(action.tier, tierSlots) }
                val goldAvailable = state.supply[TokenType.GOLD] ?: 0
                val gainedGold = if (goldAvailable > 0) 1 else 0
                val newSupply = state.supply.toMutableMap().apply {
                    if (gainedGold > 0) put(TokenType.GOLD, goldAvailable - 1)
                }
                val newTokens = player.tokens.toMutableMap().apply {
                    if (gainedGold > 0) put(TokenType.GOLD, (get(TokenType.GOLD) ?: 0) + 1)
                }
                val updatedPlayers = state.players.toMutableList().apply {
                    set(seat, player.copy(tokens = newTokens, reserved = player.reserved + card))
                }
                val summary = "【${player.name}】预留了「${card.title}」" + if (gainedGold > 0) "（+1蜜珀金）" else ""
                val next = state.copy(
                    supply = newSupply,
                    decks = newDecks,
                    market = newMarket,
                    players = updatedPlayers,
                    consecutivePasses = 0,
                    lastActionSummary = summary,
                    actionLog = appendLog(state, summary)
                )
                ApplyResult.Success(finishMainAction(next, seat))
            }

            is PlayerAction.ReserveDeckTop -> {
                if (player.reserved.size >= MAX_RESERVED) {
                    return ApplyResult.Rejected("RESERVE_LIMIT", "最多只能预留 $MAX_RESERVED 张牌")
                }
                if (action.tier !in 1..3) {
                    return ApplyResult.Rejected("INVALID_TIER", "无效等级")
                }
                val deck = state.decks[action.tier].orEmpty()
                val (card, remainingDeck) = drawFromDeck(deck)
                if (card == null) {
                    return ApplyResult.Rejected("DECK_EMPTY", "该等级牌堆已空")
                }
                val newDecks = state.decks.toMutableMap().apply { put(action.tier, remainingDeck) }
                val goldAvailable = state.supply[TokenType.GOLD] ?: 0
                val gainedGold = if (goldAvailable > 0) 1 else 0
                val newSupply = state.supply.toMutableMap().apply {
                    if (gainedGold > 0) put(TokenType.GOLD, goldAvailable - 1)
                }
                val newTokens = player.tokens.toMutableMap().apply {
                    if (gainedGold > 0) put(TokenType.GOLD, (get(TokenType.GOLD) ?: 0) + 1)
                }
                val updatedPlayers = state.players.toMutableList().apply {
                    set(seat, player.copy(tokens = newTokens, reserved = player.reserved + card))
                }
                val summary = "【${player.name}】盲留了 ${tierDisplayName(action.tier)} 牌顶" + if (gainedGold > 0) "（+1蜜珀金）" else ""
                val next = state.copy(
                    supply = newSupply,
                    decks = newDecks,
                    players = updatedPlayers,
                    consecutivePasses = 0,
                    lastActionSummary = summary,
                    actionLog = appendLog(state, summary)
                )
                ApplyResult.Success(finishMainAction(next, seat))
            }

            is PlayerAction.BuyPublic -> {
                if (action.tier !in 1..3 || action.slotIndex !in 0 until state.marketSlots) {
                    return ApplyResult.Rejected("INVALID_SLOT", "无效的牌位")
                }
                val tierSlots = state.market[action.tier]?.toMutableList()
                    ?: return ApplyResult.Rejected("INVALID_TIER", "无效等级")
                val card = tierSlots[action.slotIndex]
                    ?: return ApplyResult.Rejected("EMPTY_SLOT", "该牌位为空")
                val payment = calculatePayment(player, card)
                if (!payment.affordable) {
                    return ApplyResult.Rejected("INSUFFICIENT_FUNDS", "宝晶与蜜珀金不足以购买该牌")
                }

                val (refillCard, remainingDeck) = drawFromDeck(state.decks[action.tier].orEmpty())
                tierSlots[action.slotIndex] = refillCard
                val newDecks = state.decks.toMutableMap().apply { put(action.tier, remainingDeck) }
                val newMarket = state.market.toMutableMap().apply { put(action.tier, tierSlots) }

                val (newSupply, newPlayer) = applyPurchase(state.supply, player, card, payment)
                val updatedPlayers = state.players.toMutableList().apply { set(seat, newPlayer) }
                val summary = "【${player.name}】购买了「${card.title}」(+${card.points}分 ${card.bonus.shapeSymbol})"
                val next = state.copy(
                    supply = newSupply,
                    decks = newDecks,
                    market = newMarket,
                    players = updatedPlayers,
                    consecutivePasses = 0,
                    lastActionSummary = summary,
                    actionLog = appendLog(state, summary)
                )
                ApplyResult.Success(finishMainAction(next, seat))
            }

            is PlayerAction.BuyReserved -> {
                val cardIndex = player.reserved.indexOfFirst { it.id == action.cardId }
                if (cardIndex < 0) {
                    return ApplyResult.Rejected("RESERVED_NOT_FOUND", "你的预留区没有这张牌")
                }
                val card = player.reserved[cardIndex]
                val payment = calculatePayment(player, card)
                if (!payment.affordable) {
                    return ApplyResult.Rejected("INSUFFICIENT_FUNDS", "宝晶与蜜珀金不足以购买该预留牌")
                }

                val (newSupply, purchasedPlayer) = applyPurchase(state.supply, player, card, payment)
                val remainingReserved = player.reserved.toMutableList().apply { removeAt(cardIndex) }
                val newPlayer = purchasedPlayer.copy(reserved = remainingReserved)
                val updatedPlayers = state.players.toMutableList().apply { set(seat, newPlayer) }
                val summary = "【${player.name}】购入预留牌「${card.title}」(+${card.points}分 ${card.bonus.shapeSymbol})"
                val next = state.copy(
                    supply = newSupply,
                    players = updatedPlayers,
                    consecutivePasses = 0,
                    lastActionSummary = summary,
                    actionLog = appendLog(state, summary)
                )
                ApplyResult.Success(finishMainAction(next, seat))
            }

            is PlayerAction.PassTurn -> {
                if (hasAnyLegalMainAction(state, seat)) {
                    return ApplyResult.Rejected("PASS_NOT_ALLOWED", "仍有合法主动作可执行，不能跳过")
                }
                val newPasses = state.consecutivePasses + 1
                val summary = "【${player.name}】无合法动作，跳过回合"
                val next = state.copy(
                    consecutivePasses = newPasses,
                    lastActionSummary = summary,
                    actionLog = appendLog(state, summary)
                )
                if (newPasses >= state.playerCount) {
                    ApplyResult.Success(finalizeMatch(next.copy(revision = next.revision + 1), EndReason.STALEMATE_PASS))
                } else {
                    ApplyResult.Success(advanceTurnOrFinish(next))
                }
            }

            is PlayerAction.DiscardTokens, is PlayerAction.SelectPatron -> {
                ApplyResult.Rejected("WRONG_PHASE", "当前不在该待处理阶段")
            }
        }
    }

    private fun drawFromDeck(deck: List<Card>): Pair<Card?, List<Card>> {
        if (deck.isEmpty()) return null to emptyList()
        return deck.first() to deck.drop(1)
    }

    private fun applyPurchase(
        supply: Map<TokenType, Int>,
        player: PlayerState,
        card: Card,
        payment: PaymentBreakdown
    ): Pair<Map<TokenType, Int>, PlayerState> {
        val newSupply = supply.toMutableMap()
        val newTokens = player.tokens.toMutableMap()
        for ((color, amount) in payment.spentGems) {
            if (amount > 0) {
                val token = color.toTokenType()
                newTokens[token] = (newTokens[token] ?: 0) - amount
                newSupply[token] = (newSupply[token] ?: 0) + amount
            }
        }
        if (payment.spentGold > 0) {
            newTokens[TokenType.GOLD] = (newTokens[TokenType.GOLD] ?: 0) - payment.spentGold
            newSupply[TokenType.GOLD] = (newSupply[TokenType.GOLD] ?: 0) + payment.spentGold
        }
        val newDiscounts = player.discounts.toMutableMap().apply {
            put(card.bonus, (get(card.bonus) ?: 0) + 1)
        }
        val newPlayer = player.copy(
            tokens = newTokens,
            discounts = newDiscounts,
            purchasedCount = player.purchasedCount + 1,
            points = player.points + card.points
        )
        return newSupply to newPlayer
    }

    private fun finishMainAction(state: GameState, seat: Int): GameState {
        val player = state.players[seat]
        if (player.totalTokens() > MAX_TOKENS) {
            return state.copy(
                revision = state.revision + 1,
                pendingPhase = PendingPhase.DISCARD_TOKENS
            )
        }
        return resolvePatronsAndAdvance(state, seat)
    }

    private fun resolvePatronsAndAdvance(state: GameState, seat: Int): GameState {
        val player = state.players[seat]
        val eligible = state.patrons.filter { patron ->
            patron.requirement.all { (color, required) ->
                (player.discounts[color] ?: 0) >= required
            }
        }
        return when {
            eligible.isEmpty() -> advanceTurnOrFinish(state)
            eligible.size == 1 -> {
                val granted = grantPatron(state, seat, eligible.first(), standaloneLog = false)
                advanceTurnOrFinish(granted)
            }
            else -> state.copy(
                revision = state.revision + 1,
                pendingPhase = PendingPhase.SELECT_PATRON,
                eligiblePatronIds = eligible.map { it.id }
            )
        }
    }

    private fun grantPatron(state: GameState, seat: Int, patron: Patron, standaloneLog: Boolean): GameState {
        val player = state.players[seat]
        val updatedPlayer = player.copy(
            points = player.points + patron.points,
            patrons = player.patrons + patron
        )
        val updatedPlayers = state.players.toMutableList().apply { set(seat, updatedPlayer) }
        val remainingPatrons = state.patrons.filterNot { it.id == patron.id }
        val patronMsg = "【${player.name}】赢得宝熊贵宾「${patron.name}」青睐(+${patron.points}分)"
        val combinedSummary = if (standaloneLog) patronMsg else "${state.lastActionSummary ?: ""}；赢得贵宾「${patron.name}」(+${patron.points}分)".trimStart('；')
        return state.copy(
            patrons = remainingPatrons,
            players = updatedPlayers,
            pendingPhase = PendingPhase.NONE,
            eligiblePatronIds = emptyList(),
            lastActionSummary = combinedSummary,
            actionLog = appendLog(state, patronMsg)
        )
    }

    private fun advanceTurnOrFinish(state: GameState): GameState {
        val finalTriggered = state.finalRoundTriggered || state.players.any { it.points >= TARGET_POINTS }
        val nextSeat = (state.currentSeat + 1) % state.playerCount
        val finishingRound = nextSeat == state.startingSeat

        if (finalTriggered && finishingRound) {
            return finalizeMatch(
                state.copy(revision = state.revision + 1, finalRoundTriggered = true),
                EndReason.TARGET_SCORE_REACHED
            )
        }
        val nextRound = if (finishingRound) state.round + 1 else state.round
        return state.copy(
            revision = state.revision + 1,
            currentSeat = nextSeat,
            round = nextRound,
            finalRoundTriggered = finalTriggered,
            pendingPhase = PendingPhase.NONE,
            eligiblePatronIds = emptyList()
        )
    }

    private fun finalizeMatch(state: GameState, reason: EndReason): GameState {
        val maxPoints = state.players.maxOf { it.points }
        val topByPoints = state.players.filter { it.points == maxPoints }
        val minPurchased = topByPoints.minOf { it.purchasedCount }
        val winners = topByPoints.filter { it.purchasedCount == minPurchased }.map { it.seat }
        val singleWinner = if (winners.size == 1) winners.first() else null

        val summary = if (singleWinner != null) {
            "【${state.players[singleWinner].name}】获胜！（$maxPoints 分）"
        } else {
            val names = winners.joinToString("、") { "【${state.players[it].name}】" }
            "平局！$names 并列第一（$maxPoints 分）"
        }
        return state.copy(
            status = MatchStatus.FINISHED,
            pendingPhase = PendingPhase.NONE,
            eligiblePatronIds = emptyList(),
            winnerSeat = singleWinner,
            winnerSeats = winners,
            endReason = reason,
            lastActionSummary = summary,
            actionLog = appendLog(state, summary)
        )
    }
}

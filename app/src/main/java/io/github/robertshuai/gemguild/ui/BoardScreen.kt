package io.github.robertshuai.gemguild.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.DialogProperties
import io.github.robertshuai.gemguild.GemGuildUiState
import io.github.robertshuai.gemguild.core.AiDifficulty
import io.github.robertshuai.gemguild.core.Card
import io.github.robertshuai.gemguild.core.GemColor
import io.github.robertshuai.gemguild.core.MatchStatus
import io.github.robertshuai.gemguild.core.PendingPhase
import io.github.robertshuai.gemguild.core.PlayerAction
import io.github.robertshuai.gemguild.core.PlayerView
import io.github.robertshuai.gemguild.core.Rules
import io.github.robertshuai.gemguild.core.TokenType
import io.github.robertshuai.gemguild.core.tierDisplayName
import io.github.robertshuai.gemguild.lan.ConnectionState
import io.github.robertshuai.gemguild.lan.SeatStatus

private sealed interface CardTarget {
    data class Public(val tier: Int, val slotIndex: Int) : CardTarget
    data class Reserved(val cardId: String) : CardTarget
}

@Composable
fun BoardScreen(
    state: GemGuildUiState,
    onToggleGem: (GemColor) -> Unit,
    onClearGems: () -> Unit,
    onConfirmGems: () -> Unit,
    onAction: (PlayerAction) -> Unit,
    onVoteRematch: () -> Unit,
    onManualReconnect: () -> Unit,
    onLeave: () -> Unit
) {
    var showLeaveConfirmation by rememberSaveable(state.roomId) { mutableStateOf(false) }
    BackHandler { showLeaveConfirmation = true }

    if (showLeaveConfirmation) {
        AlertDialog(
            onDismissRequest = { showLeaveConfirmation = false },
            title = { Text("离开对局？") },
            text = { Text("确认后将退出当前房间。") },
            confirmButton = { Button(onClick = onLeave) { Text("确认离开") } },
            dismissButton = {
                OutlinedButton(onClick = { showLeaveConfirmation = false }) { Text("继续对局") }
            }
        )
    }

    val snap = state.snapshot ?: return
    var inspectedCard by remember { mutableStateOf<Pair<Card, CardTarget>?>(null) }

    val isMyTurn = snap.status == MatchStatus.IN_PROGRESS &&
        snap.currentSeat == snap.viewerSeat &&
        state.connectionState == ConnectionState.CONNECTED
    val disconnectedHuman = state.seats.firstOrNull { it.occupied && !it.isAi && !it.connected }
    val currentTurnName = state.seats.firstOrNull { it.seat == snap.currentSeat }?.playerName
        ?: "座位 ${snap.currentSeat + 1}"

    Column(modifier = Modifier.fillMaxSize().padding(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        // Top Turn Banner
        Surface(
            color = if (isMyTurn) Color(0xFF0C4A6E) else MaterialTheme.colorScheme.surface,
            shape = RoundedCornerShape(10.dp),
            border = BorderStroke(1.dp, if (isMyTurn) MaterialTheme.colorScheme.primary else Color(0xFF334155)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp).fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        BearCrownIcon(size = 16.dp)
                        Text(
                            text = when {
                                snap.status == MatchStatus.FINISHED -> "寻晶落幕 · 第 ${snap.round} 轮（${snap.playerCount}熊局）"
                                isMyTurn -> "轮到你行动啦！（第 ${snap.round} 轮 · ${snap.playerCount}熊局）"
                                else -> "当前行动：【$currentTurnName】（第 ${snap.round} 轮）"
                            },
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp,
                            color = if (isMyTurn) Color(0xFFE0F2FE) else MaterialTheme.colorScheme.onSurface
                        )
                    }
                    snap.lastActionSummary?.let {
                        Text(it, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, color = Color(0xFF94A3B8))
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (state.connectionState != ConnectionState.CONNECTED && !state.isLocalHost) {
                        OutlinedButton(
                            onClick = onManualReconnect,
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                        ) {
                            Text(if (state.isReconnecting) "重连中" else "重连", fontSize = 12.sp)
                        }
                    }
                    OutlinedButton(
                        onClick = { showLeaveConfirmation = true },
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                    ) {
                        Text("离开", fontSize = 12.sp)
                    }
                }
            }
        }

        if (disconnectedHuman != null) {
            Surface(
                color = Color(0xFF78350F),
                shape = RoundedCornerShape(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = "宝熊玩家 ${disconnectedHuman.playerName} 已断线，对局暂停并保留座位（最多 120 秒）",
                    color = Color(0xFFFEF3C7),
                    modifier = Modifier.padding(8.dp),
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }

        BoxWithConstraints(modifier = Modifier.weight(1f).fillMaxWidth()) {
            val isWide = maxWidth >= 700.dp
            val showCardTitles = maxWidth >= 520.dp
            if (isWide) {
                Column(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    OpponentsGridSection(snap = snap, seats = state.seats, columns = 3)
                    Row(modifier = Modifier.weight(1f).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Column(
                            modifier = Modifier.weight(2.1f).verticalScroll(rememberScrollState()),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            PatronsSection(snap)
                            MarketSection(
                                snap = snap,
                                isMyTurn = isMyTurn,
                                showCardTitles = true,
                                onCardClick = { c, t -> inspectedCard = c to t },
                                onReserveDeck = { tier -> onAction(PlayerAction.ReserveDeckTop(tier)) }
                            )
                        }
                        Column(
                            modifier = Modifier.weight(1f).verticalScroll(rememberScrollState()),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            SupplySection(snap, state.selectedGems, isMyTurn, onToggleGem, onClearGems, onConfirmGems, onPass = {
                                onAction(PlayerAction.PassTurn)
                            })
                            ActionLogSection(snap)
                        }
                    }
                    SelfFooterSection(snap, onReservedClick = { card ->
                        inspectedCard = card to CardTarget.Reserved(card.id)
                    })
                }
            } else {
                Column(
                    modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    OpponentsGridSection(snap = snap, seats = state.seats, columns = 2)
                    PatronsSection(snap)
                    MarketSection(
                        snap = snap,
                        isMyTurn = isMyTurn,
                        showCardTitles = showCardTitles,
                        onCardClick = { c, t -> inspectedCard = c to t },
                        onReserveDeck = { tier -> onAction(PlayerAction.ReserveDeckTop(tier)) }
                    )
                    SupplySection(snap, state.selectedGems, isMyTurn, onToggleGem, onClearGems, onConfirmGems, onPass = {
                        onAction(PlayerAction.PassTurn)
                    })
                    SelfFooterSection(snap, onReservedClick = { card ->
                        inspectedCard = card to CardTarget.Reserved(card.id)
                    })
                    ActionLogSection(snap)
                }
            }
        }
    }

    // Card detail & buy/reserve modal
    inspectedCard?.let { (card, target) ->
        val pay = Rules.calculatePayment(snap.self, card)
        val actionEnabled = isMyTurn && snap.pendingPhase == PendingPhase.NONE && disconnectedHuman == null
        AlertDialog(
            onDismissRequest = { inspectedCard = null },
            title = {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    TierBadgeIcon(tier = card.tier, size = 18.dp)
                    Text("${card.title}（${tierDisplayName(card.tier)} · ${card.points}分）", fontSize = 17.sp)
                }
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("产出折扣：")
                        TokenPill(card.bonus.toTokenType(), "${card.bonus.displayName} +1")
                    }
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("原始费用：")
                        card.cost.forEach { (c, n) ->
                            TokenPill(c.toTokenType(), "${c.shortLabel} $n")
                        }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("实付明细：")
                        if (pay.spentGems.isEmpty() && pay.spentGold == 0 && pay.affordable) {
                            Text("免费（产业折扣已全额抵扣）", color = Color(0xFF4ADE80), fontWeight = FontWeight.Bold)
                        } else {
                            pay.spentGems.forEach { (c, n) ->
                                TokenPill(c.toTokenType(), "$n")
                            }
                            if (pay.spentGold > 0) {
                                TokenPill(TokenType.GOLD, "${pay.spentGold}")
                            }
                        }
                    }
                    Text(
                        text = if (pay.affordable) "当前宝晶与蜜珀金可购买" else "当前资源不足（还差 ${pay.shortfall} 枚）",
                        color = if (pay.affordable) Color(0xFF4ADE80) else Color(0xFFF87171),
                        fontWeight = FontWeight.SemiBold
                    )
                }
            },
            confirmButton = {
                Button(
                    enabled = actionEnabled && pay.affordable,
                    onClick = {
                        inspectedCard = null
                        when (target) {
                            is CardTarget.Public -> onAction(PlayerAction.BuyPublic(target.tier, target.slotIndex))
                            is CardTarget.Reserved -> onAction(PlayerAction.BuyReserved(target.cardId))
                        }
                    }
                ) { Text("购买产业") }
            },
            dismissButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (target is CardTarget.Public) {
                        OutlinedButton(
                            enabled = actionEnabled && snap.self.reserved.size < Rules.MAX_RESERVED,
                            onClick = {
                                inspectedCard = null
                                onAction(PlayerAction.ReservePublic(target.tier, target.slotIndex))
                            }
                        ) { Text("预留") }
                    }
                    TextButton(onClick = { inspectedCard = null }) { Text("关闭") }
                }
            }
        )
    }

    // Pending Discard >10 tokens
    if (isMyTurn && snap.pendingPhase == PendingPhase.DISCARD_TOKENS) {
        val total = snap.self.totalTokens()
        val excess = total - Rules.MAX_TOKENS
        val draft = remember(snap.revision) {
            mutableStateMapOf<TokenType, Int>().apply {
                TokenType.entries.forEach { put(it, 0) }
            }
        }
        val picked = draft.values.sum()
        AlertDialog(
            onDismissRequest = {},
            title = { Text("宝晶储量超出熊袋上限（10枚）") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("当前共 $total 枚，请退还 $excess 枚（已选 $picked 枚）：")
                    TokenType.entries.filter { (snap.self.tokens[it] ?: 0) > 0 }.forEach { token ->
                        val owned = snap.self.tokens[token] ?: 0
                        val count = draft[token] ?: 0
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            TokenPill(token, "${token.displayName} 持有 $owned")
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                OutlinedButton(
                                    onClick = { if (count > 0) draft[token] = count - 1 },
                                    enabled = count > 0
                                ) { Text("-") }
                                Text(" $count ", fontWeight = FontWeight.Bold)
                                OutlinedButton(
                                    onClick = { if (count < owned) draft[token] = count + 1 },
                                    enabled = count < owned
                                ) { Text("+") }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    enabled = picked == excess,
                    onClick = { onAction(PlayerAction.DiscardTokens(draft.toMap())) }
                ) { Text("确认退还") }
            }
        )
    }

    // Pending Select Patron
    if (isMyTurn && snap.pendingPhase == PendingPhase.SELECT_PATRON) {
        AlertDialog(
            onDismissRequest = onLeave,
            properties = DialogProperties(dismissOnClickOutside = false),
            title = {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    BearPatronIcon(size = 22.dp)
                    Text("邀请一位宝熊贵宾")
                }
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("多位宝熊贵宾同时青睐你的产业，请选择本回合接待的一位：")
                    snap.eligiblePatrons.forEach { p ->
                        Button(
                            onClick = { onAction(PlayerAction.SelectPatron(p.id)) },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            BearPatronIcon(size = 16.dp)
                            Spacer(modifier = Modifier.width(6.dp))
                            val titleSuffix = if (p.title.isNotBlank()) " · ${p.title}" else ""
                            Text("${p.name}$titleSuffix（+${p.points}分）")
                        }
                    }
                }
            },
            confirmButton = {}
        )
    }

    // Game Over dialog (ranks 2~6 players)
    if (snap.status == MatchStatus.FINISHED && !showLeaveConfirmation) {
        val winners = snap.winnerSeats.ifEmpty { listOfNotNull(snap.winnerSeat) }
        val iWon = snap.viewerSeat in winners
        val title = when {
            winners.size > 1 && iWon -> "并列加冕璀璨熊王！"
            winners.size > 1 -> "平局加冕"
            iWon -> "恭喜加冕璀璨熊王！"
            else -> "宝熊对局结束"
        }
        data class Standing(val seat: Int, val name: String, val points: Int, val purchased: Int)
        val standings = (listOf(Standing(snap.self.seat, snap.self.name, snap.self.points, snap.self.purchasedCount)) +
            snap.opponents.map { Standing(it.seat, it.name, it.points, it.purchasedCount) })
            .sortedWith(compareByDescending<Standing> { it.points }.thenBy { it.purchased })

        val voted = snap.viewerSeat in state.rematchVotes
        AlertDialog(
            onDismissRequest = onLeave,
            properties = DialogProperties(dismissOnClickOutside = false),
            title = {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    BearCrownIcon(size = 24.dp)
                    Text(title)
                }
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    standings.forEachIndexed { index, st ->
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            if (st.seat in winners) {
                                BearCrownIcon(size = 16.dp)
                            }
                            Text(
                                text = "${index + 1}. ${st.name}：${st.points} 分（产业 ${st.purchased} 张）",
                                fontWeight = if (st.seat == snap.viewerSeat) FontWeight.Bold else FontWeight.Normal
                            )
                        }
                    }
                    snap.lastActionSummary?.let { Text(it, color = Color(0xFF94A3B8), fontSize = 12.sp) }
                    Text("再来一局就绪：${state.rematchVotes.size} / ${snap.playerCount}（AI 宝熊自动同意）", fontSize = 12.sp)
                }
            },
            confirmButton = {
                Button(enabled = !voted, onClick = onVoteRematch) {
                    Text(if (voted) "已投票，等待其他玩家" else "再来一局")
                }
            },
            dismissButton = {
                OutlinedButton(onClick = onLeave) { Text("离开房间") }
            }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun OpponentsGridSection(snap: PlayerView, seats: List<SeatStatus>, columns: Int) {
    if (snap.opponents.isEmpty()) return
    val rows = snap.opponents.chunked(columns.coerceAtLeast(1))
    Column(verticalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.fillMaxWidth()) {
        rows.forEach { rowOpps ->
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                rowOpps.forEach { opp ->
                    val seatMeta = seats.firstOrNull { it.seat == opp.seat }
                    val isTurn = snap.status == MatchStatus.IN_PROGRESS && snap.currentSeat == opp.seat
                    val isAi = seatMeta?.isAi == true
                    val isHard = seatMeta?.aiDifficulty == AiDifficulty.HARD
                    val aiTag = if (isAi) " [AI]" else ""
                    Surface(
                        color = if (isTurn) Color(0xFF0C4A6E) else MaterialTheme.colorScheme.surface,
                        shape = RoundedCornerShape(8.dp),
                        border = BorderStroke(if (isTurn) 2.dp else 1.dp, if (isTurn) MaterialTheme.colorScheme.primary else Color(0xFF334155)),
                        modifier = Modifier.weight(1f)
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                            verticalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    BearSeatAvatarIcon(isAi = isAi, isHardAi = isHard, size = 14.dp)
                                    Text(
                                        text = (if (isTurn) "▶ " else "") + opp.name + aiTag,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                                    BearCrownIcon(size = 11.dp)
                                    Text("${opp.points}分", fontSize = 11.sp, fontWeight = FontWeight.ExtraBold, color = MaterialTheme.colorScheme.primary)
                                }
                            }
                            Text(
                                "产业${opp.purchasedCount} · 留${opp.reservedCount} · 晶币${opp.totalTokens()}/10",
                                fontSize = 10.sp,
                                color = Color(0xFF94A3B8)
                            )
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(3.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                GemColor.entries.forEach { g ->
                                    val total = (opp.tokens[g.toTokenType()] ?: 0) + (opp.discounts[g] ?: 0)
                                    if (total > 0) CompactTokenPill(g.toTokenType(), "$total")
                                }
                                val gold = opp.tokens[TokenType.GOLD] ?: 0
                                if (gold > 0) CompactTokenPill(TokenType.GOLD, "$gold")
                            }
                        }
                    }
                }
                if (rowOpps.size < columns && snap.opponents.size > 1) {
                    repeat(columns - rowOpps.size) {
                        Spacer(modifier = Modifier.weight(1f))
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PatronsSection(snap: PlayerView) {
    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface), modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                BearPatronIcon(size = 15.dp)
                Text("宝熊贵宾（产业折扣达标自动/自选来访）", fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = Color(0xFF94A3B8))
            }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                if (snap.patrons.isEmpty()) {
                    Text("本局宝熊贵宾已全部造访", style = MaterialTheme.typography.bodySmall)
                } else {
                    snap.patrons.forEach { patron ->
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            shape = RoundedCornerShape(6.dp),
                            border = BorderStroke(1.dp, Color(0xFF475569))
                        ) {
                            Column(modifier = Modifier.padding(horizontal = 7.dp, vertical = 4.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                    BearPatronIcon(size = 13.dp)
                                    Text("${patron.name} · ${patron.points}分", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                }
                                if (patron.title.isNotBlank()) {
                                    Text(patron.title, fontSize = 9.sp, color = Color(0xFFFBBF24))
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                                    patron.requirement.forEach { (c, n) ->
                                        CompactTokenPill(c.toTokenType(), "$n")
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MarketSection(
    snap: PlayerView,
    isMyTurn: Boolean,
    showCardTitles: Boolean,
    onCardClick: (Card, CardTarget) -> Unit,
    onReserveDeck: (Int) -> Unit
) {
    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface), modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("宝熊产业市场（点牌查看详情/购买/预留）", fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = Color(0xFF94A3B8))
            for (tier in 3 downTo 1) {
                val deckCount = snap.deckCounts[tier] ?: 0
                val slots = snap.market[tier].orEmpty()
                val canBlindReserve = isMyTurn && snap.pendingPhase == PendingPhase.NONE && deckCount > 0 && snap.self.reserved.size < Rules.MAX_RESERVED

                Column(verticalArrangement = Arrangement.spacedBy(3.dp), modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            TierBadgeIcon(tier = tier, size = 14.dp)
                            Text(
                                text = "${tierDisplayName(tier)}（余 $deckCount 张）",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFFCBD5E1)
                            )
                        }
                        Surface(
                            color = if (canBlindReserve) Color(0xFF1E293B) else Color(0xFF0F172A),
                            shape = RoundedCornerShape(6.dp),
                            border = BorderStroke(1.dp, if (canBlindReserve) MaterialTheme.colorScheme.primary else Color(0xFF334155)),
                            modifier = Modifier.clickable(enabled = canBlindReserve) { onReserveDeck(tier) }
                        ) {
                            Text(
                                text = "盲留牌顶",
                                fontSize = 10.sp,
                                color = if (canBlindReserve) MaterialTheme.colorScheme.primary else Color(0xFF64748B),
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        slots.forEachIndexed { idx, card ->
                            if (card == null) {
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 76.dp)
                                        .border(1.dp, Color(0xFF334155), RoundedCornerShape(8.dp)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text("空", fontSize = 11.sp, color = Color(0xFF64748B))
                                }
                            } else {
                                val pay = Rules.calculatePayment(snap.self, card)
                                Surface(
                                    color = MaterialTheme.colorScheme.surfaceVariant,
                                    shape = RoundedCornerShape(8.dp),
                                    border = BorderStroke(1.5.dp, if (pay.affordable) Color(0xFF22C55E) else Color(0xFF475569)),
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 80.dp)
                                        .clickable { onCardClick(card, CardTarget.Public(tier, idx)) }
                                ) {
                                    Column(
                                        modifier = Modifier.padding(horizontal = 5.dp, vertical = 5.dp),
                                        verticalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                                                if (card.points > 0) BearCrownIcon(size = 11.dp)
                                                Text(
                                                    text = "${card.points}分",
                                                    fontWeight = FontWeight.ExtraBold,
                                                    fontSize = 12.sp,
                                                    color = if (card.points > 0) Color.White else Color(0xFF94A3B8)
                                                )
                                            }
                                            CompactTokenPill(card.bonus.toTokenType(), "")
                                        }

                                        if (showCardTitles) {
                                            Text(
                                                text = card.title,
                                                fontSize = 10.sp,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                color = Color(0xFFCBD5E1)
                                            )
                                        }

                                        Text(
                                            text = if (pay.affordable) "可买" else "差${pay.shortfall}",
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = if (pay.affordable) Color(0xFF4ADE80) else Color(0xFF94A3B8),
                                            modifier = Modifier.padding(vertical = 2.dp)
                                        )

                                        FlowRow(
                                            horizontalArrangement = Arrangement.spacedBy(2.dp),
                                            verticalArrangement = Arrangement.spacedBy(2.dp)
                                        ) {
                                            card.cost.forEach { (c, n) ->
                                                CompactTokenPill(c.toTokenType(), "$n")
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SupplySection(
    snap: PlayerView,
    selectedGems: List<GemColor>,
    isMyTurn: Boolean,
    onToggleGem: (GemColor) -> Unit,
    onClearGems: () -> Unit,
    onConfirmGems: () -> Unit,
    onPass: () -> Unit
) {
    val availableColorsCount = GemColor.entries.count { (snap.supply[it.toTokenType()] ?: 0) > 0 }
    val expectedDiff = minOf(3, availableColorsCount)
    val isValidSame = selectedGems.size == 2 && selectedGems[0] == selectedGems[1] && (snap.supply[selectedGems[0].toTokenType()] ?: 0) >= 4
    val isValidDiff = selectedGems.isNotEmpty() && selectedGems.toSet().size == selectedGems.size && selectedGems.size == expectedDiff
    val canConfirm = isMyTurn && snap.pendingPhase == PendingPhase.NONE && (isValidSame || isValidDiff)

    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface), modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("宝熊矿脉供应池（点击宝晶采集）", fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = Color(0xFF94A3B8))
            // 2 rows x 3 columns equal-width grid with custom jewel & bear-paw coin icons!
            TokenType.entries.chunked(3).forEach { rowTokens ->
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    rowTokens.forEach { token ->
                        val count = snap.supply[token] ?: 0
                        val gemColor = token.toGemColorOrNull()
                        val selCount = if (gemColor != null) selectedGems.count { it == gemColor } else 0
                        val enabled = gemColor != null && isMyTurn && snap.pendingPhase == PendingPhase.NONE && count > 0
                        Surface(
                            color = token.uiColor().copy(alpha = if (count > 0) 0.90f else 0.30f),
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(
                                width = if (selCount > 0) 2.5.dp else 1.dp,
                                color = if (selCount > 0) Color.White else Color.White.copy(alpha = 0.25f)
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .clickable(enabled = enabled) {
                                    if (gemColor != null) onToggleGem(gemColor)
                                }
                        ) {
                            Column(
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 5.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(1.dp)
                            ) {
                                Row(
                                    horizontalArrangement = Arrangement.Center,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    TokenVectorIcon(token = token, size = 17.dp)
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("$count", fontWeight = FontWeight.Bold, fontSize = 14.sp, color = Color.White)
                                    if (selCount > 0) {
                                        Spacer(modifier = Modifier.width(3.dp))
                                        Text("+$selCount", fontWeight = FontWeight.ExtraBold, fontSize = 11.sp, color = Color(0xFFFEF08A))
                                    }
                                }
                                Text(token.displayName, fontSize = 9.sp, color = Color.White.copy(alpha = 0.88f))
                            }
                        }
                    }
                }
            }
            if (selectedGems.isEmpty()) {
                Text(
                    text = "点选采集：拿3种不同宝晶，或同色2枚（库存≥4）",
                    fontSize = 11.sp,
                    color = Color(0xFF94A3B8)
                )
            } else {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("已选：", fontSize = 11.sp, color = Color(0xFF94A3B8))
                    selectedGems.forEach { g ->
                        TokenPill(g.toTokenType(), g.shortLabel)
                    }
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                Button(enabled = canConfirm, onClick = onConfirmGems, modifier = Modifier.weight(1f)) {
                    Text("确认采集")
                }
                OutlinedButton(enabled = selectedGems.isNotEmpty(), onClick = onClearGems) {
                    Text("清空")
                }
                OutlinedButton(enabled = isMyTurn && snap.pendingPhase == PendingPhase.NONE, onClick = onPass) {
                    Text("跳过")
                }
            }
        }
    }
}

@Composable
private fun ActionLogSection(snap: PlayerView) {
    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface), modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text("宝熊王国动态", fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = Color(0xFF94A3B8))
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 110.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                if (snap.actionLog.isEmpty()) {
                    Text("暂无记录", fontSize = 11.sp, color = Color(0xFF64748B))
                } else {
                    snap.actionLog.asReversed().forEach { line ->
                        Text(line, fontSize = 11.sp, color = Color(0xFFCBD5E1))
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SelfFooterSection(snap: PlayerView, onReservedClick: (Card) -> Unit) {
    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface), modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(8.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                BearSeatAvatarIcon(isAi = false, size = 16.dp)
                Text(
                    "我的宝熊匣 · ${snap.self.name} · ${snap.self.points}分 · 产业${snap.self.purchasedCount}张 · 晶币${snap.self.totalTokens()}/10",
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.sp
                )
            }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(5.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("总计:", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = Color(0xFF38BDF8))
                GemColor.entries.forEach { g ->
                    val tok = snap.self.tokens[g.toTokenType()] ?: 0
                    val disc = snap.self.discounts[g] ?: 0
                    val total = tok + disc
                    TokenPill(g.toTokenType(), "$total(${tok}+${disc})")
                }
                TokenPill(TokenType.GOLD, "${snap.self.tokens[TokenType.GOLD] ?: 0}")
            }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("晶币:", fontSize = 11.sp, color = Color(0xFF94A3B8))
                TokenType.entries.forEach { t ->
                    CompactTokenPill(t, "${snap.self.tokens[t] ?: 0}")
                }
                Spacer(modifier = Modifier.width(4.dp))
                Text("折扣:", fontSize = 11.sp, color = Color(0xFF94A3B8))
                GemColor.entries.forEach { g ->
                    CompactTokenPill(g.toTokenType(), "+${snap.self.discounts[g] ?: 0}")
                }
            }
            if (snap.self.reserved.isNotEmpty()) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    snap.self.reserved.forEach { card ->
                        val pay = Rules.calculatePayment(snap.self, card)
                        val tag = if (pay.affordable) "可买" else "差${pay.shortfall}"
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            shape = RoundedCornerShape(6.dp),
                            border = BorderStroke(1.dp, if (pay.affordable) Color(0xFF22C55E) else Color(0xFFF59E0B)),
                            modifier = Modifier.clickable { onReservedClick(card) }
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                CompactTokenPill(card.bonus.toTokenType(), "")
                                Text(
                                    text = "${card.title} · ${card.points}分 · $tag",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TokenPill(token: TokenType, label: String) {
    Row(
        modifier = Modifier
            .background(token.uiColor(), RoundedCornerShape(999.dp))
            .padding(horizontal = 6.dp, vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        TokenVectorIcon(token = token, size = 12.dp)
        if (label.isNotEmpty()) {
            Text(label, color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun CompactTokenPill(token: TokenType, label: String) {
    Row(
        modifier = Modifier
            .background(token.uiColor(), RoundedCornerShape(999.dp))
            .padding(horizontal = 4.dp, vertical = 1.5.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        TokenVectorIcon(token = token, size = 10.dp)
        if (label.isNotEmpty()) {
            Text(label, color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.Bold)
        }
    }
}

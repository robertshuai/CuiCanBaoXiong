package io.github.robertshuai.gemguild.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import io.github.robertshuai.gemguild.GemGuildUiState
import io.github.robertshuai.gemguild.QrUtils
import io.github.robertshuai.gemguild.core.AiDifficulty

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun LobbyScreen(
    state: GemGuildUiState,
    onSelectHostIp: (String) -> Unit,
    onRefreshHostIps: () -> Unit,
    onUpdateRoomConfig: (maxPlayers: Int, isPublic: Boolean) -> Unit,
    onAddAi: (AiDifficulty) -> Unit,
    onRemoveSeat: (Int) -> Unit,
    onStartGame: () -> Unit,
    onLeave: () -> Unit
) {
    val context = LocalContext.current
    val roomId = state.roomId.orEmpty()
    val joinCode = state.joinCode.orEmpty()
    val isHost = state.seat == 0
    val occupiedCount = state.seats.count { it.occupied }
    val showQr = state.isLocalHost && state.selectedHostIp.isNotBlank() && state.hostPort > 0 && joinCode.isNotBlank()
    val qrUri = remember(state.selectedHostIp, state.hostPort, roomId, joinCode) {
        if (showQr) QrUtils.buildJoinUri(state.selectedHostIp, state.hostPort, roomId, joinCode) else ""
    }
    val qrBitmap = remember(qrUri) {
        if (qrUri.isNotBlank()) QrUtils.generateQrBitmap(qrUri, 480) else null
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            BearCrownIcon(size = 20.dp)
            Text(
                text = "宝熊集结厅 · 房间 $roomId（${if (state.roomIsPublic) "公开窝" else "私密窝"} · 上限${state.roomMaxPlayers}人）",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )
        }

        if (showQr) {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp).fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (qrBitmap != null) {
                        Image(
                            bitmap = qrBitmap,
                            contentDescription = "加入房间二维码",
                            modifier = Modifier
                                .size(190.dp)
                                .background(Color.White)
                                .padding(8.dp)
                        )
                    }
                    val addrText = "${state.selectedHostIp}:${state.hostPort}"
                    Text("地址：$addrText", fontWeight = FontWeight.Bold)
                    Text("房间号：$roomId  ｜  加入码：$joinCode", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)

                    if (state.hostIpCandidates.size > 1) {
                        Text("检测到多个网卡地址，可切换：", style = MaterialTheme.typography.bodySmall)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            state.hostIpCandidates.forEach { cand ->
                                FilterChip(
                                    selected = cand.address == state.selectedHostIp,
                                    onClick = { onSelectHostIp(cand.address) },
                                    label = { Text("${cand.interfaceName}: ${cand.address}") }
                                )
                            }
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = {
                            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                            cm.setPrimaryClip(ClipData.newPlainText("璀璨宝熊", "$addrText 房间:$roomId 加入码:$joinCode"))
                            Toast.makeText(context, "已复制房间连接信息", Toast.LENGTH_SHORT).show()
                        }) {
                            Text("复制地址与加入码")
                        }
                        OutlinedButton(onClick = onRefreshHostIps) {
                            Text("刷新 IP")
                        }
                    }
                }
            }
        } else if (joinCode.isNotBlank()) {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("房间号：$roomId  ｜  加入码：$joinCode", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                    Text(
                        text = if (state.roomIsPublic) "公开窝：其他玩家可在房间列表免码一键加入，也可输码加入。"
                        else "私密窝：其他玩家需输入上述房间号与加入码加入。",
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
        }

        if (isHost) {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("房间设置与 AI 宝熊陪玩", fontWeight = FontWeight.Bold)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        (2..6).forEach { count ->
                            FilterChip(
                                selected = state.roomMaxPlayers == count,
                                onClick = { onUpdateRoomConfig(count, state.roomIsPublic) },
                                label = { Text("${count}人") }
                            )
                        }
                        FilterChip(
                            selected = state.roomIsPublic,
                            onClick = { onUpdateRoomConfig(state.roomMaxPlayers, !state.roomIsPublic) },
                            label = { Text(if (state.roomIsPublic) "公开窝" else "私密窝") }
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        OutlinedButton(
                            onClick = { onAddAi(AiDifficulty.NORMAL) },
                            enabled = occupiedCount < state.roomMaxPlayers,
                            modifier = Modifier.weight(1f)
                        ) {
                            BearSeatAvatarIcon(isAi = true, isHardAi = false, size = 16.dp)
                            Spacer(modifier = Modifier.width(5.dp))
                            Text("+ 见习熊 AI")
                        }
                        OutlinedButton(
                            onClick = { onAddAi(AiDifficulty.HARD) },
                            enabled = occupiedCount < state.roomMaxPlayers,
                            modifier = Modifier.weight(1f)
                        ) {
                            BearSeatAvatarIcon(isAi = true, isHardAi = true, size = 16.dp)
                            Spacer(modifier = Modifier.width(5.dp))
                            Text("+ 熊大师 AI")
                        }
                    }
                }
            }
        }

        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("宝熊席位（我的席位：${(state.seat ?: 0) + 1} · 当前 $occupiedCount/${state.roomMaxPlayers}）", fontWeight = FontWeight.Bold)
                state.seats.forEach { s ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            if (s.occupied) {
                                BearSeatAvatarIcon(
                                    isAi = s.isAi,
                                    isHardAi = s.aiDifficulty == AiDifficulty.HARD,
                                    size = 18.dp
                                )
                            }
                            val aiLabel = if (s.isAi) " [AI·${s.aiDifficulty?.displayName ?: "见习熊"}]" else ""
                            Text("座位 ${s.seat + 1}：${if (s.occupied) s.playerName + aiLabel else "空位"}")
                        }
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                text = when {
                                    !s.occupied -> "等待入座"
                                    s.isAi -> "宝熊就绪"
                                    s.connected -> "已连接"
                                    else -> "已断线"
                                },
                                color = if (s.connected || s.isAi) Color(0xFF4ADE80) else MaterialTheme.colorScheme.secondary
                            )
                            if (isHost && s.occupied && s.seat != 0) {
                                TextButton(onClick = { onRemoveSeat(s.seat) }) {
                                    Text("移除", color = MaterialTheme.colorScheme.error)
                                }
                            }
                        }
                    }
                }
            }
        }

        if (!state.isLocalHost || isHost) {
            Button(
                onClick = onStartGame,
                enabled = state.canStart,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(if (state.canStart) "开启宝熊寻晶之旅（当前 $occupiedCount 位）" else "至少需要 2 位玩家或 AI 宝熊...")
            }
        } else {
            Text("等待房主熊开启对局...", style = MaterialTheme.typography.bodyMedium)
        }

        OutlinedButton(onClick = onLeave, modifier = Modifier.fillMaxWidth()) {
            Text("离开房间")
        }
    }
}

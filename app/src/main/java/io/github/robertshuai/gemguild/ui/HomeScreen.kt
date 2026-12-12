package io.github.robertshuai.gemguild.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import io.github.robertshuai.gemguild.GemGuildUiState
import io.github.robertshuai.gemguild.R
import io.github.robertshuai.gemguild.core.TokenType

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun HomeScreen(
    state: GemGuildUiState,
    onPlayerNameChange: (String) -> Unit,
    onRoomPresetChange: (maxPlayers: Int?, isPublic: Boolean?) -> Unit,
    onCreateLocalRoom: () -> Unit,
    onOpenJoin: () -> Unit,
    onOpenRules: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Image(
            painter = painterResource(id = R.drawable.img_gem_bear_hero),
            contentDescription = "璀璨宝熊图标",
            modifier = Modifier
                .size(116.dp)
                .clip(RoundedCornerShape(26.dp))
        )
        Spacer(modifier = Modifier.height(12.dp))
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            BearCrownIcon(size = 24.dp)
            Text(
                text = "璀璨宝熊",
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary
            )
            TokenVectorIcon(token = TokenType.GOLD, size = 22.dp)
        }
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = "2~6 人宝熊王国经营桌游 · 萌熊 AI 陪玩 & 跨端联机",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.78f)
        )
        Spacer(modifier = Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            TokenType.entries.forEach { token ->
                TokenVectorIcon(token = token, size = 18.dp)
            }
        }
        Spacer(modifier = Modifier.height(20.dp))

        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = state.playerNameInput,
                    onValueChange = onPlayerNameChange,
                    label = { Text("你的宝熊昵称") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    (2..6).forEach { count ->
                        FilterChip(
                            selected = state.maxPlayersInput == count,
                            onClick = { onRoomPresetChange(count, null) },
                            label = { Text("${count}熊局") }
                        )
                    }
                    FilterChip(
                        selected = state.isPublicInput,
                        onClick = { onRoomPresetChange(null, !state.isPublicInput) },
                        label = { Text(if (state.isPublicInput) "公开窝(免码)" else "私密窝(需码)") }
                    )
                }

                Button(
                    onClick = onCreateLocalRoom,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    BearPatronIcon(size = 18.dp)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("创建宝熊房间（联机或单人打 AI 宝熊）")
                }

                OutlinedButton(
                    onClick = onOpenJoin,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("加入房间 / 连接 Ubuntu 宝熊大厅")
                }

                OutlinedButton(
                    onClick = onOpenRules,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("宝熊王国图鉴与 2~6 人规则说明")
                }
            }
        }
    }
}

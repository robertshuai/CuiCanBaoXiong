package io.github.robertshuai.gemguild.ui

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import io.github.robertshuai.gemguild.GemGuildUiState

@Composable
fun JoinScreen(
    state: GemGuildUiState,
    onUpdateInputs: (serverAddress: String?, roomId: String?, joinCode: String?, playerName: String?) -> Unit,
    onQrScanned: (String) -> Unit,
    onJoinRoom: () -> Unit,
    onQuickJoinRoom: (String) -> Unit,
    onCreateRemoteRoom: () -> Unit,
    onRefreshRemoteRooms: () -> Unit,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    var showScanner by remember { mutableStateOf(false) }
    var permissionDeniedNote by remember { mutableStateOf<String?>(null) }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            permissionDeniedNote = null
            showScanner = true
        } else {
            permissionDeniedNote = "未授予相机权限，请直接在下方手动输入房主 IP:端口、房间号与加入码"
        }
    }

    if (showScanner) {
        QrScannerDialog(
            onScanned = { raw ->
                showScanner = false
                onQrScanned(raw)
            },
            onDismiss = { showScanner = false }
        )
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text("加入房间 / 连接服务端", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)

        Button(
            onClick = {
                val granted = ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.CAMERA
                ) == PackageManager.PERMISSION_GRANTED
                if (granted) {
                    showScanner = true
                } else {
                    cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
                }
            },
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("扫码加入（扫描房主屏幕二维码）")
        }

        permissionDeniedNote?.let { note ->
            Text(note, color = MaterialTheme.colorScheme.secondary, style = MaterialTheme.typography.bodySmall)
        }

        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = state.playerNameInput,
                    onValueChange = { onUpdateInputs(null, null, null, it) },
                    label = { Text("你的昵称") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = state.serverAddressInput,
                    onValueChange = { onUpdateInputs(it, null, null, null) },
                    label = { Text("房主或 Ubuntu 服务端地址（如 192.168.1.10:8080）") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedTextField(
                        value = state.roomIdInput,
                        onValueChange = { onUpdateInputs(null, it.uppercase(), null, null) },
                        label = { Text("房间号") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = state.joinCodeInput,
                        onValueChange = { onUpdateInputs(null, null, it.uppercase(), null) },
                        label = { Text("加入码(公开房可空)") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }

                Button(onClick = onJoinRoom, modifier = Modifier.fillMaxWidth()) {
                    Text("加入房间")
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedButton(onClick = onCreateRemoteRoom, modifier = Modifier.weight(1f)) {
                        Text("在服务端创建房间")
                    }
                    OutlinedButton(onClick = onRefreshRemoteRooms, modifier = Modifier.weight(1f)) {
                        Text("查询房间列表")
                    }
                }
            }
        }

        if (state.availableRooms.isNotEmpty()) {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("服务端房间列表", fontWeight = FontWeight.Bold)
                    state.availableRooms.forEach { room ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            val vis = if (room.isPublic) "公开" else "私密"
                            Text(
                                text = "${room.roomId} · ${room.playerCount}/${room.maxPlayers}人($vis) · ${room.status}",
                                modifier = Modifier.weight(1f)
                            )
                            if (room.isPublic && room.status == "等待加入") {
                                Button(onClick = { onQuickJoinRoom(room.roomId) }) {
                                    Text("一键加入")
                                }
                            } else {
                                OutlinedButton(onClick = { onUpdateInputs(null, room.roomId, null, null) }) {
                                    Text("填入")
                                }
                            }
                        }
                    }
                }
            }
        }

        OutlinedButton(onClick = onBack, modifier = Modifier.fillMaxWidth()) {
            Text("返回首页")
        }
    }
}

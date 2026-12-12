package io.github.robertshuai.gemguild

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.lifecycle.viewmodel.compose.viewModel
import io.github.robertshuai.gemguild.ui.BoardScreen
import io.github.robertshuai.gemguild.ui.GemGuildTheme
import io.github.robertshuai.gemguild.ui.HomeScreen
import io.github.robertshuai.gemguild.ui.JoinScreen
import io.github.robertshuai.gemguild.ui.LobbyScreen
import io.github.robertshuai.gemguild.ui.RulesScreen

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            GemGuildTheme {
                val vm: GemGuildViewModel = viewModel()
                val state by vm.uiState.collectAsState()
                val snackbarHostState = remember { SnackbarHostState() }

                when (state.screen) {
                    AppScreen.JOIN, AppScreen.RULES -> BackHandler(onBack = vm::backToHome)
                    AppScreen.LOBBY -> BackHandler(onBack = vm::leaveRoom)
                    AppScreen.HOME, AppScreen.BOARD -> Unit
                }

                LaunchedEffect(state.errorMessage, state.statusMessage) {
                    val msg = state.errorMessage ?: state.statusMessage
                    if (msg != null) {
                        snackbarHostState.showSnackbar(msg)
                        vm.clearError()
                    }
                }

                Scaffold(
                    snackbarHost = { SnackbarHost(snackbarHostState) }
                ) { padding ->
                    Box(modifier = Modifier.fillMaxSize().padding(padding)) {
                        when (state.screen) {
                            AppScreen.HOME -> HomeScreen(
                                state = state,
                                onPlayerNameChange = { vm.updateInputs(playerName = it) },
                                onRoomPresetChange = { maxP, isPub ->
                                    vm.updateInputs(maxPlayers = maxP, isPublic = isPub)
                                },
                                onCreateLocalRoom = vm::startLocalHostRoom,
                                onOpenJoin = vm::openJoinScreen,
                                onOpenRules = vm::openRulesScreen
                            )
                            AppScreen.JOIN -> JoinScreen(
                                state = state,
                                onUpdateInputs = { addr, rId, code, name ->
                                    vm.updateInputs(serverAddress = addr, roomId = rId, joinCode = code, playerName = name)
                                },
                                onQrScanned = vm::applyQrPayload,
                                onJoinRoom = vm::joinRoom,
                                onQuickJoinRoom = vm::quickJoinPublicRoom,
                                onCreateRemoteRoom = vm::createRemoteRoom,
                                onRefreshRemoteRooms = vm::listRemoteRooms,
                                onBack = vm::backToHome
                            )
                            AppScreen.LOBBY -> LobbyScreen(
                                state = state,
                                onSelectHostIp = vm::selectHostIp,
                                onRefreshHostIps = vm::refreshHostIps,
                                onUpdateRoomConfig = vm::updateRoomConfig,
                                onAddAi = vm::addAi,
                                onRemoveSeat = vm::removeSeat,
                                onStartGame = vm::startGame,
                                onLeave = vm::leaveRoom
                            )
                            AppScreen.BOARD -> BoardScreen(
                                state = state,
                                onToggleGem = vm::toggleGemSelection,
                                onClearGems = vm::clearGemSelection,
                                onConfirmGems = vm::confirmGemSelection,
                                onAction = vm::submitAction,
                                onVoteRematch = vm::voteRematch,
                                onManualReconnect = vm::manualReconnect,
                                onLeave = vm::leaveRoom
                            )
                            AppScreen.RULES -> RulesScreen(onBack = vm::backToHome)
                        }
                    }
                }
            }
        }
    }
}

package com.jiom3u.app

import android.Manifest
import android.app.PictureInPictureParams
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.os.Build
import android.os.Bundle
import android.util.Rational
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.PlaylistPlay
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.LiveTv
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.core.content.ContextCompat
import com.jiom3u.app.model.Channel
import com.jiom3u.app.ui.MainViewModel
import com.jiom3u.app.ui.components.ChannelEditDialog
import com.jiom3u.app.ui.components.EnterChannelPinDialog
import com.jiom3u.app.ui.components.JioOtpLoginDialog
import com.jiom3u.app.ui.components.SetPinDialog
import com.jiom3u.app.ui.player.PlayerScreen
import com.jiom3u.app.ui.screens.EpgScreen
import com.jiom3u.app.ui.screens.HomeScreen
import com.jiom3u.app.ui.screens.PinLockScreen
import com.jiom3u.app.ui.screens.PlaylistsScreen
import com.jiom3u.app.ui.screens.SettingsScreen
import com.jiom3u.app.ui.theme.AccentCyan
import com.jiom3u.app.ui.theme.BgDeep
import com.jiom3u.app.ui.theme.BgSurface
import com.jiom3u.app.ui.theme.JioM3UTheme
import com.jiom3u.app.ui.theme.TextMuted

class MainActivity : ComponentActivity() {
    private val viewModel: MainViewModel by viewModels()
    private var isInPipModeState = mutableStateOf(false)

    private val notifPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS)
                != PackageManager.PERMISSION_GRANTED
            ) {
                notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }

        setContent {
            JioM3UTheme {
                val settings by viewModel.settings.collectAsState()
                val serverStatus by viewModel.serverStatus.collectAsState()
                val playlists by viewModel.playlists.collectAsState()
                val filteredChannels by viewModel.filteredChannels.collectAsState()
                val visibleChannels by viewModel.visibleChannels.collectAsState()
                val recentChannels by viewModel.recentChannels.collectAsState()
                val hiddenChannels by viewModel.hiddenChannels.collectAsState()
                val categories by viewModel.availableCategories.collectAsState()
                val selectedCategory by viewModel.selectedCategory.collectAsState()
                val languages by viewModel.availableLanguages.collectAsState()
                val selectedLanguage by viewModel.selectedLanguage.collectAsState()
                val searchQuery by viewModel.searchQuery.collectAsState()
                val nowPlaying by viewModel.nowPlaying.collectAsState()
                val nextPlaying by viewModel.nextPlaying.collectAsState()
                val activePlayback by viewModel.activePlayback.collectAsState()
                val previousChannel by viewModel.previousChannel.collectAsState()
                val protectionUnlocked by viewModel.protectionUnlocked.collectAsState()
                val isLocked by viewModel.isLocked.collectAsState()
                val inPip by isInPipModeState

                val snackbarHostState = remember { SnackbarHostState() }
                var selectedTab by remember { mutableIntStateOf(0) }
                var showJioLogin by remember { mutableStateOf(false) }
                var editingChannel by remember { mutableStateOf<Channel?>(null) }
                var pendingProtectedChannel by remember { mutableStateOf<Channel?>(null) }
                var showSetPinDialog by remember { mutableStateOf(false) }

                fun openChannelWithGuard(ch: Channel) {
                    val needsPin = ch.isProtected && settings.pinHash.isNotBlank() && !protectionUnlocked
                    if (needsPin) {
                        pendingProtectedChannel = ch
                    } else {
                        viewModel.playChannel(ch)
                    }
                }

                LaunchedEffect(Unit) {
                    viewModel.messages.collect { msg ->
                        snackbarHostState.showSnackbar(msg)
                    }
                }

                when {
                    isLocked -> PinLockScreen(onVerify = { pin -> viewModel.unlockWithPin(pin) })

                    activePlayback != null -> {
                        val pb = activePlayback!!
                        val currentProg = remember(pb.channel.id, nowPlaying) {
                            viewModel.repository.getCurrentProgramFor(pb.channel, nowPlaying)
                        }
                        val nextProg = remember(pb.channel.id, nextPlaying) {
                            viewModel.repository.getNextProgramFor(pb.channel, nextPlaying)
                        }
                        PlayerScreen(
                            playback = pb,
                            channels = filteredChannels.ifEmpty { visibleChannels },
                            drawerChannels = visibleChannels,
                            previousChannel = previousChannel,
                            selectedLanguage = selectedLanguage,
                            onSelectLanguage = { viewModel.selectLanguage(it) },
                            currentProgram = currentProg,
                            nextProgram = nextProg,
                            nowPlayingLookup = { ch -> viewModel.repository.getCurrentProgramFor(ch, nowPlaying) },
                            nextPlayingLookup = { ch -> viewModel.repository.getNextProgramFor(ch, nextPlaying) },
                            onPrefetchEpg = { ch -> viewModel.prefetchEpgFor(ch) },
                            onLoadSchedule = { ch, offset -> viewModel.loadScheduleFor(ch, offset) },
                            onPlayCatchup = { ch, prog -> viewModel.playCatchup(ch, prog) },
                            onEditChannel = { editingChannel = it },
                            defaultAspectRatio = settings.defaultAspectRatio,
                            autoReconnect = settings.autoReconnect,
                            customUserAgent = settings.customUserAgent,
                            isInPipMode = inPip,
                            onBack = { viewModel.closePlayer() },
                            onSelectChannel = { openChannelWithGuard(it) },
                            onRecallLastChannel = { viewModel.recallLastChannel() },
                            onSwipeChannel = { delta -> viewModel.playAdjacentChannel(delta) },
                            onSwitchQuality = { viewModel.switchQuality(it) },
                            onToggleFavorite = { viewModel.toggleFavorite(it) },
                            onEnterPip = { enterPlayerPip() }
                        )
                    }

                    else -> Scaffold(
                        containerColor = BgDeep,
                        snackbarHost = { SnackbarHost(snackbarHostState) },
                        bottomBar = {
                            NavigationBar(containerColor = BgSurface) {
                                val navColors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = AccentCyan,
                                    selectedTextColor = AccentCyan,
                                    unselectedIconColor = TextMuted,
                                    unselectedTextColor = TextMuted,
                                    indicatorColor = AccentCyan.copy(alpha = 0.14f)
                                )
                                NavigationBarItem(
                                    selected = selectedTab == 0,
                                    onClick = { selectedTab = 0 },
                                    icon = { Icon(Icons.Default.LiveTv, contentDescription = null) },
                                    label = { Text("Live TV") },
                                    colors = navColors
                                )
                                NavigationBarItem(
                                    selected = selectedTab == 1,
                                    onClick = { selectedTab = 1 },
                                    icon = { Icon(Icons.Default.CalendarMonth, contentDescription = null) },
                                    label = { Text("Guide") },
                                    colors = navColors
                                )
                                NavigationBarItem(
                                    selected = selectedTab == 2,
                                    onClick = { selectedTab = 2 },
                                    icon = { Icon(Icons.AutoMirrored.Filled.PlaylistPlay, contentDescription = null) },
                                    label = { Text("Sources") },
                                    colors = navColors
                                )
                                NavigationBarItem(
                                    selected = selectedTab == 3,
                                    onClick = { selectedTab = 3 },
                                    icon = { Icon(Icons.Default.Settings, contentDescription = null) },
                                    label = { Text("Settings") },
                                    colors = navColors
                                )
                            }
                        }
                    ) { innerPadding ->
                        Box(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
                            when (selectedTab) {
                                0 -> HomeScreen(
                                    channels = filteredChannels,
                                    recentChannels = recentChannels,
                                    playlists = playlists,
                                    selectedPlaylistId = settings.selectedPlaylistFilter,
                                    categories = categories,
                                    selectedCategory = selectedCategory,
                                    languages = languages,
                                    selectedLanguage = selectedLanguage,
                                    searchQuery = searchQuery,
                                    preferGridView = settings.preferGridView,
                                    serverStatus = serverStatus,
                                    nowPlayingLookup = { ch -> viewModel.repository.getCurrentProgramFor(ch, nowPlaying) },
                                    nextPlayingLookup = { ch -> viewModel.repository.getNextProgramFor(ch, nextPlaying) },
                                    onPrefetchEpg = { ch -> viewModel.prefetchEpgFor(ch) },
                                    onSearchChange = { viewModel.setSearchQuery(it) },
                                    onSelectPlaylist = { viewModel.selectPlaylistFilter(it) },
                                    onSelectCategory = { viewModel.selectCategory(it) },
                                    onSelectLanguage = { viewModel.selectLanguage(it) },
                                    onToggleGridView = { viewModel.toggleGridView() },
                                    onPlayChannel = { openChannelWithGuard(it) },
                                    onToggleFavorite = { viewModel.toggleFavorite(it) },
                                    onEditChannel = { editingChannel = it },
                                    onOpenJioLogin = { showJioLogin = true },
                                    onOpenPlaylists = { selectedTab = 2 }
                                )

                                1 -> EpgScreen(
                                    channels = filteredChannels,
                                    nowPlayingLookup = { ch -> viewModel.repository.getCurrentProgramFor(ch, nowPlaying) },
                                    onSyncJioEpg = { viewModel.syncJioEpg() },
                                    onLoadSchedule = { ch, offset -> viewModel.loadScheduleFor(ch, offset) },
                                    onPlayLive = { openChannelWithGuard(it) },
                                    onPlayCatchup = { ch, prog -> viewModel.playCatchup(ch, prog) }
                                )

                                2 -> PlaylistsScreen(
                                    playlists = playlists,
                                    serverStatus = serverStatus,
                                    onStartServer = { viewModel.startServer() },
                                    onStopServer = { viewModel.stopServer() },
                                    onRestartServer = { viewModel.restartServer() },
                                    onOpenJioLogin = { showJioLogin = true },
                                    onLogoutJio = { viewModel.logoutJio() },
                                    onSyncJioChannels = { viewModel.syncJioChannels() },
                                    onAddM3uUrl = { n, u, e -> viewModel.addM3uUrl(n, u, e) },
                                    onImportM3uFile = { n, uri -> viewModel.importM3uFile(n, uri) },
                                    onAddXtream = { n, h, u, p -> viewModel.addXtream(n, h, u, p) },
                                    onRefreshPlaylist = { viewModel.refreshPlaylist(it) },
                                    onTogglePlaylistEnabled = { pl, en -> viewModel.togglePlaylistEnabled(pl, en) },
                                    onDeletePlaylist = { viewModel.deletePlaylist(it) },
                                    onNotify = { viewModel.emitMessage(it) }
                                )

                                3 -> SettingsScreen(
                                    settings = settings,
                                    hiddenChannels = hiddenChannels,
                                    onUpdateSettings = { viewModel.updateSettings(it) },
                                    onApplyServerChanges = { viewModel.restartServer() },
                                    onSetPin = { viewModel.setPin(it) },
                                    onClearPin = { viewModel.clearPin() },
                                    onUnhideChannel = { viewModel.unhideChannel(it) },
                                    onResetEdits = { viewModel.resetAllEdits() }
                                )
                            }
                        }
                    }
                }

                if (showJioLogin) {
                    JioOtpLoginDialog(
                        onDismiss = { showJioLogin = false },
                        onSendOtp = { phone -> viewModel.sendJioOtp(phone) },
                        onVerifyOtp = { phone, otp -> viewModel.verifyJioOtp(phone, otp) }
                    )
                }

                editingChannel?.let { ch ->
                    ChannelEditDialog(
                        channel = ch,
                        hasPinSet = settings.pinHash.isNotBlank(),
                        onDismiss = { editingChannel = null },
                        onToggleFavorite = { viewModel.toggleFavorite(ch) },
                        onPinToTop = { viewModel.pinChannelToTop(ch) },
                        onRequestSetPin = { showSetPinDialog = true },
                        onSave = { name, group, hidden, isProtected ->
                            viewModel.saveChannelEdit(ch, name, group, hidden, isProtected)
                        },
                        onOpenCatchup = {
                            viewModel.closePlayer()
                            selectedTab = 1
                        }
                    )
                }

                pendingProtectedChannel?.let { ch ->
                    EnterChannelPinDialog(
                        channelName = ch.name,
                        onDismiss = { pendingProtectedChannel = null },
                        onVerify = { pin -> viewModel.unlockProtectionWithPin(pin) },
                        onUnlocked = { viewModel.playChannel(ch) }
                    )
                }

                if (showSetPinDialog) {
                    SetPinDialog(
                        onDismiss = { showSetPinDialog = false },
                        onSavePin = { pin -> viewModel.setPin(pin) }
                    )
                }
            }
        }
    }

    private fun enterPlayerPip() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val params = PictureInPictureParams.Builder()
                .setAspectRatio(Rational(16, 9))
                .build()
            runCatching { enterPictureInPictureMode(params) }
        }
    }

    override fun onPictureInPictureModeChanged(isInPictureInPictureMode: Boolean, newConfig: Configuration) {
        super.onPictureInPictureModeChanged(isInPictureInPictureMode, newConfig)
        isInPipModeState.value = isInPictureInPictureMode
    }
}

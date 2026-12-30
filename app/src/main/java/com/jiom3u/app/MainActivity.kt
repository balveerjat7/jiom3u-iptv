package com.jiom3u.app

import android.Manifest
import android.app.PendingIntent
import android.app.PictureInPictureParams
import android.app.RemoteAction
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ActivityInfo
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.util.Rational
import android.view.ViewGroup
import android.widget.FrameLayout
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.annotation.OptIn
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.PlaylistPlay
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.LiveTv
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.launch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.media3.common.util.UnstableApi
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import com.jiom3u.app.model.Channel
import com.jiom3u.app.ui.MainViewModel
import com.jiom3u.app.ui.components.ChannelEditDialog
import com.jiom3u.app.ui.components.EnterChannelPinDialog
import com.jiom3u.app.ui.components.JioOtpLoginDialog
import com.jiom3u.app.ui.components.SetPinDialog
import com.jiom3u.app.ui.components.UpdateDialog
import com.jiom3u.app.ui.player.HomeMiniPlayer
import com.jiom3u.app.ui.player.PlayerScreen
import com.jiom3u.app.ui.player.SharedPlayerState
import com.jiom3u.app.ui.player.rememberSharedPlayerState
import com.jiom3u.app.ui.screens.DiscoverScreen
import com.jiom3u.app.ui.screens.EpgScreen
import com.jiom3u.app.ui.screens.HomeScreen
import com.jiom3u.app.ui.screens.PinLockScreen
import com.jiom3u.app.ui.screens.PlaylistsScreen
import com.jiom3u.app.ui.screens.SettingsScreen
import com.jiom3u.app.ui.screens.SetupScreen
import com.jiom3u.app.ui.theme.AccentCyan
import com.jiom3u.app.ui.theme.AccentGreen
import com.jiom3u.app.ui.theme.BgDeep
import com.jiom3u.app.ui.theme.BgSurface
import com.jiom3u.app.ui.theme.JioM3UTheme
import com.jiom3u.app.ui.theme.TextMuted

class MainActivity : ComponentActivity() {
    companion object {
        private const val ACTION_PIP_PREV = "com.jiom3u.app.PIP_PREV"
        private const val ACTION_PIP_PLAY_PAUSE = "com.jiom3u.app.PIP_PLAY_PAUSE"
        private const val ACTION_PIP_NEXT = "com.jiom3u.app.PIP_NEXT"
        private const val REQ_PIP_PREV = 1001
        private const val REQ_PIP_PLAY_PAUSE = 1003
        private const val REQ_PIP_NEXT = 1002
    }

    private val viewModel: MainViewModel by viewModels()
    private val mainHandler = Handler(Looper.getMainLooper())
    private var isInPipModeState = mutableStateOf(false)
    private var wasInPipMode = false
    private var isPlayerPlayingForPip = false
    private var activePlayerStateRef: SharedPlayerState? = null
    private var pipDismissRunnable: Runnable? = null
    private var pipReceiverRegistered = false
    private val pendingReminderChannelId = mutableStateOf<String?>(null)

    private val pipActionReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            when (intent?.action) {
                ACTION_PIP_PREV -> viewModel.playAdjacentChannel(-1)
                ACTION_PIP_PLAY_PAUSE -> activePlayerStateRef?.togglePlayPause()
                ACTION_PIP_NEXT -> viewModel.playAdjacentChannel(+1)
            }
        }
    }

    private val notifPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        extractReminderChannel(intent)
    }

    private fun extractReminderChannel(intent: Intent?) {
        val chId = intent?.getStringExtra(com.jiom3u.app.data.ProgramReminderManager.EXTRA_REMINDER_CHANNEL_ID)
        if (!chId.isNullOrBlank()) {
            pendingReminderChannelId.value = chId
            intent.removeExtra(com.jiom3u.app.data.ProgramReminderManager.EXTRA_REMINDER_CHANNEL_ID)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        extractReminderChannel(intent)

        val pipFilter = IntentFilter().apply {
            addAction(ACTION_PIP_PREV)
            addAction(ACTION_PIP_PLAY_PAUSE)
            addAction(ACTION_PIP_NEXT)
        }
        ContextCompat.registerReceiver(this, pipActionReceiver, pipFilter, ContextCompat.RECEIVER_NOT_EXPORTED)
        pipReceiverRegistered = true

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS)
                != PackageManager.PERMISSION_GRANTED
            ) {
                notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }

        setContent {
            val settings by viewModel.settings.collectAsState()
            JioM3UTheme(
                themeMode = settings.themeMode,
                useDynamicColor = settings.useDynamicColor
            ) {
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
                val playerDrawerCategory by viewModel.playerDrawerCategory.collectAsState()
                val searchQuery by viewModel.searchQuery.collectAsState()
                val nowPlaying by viewModel.nowPlaying.collectAsState()
                val nextPlaying by viewModel.nextPlaying.collectAsState()
                val upcomingEpg by viewModel.upcomingEpg.collectAsState()
                val activePlayback by viewModel.activePlayback.collectAsState()
                val isPlayerFullscreen by viewModel.isPlayerFullscreen.collectAsState()
                val previousChannel by viewModel.previousChannel.collectAsState()
                val protectionUnlocked by viewModel.protectionUnlocked.collectAsState()
                val isLocked by viewModel.isLocked.collectAsState()
                val isBusy by viewModel.isBusy.collectAsState()
                val isLoadingFreeChannels by viewModel.isLoadingFreeChannels.collectAsState()
                val showSetupWizard by viewModel.showSetupWizard.collectAsState()
                val allChannels by viewModel.allChannels.collectAsState()
                val availableUpdate by viewModel.availableUpdate.collectAsState()
                val showUpdateDialog by viewModel.showUpdateDialog.collectAsState()
                val isCheckingUpdate by viewModel.isCheckingUpdate.collectAsState()
                val updateDownloadState by viewModel.updateDownloadState.collectAsState()
                val updateStatusText by viewModel.updateStatusText.collectAsState()
                val deadCheckState by viewModel.deadCheckState.collectAsState()
                val showDeadCheckDialog by viewModel.showDeadCheckDialog.collectAsState()
                val reminders by viewModel.reminders.collectAsState()
                val watchHabitProfile by viewModel.watchHabitProfile.collectAsState()
                val audioOnlyMode by viewModel.audioOnlyMode.collectAsState()
                val networkKind by viewModel.networkKind.collectAsState()
                val effectiveMaxHeight = remember(networkKind, settings.mobileDataMaxHeight, settings.hdOnlyOnWifi) {
                    com.jiom3u.app.data.DataUsagePolicy.computeMaxVideoHeight(
                        networkKind = networkKind,
                        mobileDataMaxHeight = settings.mobileDataMaxHeight,
                        hdOnlyOnWifi = settings.hdOnlyOnWifi
                    )
                }
                val dataLimitLabel = remember(networkKind, settings.mobileDataMaxHeight, settings.hdOnlyOnWifi) {
                    com.jiom3u.app.data.DataUsagePolicy.describeActiveLimit(
                        networkKind = networkKind,
                        mobileDataMaxHeight = settings.mobileDataMaxHeight,
                        hdOnlyOnWifi = settings.hdOnlyOnWifi
                    )
                }
                val reminderTargetId by pendingReminderChannelId
                var canInstallPackages by remember { mutableStateOf(viewModel.updateManager.canInstallPackages()) }
                val lifecycleOwner = LocalLifecycleOwner.current
                DisposableEffect(lifecycleOwner) {
                    val observer = LifecycleEventObserver { _, event ->
                        if (event == Lifecycle.Event.ON_RESUME) {
                            canInstallPackages = viewModel.updateManager.canInstallPackages()
                        }
                    }
                    lifecycleOwner.lifecycle.addObserver(observer)
                    onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
                }
                val inPip by isInPipModeState

                val snackbarHostState = remember { SnackbarHostState() }
                val uiScope = rememberCoroutineScope()
                // Live TV is the default landing tab on app open.
                val tabLive = 0
                val tabDiscover = 1
                val tabGuide = 2
                val tabSources = 3
                val tabSettings = 4
                var selectedTab by remember { mutableIntStateOf(tabLive) }
                var showJioLogin by remember { mutableStateOf(false) }
                var editingChannel by remember { mutableStateOf<Channel?>(null) }
                var pendingProtectedChannel by remember { mutableStateOf<Channel?>(null) }
                var showSetPinDialog by remember { mutableStateOf(false) }

                // Deep-link from a Program Reminder notification, or auto-resume last watched channel
                LaunchedEffect(reminderTargetId, isLocked, showSetupWizard) {
                    if (isLocked || showSetupWizard) return@LaunchedEffect
                    val targetId = reminderTargetId
                    if (!targetId.isNullOrBlank()) {
                        val ch = viewModel.findChannelByIdAfterLoad(targetId)
                        pendingReminderChannelId.value = null
                        if (ch != null) {
                            val needsPin = ch.isProtected && settings.pinHash.isNotBlank() && !protectionUnlocked
                            if (needsPin) {
                                pendingProtectedChannel = ch
                            } else {
                                selectedTab = 0
                                viewModel.playChannel(ch)
                            }
                        }
                    } else {
                        viewModel.tryAutoResumeLastChannel()
                    }
                }

                // Keep ONE shared ExoPlayer + MediaSession alive across Live TV mini-player, Guide mini-player, PiP, and Fullscreen!
                val activeProgramTitle = remember(activePlayback?.channel?.id, nowPlaying) {
                    activePlayback?.let { viewModel.repository.getCurrentProgramFor(it.channel, nowPlaying)?.title }
                }
                val sharedPlayerState = activePlayback?.let { pb ->
                    rememberSharedPlayerState(
                        context = this@MainActivity,
                        playback = pb,
                        customUserAgent = settings.customUserAgent,
                        autoReconnect = settings.autoReconnect,
                        programTitle = activeProgramTitle,
                        audioOnly = audioOnlyMode,
                        maxVideoHeight = effectiveMaxHeight,
                        dataLimitLabel = dataLimitLabel,
                        defaultAudioLanguage = settings.defaultAudioLanguage,
                        onAudioOnlyChange = { enabled -> viewModel.setAudioOnlyMode(enabled) },
                        onSwitchChannel = { delta -> viewModel.playAdjacentChannel(delta, respectDrawerCategory = true) }
                    )
                }

                DisposableEffect(sharedPlayerState) {
                    activePlayerStateRef = sharedPlayerState
                    onDispose {
                        if (activePlayerStateRef === sharedPlayerState) {
                            activePlayerStateRef = null
                        }
                    }
                }

                // Keep PiP auto-enter & Play/Pause action icon synced with playback state on Android 8+/12+
                val pipPlaying = activePlayback != null && sharedPlayerState?.isPlaying == true
                LaunchedEffect(activePlayback?.channel?.id, pipPlaying, audioOnlyMode) {
                    isPlayerPlayingForPip = pipPlaying
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                        runCatching {
                            setPictureInPictureParams(
                                buildPipParams(
                                    autoEnter = pipPlaying && !audioOnlyMode && !isLocked && !showSetupWizard,
                                    isPlaying = pipPlaying
                                )
                            )
                        }
                    }
                }

                // Reset orientation & brightness override when returning to Home / Guide / Mini Player / PiP
                LaunchedEffect(isPlayerFullscreen, activePlayback != null, inPip) {
                    if (!isPlayerFullscreen || inPip || activePlayback == null) {
                        resetWindowBrightness()
                    }
                    if (!isPlayerFullscreen && !inPip) {
                        requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
                    }
                }

                fun openChannelWithGuard(ch: Channel, switchToHome: Boolean = false) {
                    val needsPin = ch.isProtected && settings.pinHash.isNotBlank() && !protectionUnlocked
                    if (needsPin) {
                        pendingProtectedChannel = ch
                    } else {
                        if (switchToHome && !isPlayerFullscreen) selectedTab = 0
                        viewModel.playChannel(ch)
                    }
                }

                val inlinePlayerSlot: (@Composable () -> Unit)? =
                    if (activePlayback != null && sharedPlayerState != null) {
                        {
                            val pb = activePlayback!!
                            val curProg = remember(pb.channel.id, nowPlaying) {
                                viewModel.repository.getCurrentProgramFor(pb.channel, nowPlaying)
                            }
                            HomeMiniPlayer(
                                playback = pb,
                                playerState = sharedPlayerState,
                                currentProgram = curProg,
                                onExpand = { viewModel.enterFullscreen() },
                                onClose = { viewModel.closePlayer() },
                                onSwipeChannel = { delta -> viewModel.playAdjacentChannel(delta) },
                                onEnterPip = { enterPlayerPip() },
                                onUnhideChannel = { ch -> viewModel.unhideChannel(ch) },
                                onToggleFavorite = { ch -> viewModel.toggleFavorite(ch) },
                                onSwitchQuality = { q -> viewModel.switchQuality(q) }
                            )
                        }
                    } else null

                LaunchedEffect(Unit) {
                    viewModel.messages.collect { msg ->
                        snackbarHostState.showSnackbar(msg)
                    }
                }

                when {
                    isLocked -> PinLockScreen(onVerify = { pin -> viewModel.unlockWithPin(pin) })

                    showSetupWizard -> SetupScreen(
                        playlists = playlists,
                        totalChannels = allChannels.size,
                        serverStatus = serverStatus,
                        snackbarHostState = snackbarHostState,
                        onQuickFetchIndiaTv = { viewModel.fetchQuickFreeIndiaTvSuspend() },
                        onFetchOnlineCatalog = { src, force -> viewModel.fetchOnlineFreeCatalog(src, force) },
                        onFetchOnlineLanguages = { force -> viewModel.fetchOnlineLanguages(force) },
                        onAddOnlineList = { item -> viewModel.addOnlineFreeListSuspend(item) },
                        onStartJioServer = { viewModel.startServer() },
                        onOpenJioLogin = { showJioLogin = true },
                        onSyncJioChannels = { viewModel.syncJioChannelsSuspend() },
                        onAddM3uUrl = { n, u, e -> viewModel.addM3uUrlSuspend(n, u, e) },
                        onImportM3uFile = { n, uri -> viewModel.importM3uFileSuspend(n, uri) },
                        onAddXtream = { n, h, u, p -> viewModel.addXtreamSuspend(n, h, u, p) },
                        onFinishSetup = {
                            selectedTab = tabDiscover
                            viewModel.completeSetup()
                        }
                    )

                    inPip && activePlayback != null && sharedPlayerState != null -> {
                        PipVideoSurface(playerState = sharedPlayerState)
                    }

                    activePlayback != null && sharedPlayerState != null && isPlayerFullscreen -> {
                        val pb = activePlayback!!
                        val currentProg = remember(pb.channel.id, nowPlaying) {
                            viewModel.repository.getCurrentProgramFor(pb.channel, nowPlaying)
                        }
                        val nextProg = remember(pb.channel.id, nextPlaying) {
                            viewModel.repository.getNextProgramFor(pb.channel, nextPlaying)
                        }
                        PlayerScreen(
                            playback = pb,
                            playerState = sharedPlayerState,
                            channels = filteredChannels.ifEmpty { visibleChannels },
                            swipeChannels = viewModel.playerSwipeChannels(playerDrawerCategory),
                            drawerChannels = visibleChannels,
                            previousChannel = previousChannel,
                            selectedLanguage = selectedLanguage,
                            onSelectLanguage = { viewModel.selectLanguage(it) },
                            drawerCategory = playerDrawerCategory,
                            onSelectDrawerCategory = { viewModel.selectPlayerDrawerCategory(it) },
                            currentProgram = currentProg,
                            nextProgram = nextProg,
                            nowPlayingLookup = { ch -> viewModel.repository.getCurrentProgramFor(ch, nowPlaying) },
                            nextPlayingLookup = { ch -> viewModel.repository.getNextProgramFor(ch, nextPlaying) },
                            upcomingEpg = upcomingEpg,
                            upcomingLookup = { ch, map, now -> viewModel.repository.getUpcomingProgramsFor(ch, map, now) },
                            onPrefetchEpg = { ch -> viewModel.prefetchEpgFor(ch) },
                            onPrefetchExtendedEpg = { ch -> viewModel.prefetchExtendedEpgFor(ch) },
                            onLoadSchedule = { ch, offset -> viewModel.loadScheduleFor(ch, offset) },
                            onPlayCatchup = { ch, prog -> viewModel.playCatchup(ch, prog) },
                            onEditChannel = { editingChannel = it },
                            defaultAspectRatio = settings.defaultAspectRatio,
                            isInPipMode = inPip,
                            onMinimize = { viewModel.exitFullscreen() },
                            onSelectChannel = { openChannelWithGuard(it) },
                            onRecallLastChannel = { viewModel.recallLastChannel() },
                            onSwipeChannel = { delta -> viewModel.playAdjacentChannel(delta, respectDrawerCategory = true) },
                            onSwitchQuality = { viewModel.switchQuality(it) },
                            onToggleFavorite = { viewModel.toggleFavorite(it) },
                            onUnhideChannel = { viewModel.unhideChannel(it) },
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
                                    selected = selectedTab == tabLive,
                                    onClick = { selectedTab = tabLive },
                                    icon = { Icon(Icons.Default.LiveTv, contentDescription = null) },
                                    label = { Text("Live TV") },
                                    colors = navColors
                                )
                                NavigationBarItem(
                                    selected = selectedTab == tabDiscover,
                                    onClick = { selectedTab = tabDiscover },
                                    icon = { Icon(Icons.Default.AutoAwesome, contentDescription = null) },
                                    label = { Text("Discover") },
                                    colors = navColors
                                )
                                NavigationBarItem(
                                    selected = selectedTab == tabGuide,
                                    onClick = { selectedTab = tabGuide },
                                    icon = { Icon(Icons.Default.CalendarMonth, contentDescription = null) },
                                    label = { Text("Guide") },
                                    colors = navColors
                                )
                                NavigationBarItem(
                                    selected = selectedTab == tabSources,
                                    onClick = { selectedTab = tabSources },
                                    icon = { Icon(Icons.AutoMirrored.Filled.PlaylistPlay, contentDescription = null) },
                                    label = { Text("Sources") },
                                    colors = navColors
                                )
                                NavigationBarItem(
                                    selected = selectedTab == tabSettings,
                                    onClick = { selectedTab = tabSettings },
                                    icon = {
                                        BadgedBox(
                                            badge = {
                                                if (availableUpdate != null) {
                                                    Badge(containerColor = AccentGreen)
                                                }
                                            }
                                        ) {
                                            Icon(Icons.Default.Settings, contentDescription = null)
                                        }
                                    },
                                    label = { Text("Settings") },
                                    colors = navColors
                                )
                            }
                        }
                    ) { innerPadding ->
                        Box(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
                            when (selectedTab) {
                                tabLive -> HomeScreen(
                                    channels = filteredChannels,
                                    recentChannels = recentChannels,
                                    playlists = playlists.filter { it.enabled },
                                    selectedPlaylistId = settings.selectedPlaylistFilter,
                                    categories = categories,
                                    selectedCategory = selectedCategory,
                                    languages = languages,
                                    selectedLanguage = selectedLanguage,
                                    searchQuery = searchQuery,
                                    preferGridView = settings.preferGridView,
                                    serverStatus = serverStatus,
                                    isLoadingFreeChannels = isLoadingFreeChannels,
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
                                    hiddenChannels = hiddenChannels,
                                    onHideChannel = { ch ->
                                        viewModel.hideChannel(ch)
                                        uiScope.launch {
                                            snackbarHostState.currentSnackbarData?.dismiss()
                                            val result = snackbarHostState.showSnackbar(
                                                message = "Hidden ${ch.name}",
                                                actionLabel = "Undo",
                                                duration = SnackbarDuration.Short
                                            )
                                            if (result == SnackbarResult.ActionPerformed) {
                                                viewModel.unhideChannel(ch)
                                            }
                                        }
                                    },
                                    onUnhideChannel = { viewModel.unhideChannel(it) },
                                    onUnhideAllChannels = { viewModel.unhideAllChannels() },
                                    onHideLanguage = { viewModel.hideLanguage(it) },
                                    onOpenJioLogin = { showJioLogin = true },
                                    onLoadFreeChannels = { viewModel.loadDefaultFreePlaylists(silent = false) },
                                    onOpenPlaylists = { selectedTab = tabSources },
                                    activeChannelId = activePlayback?.channel?.id,
                                    inlinePlayerSlot = inlinePlayerSlot
                                )

                                tabDiscover -> DiscoverScreen(
                                    channels = visibleChannels,
                                    nowPlaying = nowPlaying,
                                    nextPlaying = nextPlaying,
                                    upcomingEpg = upcomingEpg,
                                    recentChannels = recentChannels,
                                    languages = languages,
                                    selectedLanguage = selectedLanguage,
                                    onSelectLanguage = { viewModel.selectLanguage(it) },
                                    hideSubscription = settings.jioHideSubscriptionChannels,
                                    defaultAudioLanguage = settings.defaultAudioLanguage,
                                    habitProfile = watchHabitProfile,
                                    reminders = reminders,
                                    nowLookup = { ch -> viewModel.repository.getCurrentProgramFor(ch, nowPlaying) },
                                    nextLookup = { ch -> viewModel.repository.getNextProgramFor(ch, nextPlaying) },
                                    upcomingLookup = { ch, map, now -> viewModel.repository.getUpcomingProgramsFor(ch, map, now) },
                                    onPlayLive = { openChannelWithGuard(it, switchToHome = false) },
                                    onPlayCatchup = { ch, prog -> viewModel.playCatchup(ch, prog) },
                                    onToggleFavorite = { viewModel.toggleFavorite(it) },
                                    onSetReminder = { ch, prog, lead -> viewModel.setProgramReminder(ch, prog, lead) },
                                    onCancelReminder = { id -> viewModel.cancelProgramReminder(id) },
                                    onHideShow = { title -> viewModel.hideDiscoverShow(title) },
                                    onUnhideShow = { key -> viewModel.unhideDiscoverShow(key) },
                                    onClearHiddenShows = { viewModel.clearHiddenDiscoverShows() },
                                    onRefreshGuide = { list -> viewModel.refreshGuideFor(list) },
                                    inlinePlayerSlot = inlinePlayerSlot
                                )

                                tabGuide -> EpgScreen(
                                    channels = filteredChannels,
                                    categories = categories,
                                    selectedCategory = selectedCategory,
                                    onSelectCategory = { viewModel.selectCategory(it) },
                                    languages = languages,
                                    selectedLanguage = selectedLanguage,
                                    onSelectLanguage = { viewModel.selectLanguage(it) },
                                    upcomingEpg = upcomingEpg,
                                    isRefreshing = isBusy,
                                    upcomingLookup = { ch, map, now -> viewModel.repository.getUpcomingProgramsFor(ch, map, now) },
                                    onPrefetchExtendedEpg = { ch -> viewModel.prefetchExtendedEpgFor(ch) },
                                    onRefreshGuide = { list -> viewModel.refreshGuideFor(list) },
                                    onPlayLive = { openChannelWithGuard(it, switchToHome = false) },
                                    onPlayCatchup = { ch, prog -> viewModel.playCatchup(ch, prog) },
                                    activeChannelId = activePlayback?.channel?.id,
                                    reminders = reminders,
                                    onSetReminder = { ch, prog, lead -> viewModel.setProgramReminder(ch, prog, lead) },
                                    onCancelReminder = { id -> viewModel.cancelProgramReminder(id) },
                                    inlinePlayerSlot = inlinePlayerSlot
                                )

                                tabSources -> PlaylistsScreen(
                                    playlists = playlists,
                                    serverStatus = serverStatus,
                                    onStartServer = { viewModel.startServer() },
                                    onStopServer = { viewModel.stopServer() },
                                    onRestartServer = { viewModel.restartServer() },
                                    onOpenJioLogin = { showJioLogin = true },
                                    onLogoutJio = { viewModel.logoutJio() },
                                    onSyncJioChannels = { viewModel.syncJioChannels() },
                                    onFetchOnlineCatalog = { src, force -> viewModel.fetchOnlineFreeCatalog(src, force) },
                                    onFetchOnlineLanguages = { force -> viewModel.fetchOnlineLanguages(force) },
                                    onAddOnlineList = { item -> viewModel.addOnlineFreeListSuspend(item) },
                                    onAddM3uUrl = { n, u, e -> viewModel.addM3uUrl(n, u, e) },
                                    onImportM3uFile = { n, uri -> viewModel.importM3uFile(n, uri) },
                                    onAddXtream = { n, h, u, p -> viewModel.addXtream(n, h, u, p) },
                                    onRefreshPlaylist = { viewModel.refreshPlaylist(it) },
                                    onTogglePlaylistEnabled = { pl, en -> viewModel.togglePlaylistEnabled(pl, en) },
                                    onDeletePlaylist = { viewModel.deletePlaylist(it) },
                                    onCheckAllDead = { viewModel.checkAllFreeDeadChannels() },
                                    onCheckPlaylistDead = { viewModel.checkDeadChannelsForPlaylist(it) },
                                    onNotify = { viewModel.emitMessage(it) }
                                )

                                tabSettings -> SettingsScreen(
                                    settings = settings,
                                    hiddenChannels = hiddenChannels,
                                    availableUpdate = availableUpdate,
                                    isCheckingUpdate = isCheckingUpdate,
                                    updateStatusText = updateStatusText,
                                    onCheckForUpdate = { viewModel.checkForUpdate(manual = true) },
                                    onOpenUpdateDialog = { viewModel.reopenUpdateDialog() },
                                    onUpdateSettings = { viewModel.updateSettings(it) },
                                    onApplyServerChanges = { viewModel.restartServer() },
                                    onSetPin = { viewModel.setPin(it) },
                                    onClearPin = { viewModel.clearPin() },
                                    onUnhideChannel = { viewModel.unhideChannel(it) },
                                    onResetEdits = { viewModel.resetAllEdits() },
                                    onOpenSetup = { viewModel.openSetupWizard() },
                                    reminders = reminders,
                                    onCancelReminder = { id -> viewModel.cancelProgramReminder(id) },
                                    onClearAllReminders = { viewModel.clearAllReminders() },
                                    onSyncFreeEpg = { viewModel.syncFreeEpg() },
                                    networkKind = networkKind,
                                    hasXtreamPlaylists = playlists.any { it.type == com.jiom3u.app.model.PlaylistType.XTREAM },
                                    onExportBackup = { uri, includePass, encPass -> viewModel.exportBackupToUri(uri, includePass, encPass) },
                                    onReadBackupText = { uri -> viewModel.readBackupTextFromUri(uri) },
                                    onApplyBackupRestore = { payload, replace -> viewModel.applyBackupRestore(payload, replace) },
                                    watchHabitSummary = com.jiom3u.app.model.WatchHabitLogic.summary(watchHabitProfile),
                                    onClearWatchHabits = { viewModel.clearWatchHabits() },
                                    onNotify = { viewModel.emitMessage(it) }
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
                            selectedTab = tabGuide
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

                if (showDeadCheckDialog) {
                    com.jiom3u.app.ui.components.DeadChannelDialog(
                        state = deadCheckState,
                        onStop = { viewModel.cancelDeadCheck() },
                        onHideSelected = { list -> viewModel.hideDeadChannels(list) },
                        onDismiss = { viewModel.dismissDeadCheckDialog() }
                    )
                }

                if (showUpdateDialog && availableUpdate != null) {
                    UpdateDialog(
                        updateInfo = availableUpdate!!,
                        downloadState = updateDownloadState,
                        canInstallPackages = canInstallPackages,
                        onStartDownload = { viewModel.startUpdateDownload() },
                        onCancelDownload = { viewModel.cancelUpdateDownload() },
                        onInstallNow = { viewModel.installDownloadedUpdate() },
                        onOpenInstallPermission = { viewModel.updateManager.openInstallPermissionSettings() },
                        onDismiss = { viewModel.dismissUpdateDialog() }
                    )
                }
            }
        }
    }

    private fun buildPipParams(autoEnter: Boolean, isPlaying: Boolean): PictureInPictureParams {
        val builder = PictureInPictureParams.Builder()
            .setAspectRatio(Rational(16, 9))
        val flags = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        val prevIntent = Intent(ACTION_PIP_PREV).setPackage(packageName)
        val playPauseIntent = Intent(ACTION_PIP_PLAY_PAUSE).setPackage(packageName)
        val nextIntent = Intent(ACTION_PIP_NEXT).setPackage(packageName)
        val prevPending = PendingIntent.getBroadcast(this, REQ_PIP_PREV, prevIntent, flags)
        val playPausePending = PendingIntent.getBroadcast(this, REQ_PIP_PLAY_PAUSE, playPauseIntent, flags)
        val nextPending = PendingIntent.getBroadcast(this, REQ_PIP_NEXT, nextIntent, flags)
        val prevAction = RemoteAction(
            android.graphics.drawable.Icon.createWithResource(this, android.R.drawable.ic_media_previous),
            "Previous",
            "Previous channel",
            prevPending
        )
        val playPauseAction = RemoteAction(
            android.graphics.drawable.Icon.createWithResource(
                this,
                if (isPlaying) android.R.drawable.ic_media_pause else android.R.drawable.ic_media_play
            ),
            if (isPlaying) "Pause" else "Play",
            if (isPlaying) "Pause playback" else "Resume playback",
            playPausePending
        )
        val nextAction = RemoteAction(
            android.graphics.drawable.Icon.createWithResource(this, android.R.drawable.ic_media_next),
            "Next",
            "Next channel",
            nextPending
        )
        builder.setActions(listOf(prevAction, playPauseAction, nextAction))
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            builder.setAutoEnterEnabled(autoEnter)
        }
        return builder.build()
    }

    private fun enterPlayerPip() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && viewModel.activePlayback.value != null) {
            runCatching {
                enterPictureInPictureMode(
                    buildPipParams(
                        autoEnter = isPlayerPlayingForPip,
                        isPlaying = isPlayerPlayingForPip
                    )
                )
            }
        }
    }

    override fun onStart() {
        super.onStart()
        pipDismissRunnable?.let { mainHandler.removeCallbacks(it) }
        pipDismissRunnable = null
    }

    private fun resetWindowBrightness() {
        val lp = window.attributes
        if (lp.screenBrightness >= 0f) {
            lp.screenBrightness = android.view.WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE
            window.attributes = lp
        }
    }

    override fun onUserLeaveHint() {
        super.onUserLeaveHint()
        if (
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
            !isInPipModeState.value &&
            !isFinishing &&
            viewModel.activePlayback.value != null &&
            isPlayerPlayingForPip &&
            !viewModel.audioOnlyMode.value &&
            !viewModel.isLocked.value &&
            !viewModel.showSetupWizard.value
        ) {
            resetWindowBrightness()
            enterPlayerPip()
        }
    }

    override fun onPictureInPictureModeChanged(isInPictureInPictureMode: Boolean, newConfig: Configuration) {
        super.onPictureInPictureModeChanged(isInPictureInPictureMode, newConfig)
        pipDismissRunnable?.let { mainHandler.removeCallbacks(it) }
        pipDismissRunnable = null
        val exitedPip = wasInPipMode && !isInPictureInPictureMode
        wasInPipMode = isInPictureInPictureMode
        isInPipModeState.value = isInPictureInPictureMode
        if (isInPictureInPictureMode) {
            resetWindowBrightness()
        }

        if (exitedPip) {
            // When user expands PiP back to the app, lifecycle quickly moves to STARTED/RESUMED.
            // When user closes/cuts PiP (X or swipe away), Activity remains stopped (CREATED), so stop playback.
            val runnable = Runnable {
                if (!isInPipModeState.value && !lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)) {
                    viewModel.closePlayer()
                }
            }
            pipDismissRunnable = runnable
            mainHandler.postDelayed(runnable, 300L)
        }
    }

    override fun onDestroy() {
        pipDismissRunnable?.let { mainHandler.removeCallbacks(it) }
        pipDismissRunnable = null
        activePlayerStateRef = null
        if (pipReceiverRegistered) {
            runCatching { unregisterReceiver(pipActionReceiver) }
            pipReceiverRegistered = false
        }
        super.onDestroy()
    }
}

@OptIn(UnstableApi::class)
@Composable
private fun PipVideoSurface(playerState: SharedPlayerState) {
    Box(modifier = Modifier.fillMaxSize().background(Color.Black)) {
        AndroidView(
            factory = { ctx ->
                PlayerView(ctx).apply {
                    useController = false
                    player = playerState.exoPlayer
                    resizeMode = AspectRatioFrameLayout.RESIZE_MODE_FIT
                    keepScreenOn = true
                    layoutParams = FrameLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.MATCH_PARENT
                    )
                }
            },
            update = { view ->
                if (view.player !== playerState.exoPlayer) {
                    view.player = playerState.exoPlayer
                }
            },
            modifier = Modifier.fillMaxSize()
        )
    }
}

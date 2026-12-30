package com.jiom3u.app.ui.player

import android.app.Activity
import android.content.Context
import android.content.pm.ActivityInfo
import android.media.AudioManager
import android.provider.Settings
import android.view.OrientationEventListener
import android.view.ViewGroup
import android.widget.FrameLayout
import androidx.activity.compose.BackHandler
import androidx.annotation.OptIn
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.media3.common.util.UnstableApi
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import com.jiom3u.app.model.AspectRatioMode
import com.jiom3u.app.model.Channel
import com.jiom3u.app.model.EpgProgram
import com.jiom3u.app.model.JioTvQuality
import com.jiom3u.app.ui.ActivePlayback
import com.jiom3u.app.ui.theme.AccentCyan
import com.jiom3u.app.ui.theme.BorderSubtle
import com.jiom3u.app.ui.theme.TextSecondary
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

private enum class DragMode {
    NONE,
    CHANNEL_SWIPE,
    BRIGHTNESS,
    VOLUME
}

@OptIn(UnstableApi::class)
@Composable
fun PlayerScreen(
    playback: ActivePlayback,
    playerState: SharedPlayerState,
    channels: List<Channel>,
    swipeChannels: List<Channel> = channels,
    drawerChannels: List<Channel>,
    previousChannel: Channel?,
    selectedLanguage: String,
    onSelectLanguage: (String) -> Unit,
    drawerCategory: String,
    onSelectDrawerCategory: (String) -> Unit,
    currentProgram: EpgProgram?,
    nextProgram: EpgProgram?,
    nowPlayingLookup: (Channel) -> EpgProgram?,
    nextPlayingLookup: (Channel) -> EpgProgram?,
    upcomingEpg: Map<String, List<EpgProgram>> = emptyMap(),
    upcomingLookup: (Channel, Map<String, List<EpgProgram>>, Long) -> List<EpgProgram> = { _, _, _ -> emptyList() },
    onPrefetchEpg: (Channel) -> Unit,
    onPrefetchExtendedEpg: (Channel) -> Unit = onPrefetchEpg,
    onLoadSchedule: suspend (Channel, Int) -> List<EpgProgram>,
    onPlayCatchup: (Channel, EpgProgram) -> Unit,
    onEditChannel: (Channel) -> Unit,
    defaultAspectRatio: AspectRatioMode,
    isInPipMode: Boolean,
    onMinimize: () -> Unit,
    onSelectChannel: (Channel) -> Unit,
    onRecallLastChannel: () -> Unit,
    onSwipeChannel: (Int) -> Channel?,
    onSwitchQuality: (JioTvQuality) -> Unit,
    onToggleFavorite: (Channel) -> Unit,
    onUnhideChannel: (Channel) -> Unit = {},
    onEnterPip: () -> Unit
) {
    val context = LocalContext.current
    val activity = context as? Activity
    val audioManager = remember { context.getSystemService(Context.AUDIO_SERVICE) as AudioManager }
    val maxVolume = remember { audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1) }
    val timeFmt = remember { SimpleDateFormat("hh:mm a", Locale.getDefault()) }

    var showControls by remember { mutableStateOf(true) }
    var isLocked by remember { mutableStateOf(false) }
    var showChannelDrawer by remember { mutableStateOf(false) }
    // drawerCategory is hoisted (ViewModel) so swipe/next-prev uses the same category
    // the user selected in this drawer, not the global Live TV filter.
    var showResolutionMenu by remember { mutableStateOf(false) }
    var showAudioMenu by remember { mutableStateOf(false) }
    var aspectRatio by remember { mutableStateOf(defaultAspectRatio) }

    // 3-second bottom info banner triggered whenever channel or catch-up program changes
    var showInfoBanner by remember { mutableStateOf(false) }
    var seenChannelKey by remember { mutableStateOf("${playback.channel.id}:${playback.catchupTitle.orEmpty()}") }
    LaunchedEffect(playback.channel.id, playback.catchupTitle) {
        val key = "${playback.channel.id}:${playback.catchupTitle.orEmpty()}"
        if (key != seenChannelKey) {
            seenChannelKey = key
            showInfoBanner = true
            delay(3000L)
            showInfoBanner = false
        }
    }

    // Keep seekbar position updated smoothly while controls are visible
    LaunchedEffect(showControls, playback.channel.id, playback.overrideUrl) {
        if (!showControls) return@LaunchedEffect
        while (true) {
            playerState.refreshPlaybackPosition()
            delay(500L)
        }
    }

    // Swipe HUD state
    var hudLabel by remember { mutableStateOf<String?>(null) }
    var hudProgress by remember { mutableFloatStateOf(0f) }
    var hudIcon by remember { mutableStateOf("volume") }
    var hudPreviewChannel by remember { mutableStateOf<Channel?>(null) }
    var channelSwipeToast by remember { mutableStateOf<Channel?>(null) }
    var lastMountedChannelId by remember { mutableStateOf(playback.channel.id) }

    // Continuous float accumulators for smooth volume/brightness swipe
    var brightnessFloat by remember {
        val winB = activity?.window?.attributes?.screenBrightness ?: -1f
        val initB = if (winB in 0f..1f) {
            winB
        } else {
            runCatching {
                Settings.System.getInt(context.contentResolver, Settings.System.SCREEN_BRIGHTNESS) / 255f
            }.getOrDefault(0.5f)
        }
        mutableFloatStateOf(initB.coerceIn(0.05f, 1f))
    }
    var volumeFloat by remember {
        mutableFloatStateOf(audioManager.getStreamVolume(AudioManager.STREAM_MUSIC).toFloat() / maxVolume)
    }

    val channel = playback.channel

    // Neighbor channel previews for swipe; they follow the drawer's
    // category+language pool (same pool playAdjacentChannel uses).
    val currentIndex = remember(channel.id, swipeChannels) { swipeChannels.indexOfFirst { it.id == channel.id } }
    val nextChannelPreview = remember(currentIndex, swipeChannels) {
        if (swipeChannels.size > 1 && currentIndex >= 0) swipeChannels[(currentIndex + 1) % swipeChannels.size] else null
    }
    val prevChannelPreview = remember(currentIndex, swipeChannels) {
        if (swipeChannels.size > 1 && currentIndex >= 0) swipeChannels[(currentIndex - 1 + swipeChannels.size) % swipeChannels.size] else null
    }

    // Enter immersive landscape when main player opens, restore system bars & portrait on minimize
    DisposableEffect(Unit) {
        activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
        activity?.window?.let { win ->
            WindowCompat.setDecorFitsSystemWindows(win, false)
            val ctrl = WindowCompat.getInsetsController(win, win.decorView)
            ctrl.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            ctrl.hide(WindowInsetsCompat.Type.systemBars())
        }

        // Auto-return to inline player when phone is physically rotated upright to portrait
        // (only after device has spent a moment in landscape so tapping Expand while upright doesn't bounce back)
        val enteredAtMs = System.currentTimeMillis()
        var sawLandscape = false
        var minimized = false
        val listener = object : OrientationEventListener(context) {
            override fun onOrientationChanged(orientation: Int) {
                if (orientation == ORIENTATION_UNKNOWN || minimized || isInPipMode) return
                val isPhysicallyLandscape = orientation in 65..115 || orientation in 245..295
                val isPhysicallyPortrait = orientation <= 25 || orientation >= 335
                if (isPhysicallyLandscape) {
                    sawLandscape = true
                } else if (sawLandscape && isPhysicallyPortrait && System.currentTimeMillis() - enteredAtMs > 1200L) {
                    minimized = true
                    activity?.runOnUiThread { onMinimize() }
                }
            }
        }
        if (listener.canDetectOrientation()) listener.enable()

        onDispose {
            listener.disable()
            activity?.window?.let { win ->
                val lp = win.attributes
                if (lp.screenBrightness >= 0f) {
                    lp.screenBrightness = android.view.WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE
                    win.attributes = lp
                }
                val ctrl = WindowCompat.getInsetsController(win, win.decorView)
                ctrl.show(WindowInsetsCompat.Type.systemBars())
            }
        }
    }

    LaunchedEffect(isInPipMode) {
        if (isInPipMode) {
            activity?.window?.let { win ->
                val lp = win.attributes
                if (lp.screenBrightness >= 0f) {
                    lp.screenBrightness = android.view.WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE
                    win.attributes = lp
                }
            }
        }
    }

    var tapPlayPauseFlash by remember { mutableStateOf<Boolean?>(null) } // true=playing, false=paused

    LaunchedEffect(showControls, showChannelDrawer, showResolutionMenu, showAudioMenu, isLocked, playerState.isPlaying) {
        if (showControls && playerState.isPlaying && !showChannelDrawer && !showResolutionMenu && !showAudioMenu) {
            delay(4200)
            showControls = false
        }
    }

    LaunchedEffect(tapPlayPauseFlash) {
        if (tapPlayPauseFlash != null) {
            delay(650)
            tapPlayPauseFlash = null
        }
    }

    LaunchedEffect(channel.id) {
        if (channel.id != lastMountedChannelId) {
            lastMountedChannelId = channel.id
            channelSwipeToast = channel
        }
    }

    LaunchedEffect(hudLabel, hudProgress) {
        if (hudLabel != null) {
            delay(1100)
            hudLabel = null
            hudPreviewChannel = null
        }
    }

    LaunchedEffect(channelSwipeToast) {
        if (channelSwipeToast != null) {
            delay(1500)
            channelSwipeToast = null
        }
    }

    fun cycleAspectRatio() {
        aspectRatio = when (aspectRatio) {
            AspectRatioMode.FIT -> AspectRatioMode.ZOOM
            AspectRatioMode.ZOOM -> AspectRatioMode.FILL
            AspectRatioMode.FILL -> AspectRatioMode.FIT
        }
    }

    BackHandler {
        when {
            showChannelDrawer -> showChannelDrawer = false
            showAudioMenu -> showAudioMenu = false
            showResolutionMenu -> showResolutionMenu = false
            isLocked -> showControls = true
            else -> onMinimize()
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .pointerInput(isLocked) {
                detectTapGestures(
                    onTap = {
                        if (isLocked) {
                            showControls = !showControls
                        } else {
                            val willPlay = !playerState.exoPlayer.isPlaying
                            playerState.togglePlayPause()
                            tapPlayPauseFlash = willPlay
                            showControls = true
                        }
                    },
                    onDoubleTap = { if (!isLocked) cycleAspectRatio() }
                )
            }
            .pointerInput(isLocked, channel.id, channels.size) {
                if (isLocked) return@pointerInput
                var dragMode = DragMode.NONE
                var totalDx = 0f
                var totalDy = 0f
                var startX = 0f
                var lastAppliedVolStep = -1

                detectDragGestures(
                    onDragStart = { offset ->
                        dragMode = DragMode.NONE
                        totalDx = 0f
                        totalDy = 0f
                        startX = offset.x
                        val curVol = audioManager.getStreamVolume(AudioManager.STREAM_MUSIC)
                        volumeFloat = (curVol.toFloat() / maxVolume.toFloat()).coerceIn(0f, 1f)
                        lastAppliedVolStep = curVol

                        val winB = activity?.window?.attributes?.screenBrightness ?: -1f
                        if (winB in 0f..1f) brightnessFloat = winB.coerceIn(0.05f, 1f)
                    },
                    onDrag = { change, dragAmount ->
                        totalDx += dragAmount.x
                        totalDy += dragAmount.y

                        if (dragMode == DragMode.NONE) {
                            val threshold = 18f
                            if (abs(totalDx) > threshold || abs(totalDy) > threshold) {
                                dragMode = if (abs(totalDx) > abs(totalDy) * 1.15f) {
                                    DragMode.CHANNEL_SWIPE
                                } else if (startX < size.width / 2f) {
                                    DragMode.BRIGHTNESS
                                } else {
                                    DragMode.VOLUME
                                }
                            }
                        }

                        when (dragMode) {
                            DragMode.BRIGHTNESS -> {
                                change.consume()
                                val delta = -dragAmount.y / (size.height.coerceAtLeast(1) * 0.65f)
                                brightnessFloat = (brightnessFloat + delta).coerceIn(0.02f, 1f)
                                activity?.window?.let { win ->
                                    val lp = win.attributes
                                    lp.screenBrightness = brightnessFloat
                                    win.attributes = lp
                                }
                                hudIcon = "brightness"
                                hudPreviewChannel = null
                                hudProgress = brightnessFloat
                                hudLabel = "Brightness ${(brightnessFloat * 100).roundToInt()}%"
                            }

                            DragMode.VOLUME -> {
                                change.consume()
                                val delta = -dragAmount.y / (size.height.coerceAtLeast(1) * 0.65f)
                                volumeFloat = (volumeFloat + delta).coerceIn(0f, 1f)
                                val targetStep = (volumeFloat * maxVolume).roundToInt().coerceIn(0, maxVolume)
                                if (targetStep != lastAppliedVolStep) {
                                    audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, targetStep, 0)
                                    lastAppliedVolStep = targetStep
                                    playerState.isMuted = targetStep == 0
                                }
                                hudIcon = "volume"
                                hudPreviewChannel = null
                                hudProgress = volumeFloat
                                hudLabel = "Volume ${(volumeFloat * 100).roundToInt()}%"
                            }

                            DragMode.CHANNEL_SWIPE -> {
                                change.consume()
                                hudIcon = "channel"
                                val preview = if (totalDx < 0) nextChannelPreview else prevChannelPreview
                                hudPreviewChannel = preview
                                if (preview != null) {
                                    hudLabel = if (totalDx < 0) "NEXT CHANNEL →" else "← PREVIOUS CHANNEL"
                                }
                            }

                            DragMode.NONE -> Unit
                        }
                    },
                    onDragEnd = {
                        if (dragMode == DragMode.CHANNEL_SWIPE && abs(totalDx) > 100f) {
                            val switched = if (totalDx < 0) onSwipeChannel(+1) else onSwipeChannel(-1)
                            if (switched != null) {
                                channelSwipeToast = switched
                                hudLabel = null
                                hudPreviewChannel = null
                            }
                        } else if (dragMode == DragMode.CHANNEL_SWIPE) {
                            hudLabel = null
                            hudPreviewChannel = null
                        }
                        dragMode = DragMode.NONE
                    },
                    onDragCancel = {
                        hudLabel = null
                        hudPreviewChannel = null
                        dragMode = DragMode.NONE
                    }
                )
            }
    ) {
        AndroidView(
            factory = { ctx ->
                PlayerView(ctx).apply {
                    useController = false
                    player = playerState.exoPlayer
                    layoutParams = FrameLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.MATCH_PARENT
                    )
                    keepScreenOn = true
                }
            },
            update = { view ->
                if (view.player !== playerState.exoPlayer) {
                    view.player = playerState.exoPlayer
                }
                view.keepScreenOn = !playerState.isAudioOnly
                view.resizeMode = when (aspectRatio) {
                    AspectRatioMode.FIT -> AspectRatioFrameLayout.RESIZE_MODE_FIT
                    AspectRatioMode.FILL -> AspectRatioFrameLayout.RESIZE_MODE_FILL
                    AspectRatioMode.ZOOM -> AspectRatioFrameLayout.RESIZE_MODE_ZOOM
                }
            },
            modifier = Modifier.fillMaxSize()
        )

        if (playerState.isAudioOnly && !isInPipMode) {
            AudioOnlySurface(
                channel = channel,
                programTitle = playback.catchupTitle ?: currentProgram?.title,
                compact = false,
                onSwitchToVideo = { playerState.setAudioOnly(false) },
                modifier = Modifier.fillMaxSize()
            )
        }

        if (playerState.isBuffering && playerState.errorText == null && channelSwipeToast == null && hudPreviewChannel == null) {
            CircularProgressIndicator(
                color = AccentCyan,
                strokeWidth = 3.dp,
                modifier = Modifier.align(Alignment.Center).size(46.dp)
            )
        }

        if (playerState.errorText != null && !isInPipMode) {
            Column(
                modifier = Modifier
                    .align(Alignment.Center)
                    .clip(RoundedCornerShape(14.dp))
                    .background(Color.Black.copy(alpha = 0.82f))
                    .border(1.dp, BorderSubtle, RoundedCornerShape(14.dp))
                    .padding(horizontal = 24.dp, vertical = 18.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text("Stream Unavailable", color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
                Spacer(Modifier.height(4.dp))
                Text(playerState.errorText!!.take(110), color = TextSecondary, fontSize = 12.sp)
                Spacer(Modifier.height(12.dp))
                Row(horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(10.dp)) {
                    if (playback.catchupTitle != null) {
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(20.dp))
                                .background(com.jiom3u.app.ui.theme.AccentLive)
                                .clickable {
                                    if (channel.isJioChannel) onSwitchQuality(playback.quality)
                                    else onSelectChannel(channel)
                                }
                                .padding(horizontal = 16.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Watch Live", color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                        }
                    }
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(20.dp))
                            .background(AccentCyan)
                            .clickable { playerState.retry() }
                            .padding(horizontal = 18.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Default.Refresh, contentDescription = null, tint = Color.Black, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Retry", color = Color.Black, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                    }
                }
            }
        }

        PlayerGestureHud(
            hudLabel = hudLabel,
            hudIcon = hudIcon,
            hudProgress = hudProgress,
            hudPreviewChannel = hudPreviewChannel,
            channelSwipeToast = channelSwipeToast,
            isInPipMode = isInPipMode,
            controlsVisible = showControls
        )

        AnimatedVisibility(
            visible = tapPlayPauseFlash != null && !isInPipMode,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.align(Alignment.Center)
        ) {
            Box(
                modifier = Modifier
                    .size(68.dp)
                    .clip(CircleShape)
                    .background(Color(0xD90B1018))
                    .border(1.dp, AccentCyan.copy(alpha = 0.55f), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    if (tapPlayPauseFlash == true) Icons.Default.PlayArrow else Icons.Default.Pause,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(36.dp)
                )
            }
        }

        PlayerControlsOverlay(
            visible = showControls && !isInPipMode,
            isLocked = isLocked,
            playback = playback,
            channel = channel,
            playerState = playerState,
            currentProgram = currentProgram,
            nextProgram = nextProgram,
            timeFmt = timeFmt,
            aspectRatio = aspectRatio,
            showAudioMenu = showAudioMenu,
            showResolutionMenu = showResolutionMenu,
            onUnlock = { isLocked = false },
            onLock = { isLocked = true },
            onMinimize = onMinimize,
            onEditChannel = onEditChannel,
            onToggleFavorite = onToggleFavorite,
            onOpenChannelDrawer = { showChannelDrawer = true },
            onSwipeChannel = { delta -> onSwipeChannel(delta) },
            onSetShowAudioMenu = { showAudioMenu = it },
            onSetShowResolutionMenu = { showResolutionMenu = it },
            onSwitchQuality = onSwitchQuality,
            onCycleAspectRatio = ::cycleAspectRatio,
            onEnterPip = onEnterPip,
            onUnhideChannel = onUnhideChannel,
            suppressCenterControls = hudLabel != null || hudPreviewChannel != null || playerState.errorText != null || (channelSwipeToast != null && !showControls)
        )

        ChannelInfoBanner(
            visible = showInfoBanner && !showControls && !isInPipMode && !showChannelDrawer,
            channel = channel,
            channelNumber = remember(channel.id, swipeChannels) {
                val idx = swipeChannels.indexOfFirst { it.id == channel.id }
                if (idx >= 0) idx + 1 else 0
            },
            playback = playback,
            currentProgram = currentProgram,
            nextProgram = nextProgram,
            timeFmt = timeFmt
        )

        if (showChannelDrawer && !isInPipMode) {
            CategoryChannelSwitcherDrawer(
                channels = drawerChannels.ifEmpty { channels },
                currentChannel = channel,
                selectedCategory = drawerCategory,
                onSelectCategory = onSelectDrawerCategory,
                selectedLanguage = selectedLanguage,
                onSelectLanguage = onSelectLanguage,
                timeFmt = timeFmt,
                nowPlayingLookup = nowPlayingLookup,
                nextPlayingLookup = nextPlayingLookup,
                upcomingEpg = upcomingEpg,
                upcomingLookup = upcomingLookup,
                onPrefetchEpg = onPrefetchEpg,
                onPrefetchExtendedEpg = onPrefetchExtendedEpg,
                onDismiss = { showChannelDrawer = false },
                onSelectChannel = { ch ->
                    showChannelDrawer = false
                    onSelectChannel(ch)
                },
                onPlayCatchup = { ch, prog ->
                    showChannelDrawer = false
                    onPlayCatchup(ch, prog)
                }
            )
        }
    }
}

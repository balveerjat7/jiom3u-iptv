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
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.EventNote
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.AspectRatio
import androidx.compose.material.icons.filled.Audiotrack
import androidx.compose.material.icons.filled.Brightness6
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.FullscreenExit
import androidx.compose.material.icons.filled.HighQuality
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PictureInPictureAlt
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.ScreenRotation
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.filled.Subtitles
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.media3.common.util.UnstableApi
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import coil.compose.AsyncImage
import com.jiom3u.app.model.AspectRatioMode
import com.jiom3u.app.model.Channel
import com.jiom3u.app.model.EpgProgram
import com.jiom3u.app.model.JioTvQuality
import com.jiom3u.app.ui.ActivePlayback
import com.jiom3u.app.ui.components.CatchupScheduleDialog
import com.jiom3u.app.ui.theme.AccentCyan
import com.jiom3u.app.ui.theme.AccentIndigo
import com.jiom3u.app.ui.theme.AccentLive
import com.jiom3u.app.ui.theme.BgCard
import com.jiom3u.app.ui.theme.BgElevated
import com.jiom3u.app.ui.theme.BorderSubtle
import com.jiom3u.app.ui.theme.TextMuted
import com.jiom3u.app.ui.theme.TextPrimary
import com.jiom3u.app.ui.theme.TextSecondary
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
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
    drawerChannels: List<Channel>,
    previousChannel: Channel?,
    selectedLanguage: String,
    onSelectLanguage: (String) -> Unit,
    currentProgram: EpgProgram?,
    nextProgram: EpgProgram?,
    nowPlayingLookup: (Channel) -> EpgProgram?,
    nextPlayingLookup: (Channel) -> EpgProgram?,
    onPrefetchEpg: (Channel) -> Unit,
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
    onEnterPip: () -> Unit
) {
    val context = LocalContext.current
    val activity = context as? Activity
    val audioManager = remember { context.getSystemService(Context.AUDIO_SERVICE) as AudioManager }
    val maxVolume = remember { audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1) }
    val timeFmt = remember { SimpleDateFormat("hh:mm a", Locale.getDefault()) }
    val coroutineScope = rememberCoroutineScope()

    var showControls by remember { mutableStateOf(true) }
    var isLocked by remember { mutableStateOf(false) }
    var showChannelDrawer by remember { mutableStateOf(false) }
    var showResolutionMenu by remember { mutableStateOf(false) }
    var showAudioMenu by remember { mutableStateOf(false) }
    var showScheduleDialog by remember { mutableStateOf(false) }
    var schedulePrograms by remember(playback.channel.id) { mutableStateOf<List<EpgProgram>>(emptyList()) }
    var scheduleLoading by remember { mutableStateOf(false) }
    var aspectRatio by remember { mutableStateOf(defaultAspectRatio) }

    // Swipe HUD state
    var hudLabel by remember { mutableStateOf<String?>(null) }
    var hudProgress by remember { mutableFloatStateOf(0f) }
    var hudIcon by remember { mutableStateOf("volume") }
    var channelSwipeToast by remember { mutableStateOf<String?>(null) }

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

    // Neighbor channel previews for swipe
    val currentIndex = remember(channel.id, channels) { channels.indexOfFirst { it.id == channel.id } }
    val nextChannelPreview = remember(currentIndex, channels) {
        if (channels.size > 1 && currentIndex >= 0) channels[(currentIndex + 1) % channels.size] else null
    }
    val prevChannelPreview = remember(currentIndex, channels) {
        if (channels.size > 1 && currentIndex >= 0) channels[(currentIndex - 1 + channels.size) % channels.size] else null
    }

    // Enter immersive landscape when main player opens, restore system bars & portrait on minimize
    DisposableEffect(Unit) {
        activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
        activity?.window?.let { win ->
            val ctrl = WindowCompat.getInsetsController(win, win.decorView)
            ctrl.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            ctrl.hide(WindowInsetsCompat.Type.systemBars())
        }

        // Auto-return to Home inline player when phone is physically rotated upright to portrait
        // (only after device has spent a moment in landscape so tapping Expand while upright doesn't bounce back)
        var enteredAtMs = System.currentTimeMillis()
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
                val ctrl = WindowCompat.getInsetsController(win, win.decorView)
                ctrl.show(WindowInsetsCompat.Type.systemBars())
            }
        }
    }

    LaunchedEffect(showControls, showChannelDrawer, showResolutionMenu, showAudioMenu, isLocked) {
        if (showControls && !showChannelDrawer && !showResolutionMenu && !showAudioMenu) {
            delay(4800)
            showControls = false
        }
    }

    LaunchedEffect(hudLabel, hudProgress) {
        if (hudLabel != null) {
            delay(1100)
            hudLabel = null
        }
    }

    LaunchedEffect(channelSwipeToast) {
        if (channelSwipeToast != null) {
            delay(1500)
            channelSwipeToast = null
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
                    onTap = { showControls = !showControls },
                    onDoubleTap = {
                        if (!isLocked) {
                            aspectRatio = when (aspectRatio) {
                                AspectRatioMode.FIT -> AspectRatioMode.ZOOM
                                AspectRatioMode.ZOOM -> AspectRatioMode.FILL
                                AspectRatioMode.FILL -> AspectRatioMode.FIT
                            }
                        }
                    }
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
                                hudProgress = volumeFloat
                                hudLabel = "Volume ${(volumeFloat * 100).roundToInt()}%"
                            }

                            DragMode.CHANNEL_SWIPE -> {
                                change.consume()
                                hudIcon = "channel"
                                val preview = if (totalDx < 0) nextChannelPreview else prevChannelPreview
                                if (preview != null) {
                                    hudLabel = if (totalDx < 0) "Next → ${preview.name}" else "← Prev: ${preview.name}"
                                }
                            }

                            DragMode.NONE -> Unit
                        }
                    },
                    onDragEnd = {
                        if (dragMode == DragMode.CHANNEL_SWIPE && abs(totalDx) > 100f) {
                            val switched = if (totalDx < 0) onSwipeChannel(+1) else onSwipeChannel(-1)
                            if (switched != null) channelSwipeToast = switched.name
                        }
                        dragMode = DragMode.NONE
                    },
                    onDragCancel = { dragMode = DragMode.NONE }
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
                view.resizeMode = when (aspectRatio) {
                    AspectRatioMode.FIT -> AspectRatioFrameLayout.RESIZE_MODE_FIT
                    AspectRatioMode.FILL -> AspectRatioFrameLayout.RESIZE_MODE_FILL
                    AspectRatioMode.ZOOM -> AspectRatioFrameLayout.RESIZE_MODE_ZOOM
                }
            },
            modifier = Modifier.fillMaxSize()
        )

        if (playerState.isBuffering && playerState.errorText == null) {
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
                Text("Stream Unavailable", color = TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
                Spacer(Modifier.height(4.dp))
                Text(playerState.errorText!!.take(110), color = TextSecondary, fontSize = 12.sp)
                Spacer(Modifier.height(12.dp))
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

        if (hudLabel != null && !isInPipMode) {
            Row(
                modifier = Modifier
                    .align(Alignment.Center)
                    .clip(RoundedCornerShape(24.dp))
                    .background(Color.Black.copy(alpha = 0.78f))
                    .border(1.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(24.dp))
                    .padding(horizontal = 18.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (hudIcon == "channel") {
                    Text(hudLabel!!, color = AccentCyan, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                } else {
                    Icon(
                        when {
                            hudIcon == "brightness" -> Icons.Default.Brightness6
                            hudProgress <= 0.01f -> Icons.AutoMirrored.Filled.VolumeOff
                            else -> Icons.AutoMirrored.Filled.VolumeUp
                        },
                        contentDescription = null,
                        tint = AccentCyan,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(10.dp))
                    LinearProgressIndicator(
                        progress = { hudProgress },
                        modifier = Modifier.width(110.dp).height(4.dp).clip(RoundedCornerShape(2.dp)),
                        color = AccentCyan,
                        trackColor = Color.White.copy(alpha = 0.25f)
                    )
                    Spacer(Modifier.width(10.dp))
                    Text(hudLabel!!, color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Medium)
                }
            }
        }

        if (channelSwipeToast != null && hudLabel == null && !isInPipMode) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 24.dp)
                    .clip(RoundedCornerShape(20.dp))
                    .background(Color.Black.copy(alpha = 0.75f))
                    .border(1.dp, AccentCyan.copy(alpha = 0.5f), RoundedCornerShape(20.dp))
                    .padding(horizontal = 16.dp, vertical = 6.dp)
            ) {
                Text(channelSwipeToast!!, color = Color.White, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold)
            }
        }

        AnimatedVisibility(
            visible = showControls && !isInPipMode,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.fillMaxSize()
        ) {
            if (isLocked) {
                Box(modifier = Modifier.fillMaxSize()) {
                    IconButton(
                        onClick = { isLocked = false },
                        modifier = Modifier
                            .align(Alignment.CenterStart)
                            .padding(20.dp)
                            .clip(CircleShape)
                            .background(Color.Black.copy(alpha = 0.65f))
                    ) {
                        Icon(Icons.Default.Lock, contentDescription = "Unlock", tint = AccentCyan)
                    }
                }
            } else {
                Box(modifier = Modifier.fillMaxSize()) {
                    // Top Bar
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0.88f), Color.Transparent)))
                            .padding(horizontal = 10.dp, vertical = 10.dp)
                            .align(Alignment.TopCenter),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(onClick = onMinimize) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Minimize to Home", tint = Color.White)
                        }
                        if (channel.logoUrl.isNotBlank()) {
                            AsyncImage(
                                model = channel.logoUrl,
                                contentDescription = channel.name,
                                contentScale = ContentScale.Fit,
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(Color.White.copy(alpha = 0.1f))
                                    .padding(3.dp)
                            )
                            Spacer(Modifier.width(10.dp))
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                channel.name,
                                color = Color.White,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(4.dp))
                                        .background(if (playback.catchupTitle != null) AccentCyan else AccentLive)
                                        .padding(horizontal = 5.dp, vertical = 1.dp)
                                ) {
                                    Text(
                                        if (playback.catchupTitle != null) "CATCH-UP" else "LIVE",
                                        color = if (playback.catchupTitle != null) Color.Black else Color.White,
                                        fontSize = 9.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                                Text(
                                    playback.catchupTitle ?: currentProgram?.title ?: channel.group,
                                    color = TextSecondary,
                                    fontSize = 12.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        if (previousChannel != null) {
                            IconButton(onClick = onRecallLastChannel) {
                                Icon(Icons.Default.History, contentDescription = "Previous watched channel", tint = AccentCyan)
                            }
                        }
                        IconButton(
                            onClick = {
                                showScheduleDialog = true
                                scheduleLoading = true
                                coroutineScope.launch {
                                    schedulePrograms = onLoadSchedule(channel, 0)
                                    scheduleLoading = false
                                }
                            }
                        ) {
                            Icon(Icons.AutoMirrored.Filled.EventNote, contentDescription = "Channel guide", tint = Color.White)
                        }
                        IconButton(onClick = { onEditChannel(channel) }) {
                            Icon(Icons.Default.Edit, contentDescription = "Channel settings", tint = Color.White)
                        }
                        IconButton(onClick = { onToggleFavorite(channel) }) {
                            Icon(
                                if (channel.isFavorite) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                                contentDescription = "Favorite",
                                tint = if (channel.isFavorite) AccentLive else Color.White
                            )
                        }
                        IconButton(onClick = { showChannelDrawer = true }) {
                            Icon(Icons.AutoMirrored.Filled.List, contentDescription = "Channels", tint = Color.White)
                        }
                    }

                    // Center Prev / Play-Pause / Next
                    Row(
                        modifier = Modifier.align(Alignment.Center),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(26.dp)
                    ) {
                        IconButton(
                            onClick = { onSwipeChannel(-1) },
                            modifier = Modifier.size(48.dp).clip(CircleShape).background(Color.Black.copy(alpha = 0.5f))
                        ) {
                            Icon(Icons.Default.SkipPrevious, contentDescription = "Previous channel", tint = Color.White, modifier = Modifier.size(28.dp))
                        }
                        IconButton(
                            onClick = { playerState.togglePlayPause() },
                            modifier = Modifier.size(64.dp).clip(CircleShape).background(Color.Black.copy(alpha = 0.6f))
                        ) {
                            Icon(
                                if (playerState.isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                                contentDescription = "Play/Pause",
                                tint = Color.White,
                                modifier = Modifier.size(36.dp)
                            )
                        }
                        IconButton(
                            onClick = { onSwipeChannel(+1) },
                            modifier = Modifier.size(48.dp).clip(CircleShape).background(Color.Black.copy(alpha = 0.5f))
                        ) {
                            Icon(Icons.Default.SkipNext, contentDescription = "Next channel", tint = Color.White, modifier = Modifier.size(28.dp))
                        }
                    }

                    // Bottom Bar + Live Guide
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.9f))))
                            .padding(horizontal = 14.dp, vertical = 10.dp)
                            .align(Alignment.BottomCenter)
                    ) {
                        if (currentProgram != null && playback.catchupTitle == null) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    "Now: ${currentProgram.title}",
                                    color = Color.White,
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.Medium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    "${timeFmt.format(Date(currentProgram.startMs))}–${timeFmt.format(Date(currentProgram.endMs))}",
                                    color = AccentCyan,
                                    fontSize = 10.5.sp
                                )
                            }
                            Spacer(Modifier.height(3.dp))
                            LinearProgressIndicator(
                                progress = { currentProgram.progressAt(System.currentTimeMillis()) },
                                modifier = Modifier.fillMaxWidth().height(3.dp).clip(RoundedCornerShape(2.dp)),
                                color = AccentCyan,
                                trackColor = Color.White.copy(alpha = 0.25f)
                            )
                            if (nextProgram != null) {
                                Spacer(Modifier.height(3.dp))
                                Text(
                                    "Next (${timeFmt.format(Date(nextProgram.startMs))}): ${nextProgram.title}",
                                    color = TextSecondary,
                                    fontSize = 10.5.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Spacer(Modifier.height(6.dp))
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                IconButton(onClick = { isLocked = true }) {
                                    Icon(Icons.Default.LockOpen, contentDescription = "Lock", tint = Color.White, modifier = Modifier.size(20.dp))
                                }
                                IconButton(onClick = { playerState.retry() }) {
                                    Icon(Icons.Default.Refresh, contentDescription = "Reload", tint = Color.White, modifier = Modifier.size(20.dp))
                                }
                                IconButton(onClick = { playerState.toggleMute() }) {
                                    Icon(
                                        if (playerState.isMuted) Icons.AutoMirrored.Filled.VolumeOff else Icons.AutoMirrored.Filled.VolumeUp,
                                        contentDescription = "Mute",
                                        tint = if (playerState.isMuted) AccentLive else Color.White,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }

                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                                // Audio / Subtitles Selector
                                Box {
                                    Row(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(14.dp))
                                            .background(Color.White.copy(alpha = 0.14f))
                                            .clickable { showAudioMenu = true }
                                            .padding(horizontal = 9.dp, vertical = 5.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(Icons.Default.Audiotrack, contentDescription = null, tint = AccentCyan, modifier = Modifier.size(15.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text(
                                            if (playerState.subtitleTracks.isNotEmpty()) "Audio / CC" else "Audio",
                                            color = Color.White,
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Medium
                                        )
                                    }
                                    DropdownMenu(
                                        expanded = showAudioMenu,
                                        onDismissRequest = { showAudioMenu = false },
                                        modifier = Modifier.background(BgCard)
                                    ) {
                                        DropdownMenuItem(
                                            text = { Text(if (playerState.isMuted) "Unmute Audio" else "Mute Audio", color = if (playerState.isMuted) AccentCyan else TextPrimary) },
                                            leadingIcon = {
                                                Icon(
                                                    if (playerState.isMuted) Icons.AutoMirrored.Filled.VolumeUp else Icons.AutoMirrored.Filled.VolumeOff,
                                                    contentDescription = null,
                                                    tint = AccentCyan,
                                                    modifier = Modifier.size(18.dp)
                                                )
                                            },
                                            onClick = { playerState.toggleMute(); showAudioMenu = false }
                                        )
                                        HorizontalDivider(color = BorderSubtle)
                                        DropdownMenuItem(
                                            text = { Text("Auto (Default)", color = if (playerState.selectedAudioId == null) AccentCyan else TextPrimary) },
                                            trailingIcon = {
                                                if (playerState.selectedAudioId == null) Icon(Icons.Default.Check, null, tint = AccentCyan, modifier = Modifier.size(16.dp))
                                            },
                                            onClick = { playerState.selectAudioAuto(); showAudioMenu = false }
                                        )
                                        if (playerState.audioTracks.isEmpty()) {
                                            DropdownMenuItem(enabled = false, text = { Text("Single default audio stream", color = TextMuted, fontSize = 12.sp) }, onClick = {})
                                        } else {
                                            playerState.audioTracks.forEach { track ->
                                                val chosen = playerState.selectedAudioId == track.id || (playerState.selectedAudioId == null && track.isSelected)
                                                DropdownMenuItem(
                                                    text = { Text(track.label, color = if (chosen) AccentCyan else TextPrimary) },
                                                    trailingIcon = { if (chosen) Icon(Icons.Default.Check, null, tint = AccentCyan, modifier = Modifier.size(16.dp)) },
                                                    onClick = { playerState.selectAudio(track); showAudioMenu = false }
                                                )
                                            }
                                        }
                                        if (playerState.subtitleTracks.isNotEmpty()) {
                                            HorizontalDivider(color = BorderSubtle)
                                            DropdownMenuItem(
                                                enabled = false,
                                                leadingIcon = { Icon(Icons.Default.Subtitles, null, tint = AccentIndigo, modifier = Modifier.size(16.dp)) },
                                                text = { Text("Subtitles / CC", color = AccentIndigo, fontSize = 11.sp, fontWeight = FontWeight.Bold) },
                                                onClick = {}
                                            )
                                            DropdownMenuItem(
                                                text = { Text("Off", color = if (playerState.selectedSubtitleId == "OFF") AccentCyan else TextPrimary) },
                                                trailingIcon = {
                                                    if (playerState.selectedSubtitleId == "OFF") Icon(Icons.Default.Check, null, tint = AccentCyan, modifier = Modifier.size(16.dp))
                                                },
                                                onClick = { playerState.disableSubtitles(); showAudioMenu = false }
                                            )
                                            playerState.subtitleTracks.forEach { st ->
                                                val chosen = playerState.selectedSubtitleId == st.id
                                                DropdownMenuItem(
                                                    text = { Text(st.label, color = if (chosen) AccentCyan else TextPrimary) },
                                                    trailingIcon = { if (chosen) Icon(Icons.Default.Check, null, tint = AccentCyan, modifier = Modifier.size(16.dp)) },
                                                    onClick = { playerState.selectSubtitle(st); showAudioMenu = false }
                                                )
                                            }
                                        }
                                    }
                                }

                                // Resolution / Quality Selector
                                Box {
                                    val resLabel = when {
                                        playerState.selectedVideoId != null -> playerState.videoTracks.firstOrNull { it.id == playerState.selectedVideoId }?.let { "${it.height}p" } ?: "Auto"
                                        playerState.activeVideoHeight > 0 -> "${playerState.activeVideoHeight}p"
                                        else -> playback.quality.label
                                    }
                                    Row(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(14.dp))
                                            .background(Color.White.copy(alpha = 0.14f))
                                            .clickable { showResolutionMenu = true }
                                            .padding(horizontal = 9.dp, vertical = 5.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(Icons.Default.HighQuality, contentDescription = null, tint = AccentCyan, modifier = Modifier.size(15.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text(resLabel, color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Medium)
                                    }
                                    DropdownMenu(
                                        expanded = showResolutionMenu,
                                        onDismissRequest = { showResolutionMenu = false },
                                        modifier = Modifier.background(BgCard)
                                    ) {
                                        DropdownMenuItem(
                                            text = { Text("Auto (Adaptive)", color = if (playerState.selectedVideoId == null) AccentCyan else TextPrimary) },
                                            trailingIcon = { if (playerState.selectedVideoId == null) Icon(Icons.Default.Check, null, tint = AccentCyan, modifier = Modifier.size(16.dp)) },
                                            onClick = { playerState.selectVideoAuto(); showResolutionMenu = false }
                                        )
                                        playerState.videoTracks.forEach { vt ->
                                            val chosen = playerState.selectedVideoId == vt.id
                                            DropdownMenuItem(
                                                text = { Text(vt.label, color = if (chosen) AccentCyan else TextPrimary) },
                                                trailingIcon = { if (chosen) Icon(Icons.Default.Check, null, tint = AccentCyan, modifier = Modifier.size(16.dp)) },
                                                onClick = { playerState.selectVideo(vt); showResolutionMenu = false }
                                            )
                                        }
                                        if (channel.isJioChannel) {
                                            HorizontalDivider(color = BorderSubtle)
                                            DropdownMenuItem(
                                                enabled = false,
                                                text = { Text("JioTV Server Stream", color = AccentIndigo, fontSize = 11.sp, fontWeight = FontWeight.Bold) },
                                                onClick = {}
                                            )
                                            JioTvQuality.entries.forEach { q ->
                                                val chosen = playback.quality == q
                                                DropdownMenuItem(
                                                    text = { Text(q.label, color = if (chosen) AccentCyan else TextPrimary) },
                                                    trailingIcon = { if (chosen) Icon(Icons.Default.Check, null, tint = AccentCyan, modifier = Modifier.size(16.dp)) },
                                                    onClick = { playerState.selectedVideoId = null; showResolutionMenu = false; onSwitchQuality(q) }
                                                )
                                            }
                                        }
                                    }
                                }

                                Row(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(Color.White.copy(alpha = 0.12f))
                                        .clickable {
                                            aspectRatio = when (aspectRatio) {
                                                AspectRatioMode.FIT -> AspectRatioMode.ZOOM
                                                AspectRatioMode.ZOOM -> AspectRatioMode.FILL
                                                AspectRatioMode.FILL -> AspectRatioMode.FIT
                                            }
                                        }
                                        .padding(horizontal = 8.dp, vertical = 5.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(Icons.Default.AspectRatio, contentDescription = null, tint = Color.White, modifier = Modifier.size(15.dp))
                                    Spacer(Modifier.width(3.dp))
                                    Text(aspectRatio.label, color = Color.White, fontSize = 10.5.sp)
                                }
                                IconButton(onClick = onMinimize, modifier = Modifier.size(34.dp)) {
                                    Icon(Icons.Default.ScreenRotation, contentDescription = "Portrait Home Player", tint = Color.White, modifier = Modifier.size(19.dp))
                                }
                                IconButton(onClick = onEnterPip, modifier = Modifier.size(34.dp)) {
                                    Icon(Icons.Default.PictureInPictureAlt, contentDescription = "PiP", tint = Color.White, modifier = Modifier.size(19.dp))
                                }
                                IconButton(onClick = onMinimize, modifier = Modifier.size(34.dp)) {
                                    Icon(Icons.Default.FullscreenExit, contentDescription = "Shrink to Home", tint = AccentCyan, modifier = Modifier.size(22.dp))
                                }
                            }
                        }
                    }
                }
            }
        }

        if (showChannelDrawer && !isInPipMode) {
            CategoryChannelSwitcherDrawer(
                channels = drawerChannels.ifEmpty { channels },
                currentChannel = channel,
                selectedLanguage = selectedLanguage,
                onSelectLanguage = onSelectLanguage,
                timeFmt = timeFmt,
                nowPlayingLookup = nowPlayingLookup,
                nextPlayingLookup = nextPlayingLookup,
                onPrefetchEpg = onPrefetchEpg,
                onDismiss = { showChannelDrawer = false },
                onSelectChannel = { ch ->
                    showChannelDrawer = false
                    onSelectChannel(ch)
                }
            )
        }

        if (showScheduleDialog && !isInPipMode) {
            CatchupScheduleDialog(
                channel = channel,
                programs = schedulePrograms,
                loading = scheduleLoading,
                onDismiss = { showScheduleDialog = false },
                onPlayCatchup = { prog -> onPlayCatchup(channel, prog) }
            )
        }
    }
}

@Composable
private fun CategoryChannelSwitcherDrawer(
    channels: List<Channel>,
    currentChannel: Channel,
    selectedLanguage: String,
    onSelectLanguage: (String) -> Unit,
    timeFmt: SimpleDateFormat,
    nowPlayingLookup: (Channel) -> EpgProgram?,
    nextPlayingLookup: (Channel) -> EpgProgram?,
    onPrefetchEpg: (Channel) -> Unit,
    onDismiss: () -> Unit,
    onSelectChannel: (Channel) -> Unit
) {
    var drawerSearch by remember { mutableStateOf("") }
    val languages = remember(channels) {
        val langs = channels.map { it.language }.filter { it.isNotBlank() }.distinct().sorted()
        listOf("All") + langs
    }
    val effectiveLanguage = if (languages.any { it.equals(selectedLanguage, ignoreCase = true) }) selectedLanguage else "All"
    val langFilteredChannels = remember(channels, effectiveLanguage, drawerSearch) {
        val q = drawerSearch.trim()
        channels.filter { ch ->
            (effectiveLanguage == "All" || ch.language.equals(effectiveLanguage, ignoreCase = true)) &&
                (q.isBlank() || ch.name.contains(q, ignoreCase = true) || ch.group.contains(q, ignoreCase = true))
        }
    }
    val categories = remember(langFilteredChannels) {
        val groups = langFilteredChannels.map { it.group }.filter { it.isNotBlank() }.distinct().sorted()
        val hasFavs = langFilteredChannels.any { it.isFavorite }
        buildList {
            add("All")
            if (hasFavs) add("Favorites")
            addAll(groups)
        }
    }
    val initialPage = remember(categories, currentChannel.group) {
        val idx = categories.indexOf(currentChannel.group)
        if (idx >= 0) idx else 0
    }
    val pagerState = rememberPagerState(initialPage = initialPage.coerceIn(0, (categories.size - 1).coerceAtLeast(0))) {
        categories.size
    }
    val chipListState = rememberLazyListState()
    val scope = rememberCoroutineScope()
    var showLangMenu by remember { mutableStateOf(false) }

    LaunchedEffect(effectiveLanguage) {
        val target = categories.indexOf(currentChannel.group).takeIf { it >= 0 } ?: 0
        pagerState.scrollToPage(target.coerceIn(0, (categories.size - 1).coerceAtLeast(0)))
    }

    LaunchedEffect(pagerState.currentPage, categories.size) {
        val safePage = pagerState.currentPage.coerceIn(0, (categories.size - 1).coerceAtLeast(0))
        chipListState.animateScrollToItem(safePage)
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.52f))
            .clickable { onDismiss() }
    ) {
        Column(
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .fillMaxHeight()
                .width(340.dp)
                .background(BgCard.copy(alpha = 0.97f))
                .border(1.dp, BorderSubtle)
                .clickable(enabled = false) {}
                .padding(top = 12.dp, bottom = 8.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Switch Channel", color = TextPrimary, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                    Text("Swipe left/right for categories", color = TextMuted, fontSize = 10.5.sp)
                }
                if (languages.size > 1) {
                    Box {
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(14.dp))
                                .background(AccentIndigo.copy(alpha = 0.2f))
                                .border(1.dp, AccentIndigo.copy(alpha = 0.45f), RoundedCornerShape(14.dp))
                                .clickable { showLangMenu = true }
                                .padding(horizontal = 9.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                if (effectiveLanguage == "All") "All Lang" else effectiveLanguage,
                                color = AccentIndigo,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1
                            )
                        }
                        DropdownMenu(
                            expanded = showLangMenu,
                            onDismissRequest = { showLangMenu = false },
                            modifier = Modifier.background(BgCard)
                        ) {
                            languages.forEach { lang ->
                                val chosen = lang.equals(effectiveLanguage, ignoreCase = true)
                                DropdownMenuItem(
                                    text = { Text(if (lang == "All") "All Languages" else lang, color = if (chosen) AccentCyan else TextPrimary) },
                                    trailingIcon = { if (chosen) Icon(Icons.Default.Check, null, tint = AccentCyan, modifier = Modifier.size(16.dp)) },
                                    onClick = { showLangMenu = false; onSelectLanguage(lang) }
                                )
                            }
                        }
                    }
                    Spacer(Modifier.width(4.dp))
                }
                IconButton(onClick = onDismiss, modifier = Modifier.size(32.dp)) {
                    Icon(Icons.Default.Close, contentDescription = "Close", tint = TextSecondary, modifier = Modifier.size(18.dp))
                }
            }

            OutlinedTextField(
                value = drawerSearch,
                onValueChange = { drawerSearch = it },
                placeholder = { Text("Search channel...", fontSize = 11.5.sp) },
                singleLine = true,
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, tint = TextMuted, modifier = Modifier.size(16.dp)) },
                trailingIcon = {
                    if (drawerSearch.isNotEmpty()) {
                        IconButton(onClick = { drawerSearch = "" }, modifier = Modifier.size(28.dp)) {
                            Icon(Icons.Default.Close, contentDescription = "Clear", tint = TextMuted, modifier = Modifier.size(15.dp))
                        }
                    }
                },
                shape = RoundedCornerShape(10.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = BgElevated,
                    unfocusedContainerColor = BgElevated,
                    focusedBorderColor = AccentCyan,
                    unfocusedBorderColor = BorderSubtle
                ),
                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp)
            )

            LazyRow(
                state = chipListState,
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                items(categories.size) { index ->
                    val cat = categories[index]
                    val selected = pagerState.currentPage == index
                    FilterChip(
                        selected = selected,
                        onClick = { scope.launch { pagerState.animateScrollToPage(index) } },
                        label = { Text(cat, fontSize = 11.sp, maxLines = 1) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = AccentCyan.copy(alpha = 0.24f),
                            selectedLabelColor = AccentCyan
                        )
                    )
                }
            }

            HorizontalDivider(color = BorderSubtle.copy(alpha = 0.7f))

            HorizontalPager(
                state = pagerState,
                modifier = Modifier.weight(1f).fillMaxWidth()
            ) { page ->
                val catName = categories.getOrElse(page) { "All" }
                val pageChannels = remember(langFilteredChannels, catName) {
                    when (catName) {
                        "All" -> langFilteredChannels
                        "Favorites" -> langFilteredChannels.filter { it.isFavorite }
                        else -> langFilteredChannels.filter { it.group == catName }
                    }
                }
                if (pageChannels.isEmpty()) {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Text("No channels in $catName", color = TextMuted, fontSize = 12.sp)
                    }
                } else {
                    LazyColumn(
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(7.dp),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        items(pageChannels, key = { "${catName}_${it.id}" }) { ch ->
                            val selected = ch.id == currentChannel.id
                            val nowProg = nowPlayingLookup(ch)
                            val nextProg = nextPlayingLookup(ch)
                            LaunchedEffect(ch.id, nowProg == null) {
                                if (nowProg == null && ch.isJioChannel) {
                                    onPrefetchEpg(ch)
                                }
                            }
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(11.dp))
                                    .background(if (selected) AccentCyan.copy(alpha = 0.16f) else BgElevated.copy(alpha = 0.65f))
                                    .border(
                                        1.dp,
                                        if (selected) AccentCyan.copy(alpha = 0.55f) else BorderSubtle.copy(alpha = 0.6f),
                                        RoundedCornerShape(11.dp)
                                    )
                                    .clickable { onSelectChannel(ch) }
                                    .padding(horizontal = 9.dp, vertical = 8.dp)
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    AsyncImage(
                                        model = ch.logoUrl,
                                        contentDescription = ch.name,
                                        contentScale = ContentScale.Fit,
                                        modifier = Modifier
                                            .size(32.dp)
                                            .clip(RoundedCornerShape(6.dp))
                                            .background(Color.White.copy(alpha = 0.08f))
                                            .padding(2.dp)
                                    )
                                    Spacer(Modifier.width(9.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            ch.name,
                                            color = if (selected) AccentCyan else TextPrimary,
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(ch.group, color = TextMuted, fontSize = 10.sp, maxLines = 1)
                                    }
                                    if (ch.isProtected) {
                                        Icon(Icons.Default.Lock, contentDescription = "Protected", tint = AccentIndigo, modifier = Modifier.size(13.dp))
                                        Spacer(Modifier.width(4.dp))
                                    }
                                    if (ch.isFavorite) {
                                        Icon(Icons.Default.Favorite, contentDescription = null, tint = AccentLive, modifier = Modifier.size(14.dp))
                                    }
                                }
                                Spacer(Modifier.height(5.dp))
                                if (nowProg != null) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(3.dp))
                                                .background(AccentLive)
                                                .padding(horizontal = 3.dp, vertical = 1.dp)
                                        ) {
                                            Text("NOW", color = Color.White, fontSize = 7.5.sp, fontWeight = FontWeight.Bold)
                                        }
                                        Text(
                                            nowProg.title,
                                            color = TextPrimary,
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Medium,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f)
                                        )
                                        Text(
                                            "${timeFmt.format(Date(nowProg.startMs))}–${timeFmt.format(Date(nowProg.endMs))}",
                                            color = AccentCyan,
                                            fontSize = 9.sp
                                        )
                                    }
                                    Spacer(Modifier.height(3.dp))
                                    LinearProgressIndicator(
                                        progress = { nowProg.progressAt(System.currentTimeMillis()) },
                                        modifier = Modifier.fillMaxWidth().height(2.5.dp).clip(RoundedCornerShape(2.dp)),
                                        color = AccentCyan,
                                        trackColor = BgCard
                                    )
                                    if (nextProg != null) {
                                        Spacer(Modifier.height(2.dp))
                                        Text(
                                            "Next • ${timeFmt.format(Date(nextProg.startMs))}: ${nextProg.title}",
                                            color = TextSecondary,
                                            fontSize = 9.5.sp,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                } else {
                                    Text(
                                        if (ch.isJioChannel) "Loading guide..." else "No guide data",
                                        color = TextMuted.copy(alpha = 0.75f),
                                        fontSize = 10.sp
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

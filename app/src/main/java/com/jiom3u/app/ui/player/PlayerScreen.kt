package com.jiom3u.app.ui.player

import android.app.Activity
import android.content.Context
import android.content.pm.ActivityInfo
import android.media.AudioManager
import android.net.Uri
import android.util.Base64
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
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AspectRatio
import androidx.compose.material.icons.filled.Brightness6
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.List
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PictureInPictureAlt
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.ScreenRotation
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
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
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.okhttp.OkHttpDataSource
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.drm.DefaultDrmSessionManager
import androidx.media3.exoplayer.drm.FrameworkMediaDrm
import androidx.media3.exoplayer.drm.HttpMediaDrmCallback
import androidx.media3.exoplayer.drm.LocalMediaDrmCallback
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import coil.compose.AsyncImage
import com.jiom3u.app.model.AspectRatioMode
import com.jiom3u.app.model.Channel
import com.jiom3u.app.model.EpgProgram
import com.jiom3u.app.model.JioTvQuality
import com.jiom3u.app.ui.ActivePlayback
import com.jiom3u.app.ui.theme.AccentCyan
import com.jiom3u.app.ui.theme.AccentLive
import com.jiom3u.app.ui.theme.BgCard
import com.jiom3u.app.ui.theme.BorderSubtle
import com.jiom3u.app.ui.theme.TextPrimary
import com.jiom3u.app.ui.theme.TextSecondary
import kotlinx.coroutines.delay
import okhttp3.OkHttpClient
import java.util.concurrent.TimeUnit

@OptIn(UnstableApi::class)
@Composable
fun PlayerScreen(
    playback: ActivePlayback,
    channels: List<Channel>,
    currentProgram: EpgProgram?,
    defaultAspectRatio: AspectRatioMode,
    autoReconnect: Boolean,
    customUserAgent: String,
    isInPipMode: Boolean,
    onBack: () -> Unit,
    onSelectChannel: (Channel) -> Unit,
    onSwitchQuality: (JioTvQuality) -> Unit,
    onToggleFavorite: (Channel) -> Unit,
    onEnterPip: () -> Unit
) {
    val context = LocalContext.current
    val activity = context as? Activity
    val audioManager = remember { context.getSystemService(Context.AUDIO_SERVICE) as AudioManager }
    val maxVolume = remember { audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1) }

    var showControls by remember { mutableStateOf(true) }
    var isLocked by remember { mutableStateOf(false) }
    var showChannelDrawer by remember { mutableStateOf(false) }
    var showQualityMenu by remember { mutableStateOf(false) }
    var isBuffering by remember { mutableStateOf(true) }
    var isPlaying by remember { mutableStateOf(true) }
    var errorText by remember { mutableStateOf<String?>(null) }
    var aspectRatio by remember { mutableStateOf(defaultAspectRatio) }
    var isLandscape by remember { mutableStateOf(true) }
    var retryToken by remember { mutableIntStateOf(0) }

    // Swipe HUD state
    var hudLabel by remember { mutableStateOf<String?>(null) }
    var hudProgress by remember { mutableFloatStateOf(0f) }
    var isVolumeHud by remember { mutableStateOf(false) }
    var currentBrightness by remember {
        mutableFloatStateOf(
            activity?.window?.attributes?.screenBrightness?.takeIf { it >= 0f } ?: 0.5f
        )
    }

    val channel = playback.channel
    val streamUrl = playback.overrideUrl ?: channel.streamUrl

    // Immersive fullscreen & landscape orientation handling
    DisposableEffect(isLandscape) {
        activity?.requestedOrientation = if (isLandscape) {
            ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
        } else {
            ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        }
        activity?.window?.let { win ->
            val ctrl = WindowCompat.getInsetsController(win, win.decorView)
            ctrl.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            ctrl.hide(WindowInsetsCompat.Type.systemBars())
        }
        onDispose { }
    }

    DisposableEffect(Unit) {
        onDispose {
            activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
            activity?.window?.let { win ->
                val ctrl = WindowCompat.getInsetsController(win, win.decorView)
                ctrl.show(WindowInsetsCompat.Type.systemBars())
            }
        }
    }

    // Auto-hide controls
    LaunchedEffect(showControls, showChannelDrawer, showQualityMenu, isLocked) {
        if (showControls && !showChannelDrawer && !showQualityMenu) {
            delay(4500)
            showControls = false
        }
    }

    // Clear swipe HUD after delay
    LaunchedEffect(hudLabel, hudProgress) {
        if (hudLabel != null) {
            delay(1200)
            hudLabel = null
        }
    }

    BackHandler {
        when {
            showChannelDrawer -> showChannelDrawer = false
            isLocked -> showControls = true
            else -> onBack()
        }
    }

    val effectiveUserAgent = channel.userAgent.ifBlank { customUserAgent }
        .ifBlank { "JioM3U-IPTV/1.0 (Android; Media3)" }

    val okHttpClient = remember {
        OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(30, TimeUnit.SECONDS)
            .followRedirects(true)
            .followSslRedirects(true)
            .build()
    }

    val exoPlayer = remember(channel.id) {
        val headers = HashMap<String, String>()
        if (channel.referer.isNotBlank()) headers["Referer"] = channel.referer
        val dataSourceFactory = OkHttpDataSource.Factory(okHttpClient)
            .setUserAgent(effectiveUserAgent)
            .setDefaultRequestProperties(headers)

        val loadControl = DefaultLoadControl.Builder()
            .setBufferDurationsMs(15_000, 60_000, 1_500, 3_000)
            .build()

        val mediaSourceFactory = DefaultMediaSourceFactory(dataSourceFactory)
        // Configure DRM callback if channel specifies ClearKey or Widevine
        if (channel.drmLicenseKey.isNotBlank()) {
            val isClearKey = channel.drmLicenseType.contains("clearkey", ignoreCase = true)
            val isWidevine = channel.drmLicenseType.contains("widevine", ignoreCase = true)
            runCatching {
                val drmManager = if (isClearKey) {
                    val jsonBytes = buildClearKeyJson(channel.drmLicenseKey).toByteArray(Charsets.UTF_8)
                    DefaultDrmSessionManager.Builder()
                        .setUuidAndExoMediaDrmProvider(C.CLEARKEY_UUID, FrameworkMediaDrm.DEFAULT_PROVIDER)
                        .build(LocalMediaDrmCallback(jsonBytes))
                } else if (isWidevine) {
                    val httpCallback = HttpMediaDrmCallback(channel.drmLicenseKey, dataSourceFactory)
                    headers.forEach { (k, v) -> httpCallback.setKeyRequestProperty(k, v) }
                    DefaultDrmSessionManager.Builder()
                        .setUuidAndExoMediaDrmProvider(C.WIDEVINE_UUID, FrameworkMediaDrm.DEFAULT_PROVIDER)
                        .build(httpCallback)
                } else null
                if (drmManager != null) {
                    mediaSourceFactory.setDrmSessionManagerProvider { drmManager }
                }
            }
        }

        ExoPlayer.Builder(context)
            .setMediaSourceFactory(mediaSourceFactory)
            .setLoadControl(loadControl)
            .build()
            .apply {
                playWhenReady = true
            }
    }

    LaunchedEffect(streamUrl, retryToken) {
        errorText = null
        isBuffering = true
        val itemBuilder = MediaItem.Builder().setUri(Uri.parse(streamUrl))
        val lower = streamUrl.lowercase()
        when {
            channel.manifestType.equals("mpd", ignoreCase = true) || lower.contains(".mpd") || lower.contains("/live/mpd/") ->
                itemBuilder.setMimeType(MimeTypes.APPLICATION_MPD)
            lower.contains(".m3u8") || lower.contains("/live/") ->
                itemBuilder.setMimeType(MimeTypes.APPLICATION_M3U8)
            lower.contains(".ism") ->
                itemBuilder.setMimeType(MimeTypes.APPLICATION_SS)
        }
        exoPlayer.setMediaItem(itemBuilder.build())
        exoPlayer.prepare()
        exoPlayer.playWhenReady = true
    }

    DisposableEffect(exoPlayer) {
        val listener = object : Player.Listener {
            override fun onPlaybackStateChanged(state: Int) {
                isBuffering = state == Player.STATE_BUFFERING
                if (state == Player.STATE_READY) {
                    errorText = null
                }
            }

            override fun onIsPlayingChanged(playing: Boolean) {
                isPlaying = playing
            }

            override fun onPlayerError(error: PlaybackException) {
                errorText = error.message ?: "Playback error (${error.errorCodeName})"
                isBuffering = false
            }
        }
        exoPlayer.addListener(listener)
        onDispose {
            exoPlayer.removeListener(listener)
            exoPlayer.release()
        }
    }

    // Auto-reconnect once after brief pause on error
    LaunchedEffect(errorText, autoReconnect) {
        if (errorText != null && autoReconnect) {
            delay(3500)
            if (errorText != null) {
                retryToken++
            }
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
            .pointerInput(isLocked) {
                if (isLocked) return@pointerInput
                detectVerticalDragGestures { change, dragAmount ->
                    val width = size.width.coerceAtLeast(1)
                    val delta = -dragAmount / size.height.coerceAtLeast(1) * 1.4f
                    if (change.position.x < width / 2f) {
                        // Left: Brightness
                        val next = (currentBrightness + delta).coerceIn(0.05f, 1f)
                        currentBrightness = next
                        activity?.window?.let { win ->
                            val lp = win.attributes
                            lp.screenBrightness = next
                            win.attributes = lp
                        }
                        isVolumeHud = false
                        hudProgress = next
                        hudLabel = "Brightness ${(next * 100).toInt()}%"
                    } else {
                        // Right: Volume
                        val cur = audioManager.getStreamVolume(AudioManager.STREAM_MUSIC).toFloat() / maxVolume
                        val next = (cur + delta).coerceIn(0f, 1f)
                        audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, (next * maxVolume).toInt(), 0)
                        isVolumeHud = true
                        hudProgress = next
                        hudLabel = "Volume ${(next * 100).toInt()}%"
                    }
                }
            }
    ) {
        AndroidView(
            factory = { ctx ->
                PlayerView(ctx).apply {
                    useController = false
                    player = exoPlayer
                    layoutParams = FrameLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.MATCH_PARENT
                    )
                    keepScreenOn = true
                }
            },
            update = { view ->
                view.player = exoPlayer
                view.resizeMode = when (aspectRatio) {
                    AspectRatioMode.FIT -> AspectRatioFrameLayout.RESIZE_MODE_FIT
                    AspectRatioMode.FILL -> AspectRatioFrameLayout.RESIZE_MODE_FILL
                    AspectRatioMode.ZOOM -> AspectRatioFrameLayout.RESIZE_MODE_ZOOM
                }
            },
            modifier = Modifier.fillMaxSize()
        )

        if (isBuffering && errorText == null) {
            CircularProgressIndicator(
                color = AccentCyan,
                strokeWidth = 3.dp,
                modifier = Modifier.align(Alignment.Center).size(46.dp)
            )
        }

        if (errorText != null && !isInPipMode) {
            Column(
                modifier = Modifier
                    .align(Alignment.Center)
                    .clip(RoundedCornerShape(14.dp))
                    .background(Color.Black.copy(alpha = 0.8f))
                    .border(1.dp, BorderSubtle, RoundedCornerShape(14.dp))
                    .padding(horizontal = 24.dp, vertical = 18.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text("Stream Unavailable", color = TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
                Spacer(Modifier.height(4.dp))
                Text(errorText!!.take(110), color = TextSecondary, fontSize = 12.sp)
                Spacer(Modifier.height(12.dp))
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(20.dp))
                        .background(AccentCyan)
                        .clickable { retryToken++ }
                        .padding(horizontal = 18.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Default.Refresh, contentDescription = null, tint = Color.Black, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Retry", color = Color.Black, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                }
            }
        }

        // Brightness / Volume Swipe HUD
        if (hudLabel != null && !isInPipMode) {
            Row(
                modifier = Modifier
                    .align(Alignment.Center)
                    .clip(RoundedCornerShape(24.dp))
                    .background(Color.Black.copy(alpha = 0.72f))
                    .padding(horizontal = 18.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    if (isVolumeHud) Icons.Default.VolumeUp else Icons.Default.Brightness6,
                    contentDescription = null,
                    tint = AccentCyan,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(Modifier.width(10.dp))
                LinearProgressIndicator(
                    progress = { hudProgress },
                    modifier = Modifier.width(100.dp).height(4.dp).clip(RoundedCornerShape(2.dp)),
                    color = AccentCyan,
                    trackColor = Color.White.copy(alpha = 0.25f)
                )
                Spacer(Modifier.width(10.dp))
                Text(hudLabel!!, color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Medium)
            }
        }

        // Overlay Controls (hidden in PiP)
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
                            .background(
                                Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0.85f), Color.Transparent))
                            )
                            .padding(horizontal = 10.dp, vertical = 12.dp)
                            .align(Alignment.TopCenter),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(onClick = onBack) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = Color.White)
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

                        if (channel.isJioChannel) {
                            Box {
                                Text(
                                    playback.quality.label,
                                    color = AccentCyan,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(Color.White.copy(alpha = 0.12f))
                                        .clickable { showQualityMenu = true }
                                        .padding(horizontal = 10.dp, vertical = 5.dp)
                                )
                                DropdownMenu(
                                    expanded = showQualityMenu,
                                    onDismissRequest = { showQualityMenu = false },
                                    modifier = Modifier.background(BgCard)
                                ) {
                                    JioTvQuality.entries.forEach { q ->
                                        DropdownMenuItem(
                                            text = {
                                                Text(
                                                    q.label,
                                                    color = if (q == playback.quality) AccentCyan else TextPrimary
                                                )
                                            },
                                            onClick = {
                                                showQualityMenu = false
                                                onSwitchQuality(q)
                                            }
                                        )
                                    }
                                }
                            }
                        }

                        IconButton(onClick = { onToggleFavorite(channel) }) {
                            Icon(
                                if (channel.isFavorite) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                                contentDescription = "Favorite",
                                tint = if (channel.isFavorite) AccentLive else Color.White
                            )
                        }
                        IconButton(onClick = { showChannelDrawer = true }) {
                            Icon(Icons.Default.List, contentDescription = "Channels", tint = Color.White)
                        }
                    }

                    // Center Play/Pause
                    IconButton(
                        onClick = {
                            if (exoPlayer.isPlaying) exoPlayer.pause() else exoPlayer.play()
                        },
                        modifier = Modifier
                            .align(Alignment.Center)
                            .size(64.dp)
                            .clip(CircleShape)
                            .background(Color.Black.copy(alpha = 0.55f))
                    ) {
                        Icon(
                            if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                            contentDescription = "Play/Pause",
                            tint = Color.White,
                            modifier = Modifier.size(36.dp)
                        )
                    }

                    // Bottom Bar
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(
                                Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.85f)))
                            )
                            .padding(horizontal = 14.dp, vertical = 10.dp)
                            .align(Alignment.BottomCenter)
                    ) {
                        if (currentProgram != null && playback.catchupTitle == null) {
                            LinearProgressIndicator(
                                progress = { currentProgram.progressAt(System.currentTimeMillis()) },
                                modifier = Modifier.fillMaxWidth().height(3.dp).clip(RoundedCornerShape(2.dp)),
                                color = AccentCyan,
                                trackColor = Color.White.copy(alpha = 0.25f)
                            )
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
                                IconButton(onClick = { retryToken++ }) {
                                    Icon(Icons.Default.Refresh, contentDescription = "Reload", tint = Color.White, modifier = Modifier.size(20.dp))
                                }
                            }
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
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
                                        .padding(horizontal = 10.dp, vertical = 5.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(Icons.Default.AspectRatio, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text(aspectRatio.label, color = Color.White, fontSize = 11.sp)
                                }
                                IconButton(onClick = { isLandscape = !isLandscape }) {
                                    Icon(Icons.Default.ScreenRotation, contentDescription = "Rotate", tint = Color.White, modifier = Modifier.size(20.dp))
                                }
                                IconButton(onClick = onEnterPip) {
                                    Icon(Icons.Default.PictureInPictureAlt, contentDescription = "PiP", tint = Color.White, modifier = Modifier.size(20.dp))
                                }
                            }
                        }
                    }
                }
            }
        }

        // Slide-over quick channel switcher drawer
        if (showChannelDrawer && !isInPipMode) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.45f))
                    .clickable { showChannelDrawer = false }
            ) {
                Column(
                    modifier = Modifier
                        .align(Alignment.CenterEnd)
                        .fillMaxHeight()
                        .width(280.dp)
                        .background(BgCard.copy(alpha = 0.96f))
                        .clickable(enabled = false) {}
                        .padding(12.dp)
                ) {
                    Text("Switch Channel", color = TextPrimary, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(8.dp))
                    LazyColumn(
                        contentPadding = PaddingValues(vertical = 4.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        items(channels.take(120), key = { it.id }) { ch ->
                            val selected = ch.id == channel.id
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(if (selected) AccentCyan.copy(alpha = 0.18f) else Color.Transparent)
                                    .clickable {
                                        showChannelDrawer = false
                                        onSelectChannel(ch)
                                    }
                                    .padding(horizontal = 8.dp, vertical = 7.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                AsyncImage(
                                    model = ch.logoUrl,
                                    contentDescription = ch.name,
                                    contentScale = ContentScale.Fit,
                                    modifier = Modifier
                                        .size(30.dp)
                                        .clip(RoundedCornerShape(6.dp))
                                        .background(Color.White.copy(alpha = 0.08f))
                                )
                                Spacer(Modifier.width(8.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        ch.name,
                                        color = if (selected) AccentCyan else TextPrimary,
                                        fontSize = 13.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(ch.group, color = TextSecondary, fontSize = 10.sp, maxLines = 1)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun buildClearKeyJson(rawKey: String): String {
    val trimmed = rawKey.trim()
    if (trimmed.startsWith("{")) return trimmed
    // Support standard kid:key hex format
    val parts = trimmed.split(",")
    val keysJson = parts.mapNotNull { entry ->
        val pair = entry.split(":")
        if (pair.size != 2) return@mapNotNull null
        val kid = hexToBase64Url(pair[0].trim())
        val key = hexToBase64Url(pair[1].trim())
        """{"kty":"oct","k":"$key","kid":"$kid"}"""
    }.joinToString(",")
    return """{"keys":[$keysJson],"type":"temporary"}"""
}

private fun hexToBase64Url(hex: String): String {
    val clean = hex.replace("-", "")
    if (clean.length % 2 != 0) return clean
    val bytes = ByteArray(clean.length / 2) { i ->
        clean.substring(i * 2, i * 2 + 2).toInt(16).toByte()
    }
    return Base64.encodeToString(bytes, Base64.URL_SAFE or Base64.NO_PADDING or Base64.NO_WRAP)
}

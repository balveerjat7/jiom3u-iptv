package com.jiom3u.app.ui.player

import android.view.ViewGroup
import android.widget.FrameLayout
import androidx.annotation.OptIn
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Audiotrack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.Headphones
import androidx.compose.material.icons.filled.HighQuality
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PictureInPictureAlt
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.util.UnstableApi
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import com.jiom3u.app.model.EpgProgram
import com.jiom3u.app.model.JioTvQuality
import com.jiom3u.app.ui.ActivePlayback
import com.jiom3u.app.ui.theme.AccentAmber
import com.jiom3u.app.ui.theme.AccentCyan
import com.jiom3u.app.ui.theme.AccentIndigo
import com.jiom3u.app.ui.theme.AccentLive
import com.jiom3u.app.ui.theme.BgCard
import com.jiom3u.app.ui.theme.BorderSubtle
import com.jiom3u.app.ui.theme.TextMuted
import com.jiom3u.app.ui.theme.TextPrimary
import com.jiom3u.app.ui.theme.TextSecondary
import kotlinx.coroutines.delay
import kotlin.math.abs

@OptIn(UnstableApi::class)
@Composable
fun HomeMiniPlayer(
    playback: ActivePlayback,
    playerState: SharedPlayerState,
    currentProgram: EpgProgram?,
    onExpand: () -> Unit,
    onClose: () -> Unit,
    onSwipeChannel: (Int) -> Unit,
    onEnterPip: () -> Unit = {},
    onUnhideChannel: (com.jiom3u.app.model.Channel) -> Unit = {},
    onToggleFavorite: (com.jiom3u.app.model.Channel) -> Unit = {},
    onSwitchQuality: (JioTvQuality) -> Unit = {},
    modifier: Modifier = Modifier
) {
    var showControls by remember { mutableStateOf(true) }
    var showAudioMenu by remember { mutableStateOf(false) }
    var showResolutionMenu by remember { mutableStateOf(false) }
    var dragDx by remember { mutableFloatStateOf(0f) }
    var lastChannelId by remember { mutableStateOf(playback.channel.id) }
    var switchBannerChannel by remember { mutableStateOf<com.jiom3u.app.model.Channel?>(null) }
    var tapPlayPauseFlash by remember { mutableStateOf<Boolean?>(null) }

    LaunchedEffect(playback.channel.id) {
        if (playback.channel.id != lastChannelId) {
            lastChannelId = playback.channel.id
            switchBannerChannel = playback.channel
            delay(1450)
            switchBannerChannel = null
        }
    }

    LaunchedEffect(tapPlayPauseFlash) {
        if (tapPlayPauseFlash != null) {
            delay(650)
            tapPlayPauseFlash = null
        }
    }

    LaunchedEffect(showControls, showAudioMenu, showResolutionMenu, playback.channel.id, playerState.isPlaying) {
        if (showControls && playerState.isPlaying && !showAudioMenu && !showResolutionMenu) {
            delay(3800)
            showControls = false
        }
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 6.dp)
            .aspectRatio(16f / 9f)
            .clip(RoundedCornerShape(14.dp))
            .background(Color.Black)
            .border(1.dp, AccentCyan.copy(alpha = 0.35f), RoundedCornerShape(14.dp))
            .pointerInput(playback.channel.id) {
                detectTapGestures(
                    onTap = {
                        val willPlay = !playerState.exoPlayer.isPlaying
                        playerState.togglePlayPause()
                        tapPlayPauseFlash = willPlay
                        showControls = true
                    },
                    onDoubleTap = { onExpand() }
                )
            }
            .pointerInput(playback.channel.id) {
                detectHorizontalDragGestures(
                    onDragStart = { dragDx = 0f },
                    onHorizontalDrag = { _, dragAmount -> dragDx += dragAmount },
                    onDragEnd = {
                        if (abs(dragDx) > 90f) {
                            onSwipeChannel(if (dragDx < 0) +1 else -1)
                        }
                        dragDx = 0f
                    }
                )
            }
    ) {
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
                view.keepScreenOn = !playerState.isAudioOnly
            },
            modifier = Modifier.fillMaxSize()
        )

        if (playerState.isAudioOnly) {
            AudioOnlySurface(
                channel = playback.channel,
                programTitle = playback.catchupTitle ?: currentProgram?.title,
                compact = true,
                onSwitchToVideo = { playerState.setAudioOnly(false) },
                modifier = Modifier.fillMaxSize()
            )
        }

        if (playerState.isBuffering && playerState.errorText == null && switchBannerChannel == null) {
            CircularProgressIndicator(
                color = AccentCyan,
                strokeWidth = 2.5.dp,
                modifier = Modifier.align(Alignment.Center).size(34.dp)
            )
        }

        if (playerState.errorText != null && switchBannerChannel == null) {
            Column(
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(horizontal = 24.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(Color(0xE00B1018))
                    .border(1.dp, BorderSubtle, RoundedCornerShape(14.dp))
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    playerState.errorText.orEmpty(),
                    color = Color.White,
                    fontSize = 11.5.sp,
                    lineHeight = 14.5.sp,
                    textAlign = TextAlign.Center,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(16.dp))
                        .background(AccentCyan)
                        .clickable { playerState.retry() }
                        .padding(horizontal = 14.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Default.Refresh, contentDescription = "Retry", tint = Color.Black, modifier = Modifier.size(15.dp))
                    Spacer(Modifier.width(5.dp))
                    Text("Retry", color = Color.Black, fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                }
            }
        }

        switchBannerChannel?.let { ch ->
            ChannelSwitchBanner(
                channel = ch,
                directionLabel = "SWITCHING",
                compact = true,
                modifier = Modifier.align(Alignment.Center)
            )
        }

        AnimatedVisibility(
            visible = tapPlayPauseFlash != null,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.align(Alignment.Center)
        ) {
            Box(
                modifier = Modifier
                    .size(52.dp)
                    .clip(CircleShape)
                    .background(Color(0xD90B1018))
                    .border(1.dp, AccentCyan.copy(alpha = 0.55f), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    if (tapPlayPauseFlash == true) Icons.Default.PlayArrow else Icons.Default.Pause,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(28.dp)
                )
            }
        }

        AnimatedVisibility(
            visible = showControls,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.fillMaxSize()
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                // Top compact bar
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            Brush.verticalGradient(
                                listOf(
                                    Color.Black.copy(alpha = 0.9f),
                                    Color.Black.copy(alpha = 0.55f),
                                    Color.Transparent
                                )
                            )
                        )
                        .padding(start = 10.dp, end = 4.dp, top = 6.dp, bottom = 8.dp)
                        .align(Alignment.TopCenter),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(4.dp))
                            .background(if (playback.catchupTitle != null) AccentCyan else AccentLive)
                            .padding(horizontal = 5.dp, vertical = 2.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            if (playback.catchupTitle != null) "CATCH-UP" else "LIVE",
                            color = if (playback.catchupTitle != null) Color.Black else Color.White,
                            fontSize = 8.sp,
                            lineHeight = 9.sp,
                            fontWeight = FontWeight.ExtraBold,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                    if (!playerState.activeDataLimitLabel.isNullOrBlank() && !playerState.isAudioOnly) {
                        Spacer(Modifier.width(4.dp))
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(4.dp))
                                .background(Color.Black.copy(alpha = 0.6f))
                                .border(0.6.dp, AccentCyan.copy(alpha = 0.6f), RoundedCornerShape(4.dp))
                                .padding(horizontal = 4.dp, vertical = 1.dp)
                        ) {
                            Text("SAVER", color = AccentCyan, fontSize = 7.5.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                    if (playback.channel.isHidden) {
                        Spacer(Modifier.width(4.dp))
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(4.dp))
                                .background(AccentAmber.copy(alpha = 0.22f))
                                .border(0.7.dp, AccentAmber, RoundedCornerShape(4.dp))
                                .clickable { onUnhideChannel(playback.channel) }
                                .padding(horizontal = 5.dp, vertical = 1.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Text("HIDDEN • UNHIDE", color = AccentAmber, fontSize = 7.5.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                    Spacer(Modifier.width(6.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            playback.channel.name,
                            color = Color.White,
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        val subtitle = playback.catchupTitle ?: currentProgram?.title
                        if (!subtitle.isNullOrBlank()) {
                            Text(
                                subtitle,
                                color = Color.White.copy(alpha = 0.78f),
                                fontSize = 10.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    IconButton(onClick = { onToggleFavorite(playback.channel) }, modifier = Modifier.size(30.dp)) {
                        Icon(
                            if (playback.channel.isFavorite) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                            contentDescription = "Favorite",
                            tint = if (playback.channel.isFavorite) AccentLive else Color.White,
                            modifier = Modifier.size(17.dp)
                        )
                    }
                    IconButton(onClick = onClose, modifier = Modifier.size(30.dp)) {
                        Icon(Icons.Default.Close, contentDescription = "Close player", tint = Color.White, modifier = Modifier.size(18.dp))
                    }
                }

                // Bottom bar with Mute + Audio Track + PiP + Fullscreen expand buttons
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.85f))))
                        .padding(horizontal = 8.dp, vertical = 4.dp)
                        .align(Alignment.BottomCenter)
                ) {
                    if (currentProgram != null && playback.catchupTitle == null) {
                        LinearProgressIndicator(
                            progress = { currentProgram.progressAt(System.currentTimeMillis()) },
                            modifier = Modifier.fillMaxWidth().height(2.5.dp).clip(RoundedCornerShape(2.dp)),
                            color = AccentCyan,
                            trackColor = Color.White.copy(alpha = 0.25f)
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            IconButton(onClick = { playerState.toggleMute() }, modifier = Modifier.size(32.dp)) {
                                Icon(
                                    if (playerState.isMuted) Icons.AutoMirrored.Filled.VolumeOff else Icons.AutoMirrored.Filled.VolumeUp,
                                    contentDescription = "Mute",
                                    tint = if (playerState.isMuted) AccentLive else Color.White,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            Box {
                                IconButton(
                                    onClick = { showAudioMenu = true },
                                    modifier = Modifier.size(32.dp)
                                ) {
                                    Icon(
                                        Icons.Default.Audiotrack,
                                        contentDescription = "Audio track",
                                        tint = if (playerState.selectedAudioId != null) AccentCyan else Color.White,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                                DropdownMenu(
                                    expanded = showAudioMenu,
                                    onDismissRequest = { showAudioMenu = false },
                                    modifier = Modifier.background(BgCard)
                                ) {
                                    DropdownMenuItem(
                                        text = {
                                            Text(
                                                if (playerState.isMuted) "Unmute Audio" else "Mute Audio",
                                                color = TextPrimary,
                                                fontSize = 13.sp
                                            )
                                        },
                                        leadingIcon = {
                                            Icon(
                                                if (playerState.isMuted) Icons.AutoMirrored.Filled.VolumeUp else Icons.AutoMirrored.Filled.VolumeOff,
                                                contentDescription = null,
                                                tint = if (playerState.isMuted) AccentCyan else TextSecondary,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        },
                                        onClick = {
                                            playerState.toggleMute()
                                            showAudioMenu = false
                                        }
                                    )
                                    HorizontalDivider(color = BorderSubtle)
                                    DropdownMenuItem(
                                        text = {
                                            Text(
                                                "Auto (Default)",
                                                color = if (playerState.selectedAudioId == null) AccentCyan else TextPrimary,
                                                fontSize = 13.sp,
                                                fontWeight = if (playerState.selectedAudioId == null) FontWeight.SemiBold else FontWeight.Normal
                                            )
                                        },
                                        trailingIcon = {
                                            if (playerState.selectedAudioId == null) {
                                                Icon(Icons.Default.Check, contentDescription = null, tint = AccentCyan, modifier = Modifier.size(16.dp))
                                            }
                                        },
                                        onClick = {
                                            playerState.selectAudioAuto()
                                            showAudioMenu = false
                                        }
                                    )
                                    if (playerState.audioTracks.isEmpty()) {
                                        DropdownMenuItem(
                                            text = { Text("No extra audio tracks", color = TextMuted, fontSize = 12.sp) },
                                            enabled = false,
                                            onClick = { }
                                        )
                                    } else {
                                        playerState.audioTracks.forEach { track ->
                                            val isSelected = playerState.selectedAudioId == track.id
                                            DropdownMenuItem(
                                                text = {
                                                    Text(
                                                        track.label,
                                                        color = if (isSelected) AccentCyan else TextPrimary,
                                                        fontSize = 13.sp,
                                                        fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                },
                                                trailingIcon = {
                                                    if (isSelected) {
                                                        Icon(Icons.Default.Check, contentDescription = null, tint = AccentCyan, modifier = Modifier.size(16.dp))
                                                    }
                                                },
                                                onClick = {
                                                    playerState.selectAudio(track)
                                                    showAudioMenu = false
                                                }
                                            )
                                        }
                                    }
                                }
                            }
                            IconButton(
                                onClick = { playerState.toggleAudioOnly() },
                                modifier = Modifier.size(32.dp)
                            ) {
                                Icon(
                                    Icons.Default.Headphones,
                                    contentDescription = "Audio-only mode",
                                    tint = if (playerState.isAudioOnly) AccentCyan else Color.White,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            // Resolution / Quality Selector (matches main player)
                            Box {
                                val resLabel = when {
                                    playerState.selectedVideoId != null -> playerState.videoTracks
                                        .firstOrNull { it.id == playerState.selectedVideoId }
                                        ?.let { "${it.height}p" } ?: "Auto"
                                    playerState.activeVideoHeight > 0 -> "${playerState.activeVideoHeight}p"
                                    else -> playback.quality.label
                                }
                                Row(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(Color.White.copy(alpha = 0.14f))
                                        .clickable { showResolutionMenu = true }
                                        .padding(horizontal = 7.dp, vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        Icons.Default.HighQuality,
                                        contentDescription = "Resolution",
                                        tint = AccentCyan,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Spacer(Modifier.width(3.dp))
                                    Text(
                                        resLabel,
                                        color = Color.White,
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Medium,
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                }
                                DropdownMenu(
                                    expanded = showResolutionMenu,
                                    onDismissRequest = { showResolutionMenu = false },
                                    modifier = Modifier.background(BgCard)
                                ) {
                                    DropdownMenuItem(
                                        text = {
                                            Text(
                                                "Auto (Adaptive)",
                                                color = if (playerState.selectedVideoId == null) AccentCyan else TextPrimary,
                                                fontSize = 13.sp
                                            )
                                        },
                                        trailingIcon = {
                                            if (playerState.selectedVideoId == null) {
                                                Icon(Icons.Default.Check, null, tint = AccentCyan, modifier = Modifier.size(16.dp))
                                            }
                                        },
                                        onClick = {
                                            playerState.selectVideoAuto()
                                            showResolutionMenu = false
                                        }
                                    )
                                    playerState.videoTracks.forEach { vt ->
                                        val chosen = playerState.selectedVideoId == vt.id
                                        DropdownMenuItem(
                                            text = {
                                                Text(
                                                    vt.label,
                                                    color = if (chosen) AccentCyan else TextPrimary,
                                                    fontSize = 13.sp
                                                )
                                            },
                                            trailingIcon = {
                                                if (chosen) {
                                                    Icon(Icons.Default.Check, null, tint = AccentCyan, modifier = Modifier.size(16.dp))
                                                }
                                            },
                                            onClick = {
                                                playerState.selectVideo(vt)
                                                showResolutionMenu = false
                                            }
                                        )
                                    }
                                    if (playback.channel.isJioChannel) {
                                        HorizontalDivider(color = BorderSubtle)
                                        DropdownMenuItem(
                                            enabled = false,
                                            text = {
                                                Text(
                                                    "JioTV Server Stream",
                                                    color = AccentIndigo,
                                                    fontSize = 11.sp,
                                                    fontWeight = FontWeight.Bold
                                                )
                                            },
                                            onClick = {}
                                        )
                                        JioTvQuality.entries.forEach { q ->
                                            val chosen = playback.quality == q
                                            DropdownMenuItem(
                                                text = {
                                                    Text(
                                                        q.label,
                                                        color = if (chosen) AccentCyan else TextPrimary,
                                                        fontSize = 13.sp
                                                    )
                                                },
                                                trailingIcon = {
                                                    if (chosen) {
                                                        Icon(Icons.Default.Check, null, tint = AccentCyan, modifier = Modifier.size(16.dp))
                                                    }
                                                },
                                                onClick = {
                                                    playerState.selectedVideoId = null
                                                    showResolutionMenu = false
                                                    onSwitchQuality(q)
                                                }
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Row(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(Color.White.copy(alpha = 0.14f))
                                    .border(1.dp, Color.White.copy(alpha = 0.28f), RoundedCornerShape(14.dp))
                                    .clickable {
                                        showAudioMenu = false
                                        onEnterPip()
                                    }
                                    .padding(horizontal = 8.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Default.PictureInPictureAlt, contentDescription = "Picture in Picture", tint = Color.White, modifier = Modifier.size(15.dp))
                                Spacer(Modifier.width(3.dp))
                                Text("PiP", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                            }
                            Row(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(AccentCyan.copy(alpha = 0.22f))
                                    .border(1.dp, AccentCyan.copy(alpha = 0.55f), RoundedCornerShape(14.dp))
                                    .clickable { onExpand() }
                                    .padding(horizontal = 10.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Default.Fullscreen, contentDescription = "Fullscreen", tint = AccentCyan, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(3.dp))
                                Text("Full", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }
                }
            }
        }
    }
}

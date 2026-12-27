package com.jiom3u.app.ui.player

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.AspectRatio
import androidx.compose.material.icons.filled.Audiotrack
import androidx.compose.material.icons.filled.Brightness6
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.FullscreenExit
import androidx.compose.material.icons.filled.Headphones
import androidx.compose.material.icons.filled.HighQuality
import androidx.compose.material.icons.filled.LiveTv
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PictureInPictureAlt
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.filled.Subtitles
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.jiom3u.app.model.AspectRatioMode
import com.jiom3u.app.model.Channel
import com.jiom3u.app.model.EpgProgram
import com.jiom3u.app.model.JioTvQuality
import com.jiom3u.app.ui.ActivePlayback
import com.jiom3u.app.ui.theme.AccentCyan
import com.jiom3u.app.ui.theme.AccentIndigo
import com.jiom3u.app.ui.theme.AccentLive
import com.jiom3u.app.ui.theme.BgCard
import com.jiom3u.app.ui.theme.BorderSubtle
import com.jiom3u.app.ui.theme.TextMuted
import com.jiom3u.app.ui.theme.TextPrimary
import com.jiom3u.app.ui.theme.TextSecondary
import java.text.SimpleDateFormat
import java.util.Date

@Composable
internal fun ChannelSwitchBanner(
    channel: Channel,
    directionLabel: String? = null,
    compact: Boolean = false,
    modifier: Modifier = Modifier
) {
    val logoSize = if (compact) 46.dp else 64.dp
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(if (compact) 16.dp else 20.dp))
            .background(Color.Black.copy(alpha = 0.84f))
            .border(1.dp, AccentCyan.copy(alpha = 0.6f), RoundedCornerShape(if (compact) 16.dp else 20.dp))
            .padding(
                horizontal = if (compact) 16.dp else 24.dp,
                vertical = if (compact) 12.dp else 16.dp
            ),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(if (compact) 6.dp else 8.dp)
    ) {
        if (!directionLabel.isNullOrBlank()) {
            Text(
                directionLabel,
                color = AccentCyan,
                fontSize = if (compact) 9.5.sp else 11.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 0.6.sp
            )
        }
        Box(
            modifier = Modifier
                .size(logoSize)
                .clip(RoundedCornerShape(if (compact) 12.dp else 14.dp))
                .background(Color.White.copy(alpha = 0.14f))
                .border(1.dp, Color.White.copy(alpha = 0.2f), RoundedCornerShape(if (compact) 12.dp else 14.dp))
                .padding(if (compact) 5.dp else 7.dp),
            contentAlignment = Alignment.Center
        ) {
            if (channel.logoUrl.isNotBlank()) {
                AsyncImage(
                    model = channel.logoUrl,
                    contentDescription = channel.name,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                Icon(
                    Icons.Default.LiveTv,
                    contentDescription = null,
                    tint = AccentCyan,
                    modifier = Modifier.size(if (compact) 26.dp else 34.dp)
                )
            }
        }
        Text(
            channel.name,
            color = Color.White,
            fontSize = if (compact) 12.5.sp else 15.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center
        )
    }
}

@Composable
internal fun AudioOnlySurface(
    channel: Channel,
    programTitle: String?,
    compact: Boolean,
    onSwitchToVideo: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .background(
                Brush.verticalGradient(
                    listOf(Color(0xFF0A0F18), Color(0xFF0D1B22), Color(0xFF0A0F18))
                )
            )
            .padding(if (compact) 12.dp else 28.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Box(
            modifier = Modifier
                .size(if (compact) 52.dp else 88.dp)
                .clip(RoundedCornerShape(if (compact) 14.dp else 20.dp))
                .background(Color.White.copy(alpha = 0.09f))
                .border(1.5.dp, AccentCyan.copy(alpha = 0.55f), RoundedCornerShape(if (compact) 14.dp else 20.dp))
                .padding(if (compact) 4.dp else 6.dp),
            contentAlignment = Alignment.Center
        ) {
            if (channel.logoUrl.isNotBlank()) {
                AsyncImage(
                    model = channel.logoUrl,
                    contentDescription = channel.name,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                Icon(
                    Icons.Default.Headphones,
                    contentDescription = null,
                    tint = AccentCyan,
                    modifier = Modifier.size(if (compact) 28.dp else 44.dp)
                )
            }
        }
        Spacer(Modifier.height(if (compact) 6.dp else 12.dp))
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp),
            modifier = Modifier
                .clip(RoundedCornerShape(12.dp))
                .background(AccentCyan.copy(alpha = 0.18f))
                .border(1.dp, AccentCyan.copy(alpha = 0.5f), RoundedCornerShape(12.dp))
                .padding(horizontal = if (compact) 8.dp else 10.dp, vertical = 3.dp)
        ) {
            Icon(Icons.Default.Headphones, contentDescription = null, tint = AccentCyan, modifier = Modifier.size(if (compact) 12.dp else 14.dp))
            Text(
                if (compact) "AUDIO ONLY" else "AUDIO ONLY • SCREEN-OFF READY",
                color = AccentCyan,
                fontSize = if (compact) 9.sp else 10.5.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 0.5.sp
            )
        }
        Spacer(Modifier.height(if (compact) 4.dp else 8.dp))
        Text(
            channel.name,
            color = Color.White,
            fontSize = if (compact) 13.sp else 18.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        if (!programTitle.isNullOrBlank() && !compact) {
            Spacer(Modifier.height(3.dp))
            Text(
                programTitle,
                color = TextSecondary,
                fontSize = 12.5.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Spacer(Modifier.height(if (compact) 6.dp else 14.dp))
        Text(
            "Switch to Video",
            color = Color.Black,
            fontSize = if (compact) 10.5.sp else 12.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier
                .clip(RoundedCornerShape(14.dp))
                .background(AccentCyan)
                .clickable { onSwitchToVideo() }
                .padding(horizontal = if (compact) 10.dp else 14.dp, vertical = if (compact) 4.dp else 7.dp)
        )
    }
}

@Composable
internal fun BoxScope.PlayerGestureHud(
    hudLabel: String?,
    hudIcon: String,
    hudProgress: Float,
    hudPreviewChannel: Channel?,
    channelSwipeToast: Channel?,
    isInPipMode: Boolean
) {
    if (isInPipMode) return

    if (hudIcon == "channel" && hudPreviewChannel != null && hudLabel != null) {
        ChannelSwitchBanner(
            channel = hudPreviewChannel,
            directionLabel = hudLabel,
            compact = false,
            modifier = Modifier.align(Alignment.Center)
        )
    } else if (hudLabel != null) {
        Row(
            modifier = Modifier
                .align(Alignment.Center)
                .clip(RoundedCornerShape(24.dp))
                .background(Color.Black.copy(alpha = 0.78f))
                .border(1.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(24.dp))
                .padding(horizontal = 18.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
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
            Text(hudLabel, color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Medium)
        }
    } else if (channelSwipeToast != null) {
        ChannelSwitchBanner(
            channel = channelSwipeToast,
            directionLabel = "NOW PLAYING",
            compact = false,
            modifier = Modifier.align(Alignment.Center)
        )
    }
}

@Composable
internal fun PlayerControlsOverlay(
    visible: Boolean,
    isLocked: Boolean,
    playback: ActivePlayback,
    channel: Channel,
    playerState: SharedPlayerState,
    currentProgram: EpgProgram?,
    nextProgram: EpgProgram?,
    timeFmt: SimpleDateFormat,
    aspectRatio: AspectRatioMode,
    showAudioMenu: Boolean,
    showResolutionMenu: Boolean,
    onUnlock: () -> Unit,
    onLock: () -> Unit,
    onMinimize: () -> Unit,
    onEditChannel: (Channel) -> Unit,
    onToggleFavorite: (Channel) -> Unit,
    onOpenChannelDrawer: () -> Unit,
    onSwipeChannel: (Int) -> Unit,
    onSetShowAudioMenu: (Boolean) -> Unit,
    onSetShowResolutionMenu: (Boolean) -> Unit,
    onSwitchQuality: (JioTvQuality) -> Unit,
    onCycleAspectRatio: () -> Unit,
    onEnterPip: () -> Unit
) {
    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(),
        exit = fadeOut(),
        modifier = Modifier.fillMaxSize()
    ) {
        if (isLocked) {
            Box(modifier = Modifier.fillMaxSize()) {
                IconButton(
                    onClick = onUnlock,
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
                            Brush.verticalGradient(
                                listOf(
                                    Color.Black.copy(alpha = 0.9f),
                                    Color.Black.copy(alpha = 0.5f),
                                    Color.Transparent
                                )
                            )
                        )
                        .windowInsetsPadding(WindowInsets.displayCutout.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal))
                        .padding(start = 12.dp, end = 12.dp, top = 14.dp, bottom = 20.dp)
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
                            if (!playerState.activeDataLimitLabel.isNullOrBlank() && !playerState.isAudioOnly) {
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(4.dp))
                                        .background(Color.Black.copy(alpha = 0.65f))
                                        .border(0.7.dp, AccentCyan.copy(alpha = 0.65f), RoundedCornerShape(4.dp))
                                        .padding(horizontal = 5.dp, vertical = 1.dp)
                                ) {
                                    Text(
                                        playerState.activeDataLimitLabel!!,
                                        color = AccentCyan,
                                        fontSize = 8.5.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                            Text(
                                playback.catchupTitle ?: currentProgram?.title ?: channel.group,
                                color = Color.White.copy(alpha = 0.85f),
                                fontSize = 12.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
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
                    IconButton(onClick = onOpenChannelDrawer) {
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
                        .background(
                            Brush.verticalGradient(
                                listOf(
                                    Color.Transparent,
                                    Color.Black.copy(alpha = 0.58f),
                                    Color.Black.copy(alpha = 0.92f)
                                )
                            )
                        )
                        .windowInsetsPadding(WindowInsets.displayCutout.only(WindowInsetsSides.Horizontal))
                        .padding(start = 14.dp, end = 14.dp, top = 24.dp, bottom = 12.dp)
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
                            trackColor = Color.White.copy(alpha = 0.25f),
                            gapSize = 0.dp,
                            drawStopIndicator = {}
                        )
                        if (nextProgram != null) {
                            Spacer(Modifier.height(3.dp))
                            Text(
                                "Next (${timeFmt.format(Date(nextProgram.startMs))}): ${nextProgram.title}",
                                color = Color.White.copy(alpha = 0.82f),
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
                            IconButton(onClick = onLock) {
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
                            // Audio-Only Mode Toggle (screen-off ready)
                            Row(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(if (playerState.isAudioOnly) AccentCyan.copy(alpha = 0.28f) else Color.White.copy(alpha = 0.14f))
                                    .border(
                                        width = if (playerState.isAudioOnly) 1.dp else 0.dp,
                                        color = if (playerState.isAudioOnly) AccentCyan else Color.Transparent,
                                        shape = RoundedCornerShape(14.dp)
                                    )
                                    .clickable { playerState.toggleAudioOnly() }
                                    .padding(horizontal = 9.dp, vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    Icons.Default.Headphones,
                                    contentDescription = "Audio-only mode",
                                    tint = if (playerState.isAudioOnly) AccentCyan else Color.White,
                                    modifier = Modifier.size(15.dp)
                                )
                                Spacer(Modifier.width(4.dp))
                                Text(
                                    if (playerState.isAudioOnly) "Audio ON" else "Audio Only",
                                    color = if (playerState.isAudioOnly) AccentCyan else Color.White,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Medium
                                )
                            }

                            // Audio / Subtitles Selector
                            Box {
                                Row(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(Color.White.copy(alpha = 0.14f))
                                        .clickable { onSetShowAudioMenu(true) }
                                        .padding(horizontal = 9.dp, vertical = 5.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(Icons.Default.Audiotrack, contentDescription = null, tint = AccentCyan, modifier = Modifier.size(15.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text(
                                        if (playerState.subtitleTracks.isNotEmpty()) "Track / CC" else "Track",
                                        color = Color.White,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Medium
                                    )
                                }
                                DropdownMenu(
                                    expanded = showAudioMenu,
                                    onDismissRequest = { onSetShowAudioMenu(false) },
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
                                        onClick = { playerState.toggleMute(); onSetShowAudioMenu(false) }
                                    )
                                    HorizontalDivider(color = BorderSubtle)
                                    DropdownMenuItem(
                                        text = { Text("Auto (Default)", color = if (playerState.selectedAudioId == null) AccentCyan else TextPrimary) },
                                        trailingIcon = {
                                            if (playerState.selectedAudioId == null) Icon(Icons.Default.Check, null, tint = AccentCyan, modifier = Modifier.size(16.dp))
                                        },
                                        onClick = { playerState.selectAudioAuto(); onSetShowAudioMenu(false) }
                                    )
                                    if (playerState.audioTracks.isEmpty()) {
                                        DropdownMenuItem(enabled = false, text = { Text("Single default audio stream", color = TextMuted, fontSize = 12.sp) }, onClick = {})
                                    } else {
                                        playerState.audioTracks.forEach { track ->
                                            val chosen = playerState.selectedAudioId == track.id || (playerState.selectedAudioId == null && track.isSelected)
                                            DropdownMenuItem(
                                                text = { Text(track.label, color = if (chosen) AccentCyan else TextPrimary) },
                                                trailingIcon = { if (chosen) Icon(Icons.Default.Check, null, tint = AccentCyan, modifier = Modifier.size(16.dp)) },
                                                onClick = { playerState.selectAudio(track); onSetShowAudioMenu(false) }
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
                                            onClick = { playerState.disableSubtitles(); onSetShowAudioMenu(false) }
                                        )
                                        playerState.subtitleTracks.forEach { st ->
                                            val chosen = playerState.selectedSubtitleId == st.id
                                            DropdownMenuItem(
                                                text = { Text(st.label, color = if (chosen) AccentCyan else TextPrimary) },
                                                trailingIcon = { if (chosen) Icon(Icons.Default.Check, null, tint = AccentCyan, modifier = Modifier.size(16.dp)) },
                                                onClick = { playerState.selectSubtitle(st); onSetShowAudioMenu(false) }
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
                                        .clickable { onSetShowResolutionMenu(true) }
                                        .padding(horizontal = 9.dp, vertical = 5.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(Icons.Default.HighQuality, contentDescription = null, tint = AccentCyan, modifier = Modifier.size(15.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text(resLabel, color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Medium)
                                }
                                DropdownMenu(
                                    expanded = showResolutionMenu,
                                    onDismissRequest = { onSetShowResolutionMenu(false) },
                                    modifier = Modifier.background(BgCard)
                                ) {
                                    DropdownMenuItem(
                                        text = { Text("Auto (Adaptive)", color = if (playerState.selectedVideoId == null) AccentCyan else TextPrimary) },
                                        trailingIcon = { if (playerState.selectedVideoId == null) Icon(Icons.Default.Check, null, tint = AccentCyan, modifier = Modifier.size(16.dp)) },
                                        onClick = { playerState.selectVideoAuto(); onSetShowResolutionMenu(false) }
                                    )
                                    playerState.videoTracks.forEach { vt ->
                                        val chosen = playerState.selectedVideoId == vt.id
                                        DropdownMenuItem(
                                            text = { Text(vt.label, color = if (chosen) AccentCyan else TextPrimary) },
                                            trailingIcon = { if (chosen) Icon(Icons.Default.Check, null, tint = AccentCyan, modifier = Modifier.size(16.dp)) },
                                            onClick = { playerState.selectVideo(vt); onSetShowResolutionMenu(false) }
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
                                                onClick = { playerState.selectedVideoId = null; onSetShowResolutionMenu(false); onSwitchQuality(q) }
                                            )
                                        }
                                    }
                                }
                            }

                            Row(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(Color.White.copy(alpha = 0.12f))
                                    .clickable(onClick = onCycleAspectRatio)
                                    .padding(horizontal = 8.dp, vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Default.AspectRatio, contentDescription = null, tint = Color.White, modifier = Modifier.size(15.dp))
                                Spacer(Modifier.width(3.dp))
                                Text(aspectRatio.label, color = Color.White, fontSize = 10.5.sp)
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
}

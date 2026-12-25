package com.jiom3u.app.ui.player

import android.content.Context
import android.net.Uri
import android.util.Base64
import androidx.annotation.OptIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.TrackGroup
import androidx.media3.common.TrackSelectionOverride
import androidx.media3.common.Tracks
import androidx.media3.common.VideoSize
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.okhttp.OkHttpDataSource
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.drm.DefaultDrmSessionManager
import androidx.media3.exoplayer.drm.FrameworkMediaDrm
import androidx.media3.exoplayer.drm.HttpMediaDrmCallback
import androidx.media3.exoplayer.drm.LocalMediaDrmCallback
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import com.jiom3u.app.ui.ActivePlayback
import kotlinx.coroutines.delay
import okhttp3.OkHttpClient
import java.util.Locale
import java.util.concurrent.TimeUnit

data class AudioTrackOption(
    val id: String,
    val label: String,
    val trackGroup: TrackGroup,
    val trackIndex: Int,
    val isSelected: Boolean
)

data class SubtitleTrackOption(
    val id: String,
    val label: String,
    val trackGroup: TrackGroup,
    val trackIndex: Int,
    val isSelected: Boolean
)

data class VideoTrackOption(
    val id: String,
    val label: String,
    val height: Int,
    val trackGroup: TrackGroup,
    val trackIndex: Int,
    val isSelected: Boolean
)

@Stable
class SharedPlayerState(
    val exoPlayer: ExoPlayer,
    private val onRetryRequested: () -> Unit
) {
    var isBuffering by mutableStateOf(true)
        internal set
    var isPlaying by mutableStateOf(true)
        internal set
    var isMuted by mutableStateOf(false)
    var errorText by mutableStateOf<String?>(null)
        internal set
    var audioTracks by mutableStateOf<List<AudioTrackOption>>(emptyList())
        internal set
    var subtitleTracks by mutableStateOf<List<SubtitleTrackOption>>(emptyList())
        internal set
    var videoTracks by mutableStateOf<List<VideoTrackOption>>(emptyList())
        internal set
    var selectedAudioId by mutableStateOf<String?>(null)
    var selectedSubtitleId by mutableStateOf<String?>("OFF")
    var selectedVideoId by mutableStateOf<String?>(null)
    var activeVideoHeight by mutableIntStateOf(0)
        internal set

    fun togglePlayPause() {
        if (exoPlayer.isPlaying) exoPlayer.pause() else exoPlayer.play()
    }

    fun toggleMute() {
        isMuted = !isMuted
    }

    fun retry() {
        errorText = null
        isBuffering = true
        onRetryRequested()
    }

    fun selectAudioAuto() {
        selectedAudioId = null
        exoPlayer.trackSelectionParameters = exoPlayer.trackSelectionParameters
            .buildUpon()
            .clearOverridesOfType(C.TRACK_TYPE_AUDIO)
            .build()
    }

    fun selectAudio(track: AudioTrackOption) {
        selectedAudioId = track.id
        isMuted = false
        exoPlayer.trackSelectionParameters = exoPlayer.trackSelectionParameters
            .buildUpon()
            .clearOverridesOfType(C.TRACK_TYPE_AUDIO)
            .setOverrideForType(TrackSelectionOverride(track.trackGroup, listOf(track.trackIndex)))
            .build()
    }

    fun disableSubtitles() {
        selectedSubtitleId = "OFF"
        exoPlayer.trackSelectionParameters = exoPlayer.trackSelectionParameters
            .buildUpon()
            .clearOverridesOfType(C.TRACK_TYPE_TEXT)
            .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, true)
            .build()
    }

    fun selectSubtitle(track: SubtitleTrackOption) {
        selectedSubtitleId = track.id
        exoPlayer.trackSelectionParameters = exoPlayer.trackSelectionParameters
            .buildUpon()
            .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, false)
            .clearOverridesOfType(C.TRACK_TYPE_TEXT)
            .setOverrideForType(TrackSelectionOverride(track.trackGroup, listOf(track.trackIndex)))
            .build()
    }

    fun selectVideoAuto() {
        selectedVideoId = null
        exoPlayer.trackSelectionParameters = exoPlayer.trackSelectionParameters
            .buildUpon()
            .clearOverridesOfType(C.TRACK_TYPE_VIDEO)
            .build()
    }

    fun selectVideo(track: VideoTrackOption) {
        selectedVideoId = track.id
        exoPlayer.trackSelectionParameters = exoPlayer.trackSelectionParameters
            .buildUpon()
            .clearOverridesOfType(C.TRACK_TYPE_VIDEO)
            .setOverrideForType(TrackSelectionOverride(track.trackGroup, listOf(track.trackIndex)))
            .build()
    }
}

@OptIn(UnstableApi::class)
@Composable
fun rememberSharedPlayerState(
    context: Context,
    playback: ActivePlayback,
    customUserAgent: String,
    autoReconnect: Boolean
): SharedPlayerState {
    val channel = playback.channel
    val streamUrl = playback.overrideUrl ?: channel.streamUrl
    var retryToken by remember(channel.id) { mutableIntStateOf(0) }

    val okHttpClient = remember {
        OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(30, TimeUnit.SECONDS)
            .followRedirects(true)
            .followSslRedirects(true)
            .build()
    }

    val effectiveUserAgent = channel.userAgent.ifBlank { customUserAgent }
        .ifBlank { "JioM3U-IPTV/1.5 (Android; Media3)" }

    val state = remember(channel.id) {
        val headers = HashMap<String, String>()
        if (channel.referer.isNotBlank()) headers["Referer"] = channel.referer
        val dataSourceFactory = OkHttpDataSource.Factory(okHttpClient)
            .setUserAgent(effectiveUserAgent)
            .setDefaultRequestProperties(headers)

        val loadControl = DefaultLoadControl.Builder()
            .setBufferDurationsMs(15_000, 60_000, 1_500, 3_000)
            .build()

        val mediaSourceFactory = DefaultMediaSourceFactory(dataSourceFactory)
        if (channel.drmLicenseKey.isNotBlank()) {
            val isClearKey = channel.drmLicenseType.contains("clearkey", ignoreCase = true)
            val isWidevine = channel.drmLicenseType.contains("widevine", ignoreCase = true)
            runCatching {
                val drmManager = if (isClearKey) {
                    val jsonBytes = buildClearKeyJsonShared(channel.drmLicenseKey).toByteArray(Charsets.UTF_8)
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

        val player = ExoPlayer.Builder(context)
            .setMediaSourceFactory(mediaSourceFactory)
            .setLoadControl(loadControl)
            .build()
            .apply { playWhenReady = true }

        SharedPlayerState(
            exoPlayer = player,
            onRetryRequested = { retryToken++ }
        )
    }

    LaunchedEffect(state.isMuted, state.exoPlayer) {
        state.exoPlayer.volume = if (state.isMuted) 0f else 1f
    }

    LaunchedEffect(state, streamUrl, retryToken) {
        state.errorText = null
        state.isBuffering = true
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
        state.exoPlayer.setMediaItem(itemBuilder.build())
        state.exoPlayer.prepare()
        state.exoPlayer.playWhenReady = true
    }

    DisposableEffect(state) {
        val listener = object : Player.Listener {
            override fun onPlaybackStateChanged(playbackState: Int) {
                state.isBuffering = playbackState == Player.STATE_BUFFERING
                if (playbackState == Player.STATE_READY) {
                    state.errorText = null
                }
            }

            override fun onIsPlayingChanged(playing: Boolean) {
                state.isPlaying = playing
            }

            override fun onVideoSizeChanged(videoSize: VideoSize) {
                if (videoSize.height > 0) state.activeVideoHeight = videoSize.height
            }

            override fun onTracksChanged(tracks: Tracks) {
                val parsedAudio = mutableListOf<AudioTrackOption>()
                val parsedSubtitles = mutableListOf<SubtitleTrackOption>()
                val parsedVideo = mutableListOf<VideoTrackOption>()
                for (gIdx in tracks.groups.indices) {
                    val group = tracks.groups[gIdx]
                    when (group.type) {
                        C.TRACK_TYPE_AUDIO -> {
                            for (tIdx in 0 until group.length) {
                                if (!group.isTrackSupported(tIdx)) continue
                                val f = group.getTrackFormat(tIdx)
                                val lang = formatTrackLanguage(f.language)
                                val chDesc = when (f.channelCount) {
                                    1 -> "Mono"
                                    2 -> "Stereo"
                                    6 -> "5.1"
                                    8 -> "7.1"
                                    else -> if (f.channelCount > 0) "${f.channelCount}ch" else ""
                                }
                                val br = if (f.bitrate > 0) "${f.bitrate / 1000} kbps" else ""
                                val titleParts = listOfNotNull(
                                    f.label?.takeIf { it.isNotBlank() } ?: lang,
                                    chDesc.takeIf { it.isNotBlank() },
                                    br.takeIf { it.isNotBlank() }
                                )
                                parsedAudio.add(
                                    AudioTrackOption(
                                        id = "a_${gIdx}_$tIdx",
                                        label = titleParts.joinToString(" • ").ifBlank { "Track ${parsedAudio.size + 1}" },
                                        trackGroup = group.mediaTrackGroup,
                                        trackIndex = tIdx,
                                        isSelected = group.isTrackSelected(tIdx)
                                    )
                                )
                            }
                        }

                        C.TRACK_TYPE_TEXT -> {
                            for (tIdx in 0 until group.length) {
                                if (!group.isTrackSupported(tIdx)) continue
                                val f = group.getTrackFormat(tIdx)
                                val lang = formatTrackLanguage(f.language)
                                val label = f.label?.takeIf { it.isNotBlank() }
                                    ?: lang
                                    ?: "Subtitle ${parsedSubtitles.size + 1}"
                                parsedSubtitles.add(
                                    SubtitleTrackOption(
                                        id = "s_${gIdx}_$tIdx",
                                        label = label,
                                        trackGroup = group.mediaTrackGroup,
                                        trackIndex = tIdx,
                                        isSelected = group.isTrackSelected(tIdx)
                                    )
                                )
                            }
                        }

                        C.TRACK_TYPE_VIDEO -> {
                            for (tIdx in 0 until group.length) {
                                if (!group.isTrackSupported(tIdx)) continue
                                val f = group.getTrackFormat(tIdx)
                                if (f.height <= 0) continue
                                val br = if (f.bitrate > 0) {
                                    val mbps = f.bitrate / 1_000_000f
                                    if (mbps >= 1f) String.format(Locale.US, "%.1f Mbps", mbps)
                                    else "${f.bitrate / 1000} kbps"
                                } else ""
                                val label = if (br.isNotBlank()) "${f.height}p • $br" else "${f.height}p"
                                parsedVideo.add(
                                    VideoTrackOption(
                                        id = "v_${gIdx}_$tIdx",
                                        label = label,
                                        height = f.height,
                                        trackGroup = group.mediaTrackGroup,
                                        trackIndex = tIdx,
                                        isSelected = group.isTrackSelected(tIdx)
                                    )
                                )
                            }
                        }
                    }
                }
                state.audioTracks = parsedAudio
                state.subtitleTracks = parsedSubtitles
                state.videoTracks = parsedVideo.distinctBy { it.height }.sortedByDescending { it.height }
            }

            override fun onPlayerError(error: PlaybackException) {
                state.errorText = error.message ?: "Playback error (${error.errorCodeName})"
                state.isBuffering = false
            }
        }
        state.exoPlayer.addListener(listener)
        onDispose {
            state.exoPlayer.removeListener(listener)
            state.exoPlayer.release()
        }
    }

    LaunchedEffect(state.errorText, autoReconnect) {
        if (state.errorText != null && autoReconnect) {
            delay(3500)
            if (state.errorText != null) retryToken++
        }
    }

    return state
}

private fun formatTrackLanguage(code: String?): String? {
    if (code.isNullOrBlank() || code == "und") return null
    return runCatching {
        val locale = Locale.forLanguageTag(code)
        locale.getDisplayLanguage(Locale.ENGLISH).replaceFirstChar { it.uppercase() }.takeIf { it.isNotBlank() }
    }.getOrNull() ?: code.uppercase()
}

private fun buildClearKeyJsonShared(rawKey: String): String {
    val trimmed = rawKey.trim()
    if (trimmed.startsWith("{")) return trimmed
    val parts = trimmed.split(",")
    val keysJson = parts.mapNotNull { entry ->
        val pair = entry.split(":")
        if (pair.size != 2) return@mapNotNull null
        val kid = hexToBase64UrlShared(pair[0].trim())
        val key = hexToBase64UrlShared(pair[1].trim())
        """{"kty":"oct","k":"$key","kid":"$kid"}"""
    }.joinToString(",")
    return """{"keys":[$keysJson],"type":"temporary"}"""
}

private fun hexToBase64UrlShared(hex: String): String {
    val clean = hex.replace("-", "")
    if (clean.length % 2 != 0) return clean
    val bytes = ByteArray(clean.length / 2) { i ->
        clean.substring(i * 2, i * 2 + 2).toInt(16).toByte()
    }
    return Base64.encodeToString(bytes, Base64.URL_SAFE or Base64.NO_PADDING or Base64.NO_WRAP)
}

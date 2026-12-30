package com.jiom3u.app.ui.player

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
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
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.ForwardingPlayer
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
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
import androidx.media3.exoplayer.drm.DefaultDrmSessionManagerProvider
import androidx.media3.exoplayer.drm.FrameworkMediaDrm
import androidx.media3.exoplayer.drm.LocalMediaDrmCallback
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaStyleNotificationHelper
import com.jiom3u.app.MainActivity
import com.jiom3u.app.model.AudioLanguageOptions
import com.jiom3u.app.model.CatchupLogic
import com.jiom3u.app.model.StreamFormatResolver
import com.jiom3u.app.ui.ActivePlayback
import kotlinx.coroutines.delay
import okhttp3.OkHttpClient
import java.util.Locale
import java.util.concurrent.TimeUnit

private const val MEDIA_CHANNEL_ID = "jiom3u_media_playback"
private const val MEDIA_NOTIF_ID = 5002
private const val ACTION_MEDIA_PREV = "com.jiom3u.app.PIP_PREV"
private const val ACTION_MEDIA_PLAY_PAUSE = "com.jiom3u.app.PIP_PLAY_PAUSE"
private const val ACTION_MEDIA_NEXT = "com.jiom3u.app.PIP_NEXT"
private var latestMediaNotifToken: Long = 0L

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
    var lastErrorCodeName by mutableStateOf<String?>(null)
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
    var isAudioOnly by mutableStateOf(false)
        internal set
    var activeDataLimitLabel by mutableStateOf<String?>(null)
        internal set
    var isSeekable by mutableStateOf(false)
        internal set
    var isLiveWindow by mutableStateOf(false)
        internal set
    var isBehindLiveEdge by mutableStateOf(false)
        internal set
    var currentPositionMs by mutableStateOf(0L)
        internal set
    var durationMs by mutableStateOf(0L)
        internal set
    private var lastMaxVideoHeight: Int = Int.MAX_VALUE
    private var lastPreferHighest: Boolean = false
    internal var preferredAudioLanguage: String = "auto"
    internal var manualAudioOverride: Boolean = false
    private var onAudioOnlyToggleCallback: ((Boolean) -> Unit)? = null

    internal fun applyPreferredAudioLanguage(langCode: String) {
        preferredAudioLanguage = langCode
        val codes = AudioLanguageOptions.preferredExoCodes(langCode)
        val builder = exoPlayer.trackSelectionParameters.buildUpon()
        if (!manualAudioOverride) {
            builder.clearOverridesOfType(C.TRACK_TYPE_AUDIO)
        }
        if (codes.isEmpty()) {
            builder.setPreferredAudioLanguages()
        } else {
            builder.setPreferredAudioLanguages(*codes.toTypedArray())
        }
        exoPlayer.trackSelectionParameters = builder.build()
    }

    fun refreshPlaybackPosition() {
        val dur = exoPlayer.duration.takeIf { it > 0L && it != C.TIME_UNSET } ?: 0L
        val pos = exoPlayer.currentPosition.coerceAtLeast(0L)
        val live = exoPlayer.isCurrentMediaItemLive
        durationMs = dur
        currentPositionMs = if (dur > 0L) pos.coerceAtMost(dur) else pos
        isLiveWindow = live
        isSeekable = exoPlayer.isCurrentMediaItemSeekable && dur > 0L
        isBehindLiveEdge = live && dur > 0L && (dur - currentPositionMs) > 25_000L
    }

    fun jumpToLiveEdge() {
        exoPlayer.seekToDefaultPosition()
        val dur = exoPlayer.duration.takeIf { it > 0L && it != C.TIME_UNSET } ?: 0L
        if (dur > 0L) currentPositionMs = dur
        isBehindLiveEdge = false
    }

    fun seekTo(positionMs: Long) {
        val dur = exoPlayer.duration.takeIf { it > 0L && it != C.TIME_UNSET } ?: 0L
        val target = if (dur > 0L) positionMs.coerceIn(0L, dur) else positionMs.coerceAtLeast(0L)
        exoPlayer.seekTo(target)
        currentPositionMs = target
        isBehindLiveEdge = isLiveWindow && dur > 0L && (dur - target) > 25_000L
    }

    fun seekBy(deltaMs: Long) {
        seekTo(exoPlayer.currentPosition + deltaMs)
    }

    internal fun bindAudioOnlyCallback(cb: (Boolean) -> Unit) {
        onAudioOnlyToggleCallback = cb
    }

    internal fun applyVideoConstraints(audioOnly: Boolean, maxVideoHeight: Int, preferHighest: Boolean = false) {
        isAudioOnly = audioOnly
        lastMaxVideoHeight = maxVideoHeight
        lastPreferHighest = preferHighest
        val builder = exoPlayer.trackSelectionParameters.buildUpon()
            .setTrackTypeDisabled(C.TRACK_TYPE_VIDEO, audioOnly)
        if (!audioOnly) {
            if (maxVideoHeight < Int.MAX_VALUE && maxVideoHeight > 0) {
                builder.setMaxVideoSize(Int.MAX_VALUE, maxVideoHeight)
                // A hard cap wins over "prefer highest"; avoid fighting the data saver.
                builder.setForceHighestSupportedBitrate(false)
            } else {
                builder.clearVideoSizeConstraints()
                builder.setForceHighestSupportedBitrate(preferHighest)
            }
        } else {
            builder.setForceHighestSupportedBitrate(false)
        }
        exoPlayer.trackSelectionParameters = builder.build()
    }

    fun toggleAudioOnly() {
        setAudioOnly(!isAudioOnly)
    }

    fun setAudioOnly(enabled: Boolean) {
        applyVideoConstraints(enabled, lastMaxVideoHeight, lastPreferHighest)
        onAudioOnlyToggleCallback?.invoke(enabled)
    }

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
        manualAudioOverride = false
        exoPlayer.trackSelectionParameters = exoPlayer.trackSelectionParameters
            .buildUpon()
            .clearOverridesOfType(C.TRACK_TYPE_AUDIO)
            .build()
        applyPreferredAudioLanguage(preferredAudioLanguage)
    }

    fun selectAudio(track: AudioTrackOption) {
        selectedAudioId = track.id
        manualAudioOverride = true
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
        val builder = exoPlayer.trackSelectionParameters.buildUpon()
            .clearOverridesOfType(C.TRACK_TYPE_VIDEO)
        if (lastMaxVideoHeight < Int.MAX_VALUE && lastMaxVideoHeight > 0) {
            builder.setMaxVideoSize(Int.MAX_VALUE, lastMaxVideoHeight)
            builder.setForceHighestSupportedBitrate(false)
        } else {
            builder.clearVideoSizeConstraints()
            builder.setForceHighestSupportedBitrate(lastPreferHighest)
        }
        exoPlayer.trackSelectionParameters = builder.build()
    }

    fun selectVideo(track: VideoTrackOption) {
        selectedVideoId = track.id
        exoPlayer.trackSelectionParameters = exoPlayer.trackSelectionParameters
            .buildUpon()
            .setTrackTypeDisabled(C.TRACK_TYPE_VIDEO, false)
            .clearOverridesOfType(C.TRACK_TYPE_VIDEO)
            // Manual pick is explicit; don't let "force highest" fight it.
            .setForceHighestSupportedBitrate(false)
            .setOverrideForType(TrackSelectionOverride(track.trackGroup, listOf(track.trackIndex)))
            .build()
        if (isAudioOnly) {
            isAudioOnly = false
            onAudioOnlyToggleCallback?.invoke(false)
        }
    }
}

@OptIn(UnstableApi::class)
@Composable
fun rememberSharedPlayerState(
    context: Context,
    playback: ActivePlayback,
    customUserAgent: String,
    autoReconnect: Boolean,
    programTitle: String? = null,
    audioOnly: Boolean = false,
    maxVideoHeight: Int = Int.MAX_VALUE,
    dataLimitLabel: String? = null,
    defaultAudioLanguage: String = "auto",
    onAudioOnlyChange: (Boolean) -> Unit = {},
    onSwitchChannel: (Int) -> Unit = {}
): SharedPlayerState {
    val channel = playback.channel
    val streamUrl = playback.overrideUrl ?: channel.streamUrl
    val isCatchupStream = StreamFormatResolver.isCatchupStream(streamUrl, playback.catchupTitle != null)
    // Per-playback DRM override (catch-up Widevine license URL from /catchup/render) or live channel DRM.
    val overrideDrmUrl = playback.overrideDrmLicenseUrl?.trim().takeUnless { it.isNullOrEmpty() }
    val channelDrmAllowed = StreamFormatResolver.shouldAttachChannelDrm(streamUrl, channel.drmLicenseKey, isCatchupStream)
    val useDrm = overrideDrmUrl != null || channelDrmAllowed
    val effectiveDrmLicenseUrl = overrideDrmUrl ?: channel.drmLicenseKey
    val effectiveDrmLicenseType = if (overrideDrmUrl != null) {
        playback.overrideDrmLicenseType.orEmpty().ifBlank { "widevine" }
    } else {
        channel.drmLicenseType
    }
    val isClearKeyDrm = useDrm && effectiveDrmLicenseType.contains("clearkey", ignoreCase = true)
    var retryToken by remember { mutableIntStateOf(0) }
    var autoRetryAttempts by remember { mutableIntStateOf(0) }
    val currentOnSwitchChannel by rememberUpdatedState(onSwitchChannel)
    val currentOnAudioOnlyChange by rememberUpdatedState(onAudioOnlyChange)
    // Keep player listener diagnostics in sync when an ExoPlayer instance is reused across channels.
    val currentListenerChannelName by rememberUpdatedState(channel.name)
    val currentListenerIsCatchup by rememberUpdatedState(isCatchupStream)

    val okHttpClient = remember {
        OkHttpClient.Builder()
            .connectTimeout(10, TimeUnit.SECONDS)
            .readTimeout(30, TimeUnit.SECONDS)
            .followRedirects(true)
            .followSslRedirects(true)
            .build()
    }

    val effectiveUserAgent = channel.userAgent.ifBlank { customUserAgent }
        .ifBlank { "JioM3U-IPTV/1.15 (Android; Media3)" }

    // Reuse the same ExoPlayer/MediaSession when switching between channels with the same
    // network + DRM configuration, avoiding full player/session teardown on every tap.
    // Lower start buffer thresholds so a switched channel begins playing sooner.
    val preferHighest = remember(playback.preferMaxQuality, playback.quality, maxVideoHeight) {
        // Prefer the highest bitrate when the playback asked for max (High
        // setting) or the playback is explicitly marked preferMax. A
        // data-saver cap (maxVideoHeight set) always wins over this.
        (playback.preferMaxQuality || playback.quality == com.jiom3u.app.model.JioTvQuality.HIGH) &&
            (maxVideoHeight == Int.MAX_VALUE || maxVideoHeight <= 0)
    }

    val state = remember(
        isCatchupStream,
        useDrm,
        effectiveDrmLicenseUrl,
        effectiveDrmLicenseType,
        isClearKeyDrm,
        effectiveUserAgent,
        channel.referer
    ) {
        val headers = HashMap<String, String>()
        if (channel.referer.isNotBlank()) headers["Referer"] = channel.referer
        val dataSourceFactory = OkHttpDataSource.Factory(okHttpClient)
            .setUserAgent(effectiveUserAgent)
            .setDefaultRequestProperties(headers)

        val loadControl = DefaultLoadControl.Builder()
            .setBufferDurationsMs(10_000, 45_000, 750, 1_500)
            .build()

        val mediaSourceFactory = DefaultMediaSourceFactory(dataSourceFactory)
        if (isClearKeyDrm) {
            // ClearKey local key material stays on LocalMediaDrmCallback (keys are hex/JSON, not a URL).
            runCatching {
                val jsonBytes = buildClearKeyJsonShared(effectiveDrmLicenseUrl).toByteArray(Charsets.UTF_8)
                val drmManager = DefaultDrmSessionManager.Builder()
                    .setUuidAndExoMediaDrmProvider(C.CLEARKEY_UUID, FrameworkMediaDrm.DEFAULT_PROVIDER)
                    .build(LocalMediaDrmCallback(jsonBytes))
                mediaSourceFactory.setDrmSessionManagerProvider { drmManager }
            }
        } else if (useDrm) {
            // Widevine (live or catch-up override): DrmSessionManager is built per-MediaItem from
            // MediaItem.DrmConfiguration, using our OkHttp data source for license POST requests.
            runCatching {
                val provider = DefaultDrmSessionManagerProvider().apply {
                    setDrmHttpDataSourceFactory(dataSourceFactory)
                }
                mediaSourceFactory.setDrmSessionManagerProvider(provider)
            }
        }

        val audioAttributes = AudioAttributes.Builder()
            .setContentType(C.AUDIO_CONTENT_TYPE_MOVIE)
            .setUsage(C.USAGE_MEDIA)
            .build()

        val player = ExoPlayer.Builder(context)
            .setAudioAttributes(audioAttributes, /* handleAudioFocus = */ true)
            .setHandleAudioBecomingNoisy(true)
            .setWakeMode(C.WAKE_MODE_NETWORK)
            .setMediaSourceFactory(mediaSourceFactory)
            .setLoadControl(loadControl)
            .build()
            .apply { playWhenReady = true }

        SharedPlayerState(
            exoPlayer = player,
            onRetryRequested = { retryToken++ }
        ).apply {
            bindAudioOnlyCallback { currentOnAudioOnlyChange(it) }
            applyVideoConstraints(
                audioOnly = audioOnly,
                maxVideoHeight = maxVideoHeight,
                preferHighest = preferHighest
            )
            applyPreferredAudioLanguage(defaultAudioLanguage)
            activeDataLimitLabel = dataLimitLabel
        }
    }

    LaunchedEffect(state, audioOnly, maxVideoHeight, dataLimitLabel, defaultAudioLanguage, preferHighest) {
        state.bindAudioOnlyCallback { currentOnAudioOnlyChange(it) }
        state.applyVideoConstraints(
            audioOnly = audioOnly,
            maxVideoHeight = maxVideoHeight,
            preferHighest = preferHighest
        )
        if (!state.manualAudioOverride) {
            state.applyPreferredAudioLanguage(defaultAudioLanguage)
        }
        state.activeDataLimitLabel = dataLimitLabel
    }

    val mediaSession = remember(state) {
        val forwardingPlayer = object : ForwardingPlayer(state.exoPlayer) {
            override fun getAvailableCommands(): Player.Commands {
                return super.getAvailableCommands().buildUpon()
                    .add(Player.COMMAND_SEEK_TO_PREVIOUS)
                    .add(Player.COMMAND_SEEK_TO_NEXT)
                    .add(Player.COMMAND_SEEK_TO_PREVIOUS_MEDIA_ITEM)
                    .add(Player.COMMAND_SEEK_TO_NEXT_MEDIA_ITEM)
                    .build()
            }

            override fun isCommandAvailable(command: Int): Boolean {
                return when (command) {
                    Player.COMMAND_SEEK_TO_PREVIOUS,
                    Player.COMMAND_SEEK_TO_NEXT,
                    Player.COMMAND_SEEK_TO_PREVIOUS_MEDIA_ITEM,
                    Player.COMMAND_SEEK_TO_NEXT_MEDIA_ITEM -> true
                    else -> super.isCommandAvailable(command)
                }
            }

            override fun seekToPrevious() {
                currentOnSwitchChannel(-1)
            }

            override fun seekToPreviousMediaItem() {
                currentOnSwitchChannel(-1)
            }

            override fun seekToNext() {
                currentOnSwitchChannel(+1)
            }

            override fun seekToNextMediaItem() {
                currentOnSwitchChannel(+1)
            }
        }

        val openAppIntent = PendingIntent.getActivity(
            context,
            2000,
            Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        // Unique ID prevents IllegalStateException while Compose swaps players between channels
        MediaSession.Builder(context, forwardingPlayer)
            .setId("jiom3u_${System.nanoTime()}")
            .setSessionActivity(openAppIntent)
            .build()
    }

    LaunchedEffect(state.isMuted, state.exoPlayer) {
        state.exoPlayer.volume = if (state.isMuted) 0f else 1f
    }

    LaunchedEffect(state, streamUrl, retryToken) {
        state.errorText = null
        state.isBuffering = true
        val metaBuilder = MediaMetadata.Builder()
            .setTitle(channel.name)
            .setArtist(playback.catchupTitle ?: programTitle ?: channel.group.ifBlank { "Live TV" })
            .setAlbumTitle("JioM3U IPTV")
        if (channel.logoUrl.startsWith("http", ignoreCase = true)) {
            metaBuilder.setArtworkUri(Uri.parse(channel.logoUrl))
        }
        val itemBuilder = MediaItem.Builder()
            .setUri(Uri.parse(streamUrl))
            .setMediaMetadata(metaBuilder.build())
        val mimeKey = StreamFormatResolver.resolveMimeTypeKey(
            streamUrl = streamUrl,
            channelManifestType = channel.manifestType,
            isCatchup = isCatchupStream
        )
        when (mimeKey) {
            StreamFormatResolver.MIME_KEY_DASH -> itemBuilder.setMimeType(MimeTypes.APPLICATION_MPD)
            StreamFormatResolver.MIME_KEY_HLS -> itemBuilder.setMimeType(MimeTypes.APPLICATION_M3U8)
            StreamFormatResolver.MIME_KEY_SS -> itemBuilder.setMimeType(MimeTypes.APPLICATION_SS)
        }
        if (useDrm && !isClearKeyDrm && effectiveDrmLicenseUrl.isNotBlank()) {
            val licenseHeaders = HashMap<String, String>()
            if (channel.referer.isNotBlank()) licenseHeaders["Referer"] = channel.referer
            val drmBuilder = MediaItem.DrmConfiguration.Builder(C.WIDEVINE_UUID)
                .setLicenseUri(effectiveDrmLicenseUrl)
                .setForceDefaultLicenseUri(true)
            if (licenseHeaders.isNotEmpty()) {
                drmBuilder.setLicenseRequestHeaders(licenseHeaders)
            }
            itemBuilder.setDrmConfiguration(drmBuilder.build())
        }
        state.exoPlayer.setMediaItem(itemBuilder.build())
        state.exoPlayer.prepare()
        state.exoPlayer.playWhenReady = true
    }

    // Update lock-screen & notification media controls cleanly when playback state or program changes
    val notifToken = remember(state) {
        System.nanoTime().also { latestMediaNotifToken = it }
    }
    val subtitleText = playback.catchupTitle ?: programTitle ?: channel.group.ifBlank { "Live TV" }
    LaunchedEffect(state, mediaSession, state.isPlaying, subtitleText) {
        postMediaNotification(
            context = context,
            mediaSession = mediaSession,
            title = channel.name,
            subtitle = subtitleText,
            isPlaying = state.isPlaying
        )
    }

    DisposableEffect(state, mediaSession) {
        val listener = object : Player.Listener {
            override fun onPlaybackStateChanged(playbackState: Int) {
                state.isBuffering = playbackState == Player.STATE_BUFFERING
                if (playbackState == Player.STATE_READY) {
                    state.errorText = null
                    state.refreshPlaybackPosition()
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
                val prefLang = state.preferredAudioLanguage
                if (state.manualAudioOverride && state.selectedAudioId != null &&
                    parsedAudio.isNotEmpty() && parsedAudio.none { it.id == state.selectedAudioId }
                ) {
                    state.manualAudioOverride = false
                    state.selectedAudioId = null
                    state.applyPreferredAudioLanguage(prefLang)
                }
                if (!state.manualAudioOverride && !prefLang.equals("auto", ignoreCase = true) && parsedAudio.size > 1) {
                    val alreadyMatches = parsedAudio.any { opt ->
                        opt.isSelected && AudioLanguageOptions.matchesTrack(prefLang, null, opt.label)
                    }
                    if (!alreadyMatches) {
                        val fallbackMatch = parsedAudio.firstOrNull { opt ->
                            AudioLanguageOptions.matchesTrack(prefLang, null, opt.label)
                        }
                        if (fallbackMatch != null) {
                            state.selectedAudioId = fallbackMatch.id
                            state.exoPlayer.trackSelectionParameters = state.exoPlayer.trackSelectionParameters
                                .buildUpon()
                                .clearOverridesOfType(C.TRACK_TYPE_AUDIO)
                                .setOverrideForType(TrackSelectionOverride(fallbackMatch.trackGroup, listOf(fallbackMatch.trackIndex)))
                                .build()
                        }
                    }
                }
            }

            override fun onPlayerError(error: PlaybackException) {
                val msg = error.message ?: "Playback error (${error.errorCodeName})"
                val httpStatus = generateSequence(error.cause) { it.cause }
                    .filterIsInstance<androidx.media3.datasource.HttpDataSource.InvalidResponseCodeException>()
                    .firstOrNull()
                    ?.responseCode
                com.jiom3u.app.data.AppLogger.error(
                    "Player",
                    "Ch='${currentListenerChannelName}' code=${error.errorCodeName} http=${httpStatus ?: "-"} catchup=$currentListenerIsCatchup msg=$msg"
                )
                state.lastErrorCodeName = error.errorCodeName
                state.errorText = StreamFormatResolver.friendlyPlaybackError(
                    errorCodeName = error.errorCodeName,
                    rawMessage = msg,
                    isCatchup = currentListenerIsCatchup,
                    httpStatusCode = httpStatus
                )
                state.isBuffering = false
            }
        }
        state.exoPlayer.addListener(listener)
        onDispose {
            state.exoPlayer.removeListener(listener)
            mediaSession.release()
            state.exoPlayer.release()
            if (latestMediaNotifToken == notifToken) {
                val nm = context.getSystemService(NotificationManager::class.java)
                nm?.cancel(MEDIA_NOTIF_ID)
            }
        }
    }

    LaunchedEffect(streamUrl) {
        autoRetryAttempts = 0
    }

    // Only reset retry budget after 20s of stable, error-free playback (avoids infinite
    // error -> brief ready -> error loops while still recovering cleanly after real playback).
    LaunchedEffect(state, streamUrl, state.errorText == null) {
        if (state.errorText == null) {
            delay(20_000L)
            autoRetryAttempts = 0
        }
    }

    LaunchedEffect(state.errorText, autoReconnect, isCatchupStream, streamUrl) {
        val err = state.errorText
        val code = state.lastErrorCodeName.orEmpty()
        if (err != null) {
            val maxRetries = CatchupLogic.RetryBackoffPolicy.MAX_AUTO_RETRIES
            if (CatchupLogic.RetryBackoffPolicy.shouldRetry(autoReconnect, code, isCatchupStream, autoRetryAttempts)) {
                val nextAttempt = autoRetryAttempts + 1
                val waitMs = CatchupLogic.RetryBackoffPolicy.delayMsForAttempt(nextAttempt)
                com.jiom3u.app.data.AppLogger.info(
                    "Player",
                    "Auto-retry $nextAttempt/$maxRetries in ${waitMs / 1000}s for '${channel.name}'"
                )
                delay(waitMs)
                if (state.errorText != null) {
                    autoRetryAttempts = nextAttempt
                    retryToken++
                }
            } else if (autoReconnect && autoRetryAttempts >= maxRetries) {
                if (autoRetryAttempts == maxRetries) {
                    autoRetryAttempts = maxRetries + 1
                    com.jiom3u.app.data.AppLogger.warn(
                        "Player",
                        "Auto-retry limit reached for '${channel.name}'; waiting for manual Retry"
                    )
                }
            }
        }
    }

    return state
}

@OptIn(UnstableApi::class)
private fun postMediaNotification(
    context: Context,
    mediaSession: MediaSession,
    title: String,
    subtitle: String,
    isPlaying: Boolean
) {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
        ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
    ) {
        return
    }
    runCatching {
        val nm = context.getSystemService(NotificationManager::class.java) ?: return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val existing = nm.getNotificationChannel(MEDIA_CHANNEL_ID)
            if (existing == null) {
                val channel = NotificationChannel(
                    MEDIA_CHANNEL_ID,
                    "Now Playing Controls",
                    NotificationManager.IMPORTANCE_LOW
                ).apply {
                    description = "Lock screen and notification playback controls"
                    setShowBadge(false)
                }
                nm.createNotificationChannel(channel)
            }
        }

        val pendingFlags = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        val openPending = PendingIntent.getActivity(
            context,
            2001,
            Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            pendingFlags
        )
        val prevPending = PendingIntent.getBroadcast(
            context,
            2002,
            Intent(ACTION_MEDIA_PREV).setPackage(context.packageName),
            pendingFlags
        )
        val playPausePending = PendingIntent.getBroadcast(
            context,
            2003,
            Intent(ACTION_MEDIA_PLAY_PAUSE).setPackage(context.packageName),
            pendingFlags
        )
        val nextPending = PendingIntent.getBroadcast(
            context,
            2004,
            Intent(ACTION_MEDIA_NEXT).setPackage(context.packageName),
            pendingFlags
        )

        val notification = NotificationCompat.Builder(context, MEDIA_CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_media_play)
            .setContentTitle(title)
            .setContentText(subtitle)
            .setSubText("JioM3U IPTV")
            .setContentIntent(openPending)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setOnlyAlertOnce(true)
            .setOngoing(isPlaying)
            .addAction(android.R.drawable.ic_media_previous, "Previous", prevPending)
            .addAction(
                if (isPlaying) android.R.drawable.ic_media_pause else android.R.drawable.ic_media_play,
                if (isPlaying) "Pause" else "Play",
                playPausePending
            )
            .addAction(android.R.drawable.ic_media_next, "Next", nextPending)
            .setStyle(
                MediaStyleNotificationHelper.MediaStyle(mediaSession)
                    .setShowActionsInCompactView(0, 1, 2)
            )
            .build()

        nm.notify(MEDIA_NOTIF_ID, notification)
    }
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

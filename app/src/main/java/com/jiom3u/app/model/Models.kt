package com.jiom3u.app.model

import kotlinx.serialization.Serializable

@Serializable
enum class PlaylistType {
    JIOTV_GO,
    M3U_URL,
    M3U_FILE,
    XTREAM
}

@Serializable
enum class JioTvQuality(val apiValue: String, val label: String) {
    AUTO("auto", "Auto"),
    HIGH("high", "High"),
    MEDIUM("medium", "Medium"),
    LOW("low", "Low")
}

@Serializable
enum class AspectRatioMode(val label: String) {
    FIT("Fit"),
    FILL("Fill"),
    ZOOM("Zoom")
}

@Serializable
data class Playlist(
    val id: String,
    val name: String,
    val type: PlaylistType,
    val sourceUrl: String = "",
    val epgUrl: String = "",
    val xtreamHost: String = "",
    val xtreamUsername: String = "",
    val xtreamPassword: String = "",
    val enabled: Boolean = true,
    val channelCount: Int = 0,
    val lastSyncedAt: Long = 0L
)

@Serializable
data class Channel(
    val id: String,
    val playlistId: String,
    val name: String,
    val originalName: String = name,
    val streamUrl: String,
    val logoUrl: String = "",
    val group: String = "General",
    val originalGroup: String = group,
    val tvgId: String = "",
    val language: String = "",
    val isHd: Boolean = false,
    val isCatchupAvailable: Boolean = false,
    val catchupSource: String = "",
    val catchupDays: Int = 0,
    val requiresSubscription: Boolean = false,
    val isJioChannel: Boolean = false,
    val jioChannelId: String = "",
    val manifestType: String = "",
    val drmLicenseType: String = "",
    val drmLicenseKey: String = "",
    val userAgent: String = "",
    val referer: String = "",
    val isFavorite: Boolean = false,
    val isHidden: Boolean = false,
    val isProtected: Boolean = false,
    val sortOrder: Int = 0,
    val lastPlayedAt: Long = 0L
)

@Serializable
data class EpgProgram(
    val channelKey: String,
    val title: String,
    val description: String = "",
    val category: String = "",
    val startMs: Long,
    val endMs: Long,
    val posterUrl: String = "",
    val srno: String = ""
) {
    fun progressAt(nowMs: Long): Float {
        val total = (endMs - startMs).coerceAtLeast(1L)
        return ((nowMs - startMs).toFloat() / total.toFloat()).coerceIn(0f, 1f)
    }

    fun isLiveAt(nowMs: Long): Boolean = nowMs in startMs..endMs
}

enum class ServerRunState {
    STOPPED,
    STARTING,
    RUNNING,
    ERROR
}

data class JioTvServerStatus(
    val state: ServerRunState = ServerRunState.STOPPED,
    val isRemoteMode: Boolean = false,
    val baseUrl: String = "http://127.0.0.1:5001",
    val isLoggedIn: Boolean = false,
    val errorMessage: String? = null,
    val lastLogs: List<String> = emptyList()
)

@Serializable
enum class AppThemeMode(val label: String, val subtitle: String) {
    SYSTEM("System", "Auto match"),
    LIGHT("Light", "Bright clean"),
    DUSK("Dusk", "Soft twilight"),
    DARK("Dark", "Deep slate"),
    OLED("OLED", "Pure black")
}

@Serializable
data class ProgramReminder(
    val id: String,
    val channelId: String,
    val channelName: String,
    val programTitle: String,
    val startMs: Long,
    val endMs: Long,
    val leadMinutes: Int = 5
) {
    val triggerAtMs: Long get() = startMs - leadMinutes * 60_000L
}

@Serializable
data class AppSettings(
    val jioUseRemoteServer: Boolean = false,
    val jioRemoteServerUrl: String = "",
    val jioPort: Int = 5001,
    val jioPublicLan: Boolean = false,
    val jioEnableDrm: Boolean = true,
    val jioEnableEpg: Boolean = true,
    val jioDisableTsHandler: Boolean = false,
    val jioAutoStart: Boolean = true,
    val jioDefaultQuality: JioTvQuality = JioTvQuality.AUTO,
    val jioHideSubscriptionChannels: Boolean = false,
    val defaultAspectRatio: AspectRatioMode = AspectRatioMode.FIT,
    val defaultAudioLanguage: String = "auto",
    val autoReconnect: Boolean = true,
    val autoResumeLastChannel: Boolean = false,
    val mobileDataMaxHeight: Int = 0, // 0 = no limit, or 360 / 480 / 720
    val hdOnlyOnWifi: Boolean = false,
    val freeEpgEnabled: Boolean = true,
    val customFreeEpgUrl: String = "",
    val customUserAgent: String = "",
    val preferGridView: Boolean = false,
    val pinLockEnabled: Boolean = false,
    val pinHash: String = "",
    val selectedPlaylistFilter: String = "ALL",
    val freeDefaultsBootstrapped: Boolean = false,
    val hasCompletedSetup: Boolean = false,
    val themeMode: AppThemeMode = AppThemeMode.DARK,
    val useDynamicColor: Boolean = true
)

@Serializable
enum class FreeTvSource(val label: String) {
    FREE_CODECS("Free-Codecs"),
    IPTV_ORG("iptv-org"),
    FREE_TV("Free-TV")
}

@Serializable
data class OnlineIptvList(
    val id: String,
    val name: String,
    val kind: String, // "country", "category", or "language"
    val code: String,
    val url: String,
    val fallbackUrl: String = "",
    val defaultLanguage: String = "",
    val workingCount: Int = 0,
    val totalCount: Int = 0,
    val checkedAt: Long = 0L,
    val sourceLabel: String = "free-codecs verified"
)

object AppLinks {
    const val TELEGRAM_SUPPORT_URL = "https://t.me/jiom3u_iptv"
    const val GITHUB_REPO_URL = "https://github.com/balveerjat7/jiom3u-iptv"
}

object EpgCatchupPolicy {
    const val DEFAULT_LOOKBACK_HOURS = 24
    const val DEFAULT_MAX_CATCHUP_DAYS = 7

    fun isPlayableCatchup(channel: Channel, program: EpgProgram, nowMs: Long): Boolean {
        if (program.endMs > nowMs) return false
        val maxDays = if (channel.catchupDays > 0) channel.catchupDays else DEFAULT_MAX_CATCHUP_DAYS
        val maxAgeMs = maxDays * 86_400_000L
        if (nowMs - program.startMs > maxAgeMs) return false
        return (channel.isJioChannel && channel.isCatchupAvailable) ||
            channel.catchupSource.isNotBlank()
    }
}

object StreamFormatResolver {
    const val MIME_KEY_HLS = "m3u8"
    const val MIME_KEY_DASH = "mpd"
    const val MIME_KEY_SS = "ss"

    fun isCatchupStream(streamUrl: String, hasCatchupTitle: Boolean): Boolean {
        if (hasCatchupTitle) return true
        val lower = streamUrl.lowercase()
        return lower.contains("/catchup/")
    }

    /**
     * URL-driven MIME resolution ensures HLS catch-up URLs (.m3u8 / /catchup/stream/)
     * are never forced through DASH (.mpd) parsing even when the live channel uses MPD/DRM.
     */
    fun resolveMimeTypeKey(
        streamUrl: String,
        channelManifestType: String,
        isCatchup: Boolean
    ): String? {
        val lower = streamUrl.lowercase()
        return when {
            lower.contains(".m3u8") || lower.contains("/catchup/stream/") -> MIME_KEY_HLS
            lower.contains(".mpd") || lower.contains("/render.mpd") || lower.contains("/live/mpd/") -> MIME_KEY_DASH
            lower.contains(".ism") -> MIME_KEY_SS
            !isCatchup && channelManifestType.equals("mpd", ignoreCase = true) -> MIME_KEY_DASH
            lower.contains("/live/") -> MIME_KEY_HLS
            else -> null
        }
    }

    fun shouldAttachChannelDrm(
        streamUrl: String,
        channelDrmLicenseKey: String,
        isCatchup: Boolean
    ): Boolean {
        if (channelDrmLicenseKey.isBlank() || isCatchup) return false
        val lower = streamUrl.lowercase()
        return !lower.contains(".m3u8") && !lower.contains("/catchup/")
    }

    /**
     * Errors that cannot heal themselves by re-loading the exact same URL after a few seconds.
     * HTTP 4xx (400/403/404) and malformed manifests caused endless 3.5s retry loops in logs.
     * Transient network disconnects/timeouts still auto-reconnect, bounded by RetryBackoffPolicy.
     */
    private val NON_RETRYABLE_ERROR_CODES = setOf(
        "ERROR_CODE_PARSING_MANIFEST_MALFORMED",
        "ERROR_CODE_PARSING_MANIFEST_UNSUPPORTED",
        "ERROR_CODE_PARSING_CONTAINER_MALFORMED",
        "ERROR_CODE_PARSING_CONTAINER_UNSUPPORTED",
        "ERROR_CODE_IO_BAD_HTTP_STATUS",
        "ERROR_CODE_CONTENT_UNSUPPORTED_TYPE",
        "ERROR_CODE_DRM_SCHEME_UNSUPPORTED"
    )

    fun shouldAutoReconnect(errorCodeName: String, isCatchup: Boolean): Boolean {
        if (errorCodeName in NON_RETRYABLE_ERROR_CODES) return false
        return true
    }

    fun friendlyPlaybackError(
        errorCodeName: String,
        rawMessage: String?,
        isCatchup: Boolean,
        httpStatusCode: Int? = null
    ): String {
        val raw = rawMessage.orEmpty()
        val combined = "$errorCodeName $raw"
        val code = httpStatusCode ?: when {
            combined.contains("54113") -> 54113
            Regex("""\b401\b""").containsMatchIn(raw) -> 401
            Regex("""\b403\b""").containsMatchIn(raw) -> 403
            Regex("""\b404\b""").containsMatchIn(raw) -> 404
            Regex("""\b429\b""").containsMatchIn(raw) -> 429
            Regex("""\b500\b""").containsMatchIn(raw) -> 500
            Regex("""\b502\b""").containsMatchIn(raw) -> 502
            Regex("""\b503\b""").containsMatchIn(raw) -> 503
            Regex("""\b504\b""").containsMatchIn(raw) -> 504
            else -> null
        }

        if (isCatchup) {
            return when {
                code == 403 || code == 401 -> "Catch-up access denied. Please re-login to JioTV."
                code == 404 || errorCodeName == "ERROR_CODE_IO_BAD_HTTP_STATUS" ->
                    "Catch-up is not available for this show on JioTV."
                code == 503 || code == 502 || code == 504 || code == 500 ->
                    "Catch-up server is busy right now. Try again shortly."
                errorCodeName == "ERROR_CODE_PARSING_MANIFEST_MALFORMED" ->
                    "Could not load this catch-up stream."
                errorCodeName == "ERROR_CODE_IO_NETWORK_CONNECTION_FAILED" ->
                    "No internet connection. Check your network."
                errorCodeName == "ERROR_CODE_IO_NETWORK_CONNECTION_TIMEOUT" ->
                    "Connection timed out. Please retry."
                else -> "Catch-up unavailable right now. Please retry."
            }
        }

        return when {
            code == 54113 -> "Channel server is temporarily down. Try again later."
            code == 401 || code == 403 -> "Access denied. Re-login to JioTV or channel may be geo-blocked."
            code == 404 -> "Channel stream not found or moved."
            code == 429 -> "Too many requests. Wait a moment and retry."
            code == 500 || code == 502 || code == 503 || code == 504 ->
                "Server is busy or down ($code). Try again shortly."
            errorCodeName == "ERROR_CODE_IO_BAD_HTTP_STATUS" ->
                "Channel stream could not be reached. Please retry."
            errorCodeName == "ERROR_CODE_IO_NETWORK_CONNECTION_FAILED" ->
                "No internet connection. Check your network."
            errorCodeName == "ERROR_CODE_IO_NETWORK_CONNECTION_TIMEOUT" ->
                "Connection timed out. Please retry."
            errorCodeName.startsWith("ERROR_CODE_DRM_") ->
                "DRM license error. Re-login or try another channel."
            errorCodeName.startsWith("ERROR_CODE_PARSING_") ->
                "Stream format not supported or unavailable."
            errorCodeName.startsWith("ERROR_CODE_DECODER_") ->
                "Video decoder error. Try lowering quality."
            else -> "Unable to play this channel right now."
        }
    }
}

data class AudioLanguageOption(
    val code: String,
    val label: String,
    val aliases: List<String> = emptyList()
)

object AudioLanguageOptions {
    val ALL: List<AudioLanguageOption> = listOf(
        AudioLanguageOption("auto", "Auto"),
        AudioLanguageOption("hi", "Hindi", listOf("hi", "hin", "hindi")),
        AudioLanguageOption("en", "English", listOf("en", "eng", "english")),
        AudioLanguageOption("ta", "Tamil", listOf("ta", "tam", "tamil")),
        AudioLanguageOption("te", "Telugu", listOf("te", "tel", "telugu")),
        AudioLanguageOption("bn", "Bengali", listOf("bn", "ben", "bengali", "bangla")),
        AudioLanguageOption("mr", "Marathi", listOf("mr", "mar", "marathi")),
        AudioLanguageOption("kn", "Kannada", listOf("kn", "kan", "kannada")),
        AudioLanguageOption("ml", "Malayalam", listOf("ml", "mal", "malayalam")),
        AudioLanguageOption("gu", "Gujarati", listOf("gu", "guj", "gujarati")),
        AudioLanguageOption("pa", "Punjabi", listOf("pa", "pan", "punjabi")),
        AudioLanguageOption("or", "Odia", listOf("or", "ori", "odia", "oriya")),
        AudioLanguageOption("ur", "Urdu", listOf("ur", "urd", "urdu"))
    )

    fun optionFor(code: String): AudioLanguageOption =
        ALL.firstOrNull { it.code.equals(code, ignoreCase = true) } ?: ALL.first()

    /**
     * Returns ISO-639-1 and ISO-639-2 codes for ExoPlayer's setPreferredAudioLanguages.
     */
    fun preferredExoCodes(code: String): List<String> {
        if (code.isBlank() || code.equals("auto", ignoreCase = true)) return emptyList()
        val opt = optionFor(code)
        if (opt.code == "auto") return emptyList()
        return opt.aliases.take(2).ifEmpty { listOf(opt.code) }
    }

    /**
     * Fallback matcher for IPTV tracks whose language tag is missing/und or encoded in the label.
     */
    fun matchesTrack(targetCode: String, trackLanguage: String?, trackLabel: String?): Boolean {
        if (targetCode.isBlank() || targetCode.equals("auto", ignoreCase = true)) return false
        val opt = optionFor(targetCode)
        if (opt.code == "auto") return false
        val langNorm = trackLanguage.orEmpty().trim().lowercase()
        val labelNorm = trackLabel.orEmpty().trim().lowercase()
        return opt.aliases.any { alias ->
            langNorm == alias ||
                langNorm.startsWith("$alias-") ||
                langNorm.startsWith("${alias}_") ||
                (alias.length >= 4 && labelNorm.contains(alias))
        }
    }
}

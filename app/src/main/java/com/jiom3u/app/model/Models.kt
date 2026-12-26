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
    SYSTEM("System", "Follow phone"),
    LIGHT("Light", "Bright clean"),
    DUSK("Dusk", "Soft twilight"),
    DARK("Dark", "Deep slate"),
    OLED("OLED", "Pure black")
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
    val autoReconnect: Boolean = true,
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

data class FreePlaylistPreset(
    val id: String,
    val name: String,
    val description: String,
    val m3uUrl: String,
    val fallbackUrls: List<String> = emptyList(),
    val badge: String = "FREE",
    val defaultLanguage: String = "",
    val autoLoadOnFirstLaunch: Boolean = false
)

val BUILTIN_FREE_PRESETS: List<FreePlaylistPreset> = listOf(
    FreePlaylistPreset(
        id = "free_iptv_india",
        name = "Free Live TV — India",
        description = "800+ free-to-air Indian channels fetched live (auto-fallback mirrors)",
        m3uUrl = "https://iptv-org.github.io/iptv/countries/in.m3u",
        fallbackUrls = listOf(
            "https://raw.githubusercontent.com/iptv-org/iptv/master/streams/in.m3u",
            "https://raw.githubusercontent.com/Free-TV/IPTV/master/playlists/playlist_india.m3u8",
            "https://cdn.jsdelivr.net/gh/Free-TV/IPTV@master/playlists/playlist_india.m3u8"
        ),
        badge = "INDIA",
        autoLoadOnFirstLaunch = true
    ),
    FreePlaylistPreset(
        id = "free_iptv_hindi",
        name = "Free Hindi TV",
        description = "340+ Hindi free public channels (no login needed)",
        m3uUrl = "https://iptv-org.github.io/iptv/languages/hin.m3u",
        fallbackUrls = listOf(
            "https://raw.githubusercontent.com/iptv-org/iptv/master/streams/in.m3u"
        ),
        badge = "HINDI",
        defaultLanguage = "Hindi"
    ),
    FreePlaylistPreset(
        id = "free_iptv_global",
        name = "Free-TV Global",
        description = "2,000+ curated free-to-air channels worldwide (auto-fallback CDN)",
        m3uUrl = "https://raw.githubusercontent.com/Free-TV/IPTV/master/playlist.m3u8",
        fallbackUrls = listOf(
            "https://cdn.jsdelivr.net/gh/Free-TV/IPTV@master/playlist.m3u8"
        ),
        badge = "GLOBAL"
    ),
    FreePlaylistPreset(
        id = "free_iptv_news",
        name = "Free Global News",
        description = "1,000+ live public news channels worldwide",
        m3uUrl = "https://iptv-org.github.io/iptv/categories/news.m3u",
        badge = "NEWS"
    ),
    FreePlaylistPreset(
        id = "free_iptv_movies",
        name = "Free Movies",
        description = "770+ free public movie streams",
        m3uUrl = "https://iptv-org.github.io/iptv/categories/movies.m3u",
        badge = "MOVIES"
    ),
    FreePlaylistPreset(
        id = "free_iptv_music",
        name = "Free Music",
        description = "770+ live 24x7 music channels",
        m3uUrl = "https://iptv-org.github.io/iptv/categories/music.m3u",
        badge = "MUSIC"
    ),
    FreePlaylistPreset(
        id = "free_iptv_sports",
        name = "Free Sports",
        description = "540+ free public sports channels",
        m3uUrl = "https://iptv-org.github.io/iptv/categories/sports.m3u",
        badge = "SPORTS"
    ),
    FreePlaylistPreset(
        id = "free_iptv_kids",
        name = "Free Kids",
        description = "460+ family & kids free-to-air channels",
        m3uUrl = "https://iptv-org.github.io/iptv/categories/kids.m3u",
        badge = "KIDS"
    ),
    FreePlaylistPreset(
        id = "free_iptv_docs",
        name = "Free Documentary",
        description = "230+ science, nature & documentary streams",
        m3uUrl = "https://iptv-org.github.io/iptv/categories/documentary.m3u",
        badge = "DOCS"
    )
)

package com.jiom3u.app

import android.app.Application
import coil.ImageLoader
import coil.ImageLoaderFactory
import coil.disk.DiskCache
import coil.memory.MemoryCache
import com.jiom3u.app.data.AppLogger
import com.jiom3u.app.data.AppUpdateManager
import com.jiom3u.app.data.ChannelDatabase
import com.jiom3u.app.data.PlaylistRepository
import com.jiom3u.app.data.ProgramReminderManager
import com.jiom3u.app.data.SettingsStore
import com.jiom3u.app.data.WatchHabitStore
import com.jiom3u.app.data.XtreamClient
import com.jiom3u.app.server.JioTvApiClient
import com.jiom3u.app.server.JioTvServerManager
import okhttp3.OkHttpClient
import java.util.concurrent.TimeUnit

class JioM3UApp : Application(), ImageLoaderFactory {
    lateinit var settingsStore: SettingsStore
        private set
    lateinit var watchHabitStore: WatchHabitStore
        private set
    lateinit var httpClient: OkHttpClient
        private set
    lateinit var database: ChannelDatabase
        private set
    lateinit var jioTvServerManager: JioTvServerManager
        private set
    lateinit var jioTvApiClient: JioTvApiClient
        private set
    lateinit var xtreamClient: XtreamClient
        private set
    lateinit var repository: PlaylistRepository
        private set
    lateinit var updateManager: AppUpdateManager
        private set
    lateinit var programReminderManager: ProgramReminderManager
        private set

    override fun onCreate() {
        super.onCreate()
        AppLogger.init(this)
        AppLogger.installCrashHandler(this)
        settingsStore = SettingsStore(this)
        watchHabitStore = WatchHabitStore(this)
        httpClient = OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(45, TimeUnit.SECONDS)
            .followRedirects(true)
            .followSslRedirects(true)
            .build()
        database = ChannelDatabase(this)
        jioTvServerManager = JioTvServerManager(this, settingsStore)
        jioTvApiClient = JioTvApiClient(httpClient)
        xtreamClient = XtreamClient(httpClient)
        repository = PlaylistRepository(
            context = this,
            db = database,
            settingsStore = settingsStore,
            jioApi = jioTvApiClient,
            xtreamClient = xtreamClient,
            httpClient = httpClient
        )
        updateManager = AppUpdateManager(this, httpClient)
        programReminderManager = ProgramReminderManager(this)
    }

    override fun newImageLoader(): ImageLoader {
        return ImageLoader.Builder(this)
            .okHttpClient(httpClient)
            .memoryCache {
                MemoryCache.Builder(this)
                    .maxSizePercent(0.12)
                    .build()
            }
            .diskCache {
                DiskCache.Builder()
                    .directory(cacheDir.resolve("image_cache"))
                    .maxSizeBytes(32L * 1024L * 1024L)
                    .build()
            }
            .allowRgb565(true)
            .crossfade(false)
            .respectCacheHeaders(false)
            .build()
    }
}

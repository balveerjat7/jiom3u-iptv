package com.jiom3u.app

import android.app.Application
import com.jiom3u.app.data.AppLogger
import com.jiom3u.app.data.AppUpdateManager
import com.jiom3u.app.data.ChannelDatabase
import com.jiom3u.app.data.PlaylistRepository
import com.jiom3u.app.data.ProgramReminderManager
import com.jiom3u.app.data.SettingsStore
import com.jiom3u.app.data.XtreamClient
import com.jiom3u.app.server.JioTvApiClient
import com.jiom3u.app.server.JioTvServerManager
import okhttp3.OkHttpClient
import java.util.concurrent.TimeUnit

class JioM3UApp : Application() {
    lateinit var settingsStore: SettingsStore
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
}

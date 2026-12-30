package com.jiom3u.app.ui

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.jiom3u.app.JioM3UApp
import com.jiom3u.app.data.AppLogger
import com.jiom3u.app.data.BackupManager
import com.jiom3u.app.data.BackupPayload
import com.jiom3u.app.data.BackupSummary
import com.jiom3u.app.data.DeadChannelChecker
import com.jiom3u.app.data.DeadChannelResult
import com.jiom3u.app.model.AppSettings
import com.jiom3u.app.model.CatchupLogic
import com.jiom3u.app.model.Channel
import com.jiom3u.app.model.EpgCatchupPolicy
import com.jiom3u.app.model.EpgProgram
import com.jiom3u.app.model.JioTvQuality
import com.jiom3u.app.model.JioTvServerStatus
import com.jiom3u.app.model.Playlist
import com.jiom3u.app.model.ServerRunState
import com.jiom3u.app.model.WatchHabitLogic
import com.jiom3u.app.model.WatchHabitProfile
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

data class ActivePlayback(
    val channel: Channel,
    val overrideUrl: String? = null,
    val quality: JioTvQuality = JioTvQuality.AUTO,
    val catchupTitle: String? = null,
    val catchupPosterUrl: String? = null,
    val overrideDrmLicenseUrl: String? = null,
    val overrideDrmLicenseType: String? = null,
    // When true, ask the player to force the highest supported bitrate
    // (used for "High" setting) while still using the adaptive stream.
    val preferMaxQuality: Boolean = false
)

data class DeadCheckUiState(
    val scopeLabel: String = "",
    val total: Int = 0,
    val checked: Int = 0,
    val aliveCount: Int = 0,
    val skippedCount: Int = 0,
    val deadResults: List<DeadChannelResult> = emptyList(),
    val isRunning: Boolean = false
)

class MainViewModel(application: Application) : AndroidViewModel(application) {
    private val app = application as JioM3UApp
    val settingsStore = app.settingsStore
    val watchHabitStore = app.watchHabitStore
    val repository = app.repository
    val serverManager = app.jioTvServerManager
    private val jioApi = app.jioTvApiClient
    private val deadChannelChecker = DeadChannelChecker(app.httpClient)

    private var habitSessionChannel: Channel? = null
    private var sessionPreferredQuality: JioTvQuality? = null
    private var habitSessionProgram: EpgProgram? = null
    private var habitSessionStartMs: Long = 0L

    private val _deadCheckState = MutableStateFlow(DeadCheckUiState())
    val deadCheckState: StateFlow<DeadCheckUiState> = _deadCheckState.asStateFlow()

    private val _showDeadCheckDialog = MutableStateFlow(false)
    val showDeadCheckDialog: StateFlow<Boolean> = _showDeadCheckDialog.asStateFlow()

    private var deadCheckJob: Job? = null

    val settings: StateFlow<AppSettings> = settingsStore.settings
    val watchHabitProfile: StateFlow<WatchHabitProfile> = watchHabitStore.profile
    val serverStatus: StateFlow<JioTvServerStatus> = serverManager.status
    val playlists: StateFlow<List<Playlist>> = repository.playlists
    val allChannels: StateFlow<List<Channel>> = repository.channels
    val nowPlaying: StateFlow<Map<String, EpgProgram>> = repository.nowPlaying
    val nextPlaying: StateFlow<Map<String, EpgProgram>> = repository.nextPlaying
    val upcomingEpg: StateFlow<Map<String, List<EpgProgram>>> = repository.upcomingEpg

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _selectedCategory = MutableStateFlow("All")
    val selectedCategory: StateFlow<String> = _selectedCategory.asStateFlow()

    private val _selectedLanguage = MutableStateFlow("All")
    val selectedLanguage: StateFlow<String> = _selectedLanguage.asStateFlow()

    // Drawer category is synced with the Home/Live TV category so a selection on
    // either screen is reflected on the other. Both read/write the same state.
    val playerDrawerCategory: StateFlow<String> = _selectedCategory

    fun selectPlayerDrawerCategory(category: String) {
        _selectedCategory.value = category
    }

    /** Channel pool visible in the player drawer for the current category + language. */
    fun playerSwipeChannels(category: String = _selectedCategory.value): List<Channel> =
        com.jiom3u.app.model.PlayerSwipeLogic.resolvePool(
            channels = visibleChannels.value,
            language = _selectedLanguage.value,
            category = category
        )

    private val _favoritesOnly = MutableStateFlow(false)
    val favoritesOnly: StateFlow<Boolean> = _favoritesOnly.asStateFlow()

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    private val _activePlayback = MutableStateFlow<ActivePlayback?>(null)
    val activePlayback: StateFlow<ActivePlayback?> = _activePlayback.asStateFlow()

    private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val messages: SharedFlow<String> = _messages.asSharedFlow()

    private val _isLocked = MutableStateFlow(
        settingsStore.current.pinLockEnabled && settingsStore.current.pinHash.isNotBlank()
    )
    val isLocked: StateFlow<Boolean> = _isLocked.asStateFlow()

    private val cacheLoaded = MutableStateFlow(false)
    private var autoSyncedOnce = false
    private var epgRetryJob: kotlinx.coroutines.Job? = null

    val visibleChannels: StateFlow<List<Channel>> = combine(
        allChannels,
        settings
    ) { list, s ->
        list.filter { ch ->
            !ch.isHidden && !(s.jioHideSubscriptionChannels && ch.isJioChannel && ch.requiresSubscription)
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val hiddenChannels: StateFlow<List<Channel>> = combine(allChannels) { (list) ->
        list.filter { it.isHidden }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val recentChannels: StateFlow<List<Channel>> = combine(visibleChannels) { (list) ->
        list.filter { it.lastPlayedAt > 0L }.sortedByDescending { it.lastPlayedAt }.take(12)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val availableCategories: StateFlow<List<String>> = combine(
        visibleChannels,
        settings,
        _selectedLanguage
    ) { list, s, lang ->
        val filtered = list.filter { ch ->
            (s.selectedPlaylistFilter == "ALL" || ch.playlistId == s.selectedPlaylistFilter) &&
                (lang == "All" || ch.language.equals(lang, ignoreCase = true))
        }
        val cats = filtered.map { it.group }.filter { it.isNotBlank() }.distinct().sorted()
        listOf("All", "Favorites") + cats
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), listOf("All", "Favorites"))

    val availableLanguages: StateFlow<List<String>> = combine(
        visibleChannels,
        settings
    ) { list, s ->
        val filtered = if (s.selectedPlaylistFilter == "ALL") list else list.filter { it.playlistId == s.selectedPlaylistFilter }
        val langs = filtered.map { it.language }.filter { it.isNotBlank() }.distinct().sorted()
        listOf("All") + langs
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), listOf("All"))

    private val filterPair = combine(_selectedCategory, _selectedLanguage) { cat, lang -> cat to lang }

    val filteredChannels: StateFlow<List<Channel>> = combine(
        visibleChannels,
        settings,
        filterPair,
        _favoritesOnly,
        _searchQuery
    ) { list, s, (cat, lang), favOnly, q ->
        val trimmed = q.trim()
        list.filter { ch ->
            if (s.selectedPlaylistFilter != "ALL" && ch.playlistId != s.selectedPlaylistFilter) return@filter false
            if (lang != "All" && !ch.language.equals(lang, ignoreCase = true)) return@filter false
            if (favOnly && !ch.isFavorite) return@filter false
            if (cat == "Favorites" && !ch.isFavorite) return@filter false
            if (cat != "All" && cat != "Favorites" && ch.group != cat) return@filter false
            if (trimmed.isNotBlank()) {
                ch.name.contains(trimmed, ignoreCase = true) ||
                    ch.group.contains(trimmed, ignoreCase = true) ||
                    ch.language.contains(trimmed, ignoreCase = true)
            } else true
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private val _isLoadingFreeChannels = MutableStateFlow(false)
    val isLoadingFreeChannels: StateFlow<Boolean> = _isLoadingFreeChannels.asStateFlow()

    private val _showSetupWizard = MutableStateFlow(false)
    val showSetupWizard: StateFlow<Boolean> = _showSetupWizard.asStateFlow()

    val updateManager = app.updateManager
    val reminderManager = app.programReminderManager
    val reminders: StateFlow<List<com.jiom3u.app.model.ProgramReminder>> = reminderManager.reminders

    private var autoResumedOnce = false

    private val _audioOnlyMode = MutableStateFlow(false)
    val audioOnlyMode: StateFlow<Boolean> = _audioOnlyMode.asStateFlow()

    val networkKind: StateFlow<com.jiom3u.app.data.NetworkKind> =
        com.jiom3u.app.data.DataUsagePolicy.observeNetworkKind(app)
            .stateIn(
                viewModelScope,
                SharingStarted.WhileSubscribed(5_000),
                com.jiom3u.app.data.DataUsagePolicy.detectNetworkKind(app)
            )

    fun setAudioOnlyMode(enabled: Boolean) {
        _audioOnlyMode.value = enabled
        emitMessage(
            if (enabled) "Audio-only mode ON — screen can turn off to save data & battery"
            else "Switched back to video"
        )
    }

    fun toggleAudioOnlyMode() {
        setAudioOnlyMode(!_audioOnlyMode.value)
    }

    private val _availableUpdate = MutableStateFlow<com.jiom3u.app.data.UpdateInfo?>(null)
    val availableUpdate: StateFlow<com.jiom3u.app.data.UpdateInfo?> = _availableUpdate.asStateFlow()

    private val _showUpdateDialog = MutableStateFlow(false)
    val showUpdateDialog: StateFlow<Boolean> = _showUpdateDialog.asStateFlow()

    private val _isCheckingUpdate = MutableStateFlow(false)
    val isCheckingUpdate: StateFlow<Boolean> = _isCheckingUpdate.asStateFlow()

    private val _updateDownloadState = MutableStateFlow<com.jiom3u.app.data.UpdateDownloadState>(
        com.jiom3u.app.data.UpdateDownloadState.Idle
    )
    val updateDownloadState: StateFlow<com.jiom3u.app.data.UpdateDownloadState> = _updateDownloadState.asStateFlow()

    private val _updateStatusText = MutableStateFlow("")
    val updateStatusText: StateFlow<String> = _updateStatusText.asStateFlow()

    private var updateDownloadJob: kotlinx.coroutines.Job? = null

    init {
        viewModelScope.launch {
            repository.loadFromCache()
            cacheLoaded.value = true
            val s = settingsStore.current
            if (!s.hasCompletedSetup && allChannels.value.isEmpty()) {
                _showSetupWizard.value = true
            }
            if (s.jioUseRemoteServer) {
                serverManager.checkRemoteHealth()
            } else if (s.jioAutoStart) {
                serverManager.requestServiceStart()
            }
        }

        // Silently check GitHub for newer app release shortly after launch
        viewModelScope.launch {
            delay(2_500L)
            checkForUpdate(manual = false)
        }

        // Auto-sync JioTV channels once server becomes running & logged in if cache is empty
        viewModelScope.launch {
            serverStatus.collect { st ->
                if (st.state == ServerRunState.RUNNING && st.isLoggedIn && !autoSyncedOnce) {
                    cacheLoaded.first { it }
                    val hasJio = allChannels.value.any { it.isJioChannel }
                    if (hasJio) {
                        autoSyncedOnce = true
                        if (nowPlaying.value.isEmpty() && settingsStore.current.jioEnableEpg) {
                            scheduleJioEpgRetry()
                        }
                    } else {
                        val res = repository.syncJioTvChannels()
                        if (res.isSuccess) {
                            autoSyncedOnce = true
                            val count = res.getOrDefault(0)
                            emitMessage("Synced $count JioTV channels")
                            if (settingsStore.current.jioEnableEpg) {
                                scheduleJioEpgRetry()
                            }
                        }
                    }
                }
            }
        }

        // Self-heal stale selectedPlaylistFilter (e.g. if the active playlist was deleted or disabled)
        viewModelScope.launch {
            cacheLoaded.first { it }
            combine(playlists, settings) { list, s -> list to s.selectedPlaylistFilter }
                .collect { (list, selectedId) ->
                    if (selectedId != "ALL" && list.none { it.id == selectedId && it.enabled }) {
                        selectPlaylistFilter("ALL")
                    }
                }
        }

        // Keep live EPG now/next guide fresh every 60 seconds
        viewModelScope.launch {
            while (true) {
                delay(60_000L)
                repository.refreshNowPlaying()
            }
        }
    }

    fun checkForUpdate(manual: Boolean = true) {
        if (_isCheckingUpdate.value) return
        viewModelScope.launch {
            _isCheckingUpdate.value = true
            if (manual) _updateStatusText.value = "Checking for updates..."
            val res = updateManager.checkForUpdate()
            _isCheckingUpdate.value = false
            res.onSuccess { info ->
                if (info != null) {
                    _availableUpdate.value = info
                    _updateStatusText.value = "Update available: v${info.versionName}"
                    _showUpdateDialog.value = true
                } else {
                    _availableUpdate.value = null
                    _updateStatusText.value = "You're on the latest version (v${com.jiom3u.app.BuildConfig.VERSION_NAME})"
                    if (manual) {
                        emitMessage("App is up to date (v${com.jiom3u.app.BuildConfig.VERSION_NAME})")
                    }
                }
            }.onFailure { err ->
                _updateStatusText.value = if (manual) (err.message ?: "Update check failed") else ""
                if (manual) {
                    emitMessage(err.message ?: "Could not check for updates")
                }
            }
        }
    }

    fun reopenUpdateDialog() {
        if (_availableUpdate.value != null) {
            _showUpdateDialog.value = true
        }
    }

    fun dismissUpdateDialog() {
        _showUpdateDialog.value = false
    }

    fun startUpdateDownload() {
        val info = _availableUpdate.value ?: return
        if (updateDownloadJob?.isActive == true) return
        updateDownloadJob = viewModelScope.launch {
            val res = updateManager.downloadApk(info) { state ->
                _updateDownloadState.value = state
            }
            res.onSuccess { file ->
                if (updateManager.canInstallPackages()) {
                    updateManager.launchInstaller(file).onFailure {
                        emitMessage("Tap Install Now: ${it.message}")
                    }
                } else {
                    emitMessage("Allow 'Install unknown apps' to install v${info.versionName}")
                }
            }
        }
    }

    fun cancelUpdateDownload() {
        updateDownloadJob?.cancel()
        updateDownloadJob = null
        _updateDownloadState.value = com.jiom3u.app.data.UpdateDownloadState.Idle
    }

    fun installDownloadedUpdate() {
        val state = _updateDownloadState.value
        if (state is com.jiom3u.app.data.UpdateDownloadState.ReadyToInstall) {
            if (!updateManager.canInstallPackages()) {
                updateManager.openInstallPermissionSettings()
            } else {
                viewModelScope.launch {
                    updateManager.launchInstaller(state.apkFile).onFailure {
                        emitMessage("Could not launch installer: ${it.message}")
                    }
                }
            }
        }
    }

    private fun scheduleJioEpgRetry() {
        if (epgRetryJob?.isActive == true) return
        epgRetryJob = viewModelScope.launch {
            repeat(3) { attempt ->
                if (attempt > 0) delay(30_000L)
                val res = repository.syncJioEpgXml()
                if (res.isSuccess && (res.getOrNull() ?: 0) > 0) return@launch
            }
        }
    }

    fun prefetchEpgFor(channel: Channel) {
        if (!channel.isJioChannel) return
        if (repository.getCurrentProgramFor(channel, nowPlaying.value) != null) return
        viewModelScope.launch {
            repository.prefetchJioChannelEpg(channel.jioChannelId, includeTomorrow = false)
        }
    }

    fun prefetchExtendedEpgFor(channel: Channel, force: Boolean = false) {
        if (!channel.isJioChannel) return
        viewModelScope.launch(Dispatchers.Default) {
            val now = System.currentTimeMillis()
            val existing = repository.getUpcomingProgramsFor(channel, upcomingEpg.value, now)
            val latestEnd = existing.maxOfOrNull { it.endMs } ?: 0L
            if (!force && existing.isNotEmpty() && latestEnd >= now + 34L * 3600_000L) return@launch
            repository.prefetchJioChannelEpg(channel.jioChannelId, includeTomorrow = true, force = force)
        }
    }

    fun refreshGuideFor(channels: List<Channel>) {
        viewModelScope.launch {
            _isBusy.value = true
            val hasJio = allChannels.value.any { it.isJioChannel }
            val xmlRes = if (hasJio) repository.syncJioEpgXml() else null
            val jioTargets = channels.filter { it.isJioChannel }.take(15)
            jioTargets.forEachIndexed { idx, ch ->
                repository.prefetchJioChannelEpg(
                    jioChannelId = ch.jioChannelId,
                    includeTomorrow = true,
                    force = true,
                    refreshMaps = idx == jioTargets.lastIndex || (idx + 1) % 5 == 0
                )
            }
            if (jioTargets.isNotEmpty()) {
                repository.refreshNowPlaying()
            }
            val freeRes = if (settingsStore.current.freeEpgEnabled && allChannels.value.any { !it.isJioChannel }) {
                repository.syncFreePlaylistsEpg(forceRefreshConfig = true)
            } else null
            _isBusy.value = false

            val freeCount = freeRes?.getOrNull() ?: 0
            val jioCount = xmlRes?.getOrNull()
            when {
                jioCount != null && freeCount > 0 ->
                    emitMessage("Guide refreshed (JioTV: $jioCount, Free TV: $freeCount)")
                jioCount != null ->
                    emitMessage("Guide refreshed ($jioCount XML entries + 36h live schedule)")
                freeCount > 0 ->
                    emitMessage("Free TV guide refreshed ($freeCount matched entries)")
                jioTargets.isNotEmpty() ->
                    emitMessage("Refreshed 36h live guide for ${jioTargets.size} channels")
                freeRes?.isFailure == true ->
                    emitMessage("Free EPG failed: ${freeRes.exceptionOrNull()?.message}")
                else ->
                    emitMessage("EPG not ready yet: ${xmlRes?.exceptionOrNull()?.message ?: "no data"}")
            }
        }
    }

    fun syncFreeEpg() {
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.syncFreePlaylistsEpg(forceRefreshConfig = true)
            _isBusy.value = false
            res.onSuccess { count ->
                emitMessage(
                    if (count > 0) "Synced $count Free TV EPG entries"
                    else "No matching Free TV EPG entries found"
                )
            }.onFailure {
                emitMessage("Free EPG failed: ${it.message}")
            }
        }
    }

    fun emitMessage(msg: String) {
        _messages.tryEmit(msg)
    }

    fun setSearchQuery(q: String) {
        _searchQuery.value = q
    }

    fun selectCategory(cat: String) {
        _selectedCategory.value = cat
    }

    fun selectLanguage(lang: String) {
        _selectedLanguage.value = lang
    }

    fun toggleFavoritesOnly() {
        _favoritesOnly.value = !_favoritesOnly.value
    }

    fun selectPlaylistFilter(playlistId: String) {
        settingsStore.update { it.copy(selectedPlaylistFilter = playlistId) }
        _selectedCategory.value = "All"
        _selectedLanguage.value = "All"
    }

    fun toggleGridView() {
        settingsStore.update { it.copy(preferGridView = !it.preferGridView) }
    }

    private val _isPlayerFullscreen = MutableStateFlow(false)
    val isPlayerFullscreen: StateFlow<Boolean> = _isPlayerFullscreen.asStateFlow()

    private val _previousChannel = MutableStateFlow<Channel?>(null)
    val previousChannel: StateFlow<Channel?> = _previousChannel.asStateFlow()

    private val _protectionUnlocked = MutableStateFlow(false)
    val protectionUnlocked: StateFlow<Boolean> = _protectionUnlocked.asStateFlow()

    fun enterFullscreen() {
        if (_activePlayback.value != null) {
            _isPlayerFullscreen.value = true
        }
    }

    fun exitFullscreen() {
        _isPlayerFullscreen.value = false
    }

    fun playChannel(
        channel: Channel,
        quality: JioTvQuality? = null,
        forceFullscreen: Boolean? = null
    ) {
        autoResumedOnce = true
        val prev = _activePlayback.value?.channel
        if (prev != null && prev.id != channel.id) {
            _previousChannel.value = prev
        }
        val s = settingsStore.current
        if (quality != null) {
            sessionPreferredQuality = quality
        }
        val requestedQuality = com.jiom3u.app.model.JioQualityResolver.pickEffectivePreferredQuality(
            explicitQuality = quality,
            sessionPreferredQuality = sessionPreferredQuality,
            settingsDefaultQuality = s.jioDefaultQuality
        )
        // Settings is the source of truth: Data-saver caps always win.
        // When "High" is chosen (and no cap applies), preferMax becomes true so
        // we request the adaptive stream and the player picks the highest
        // available bitrate (e.g. 1080p) instead of the fixed "high" (often 720p).
        val effectiveQuality = if (channel.isJioChannel) {
            com.jiom3u.app.data.DataUsagePolicy.computeEffectiveJioQuality(
                preferred = requestedQuality,
                networkKind = networkKind.value,
                mobileDataMaxHeight = s.mobileDataMaxHeight,
                hdOnlyOnWifi = s.hdOnlyOnWifi
            )
        } else {
            requestedQuality
        }
        // "High" means "give me max available quality": use the adaptive (AUTO)
        // manifest and let the player force highest bitrate. Data-saver cap wins.
        val preferMax = channel.isJioChannel &&
            requestedQuality == JioTvQuality.HIGH &&
            com.jiom3u.app.data.DataUsagePolicy.computeMaxVideoHeight(
                networkKind = networkKind.value,
                mobileDataMaxHeight = s.mobileDataMaxHeight,
                hdOnlyOnWifi = s.hdOnlyOnWifi
            ) == com.jiom3u.app.data.DataUsagePolicy.UNLIMITED_HEIGHT
        val url = com.jiom3u.app.model.JioQualityResolver.resolveJioLiveStreamUrl(
            channel = channel,
            baseUrl = settingsStore.effectiveJioBaseUrl(),
            effectiveQuality = effectiveQuality,
            preferMax = preferMax
        )
        _activePlayback.value = ActivePlayback(
            channel = channel,
            overrideUrl = url,
            quality = effectiveQuality,
            preferMaxQuality = preferMax
        )
        beginHabitSession(channel, repository.getCurrentProgramFor(channel, nowPlaying.value))
        if (forceFullscreen != null) {
            _isPlayerFullscreen.value = forceFullscreen
        }
        viewModelScope.launch {
            repository.markPlayed(channel)
            if (channel.isJioChannel) {
                repository.prefetchJioChannelEpg(channel.jioChannelId)
            }
        }
    }

    fun tryAutoResumeLastChannel() {
        if (autoResumedOnce) return
        if (!settingsStore.current.autoResumeLastChannel) return
        if (_activePlayback.value != null) {
            autoResumedOnce = true
            return
        }
        viewModelScope.launch {
            cacheLoaded.first { it }
            if (autoResumedOnce || _activePlayback.value != null || !settingsStore.current.autoResumeLastChannel) {
                return@launch
            }
            val lastChannel = allChannels.value
                .filter { !it.isHidden && it.lastPlayedAt > 0L }
                .maxByOrNull { it.lastPlayedAt }
            if (lastChannel == null) {
                autoResumedOnce = true
                return@launch
            }
            if (lastChannel.isProtected && settingsStore.current.pinHash.isNotBlank() && !_protectionUnlocked.value) {
                autoResumedOnce = true
                return@launch
            }
            if (lastChannel.isJioChannel) {
                awaitJioServerReady(timeoutMs = 8_000L)
            }
            if (!autoResumedOnce && _activePlayback.value == null) {
                playChannel(lastChannel)
                emitMessage("Resumed ${lastChannel.name}")
            }
        }
    }

    suspend fun findChannelByIdAfterLoad(channelId: String): Channel? {
        cacheLoaded.first { it }
        return allChannels.value.firstOrNull { it.id == channelId }
    }

    fun setProgramReminder(channel: Channel, program: EpgProgram, leadMinutes: Int = 5) {
        reminderManager.scheduleReminder(channel, program, leadMinutes)
            .onSuccess {
                val leadText = if (leadMinutes <= 0) "at start" else "${leadMinutes}m before"
                emitMessage("Reminder set for ${program.title} ($leadText)")
            }
            .onFailure {
                emitMessage(it.message ?: "Could not set reminder")
            }
    }

    fun cancelProgramReminder(reminderId: String) {
        reminderManager.cancelReminder(reminderId)
        emitMessage("Reminder cancelled")
    }

    fun clearAllReminders() {
        reminderManager.clearAll()
        emitMessage("All reminders cleared")
    }

    fun recallLastChannel(): Channel? {
        val prev = _previousChannel.value ?: return null
        playChannel(prev)
        return prev
    }

    fun playAdjacentChannel(delta: Int, respectDrawerCategory: Boolean = false): Channel? {
        val current = _activePlayback.value?.channel ?: return null
        // Swipe/next-prev in the full-screen player follows the category+language
        // chosen in that player's drawer; mini-player/system actions keep the
        // global filtered list.
        val pool = if (respectDrawerCategory) {
            playerSwipeChannels().ifEmpty { visibleChannels.value }
        } else {
            filteredChannels.value.ifEmpty { visibleChannels.value }
        }
        if (pool.size <= 1) return null
        val idx = pool.indexOfFirst { it.id == current.id }
        val nextIdx = if (idx < 0) 0 else ((idx + delta) % pool.size + pool.size) % pool.size
        val next = pool[nextIdx]
        // Keep the channel's own quality choice when swiping; only fall back to
        // the default when there is no active playback context.
        val q = _activePlayback.value?.quality ?: settingsStore.current.jioDefaultQuality
        playChannel(next, q)
        return next
    }

    fun switchQuality(quality: JioTvQuality) {
        val current = _activePlayback.value ?: return
        if (!current.channel.isJioChannel) return
        sessionPreferredQuality = quality
        val s = settingsStore.current
        val effectiveQuality = com.jiom3u.app.data.DataUsagePolicy.computeEffectiveJioQuality(
            preferred = quality,
            networkKind = networkKind.value,
            mobileDataMaxHeight = s.mobileDataMaxHeight,
            hdOnlyOnWifi = s.hdOnlyOnWifi
        )
        val preferMax = quality == JioTvQuality.HIGH &&
            com.jiom3u.app.data.DataUsagePolicy.computeMaxVideoHeight(
                networkKind = networkKind.value,
                mobileDataMaxHeight = s.mobileDataMaxHeight,
                hdOnlyOnWifi = s.hdOnlyOnWifi
            ) == com.jiom3u.app.data.DataUsagePolicy.UNLIMITED_HEIGHT
        val url = com.jiom3u.app.model.JioQualityResolver.resolveJioLiveStreamUrl(
            channel = current.channel,
            baseUrl = settingsStore.effectiveJioBaseUrl(),
            effectiveQuality = effectiveQuality,
            preferMax = preferMax
        )
        _activePlayback.value = current.copy(
            overrideUrl = url,
            quality = effectiveQuality,
            catchupTitle = null,
            catchupPosterUrl = null,
            overrideDrmLicenseUrl = null,
            overrideDrmLicenseType = null,
            preferMaxQuality = preferMax
        )
    }

    private var catchupResolveJob: Job? = null

    fun playCatchup(channel: Channel, program: EpgProgram) {
        if (!channel.isJioChannel) {
            startCatchupPlayback(channel, program)
            return
        }
        if (!channel.isCatchupAvailable) {
            emitMessage("Catch-up is not available for this channel on JioTV.")
            return
        }
        // Cancel any in-flight resolution from a rapid previous tap so only the last tap plays.
        catchupResolveJob?.cancel()
        catchupResolveJob = viewModelScope.launch {
            try {
                val resolved = ensureJioSrno(channel, program)
                if (resolved == null || CatchupLogic.normalizeSrno(resolved.srno).isBlank()) {
                    AppLogger.warn(
                        "Catchup",
                        "srno not found for '${channel.name}' '${program.title}' start=${program.startMs}"
                    )
                    emitMessage("Catch-up details not found for this show right now.")
                    return@launch
                }
                val cleanProgram = resolved.copy(srno = CatchupLogic.normalizeSrno(resolved.srno))
                val baseUrl = settingsStore.effectiveJioBaseUrl()
                val q = settingsStore.current.jioDefaultQuality.apiValue
                val renderRes = jioApi.fetchCatchupRender(baseUrl, channel.jioChannelId, cleanProgram, quality = q)
                val info = renderRes.getOrNull()
                if (info != null) {
                    AppLogger.info(
                        "Catchup",
                        "Catch-up ready '${channel.name}' '${cleanProgram.title}' drm=${info.isDrm} srno=${cleanProgram.srno}"
                    )
                    _activePlayback.value = ActivePlayback(
                        channel = channel,
                        overrideUrl = info.playUrl,
                        quality = settingsStore.current.jioDefaultQuality,
                        catchupTitle = cleanProgram.title,
                        catchupPosterUrl = cleanProgram.posterUrl.takeIf { it.isNotBlank() },
                        overrideDrmLicenseUrl = info.licenseUrl.takeIf { it.isNotBlank() },
                        overrideDrmLicenseType = if (info.licenseUrl.isNotBlank()) "widevine" else null
                    )
                    beginHabitSession(channel, cleanProgram)
                } else if (channel.drmLicenseKey.isBlank()) {
                    // Non-DRM channel fallback: direct HLS catch-up stream endpoint.
                    val fallbackUrl = jioApi.buildCatchupUrl(baseUrl, channel.jioChannelId, cleanProgram)
                    _activePlayback.value = ActivePlayback(
                        channel = channel,
                        overrideUrl = fallbackUrl,
                        quality = settingsStore.current.jioDefaultQuality,
                        catchupTitle = cleanProgram.title,
                        catchupPosterUrl = cleanProgram.posterUrl.takeIf { it.isNotBlank() }
                    )
                } else {
                    val reason = renderRes.exceptionOrNull()?.message.orEmpty()
                    AppLogger.warn("Catchup", "Catch-up render failed for '${channel.name}': $reason")
                    emitMessage("Could not start catch-up for this show. Please try again or watch Live.")
                }
            } catch (ce: CancellationException) {
                throw ce
            } catch (t: Throwable) {
                AppLogger.error("Catchup", "Catch-up launch failed", t)
                emitMessage("Could not start catch-up: ${t.message ?: "unexpected error"}")
            }
        }
    }

    private suspend fun ensureJioSrno(channel: Channel, program: EpgProgram): EpgProgram? {
        val existingSrno = CatchupLogic.normalizeSrno(program.srno)
        if (existingSrno.isNotBlank()) return program.copy(srno = existingSrno)
        // Check local SQLite cache first so already-prefetched srno is reused without network.
        repository.findCachedJioProgram(channel.jioChannelId, program)?.let { cached ->
            if (CatchupLogic.normalizeSrno(cached.srno).isNotBlank()) return cached
        }
        return resolveJioCatchupProgram(channel, program)
    }

    private suspend fun resolveJioCatchupProgram(channel: Channel, program: EpgProgram): EpgProgram? {
        val now = System.currentTimeMillis()
        val maxBack = (if (channel.catchupDays > 0) channel.catchupDays else EpgCatchupPolicy.DEFAULT_MAX_CATCHUP_DAYS)
            .coerceIn(1, EpgCatchupPolicy.DEFAULT_MAX_CATCHUP_DAYS)
        val offsets = CatchupLogic.candidateDayOffsets(program.startMs, now, maxDaysBack = maxBack)
        var fetchedAny = false
        for (offset in offsets) {
            val res = repository.fetchJioChannelSchedule(channel.jioChannelId, offset, refreshMaps = false)
            val epg = res.getOrNull().orEmpty()
            if (epg.isNotEmpty()) fetchedAny = true
            val match = CatchupLogic.CatchupMatchPolicy.findBestMatch(epg, program)
            if (match != null && CatchupLogic.normalizeSrno(match.srno).isNotBlank()) {
                if (fetchedAny) repository.refreshNowPlaying()
                return CatchupLogic.CatchupMatchPolicy.mergeTargetWithMatch(program, match)
            }
        }
        if (fetchedAny) repository.refreshNowPlaying()
        return null
    }

    private fun startCatchupPlayback(channel: Channel, program: EpgProgram) {
        val url = if (channel.catchupSource.isNotBlank()) {
            CatchupLogic.CatchupTemplate.expand(
                template = channel.catchupSource,
                startMs = program.startMs,
                endMs = program.endMs,
                tz = java.util.TimeZone.getDefault()
            )
        } else {
            channel.streamUrl
        }
        _activePlayback.value = ActivePlayback(
            channel = channel,
            overrideUrl = url,
            quality = settingsStore.current.jioDefaultQuality,
            catchupTitle = program.title,
            catchupPosterUrl = program.posterUrl.takeIf { it.isNotBlank() },
            overrideDrmLicenseUrl = null,
            overrideDrmLicenseType = null
        )
    }

    private fun flushHabitSession() {
        val ch = habitSessionChannel ?: return
        val start = habitSessionStartMs
        val prog = habitSessionProgram
        habitSessionChannel = null
        habitSessionProgram = null
        habitSessionStartMs = 0L
        if (start <= 0L) return
        val durationMs = System.currentTimeMillis() - start
        if (durationMs >= WatchHabitLogic.MIN_WATCH_DURATION_MS) {
            watchHabitStore.recordWatch(ch, prog, durationMs)
        }
    }

    private fun beginHabitSession(channel: Channel, program: EpgProgram?) {
        flushHabitSession()
        if (channel.isHidden) return
        habitSessionChannel = channel
        habitSessionProgram = program
        habitSessionStartMs = System.currentTimeMillis()
    }

    fun hideDiscoverShow(title: String) {
        watchHabitStore.hideShow(title)
        emitMessage("Hidden \"$title\" from Discover")
    }

    fun unhideDiscoverShow(showKey: String) {
        watchHabitStore.unhideShow(showKey)
    }

    fun clearHiddenDiscoverShows() {
        watchHabitStore.clearHiddenShows()
        emitMessage("All hidden shows restored")
    }

    fun clearWatchHabits() {
        habitSessionChannel = null
        habitSessionProgram = null
        habitSessionStartMs = 0L
        watchHabitStore.clearAll()
        emitMessage("Watch habits cleared")
    }

    override fun onCleared() {
        flushHabitSession()
        super.onCleared()
    }

    fun closePlayer() {
        flushHabitSession()
        _isPlayerFullscreen.value = false
        _activePlayback.value = null
    }

    fun startServer() {
        serverManager.requestServiceStart()
    }

    fun stopServer() {
        serverManager.requestServiceStop()
    }

    fun restartServer() {
        serverManager.restart()
    }

    suspend fun sendJioOtp(phone: String): Result<Unit> {
        val res = jioApi.sendOtp(settingsStore.effectiveJioBaseUrl(), phone)
        res.onSuccess { emitMessage("OTP sent to +91${phone.filter { it.isDigit() }.takeLast(10)}") }
            .onFailure { emitMessage(it.message ?: "Failed to send OTP") }
        return res
    }

    suspend fun verifyJioOtp(phone: String, otp: String): Result<Unit> {
        val res = jioApi.verifyOtp(settingsStore.effectiveJioBaseUrl(), phone, otp)
        res.onSuccess {
            serverManager.setLoggedIn(true)
            emitMessage("JioTV login successful! Syncing channels...")
            syncJioChannels(silent = false)
        }.onFailure {
            emitMessage(it.message ?: "Invalid OTP")
        }
        return res
    }

    fun logoutJio() {
        viewModelScope.launch {
            jioApi.logout(settingsStore.effectiveJioBaseUrl())
            serverManager.setLoggedIn(false)
            emitMessage("Logged out of JioTV Go")
        }
    }

    private suspend fun awaitJioServerReady(timeoutMs: Long = 10_000L) {
        val s = settingsStore.current
        if (!s.jioUseRemoteServer && serverStatus.value.state == ServerRunState.STOPPED) {
            serverManager.requestServiceStart()
        }
        if (serverStatus.value.state == ServerRunState.STARTING || serverStatus.value.state == ServerRunState.STOPPED) {
            withTimeoutOrNull(timeoutMs) {
                serverStatus.first { it.state == ServerRunState.RUNNING || it.state == ServerRunState.ERROR }
            }
        }
    }

    fun syncJioChannels(silent: Boolean = false) {
        viewModelScope.launch {
            if (!silent) _isBusy.value = true
            awaitJioServerReady()
            val res = repository.syncJioTvChannels()
            if (!silent) _isBusy.value = false
            res.onSuccess { count ->
                autoSyncedOnce = true
                emitMessage("Synced $count JioTV channels")
                if (settingsStore.current.jioEnableEpg) {
                    scheduleJioEpgRetry()
                }
            }.onFailure {
                if (!silent) emitMessage("JioTV sync failed: ${it.message}")
            }
        }
    }

    fun syncJioEpg() {
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.syncJioEpgXml()
            _isBusy.value = false
            res.onSuccess { count -> emitMessage("Loaded $count EPG entries") }
                .onFailure { emitMessage("EPG not ready yet: ${it.message}") }
        }
    }

    fun loadDefaultFreePlaylists(silent: Boolean = false) {
        viewModelScope.launch {
            _isLoadingFreeChannels.value = true
            val res = repository.fetchQuickFreeIndiaTv()
            res.onSuccess { count ->
                settingsStore.update { it.copy(freeDefaultsBootstrapped = true) }
                if (!silent) emitMessage("Fetched $count verified free channels online")
            }.onFailure {
                if (!silent) emitMessage("Could not fetch Free TV: ${it.message}")
            }
            _isLoadingFreeChannels.value = false
        }
    }

    fun openSetupWizard() {
        _showSetupWizard.value = true
    }

    fun completeSetup() {
        settingsStore.update { it.copy(hasCompletedSetup = true) }
        _showSetupWizard.value = false
    }

    suspend fun fetchOnlineFreeCatalog(
        source: com.jiom3u.app.model.FreeTvSource = com.jiom3u.app.model.FreeTvSource.FREE_CODECS,
        forceRefresh: Boolean = false
    ): Result<List<com.jiom3u.app.model.OnlineIptvList>> =
        repository.fetchOnlineFreeCatalog(source = source, forceRefresh = forceRefresh)

    suspend fun fetchOnlineLanguages(forceRefresh: Boolean = false): Result<List<com.jiom3u.app.model.OnlineIptvList>> =
        repository.fetchOnlineLanguages(forceRefresh = forceRefresh)

    suspend fun addOnlineFreeListSuspend(item: com.jiom3u.app.model.OnlineIptvList): Result<Int> {
        val res = repository.addOrSyncOnlineList(item)
        res.onSuccess { count ->
            settingsStore.update { it.copy(freeDefaultsBootstrapped = true) }
            emitMessage("${item.name} ready ($count channels)")
        }.onFailure {
            emitMessage("Failed to fetch ${item.name}: ${it.message}")
        }
        return res
    }

    suspend fun fetchQuickFreeIndiaTvSuspend(): Result<Int> {
        val res = repository.fetchQuickFreeIndiaTv()
        res.onSuccess { count ->
            settingsStore.update { it.copy(freeDefaultsBootstrapped = true) }
            emitMessage("Fetched $count verified India TV channels")
        }
        return res
    }

    suspend fun syncJioChannelsSuspend(): Result<Int> {
        awaitJioServerReady()
        val res = repository.syncJioTvChannels()
        res.onSuccess { count ->
            autoSyncedOnce = true
            emitMessage("Synced $count JioTV channels")
            if (settingsStore.current.jioEnableEpg) scheduleJioEpgRetry()
        }
        return res
    }

    suspend fun addM3uUrlSuspend(name: String, url: String, epgUrl: String): Result<Int> {
        val res = repository.addM3uUrlPlaylist(name, url, epgUrl)
        res.onSuccess { count -> emitMessage("Added playlist ($count channels)") }
        return res
    }

    suspend fun importM3uFileSuspend(name: String, uri: Uri): Result<Int> {
        val res = repository.importM3uFile(name, uri)
        res.onSuccess { count -> emitMessage("Imported $count channels") }
        return res
    }

    suspend fun addXtreamSuspend(name: String, host: String, user: String, pass: String): Result<Int> {
        val res = repository.addXtreamPlaylist(name, host, user, pass)
        res.onSuccess { count -> emitMessage("Xtream connected ($count channels)") }
        return res
    }

    fun addM3uUrl(name: String, url: String, epgUrl: String) {
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.addM3uUrlPlaylist(name, url, epgUrl)
            _isBusy.value = false
            res.onSuccess { count -> emitMessage("Added playlist ($count channels)") }
                .onFailure { emitMessage("M3U failed: ${it.message}") }
        }
    }

    fun importM3uFile(name: String, uri: Uri) {
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.importM3uFile(name, uri)
            _isBusy.value = false
            res.onSuccess { count -> emitMessage("Imported $count channels") }
                .onFailure { emitMessage("Import failed: ${it.message}") }
        }
    }

    fun addXtream(name: String, host: String, user: String, pass: String) {
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.addXtreamPlaylist(name, host, user, pass)
            _isBusy.value = false
            res.onSuccess { count -> emitMessage("Xtream connected ($count channels)") }
                .onFailure { emitMessage("Xtream failed: ${it.message}") }
        }
    }

    fun refreshPlaylist(playlist: Playlist) {
        viewModelScope.launch {
            _isBusy.value = true
            if (playlist.type == com.jiom3u.app.model.PlaylistType.JIOTV_GO) {
                awaitJioServerReady()
            }
            val res = repository.refreshPlaylist(playlist)
            _isBusy.value = false
            res.onSuccess { count ->
                if (playlist.type == com.jiom3u.app.model.PlaylistType.JIOTV_GO) {
                    autoSyncedOnce = true
                }
                emitMessage("Refreshed ${playlist.name}: $count channels")
            }.onFailure { emitMessage("Refresh failed: ${it.message}") }
        }
    }

    fun togglePlaylistEnabled(playlist: Playlist, enabled: Boolean) {
        viewModelScope.launch {
            repository.togglePlaylistEnabled(playlist, enabled)
            if (!enabled && settingsStore.current.selectedPlaylistFilter == playlist.id) {
                selectPlaylistFilter("ALL")
            }
        }
    }

    fun deletePlaylist(playlist: Playlist) {
        viewModelScope.launch {
            repository.deletePlaylist(playlist.id)
            if (settingsStore.current.selectedPlaylistFilter == playlist.id) {
                selectPlaylistFilter("ALL")
            }
            emitMessage("Removed ${playlist.name}")
        }
    }

    fun toggleFavorite(channel: Channel) {
        val nextFavorite = !channel.isFavorite
        // Update both the shared channel list and the active playback snapshot right away,
        // so the heart turns red instantly in the player and Home Live (no DB reload wait).
        repository.updateFavoriteInMemory(channel.id, nextFavorite)
        val active = _activePlayback.value
        if (active != null && active.channel.id == channel.id) {
            _activePlayback.value = active.copy(channel = active.channel.copy(isFavorite = nextFavorite))
        }
        viewModelScope.launch { repository.toggleFavorite(channel, desiredFavorite = nextFavorite) }
    }

    fun saveChannelEdit(channel: Channel, name: String, group: String, hidden: Boolean, isProtected: Boolean = channel.isProtected) {
        val active = _activePlayback.value
        if (active != null && active.channel.id == channel.id) {
            _activePlayback.value = active.copy(
                channel = active.channel.copy(
                    name = name.trim().ifBlank { active.channel.name },
                    group = group.trim().ifBlank { active.channel.group },
                    isHidden = hidden,
                    isProtected = isProtected
                )
            )
        }
        viewModelScope.launch {
            repository.updateChannelCustom(channel, name, group, hidden, isProtected)
            emitMessage("Channel updated")
        }
    }

    fun pinChannelToTop(channel: Channel) {
        viewModelScope.launch {
            repository.pinChannelToTop(channel)
            emitMessage("${channel.name} pinned to top")
        }
    }

    fun hideChannel(channel: Channel) {
        repository.updateHiddenInMemory(channel.id, true)
        val active = _activePlayback.value
        if (active != null && active.channel.id == channel.id) {
            _activePlayback.value = active.copy(channel = active.channel.copy(isHidden = true))
        }
        viewModelScope.launch {
            repository.setChannelHidden(channel, true)
        }
    }

    fun unhideChannel(channel: Channel) {
        repository.updateHiddenInMemory(channel.id, false)
        val active = _activePlayback.value
        if (active != null && active.channel.id == channel.id) {
            _activePlayback.value = active.copy(channel = active.channel.copy(isHidden = false))
        }
        viewModelScope.launch {
            repository.setChannelHidden(channel, false)
            emitMessage("${channel.name} restored")
        }
    }

    fun unhideAllChannels() {
        val targets = hiddenChannels.value
        if (targets.isEmpty()) return
        val ids = targets.map { it.id }.toSet()
        repository.updateHiddenIdsInMemory(ids, false)
        val active = _activePlayback.value
        if (active != null && active.channel.id in ids) {
            _activePlayback.value = active.copy(channel = active.channel.copy(isHidden = false))
        }
        viewModelScope.launch {
            repository.unhideChannels(targets)
            emitMessage("Restored ${targets.size} hidden channel${if (targets.size == 1) "" else "s"}")
        }
    }

    fun hideLanguage(language: String) {
        val trimmed = language.trim()
        if (trimmed.isBlank() || trimmed.equals("All", ignoreCase = true)) return
        val selectedPlaylist = settingsStore.current.selectedPlaylistFilter
        val targets = visibleChannels.value.filter { ch ->
            ch.language.equals(trimmed, ignoreCase = true) &&
                (selectedPlaylist == "ALL" || ch.playlistId == selectedPlaylist)
        }
        if (targets.isEmpty()) return
        val ids = targets.map { it.id }.toSet()
        repository.updateHiddenIdsInMemory(ids, true)
        val active = _activePlayback.value
        if (active != null && active.channel.id in ids) {
            _activePlayback.value = active.copy(channel = active.channel.copy(isHidden = true))
        }
        if (_selectedLanguage.value.equals(trimmed, ignoreCase = true)) {
            _selectedLanguage.value = "All"
        }
        viewModelScope.launch {
            repository.hideChannels(targets)
            emitMessage("Hidden ${targets.size} $trimmed channel${if (targets.size == 1) "" else "s"}")
        }
    }

    fun checkAllFreeDeadChannels() {
        val enabledFreeIds = playlists.value
            .filter { it.enabled && it.type != com.jiom3u.app.model.PlaylistType.JIOTV_GO }
            .map { it.id }
            .toSet()
        val targets = allChannels.value.filter {
            !it.isJioChannel && !it.isHidden && it.playlistId in enabledFreeIds
        }
        startDeadCheck("All Free IPTV (${targets.size} channels)", targets)
    }

    fun checkDeadChannelsForPlaylist(playlist: Playlist) {
        if (playlist.type == com.jiom3u.app.model.PlaylistType.JIOTV_GO) return
        val targets = allChannels.value.filter {
            !it.isJioChannel && !it.isHidden && it.playlistId == playlist.id
        }
        startDeadCheck("${playlist.name} (${targets.size} channels)", targets)
    }

    private fun startDeadCheck(scopeLabel: String, targets: List<Channel>) {
        deadCheckJob?.cancel()
        _deadCheckState.value = DeadCheckUiState(
            scopeLabel = scopeLabel,
            total = targets.size,
            checked = 0,
            aliveCount = 0,
            skippedCount = 0,
            deadResults = emptyList(),
            isRunning = targets.isNotEmpty()
        )
        _showDeadCheckDialog.value = true
        if (targets.isEmpty()) return

        deadCheckJob = viewModelScope.launch {
            try {
                deadChannelChecker.checkChannels(targets) { p ->
                    _deadCheckState.value = DeadCheckUiState(
                        scopeLabel = scopeLabel,
                        total = p.total,
                        checked = p.checked,
                        aliveCount = p.aliveCount,
                        skippedCount = p.skippedCount,
                        deadResults = p.deadResults,
                        isRunning = p.isRunning
                    )
                }
            } catch (_: CancellationException) {
                _deadCheckState.value = _deadCheckState.value.copy(isRunning = false)
            }
        }
    }

    fun cancelDeadCheck() {
        deadCheckJob?.cancel()
        deadCheckJob = null
        _deadCheckState.value = _deadCheckState.value.copy(isRunning = false)
    }

    fun hideDeadChannels(channels: List<Channel>) {
        if (channels.isEmpty()) return
        cancelDeadCheck()
        viewModelScope.launch {
            repository.hideChannels(channels)
            val hiddenIds = channels.map { it.id }.toSet()
            _deadCheckState.value = _deadCheckState.value.copy(
                deadResults = _deadCheckState.value.deadResults.filterNot { it.channel.id in hiddenIds }
            )
            emitMessage("Hidden ${channels.size} dead channel(s)")
            if (_deadCheckState.value.deadResults.isEmpty()) {
                _showDeadCheckDialog.value = false
            }
        }
    }

    fun dismissDeadCheckDialog() {
        cancelDeadCheck()
        _showDeadCheckDialog.value = false
    }

    fun resetAllEdits() {
        viewModelScope.launch {
            repository.resetAllChannelEdits()
            emitMessage("Channel edits & hidden list reset")
        }
    }

    fun updateSettings(transform: (AppSettings) -> AppSettings) {
        val prevQuality = settingsStore.current.jioDefaultQuality
        settingsStore.update(transform)
        if (settingsStore.current.jioDefaultQuality != prevQuality) {
            sessionPreferredQuality = null
        }
    }

    fun unlockWithPin(pin: String): Boolean {
        val ok = settingsStore.verifyPin(pin)
        if (ok) {
            _isLocked.value = false
            _protectionUnlocked.value = true
        }
        return ok
    }

    fun unlockProtectionWithPin(pin: String): Boolean {
        val ok = settingsStore.verifyPin(pin)
        if (ok) _protectionUnlocked.value = true
        return ok
    }

    fun lockProtection() {
        _protectionUnlocked.value = false
        emitMessage("Protected channels locked")
    }

    fun setPin(pin: String) {
        settingsStore.update {
            it.copy(
                pinLockEnabled = true,
                pinHash = settingsStore.hashPin(pin)
            )
        }
        emitMessage("App PIN lock enabled")
    }

    fun clearPin() {
        settingsStore.update { it.copy(pinLockEnabled = false, pinHash = "") }
        _isLocked.value = false
        emitMessage("App PIN lock disabled")
    }

    suspend fun loadScheduleFor(channel: Channel, dayOffset: Int): List<EpgProgram> {
        val now = System.currentTimeMillis()
        val (dayStart, dayEnd) = CatchupLogic.istDayBounds(now, dayOffset)
        val cached = repository.getCachedScheduleFor(channel, dayStart, dayEnd - 1L)
        if (!channel.isJioChannel) return cached
        val res = repository.fetchJioChannelSchedule(channel.jioChannelId, dayOffset)
        val fresh = res.getOrDefault(emptyList())
        return if (fresh.isNotEmpty()) fresh else cached
    }

    suspend fun exportBackupToUri(
        uri: Uri,
        includeXtreamPasswords: Boolean,
        encryptionPassword: String?
    ): Result<BackupSummary> = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
        runCatching {
            val (pls, edits) = repository.getBackupSnapshot()
            val payload = BackupManager.buildPayload(
                appVersion = com.jiom3u.app.BuildConfig.VERSION_NAME,
                playlists = pls,
                edits = edits,
                settings = settingsStore.current,
                reminders = reminderManager.reminders.value,
                includeXtreamPasswords = includeXtreamPasswords
            )
            val text = BackupManager.exportToText(payload, encryptionPassword = encryptionPassword)
            getApplication<Application>().contentResolver.openOutputStream(uri)?.use { out ->
                out.write(text.toByteArray(Charsets.UTF_8))
                out.flush()
            } ?: error("Could not open backup destination")
            val summary = BackupManager.summarize(payload)
            AppLogger.info(
                "Backup",
                "Exported backup playlists=${summary.playlistCount} favs=${summary.favoriteCount} edits=${summary.editCount} encrypted=${!encryptionPassword.isNullOrEmpty()}"
            )
            summary
        }.onFailure { err ->
            AppLogger.error("Backup", "Export failed", err)
        }
    }

    suspend fun readBackupTextFromUri(uri: Uri): Result<String> =
        kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            runCatching {
                getApplication<Application>().contentResolver.openInputStream(uri)?.use { inp ->
                    inp.bufferedReader(Charsets.UTF_8).readText()
                } ?: error("Could not read selected backup file")
            }
        }

    fun applyBackupRestore(payload: BackupPayload, replaceExisting: Boolean) {
        viewModelScope.launch {
            runCatching {
                val summary = BackupManager.summarize(payload)
                val toSync = repository.applyBackupMetadata(
                    playlists = payload.playlists,
                    edits = payload.channelEdits.map { it.toChannelEdit() },
                    replaceExisting = replaceExisting
                )
                // Preserve existing local PIN lock so restoring doesn't silently turn off a user's current PIN.
                val cur = settingsStore.current
                settingsStore.update {
                    payload.settings.copy(
                        pinLockEnabled = cur.pinLockEnabled,
                        pinHash = cur.pinHash,
                        hasCompletedSetup = true,
                        selectedPlaylistFilter = "ALL"
                    )
                }
                val restoredReminders = reminderManager.restoreReminders(
                    incoming = payload.reminders,
                    replaceExisting = replaceExisting
                )

                var synced = 0
                var failed = 0
                toSync.forEach { pl ->
                    repository.refreshPlaylist(pl)
                        .onSuccess { synced++ }
                        .onFailure { failed++ }
                }

                val parts = mutableListOf<String>()
                parts.add("${summary.favoriteCount} favorites, ${summary.editCount} edits")
                if (restoredReminders > 0) parts.add("$restoredReminders reminders")
                if (toSync.isNotEmpty()) parts.add("$synced/${toSync.size} playlists synced")
                if (summary.jioEditCount > 0 && !serverStatus.value.isLoggedIn) {
                    parts.add("Login to JioTV OTP & sync to restore Jio channels")
                } else if (summary.xtreamWithoutPasswordCount > 0) {
                    parts.add("Re-enter password for ${summary.xtreamWithoutPasswordCount} Xtream list(s)")
                } else if (failed > 0) {
                    parts.add("$failed playlist(s) failed to sync")
                }
                val msg = "Restored: " + parts.joinToString(" • ")
                AppLogger.info("Backup", msg)
                emitMessage(msg)
            }.onFailure { err ->
                AppLogger.error("Backup", "Restore failed", err)
                emitMessage("Restore failed: ${err.message}")
            }
        }
    }
}

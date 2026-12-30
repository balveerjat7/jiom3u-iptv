package com.jiom3u.app.data

import android.content.Context
import com.jiom3u.app.model.Channel
import com.jiom3u.app.model.EpgProgram
import com.jiom3u.app.model.WatchHabitLogic
import com.jiom3u.app.model.WatchHabitProfile
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.util.Calendar

/**
 * Lightweight, self-cleaning SharedPreferences store for local Discover watch habits.
 * Kept strictly separate from ChannelDatabase and portable backups (< 10 KB max).
 */
class WatchHabitStore(context: Context) {
    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    private val _profile = MutableStateFlow(loadAndPrune())
    val profile: StateFlow<WatchHabitProfile> = _profile.asStateFlow()

    val current: WatchHabitProfile get() = _profile.value

    private fun loadAndPrune(): WatchHabitProfile {
        val raw = prefs.getString(KEY_PROFILE, null) ?: return WatchHabitProfile()
        val parsed = runCatching { json.decodeFromString<WatchHabitProfile>(raw) }
            .getOrDefault(WatchHabitProfile())
        val pruned = WatchHabitLogic.pruneAndDecay(parsed, System.currentTimeMillis())
        if (pruned != parsed) {
            persist(pruned)
        }
        return pruned
    }

    private fun persist(profile: WatchHabitProfile) {
        prefs.edit().putString(KEY_PROFILE, json.encodeToString(profile)).apply()
    }

    fun recordWatch(channel: Channel, program: EpgProgram?, durationMs: Long, nowMs: Long = System.currentTimeMillis()) {
        if (durationMs < WatchHabitLogic.MIN_WATCH_DURATION_MS) return
        val cal = Calendar.getInstance().apply { timeInMillis = nowMs }
        val hour = cal.get(Calendar.HOUR_OF_DAY)
        val dayKey = cal.get(Calendar.YEAR) * 1000 + cal.get(Calendar.DAY_OF_YEAR)
        val updated = WatchHabitLogic.recordWatch(
            profile = _profile.value,
            channelId = channel.id,
            channelGroup = channel.group,
            channelLanguage = channel.language,
            programTitle = program?.title,
            programCategory = program?.category,
            durationMs = durationMs,
            nowMs = nowMs,
            hourOfDay = hour,
            dayKey = dayKey
        )
        _profile.value = updated
        persist(updated)
    }

    fun hideShow(title: String) {
        val updated = WatchHabitLogic.hideShow(_profile.value, title, System.currentTimeMillis())
        _profile.value = updated
        persist(updated)
    }

    fun unhideShow(showKey: String) {
        val updated = WatchHabitLogic.unhideShow(_profile.value, showKey)
        _profile.value = updated
        persist(updated)
    }

    fun clearHiddenShows() {
        val updated = _profile.value.copy(hiddenShows = emptyList())
        _profile.value = updated
        persist(updated)
    }

    fun clearAll() {
        val empty = WatchHabitProfile()
        _profile.value = empty
        prefs.edit().remove(KEY_PROFILE).apply()
    }

    companion object {
        private const val PREFS_NAME = "jiom3u_watch_habits"
        private const val KEY_PROFILE = "profile_json"
    }
}

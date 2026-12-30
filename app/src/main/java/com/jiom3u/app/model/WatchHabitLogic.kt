package com.jiom3u.app.model

import kotlinx.serialization.Serializable
import java.util.Locale
import kotlin.math.ln
import kotlin.math.pow

/**
 * Self-cleaning, strictly bounded local watch-habit model for Discover.
 *
 * Design guarantees (so local data never piles up into a messy "khichdi"):
 * - Minimum 30s watch filter ignores accidental channel taps/zaps.
 * - Rolling 7-day half-life decay naturally fades older habits.
 * - Entries older than 21 days or below score 0.5 are automatically pruned.
 * - Hard caps keep storage tiny (< 10 KB): 40 channels, 30 shows, 15 groups,
 *   10 languages, 4 time slots, 50 hidden shows.
 * - Daily diminishing-returns cap stops one long binge from hijacking Discover.
 */
@Serializable
enum class TimeSlot(val label: String, val greeting: String, val focusHint: String) {
    MORNING("Morning", "Good Morning", "News, Devotional & Kids picks"),
    AFTERNOON("Afternoon", "Good Afternoon", "Movies, Serials & Lifestyle"),
    PRIME_TIME("Prime Time", "Prime Time Picks", "Entertainment, Sports & Movies"),
    LATE_NIGHT("Late Night", "Late Night Picks", "Movies, Music & Documentaries");

    companion object {
        fun fromHour(hourOfDay: Int): TimeSlot = when (hourOfDay) {
            in 5..11 -> MORNING
            in 12..16 -> AFTERNOON
            in 17..22 -> PRIME_TIME
            else -> LATE_NIGHT
        }
    }
}

@Serializable
data class HabitEntry(
    val score: Double = 0.0,
    val watchCount: Int = 0,
    val lastWatchedAt: Long = 0L,
    val dayKey: Int = 0,
    val todayGain: Double = 0.0
)

@Serializable
data class HiddenShowEntry(
    val key: String,
    val title: String,
    val hiddenAt: Long = 0L
)

@Serializable
data class WatchHabitProfile(
    val channels: Map<String, HabitEntry> = emptyMap(),
    val shows: Map<String, HabitEntry> = emptyMap(),
    val groups: Map<String, HabitEntry> = emptyMap(),
    val languages: Map<String, HabitEntry> = emptyMap(),
    val timeSlotGroups: Map<String, Double> = emptyMap(), // "PRIME_TIME|sports" -> decayed score
    val hiddenShows: List<HiddenShowEntry> = emptyList(),
    val lastDecayAt: Long = 0L
) {
    val hiddenShowKeys: Set<String>
        get() = hiddenShows.mapTo(HashSet()) { it.key }
}

object WatchHabitLogic {
    const val MIN_WATCH_DURATION_MS = 30_000L
    const val HALF_LIFE_DAYS = 7.0
    const val MAX_AGE_DAYS = 21.0
    const val MIN_SCORE_THRESHOLD = 0.5
    const val MAX_DAILY_GAIN_PER_KEY = 6.0

    const val MAX_CHANNELS = 40
    const val MAX_SHOWS = 30
    const val MAX_GROUPS = 15
    const val MAX_LANGUAGES = 10
    const val MAX_TIME_SLOT_GROUPS = 24
    const val MAX_HIDDEN_SHOWS = 50

    private const val DAY_MS = 86_400_000.0

    fun decayFactor(elapsedMs: Long): Double {
        if (elapsedMs <= 0L) return 1.0
        val days = elapsedMs / DAY_MS
        return 0.5.pow(days / HALF_LIFE_DAYS)
    }

    /** Compute a bounded, diminishing-returns session gain for a watch duration. */
    fun sessionGain(durationMs: Long): Double {
        if (durationMs < MIN_WATCH_DURATION_MS) return 0.0
        val minutes = (durationMs / 60_000.0).coerceAtLeast(0.5)
        // Smooth log curve: 1m -> ~0.7, 10m -> ~2.4, 30m -> ~3.4, 60m -> ~4.1
        return (ln(1.0 + minutes) * 1.0).coerceIn(0.5, 4.5)
    }

    fun pruneAndDecay(profile: WatchHabitProfile, nowMs: Long): WatchHabitProfile {
        val elapsed = if (profile.lastDecayAt > 0L) nowMs - profile.lastDecayAt else 0L
        val factor = if (elapsed >= 3_600_000L) decayFactor(elapsed) else 1.0
        val maxAgeMs = (MAX_AGE_DAYS * DAY_MS).toLong()

        fun cleanMap(src: Map<String, HabitEntry>, maxSize: Int): Map<String, HabitEntry> {
            return src.mapNotNull { (k, entry) ->
                val newScore = entry.score * factor
                val tooOld = entry.lastWatchedAt > 0L && (nowMs - entry.lastWatchedAt) > maxAgeMs
                if (tooOld || newScore < MIN_SCORE_THRESHOLD) null
                else k to entry.copy(score = newScore)
            }
                .sortedByDescending { it.second.score }
                .take(maxSize)
                .toMap(LinkedHashMap())
        }

        val cleanedSlots = profile.timeSlotGroups.mapNotNull { (k, v) ->
            val newVal = v * factor
            if (newVal < MIN_SCORE_THRESHOLD) null else k to newVal
        }
            .sortedByDescending { it.second }
            .take(MAX_TIME_SLOT_GROUPS)
            .toMap(LinkedHashMap())

        val cleanedHidden = profile.hiddenShows
            .distinctBy { it.key }
            .sortedByDescending { it.hiddenAt }
            .take(MAX_HIDDEN_SHOWS)

        return WatchHabitProfile(
            channels = cleanMap(profile.channels, MAX_CHANNELS),
            shows = cleanMap(profile.shows, MAX_SHOWS),
            groups = cleanMap(profile.groups, MAX_GROUPS),
            languages = cleanMap(profile.languages, MAX_LANGUAGES),
            timeSlotGroups = cleanedSlots,
            hiddenShows = cleanedHidden,
            lastDecayAt = if (elapsed >= 3_600_000L || profile.lastDecayAt == 0L) nowMs else profile.lastDecayAt
        )
    }

    private fun upsertEntry(
        map: Map<String, HabitEntry>,
        key: String,
        gain: Double,
        nowMs: Long,
        dayKey: Int,
        maxSize: Int
    ): Map<String, HabitEntry> {
        if (key.isBlank() || gain <= 0.0) return map
        val existing = map[key]
        val prevTodayGain = if (existing != null && existing.dayKey == dayKey) existing.todayGain else 0.0
        val allowedGain = (MAX_DAILY_GAIN_PER_KEY - prevTodayGain).coerceAtLeast(0.0)
        val applied = minOf(gain, allowedGain)
        val updated = HabitEntry(
            score = (existing?.score ?: 0.0) + applied,
            watchCount = (existing?.watchCount ?: 0) + 1,
            lastWatchedAt = nowMs,
            dayKey = dayKey,
            todayGain = prevTodayGain + applied
        )
        val next = LinkedHashMap(map)
        next[key] = updated
        return next.entries
            .sortedByDescending { it.value.score }
            .take(maxSize)
            .associateTo(LinkedHashMap()) { it.key to it.value }
    }

    fun recordWatch(
        profile: WatchHabitProfile,
        channelId: String,
        channelGroup: String,
        channelLanguage: String,
        programTitle: String?,
        programCategory: String?,
        durationMs: Long,
        nowMs: Long,
        hourOfDay: Int,
        dayKey: Int
    ): WatchHabitProfile {
        val gain = sessionGain(durationMs)
        if (gain <= 0.0) return profile

        val decayed = pruneAndDecay(profile, nowMs)
        val groupKey = (programCategory?.takeIf { it.isNotBlank() } ?: channelGroup)
            .trim().lowercase(Locale.ROOT)
        val langKey = channelLanguage.trim().lowercase(Locale.ROOT)
        val showKey = programTitle
            ?.takeIf { !DiscoverLogic.isGenericTitle(it) }
            ?.let { DiscoverLogic.showKey(it) }
            ?.takeIf { it.length >= 3 }
            .orEmpty()

        val slot = TimeSlot.fromHour(hourOfDay)
        val nextSlotGroups = LinkedHashMap(decayed.timeSlotGroups)
        if (groupKey.isNotBlank()) {
            val slotKey = "${slot.name}|$groupKey"
            nextSlotGroups[slotKey] = ((nextSlotGroups[slotKey] ?: 0.0) + gain).coerceAtMost(30.0)
        }
        val cappedSlots = nextSlotGroups.entries
            .sortedByDescending { it.value }
            .take(MAX_TIME_SLOT_GROUPS)
            .associateTo(LinkedHashMap()) { it.key to it.value }

        return decayed.copy(
            channels = upsertEntry(decayed.channels, channelId, gain, nowMs, dayKey, MAX_CHANNELS),
            shows = if (showKey.isNotBlank()) {
                upsertEntry(decayed.shows, showKey, gain, nowMs, dayKey, MAX_SHOWS)
            } else decayed.shows,
            groups = if (groupKey.isNotBlank()) {
                upsertEntry(decayed.groups, groupKey, gain * 0.85, nowMs, dayKey, MAX_GROUPS)
            } else decayed.groups,
            languages = if (langKey.isNotBlank()) {
                upsertEntry(decayed.languages, langKey, gain * 0.7, nowMs, dayKey, MAX_LANGUAGES)
            } else decayed.languages,
            timeSlotGroups = cappedSlots,
            lastDecayAt = nowMs
        )
    }

    fun hideShow(profile: WatchHabitProfile, title: String, nowMs: Long): WatchHabitProfile {
        val key = DiscoverLogic.showKey(title)
        if (key.isBlank()) return profile
        val updated = (listOf(HiddenShowEntry(key = key, title = title.trim(), hiddenAt = nowMs)) +
            profile.hiddenShows.filterNot { it.key == key })
            .take(MAX_HIDDEN_SHOWS)
        return profile.copy(hiddenShows = updated)
    }

    fun unhideShow(profile: WatchHabitProfile, key: String): WatchHabitProfile {
        return profile.copy(hiddenShows = profile.hiddenShows.filterNot { it.key == key })
    }

    fun channelAffinityBonus(profile: WatchHabitProfile, channelId: String): Int {
        val s = profile.channels[channelId]?.score ?: return 0
        return (s * 4.5).toInt().coerceIn(0, 35)
    }

    fun showAffinityBonus(profile: WatchHabitProfile, title: String): Int {
        val key = DiscoverLogic.showKey(title)
        val s = profile.shows[key]?.score ?: return 0
        return (s * 5.0).toInt().coerceIn(0, 32)
    }

    fun groupAffinityBonus(profile: WatchHabitProfile, group: String, slot: TimeSlot): Int {
        val g = group.trim().lowercase(Locale.ROOT)
        if (g.isBlank()) return 0
        val base = ((profile.groups[g]?.score ?: 0.0) * 2.5).toInt().coerceIn(0, 18)
        val slotBonus = ((profile.timeSlotGroups["${slot.name}|$g"] ?: 0.0) * 2.0).toInt().coerceIn(0, 14)
        return base + slotBonus
    }

    fun languageAffinityBonus(profile: WatchHabitProfile, language: String): Int {
        val l = language.trim().lowercase(Locale.ROOT)
        if (l.isBlank()) return 0
        return ((profile.languages[l]?.score ?: 0.0) * 2.0).toInt().coerceIn(0, 14)
    }

    fun summary(profile: WatchHabitProfile): String {
        val ch = profile.channels.size
        val sh = profile.shows.size
        val hid = profile.hiddenShows.size
        if (ch == 0 && sh == 0 && hid == 0) return "No watch habits stored yet"
        return buildString {
            append("$ch channels • $sh shows learned")
            if (hid > 0) append(" • $hid hidden")
        }
    }
}

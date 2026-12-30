package com.jiom3u.app.model

import java.util.Locale

/**
 * Pure Kotlin ranking/grouping helpers for the Discover screen.
 * No Android framework classes so ranking can be verified by JVM unit tests.
 * Uses local EPG + channel metadata + self-cleaning WatchHabitProfile.
 */
object DiscoverLogic {
    enum class Mood(val label: String) {
        FOR_YOU("For You"),
        FAVORITES("Favorites"),
        MOVIES("Movies"),
        SERIALS("Serials"),
        SPORTS("Sports"),
        NEWS("News"),
        KIDS("Kids"),
        CATCHUP("Catch-up")
    }

    data class Pick(
        val channel: Channel,
        val program: EpgProgram,
        val score: Int,
        val reason: String
    )

    data class Episode(
        val channel: Channel,
        val program: EpgProgram
    )

    data class Show(
        val title: String,
        val posterUrl: String,
        val episodes: List<Episode>,
        val score: Int,
        val reason: String
    )

    private const val MIN_LIVE_REMAINING_MS = 10L * 60_000L
    private const val ENDING_SOON_MS = 3L * 60_000L
    private const val ENDING_SOON_PENALTY = -60
    private const val GENERIC_TITLES = "no program|untitled|unknown|n/a|no title"

    private val episodeSuffix = Regex(
        "(?i)[\\s\\-–:|]*\\b(?:ep(?:isode)?\\.?\\s*#?\\d+|part\\s*\\d+)\\b.*$"
    )
    private val dateSuffix = Regex("[\\s\\-–:|]*\\d{1,2}[-/]\\d{1,2}[-/]\\d{2,4}\\s*$")

    fun isGenericTitle(title: String): Boolean {
        val clean = title.trim().lowercase(Locale.ROOT)
        return clean.isEmpty() || clean in GENERIC_TITLES.split("|")
    }

    /** Groups "Taarak Mehta Ep 1" and "Taarak Mehta Ep 2" under one show. */
    fun showKey(title: String): String {
        val stripped = episodeSuffix.replace(title.trim(), "").let { dateSuffix.replace(it, "") }
        val base = if (stripped.trim().length >= 4) stripped else title
        return CatchupLogic.CatchupMatchPolicy.normalizeTitle(base)
    }

    fun isChannelAllowed(
        channel: Channel,
        hideSubscription: Boolean,
        hdOnly: Boolean = false,
        catchupOnly: Boolean = false
    ): Boolean {
        if (channel.isHidden) return false
        if (hideSubscription && channel.isJioChannel && channel.requiresSubscription) return false
        if (hdOnly && !channel.isHd) return false
        if (catchupOnly && !channel.isCatchupAvailable && channel.catchupSource.isBlank()) return false
        return true
    }

    /** Filter channels to the selected language; "All" (or blank) keeps everything. */
    fun filterByLanguage(channels: List<Channel>, language: String): List<Channel> {
        val target = language.trim()
        if (target.isEmpty() || target.equals("All", ignoreCase = true)) return channels
        return channels.filter { it.language.equals(target, ignoreCase = true) }
    }

    fun matchesSearch(channel: Channel, program: EpgProgram, query: String): Boolean {
        val q = query.trim().lowercase(Locale.ROOT)
        if (q.isEmpty()) return true
        return program.title.lowercase(Locale.ROOT).contains(q) ||
            channel.name.lowercase(Locale.ROOT).contains(q) ||
            channel.group.lowercase(Locale.ROOT).contains(q) ||
            program.category.lowercase(Locale.ROOT).contains(q) ||
            channel.language.lowercase(Locale.ROOT).contains(q)
    }

    private fun haystack(channel: Channel, program: EpgProgram): String {
        return listOf(channel.group, program.category, program.title, channel.name)
            .joinToString(" ").lowercase(Locale.ROOT)
    }

    fun moodMatches(mood: Mood, channel: Channel, program: EpgProgram): Boolean {
        return when (mood) {
            Mood.FOR_YOU, Mood.CATCHUP -> true
            Mood.FAVORITES -> channel.isFavorite
            Mood.MOVIES -> listOf("movie", "film", "cinema").any { it in haystack(channel, program) }
            Mood.SERIALS -> listOf("serial", "drama", "soap", "entertainment").any { it in haystack(channel, program) }
            Mood.SPORTS -> listOf("sport", "cricket", "football", "kabaddi", "tennis").any { it in haystack(channel, program) }
            Mood.NEWS -> "news" in haystack(channel, program)
            Mood.KIDS -> listOf("kids", "cartoon", "children").any { it in haystack(channel, program) }
        }
    }

    private fun timeSlotBoost(slot: TimeSlot?, channel: Channel, program: EpgProgram): Int {
        if (slot == null) return 0
        val h = haystack(channel, program)
        val matched = when (slot) {
            TimeSlot.MORNING -> listOf("news", "devotional", "bhakti", "kids", "cartoon").any { it in h }
            TimeSlot.AFTERNOON -> listOf("movie", "serial", "drama", "lifestyle", "entertainment").any { it in h }
            TimeSlot.PRIME_TIME -> listOf("entertainment", "sport", "cricket", "movie", "cinema", "serial").any { it in h }
            TimeSlot.LATE_NIGHT -> listOf("movie", "film", "music", "infotainment", "documentary").any { it in h }
        }
        return if (matched) 10 else 0
    }

    private fun defaultAudioMatches(defaultAudioLanguage: String, channelLanguage: String): Boolean {
        if (defaultAudioLanguage.isBlank() || defaultAudioLanguage.equals("auto", ignoreCase = true)) return false
        if (channelLanguage.isBlank()) return false
        return AudioLanguageOptions.matchesTrack(defaultAudioLanguage, channelLanguage, channelLanguage)
    }

    private fun recentAffinity(channel: Channel, recentGroups: Set<String>, recentLanguages: Set<String>): Int {
        var bonus = 0
        if (channel.group.isNotBlank() && recentGroups.contains(channel.group.lowercase(Locale.ROOT))) bonus += 15
        if (channel.language.isNotBlank() && recentLanguages.contains(channel.language.lowercase(Locale.ROOT))) bonus += 10
        return bonus
    }

    private fun scoreFor(
        channel: Channel,
        program: EpgProgram,
        recentChannelIds: Set<String>,
        recentGroups: Set<String>,
        recentLanguages: Set<String>,
        habitProfile: WatchHabitProfile,
        defaultAudioLanguage: String,
        timeSlot: TimeSlot?,
        nowMs: Long
    ): Pair<Int, String> {
        var score = 0
        var reason = "Live"

        if (channel.isFavorite) {
            score += 50
            reason = "Favorite"
        }

        val chHabit = WatchHabitLogic.channelAffinityBonus(habitProfile, channel.id)
        val showHabit = WatchHabitLogic.showAffinityBonus(habitProfile, program.title)
        val groupKey = program.category.ifBlank { channel.group }
        val groupHabit = if (timeSlot != null) {
            WatchHabitLogic.groupAffinityBonus(habitProfile, groupKey, timeSlot)
        } else 0
        val langHabit = WatchHabitLogic.languageAffinityBonus(habitProfile, channel.language)
        score += chHabit + showHabit + groupHabit + langHabit

        if (showHabit >= 8 && reason == "Live") {
            reason = "You watch this"
        } else if (chHabit >= 10 && reason == "Live") {
            reason = "Most watched"
        } else if (recentChannelIds.contains(channel.id)) {
            score += 22
            if (reason == "Live") reason = "Recently watched"
        }

        val affinity = recentAffinity(channel, recentGroups, recentLanguages)
        score += affinity
        if ((affinity > 0 || groupHabit >= 8) && reason == "Live") {
            reason = "Matches taste"
        }

        if (defaultAudioMatches(defaultAudioLanguage, channel.language)) {
            score += 12
            if (reason == "Live") reason = "Your language"
        }

        val slotBonus = timeSlotBoost(timeSlot, channel, program)
        score += slotBonus
        if (slotBonus > 0 && reason == "Live" && timeSlot != null) {
            reason = timeSlot.label
        }

        if (channel.isHd) score += 8
        if (program.posterUrl.isNotBlank()) score += 8
        val remaining = program.endMs - nowMs
        if (remaining >= MIN_LIVE_REMAINING_MS) score += 10
        if (remaining in 0..ENDING_SOON_MS) score += ENDING_SOON_PENALTY
        return score to reason
    }

    private fun recentSignals(recentChannels: List<Channel>): Triple<Set<String>, Set<String>, Set<String>> {
        val ids = recentChannels.map { it.id }.toSet()
        val groups = recentChannels.mapNotNull { it.group.takeIf(String::isNotBlank)?.lowercase(Locale.ROOT) }.toSet()
        val languages = recentChannels.mapNotNull { it.language.takeIf(String::isNotBlank)?.lowercase(Locale.ROOT) }.toSet()
        return Triple(ids, groups, languages)
    }

    /** Rank currently-live programs, deduplicating repeated titles and hiding dismissed shows. */
    fun rankLive(
        channels: List<Channel>,
        nowLookup: (Channel) -> EpgProgram?,
        recentChannels: List<Channel> = emptyList(),
        hideSubscription: Boolean = false,
        mood: Mood = Mood.FOR_YOU,
        nowMs: Long = System.currentTimeMillis(),
        limit: Int = 18,
        habitProfile: WatchHabitProfile = WatchHabitProfile(),
        defaultAudioLanguage: String = "auto",
        timeSlot: TimeSlot? = null,
        searchQuery: String = "",
        hdOnly: Boolean = false,
        catchupOnly: Boolean = false
    ): List<Pick> {
        val (recentIds, recentGroups, recentLanguages) = recentSignals(recentChannels)
        val hiddenKeys = habitProfile.hiddenShowKeys
        val bestByTitle = LinkedHashMap<String, Pick>()
        for (ch in channels) {
            if (!isChannelAllowed(ch, hideSubscription, hdOnly, catchupOnly)) continue
            val prog = nowLookup(ch) ?: continue
            if (!prog.isLiveAt(nowMs) || isGenericTitle(prog.title)) continue
            if (!moodMatches(mood, ch, prog)) continue
            if (!matchesSearch(ch, prog, searchQuery)) continue
            val titleKey = showKey(prog.title)
            if (titleKey in hiddenKeys) continue
            val (score, reason) = scoreFor(
                channel = ch,
                program = prog,
                recentChannelIds = recentIds,
                recentGroups = recentGroups,
                recentLanguages = recentLanguages,
                habitProfile = habitProfile,
                defaultAudioLanguage = defaultAudioLanguage,
                timeSlot = timeSlot,
                nowMs = nowMs
            )
            val pick = Pick(ch, prog, score, reason)
            val existing = bestByTitle[titleKey]
            if (existing == null || pick.score > existing.score) {
                bestByTitle[titleKey] = pick
            }
        }
        return bestByTitle.values
            .sortedWith(compareByDescending<Pick> { it.score }.thenByDescending { it.program.startMs })
            .take(limit)
    }

    /** Live picks related to channels/groups/languages the user recently watched or learned. */
    fun rankAffinity(
        channels: List<Channel>,
        nowLookup: (Channel) -> EpgProgram?,
        recentChannels: List<Channel> = emptyList(),
        hideSubscription: Boolean = false,
        mood: Mood = Mood.FOR_YOU,
        nowMs: Long = System.currentTimeMillis(),
        limit: Int = 8,
        habitProfile: WatchHabitProfile = WatchHabitProfile(),
        defaultAudioLanguage: String = "auto",
        timeSlot: TimeSlot? = null,
        searchQuery: String = "",
        hdOnly: Boolean = false,
        catchupOnly: Boolean = false
    ): List<Pick> {
        if (recentChannels.isEmpty() && habitProfile.channels.isEmpty() && habitProfile.groups.isEmpty()) {
            return emptyList()
        }
        val (ids, groups, languages) = recentSignals(recentChannels)
        val habitGroups = habitProfile.groups.keys
        val habitLangs = habitProfile.languages.keys
        return rankLive(
            channels = channels,
            nowLookup = nowLookup,
            recentChannels = recentChannels,
            hideSubscription = hideSubscription,
            mood = mood,
            nowMs = nowMs,
            limit = 60,
            habitProfile = habitProfile,
            defaultAudioLanguage = defaultAudioLanguage,
            timeSlot = timeSlot,
            searchQuery = searchQuery,
            hdOnly = hdOnly,
            catchupOnly = catchupOnly
        ).filter { pick ->
            ids.contains(pick.channel.id) ||
                habitProfile.channels.containsKey(pick.channel.id) ||
                (pick.channel.group.isNotBlank() && (groups.contains(pick.channel.group.lowercase(Locale.ROOT)) ||
                    habitGroups.contains(pick.channel.group.lowercase(Locale.ROOT)))) ||
                (pick.channel.language.isNotBlank() && (languages.contains(pick.channel.language.lowercase(Locale.ROOT)) ||
                    habitLangs.contains(pick.channel.language.lowercase(Locale.ROOT))))
        }.take(limit)
    }

    /** Programs starting within [withinMs] — quick look at what starts next. */
    fun rankUpcoming(
        channels: List<Channel>,
        nextLookup: (Channel) -> EpgProgram?,
        recentChannels: List<Channel> = emptyList(),
        hideSubscription: Boolean = false,
        mood: Mood = Mood.FOR_YOU,
        nowMs: Long = System.currentTimeMillis(),
        withinMs: Long = 60L * 60_000L,
        limit: Int = 12,
        habitProfile: WatchHabitProfile = WatchHabitProfile(),
        defaultAudioLanguage: String = "auto",
        timeSlot: TimeSlot? = null,
        searchQuery: String = "",
        hdOnly: Boolean = false,
        catchupOnly: Boolean = false
    ): List<Pick> {
        val (recentIds, recentGroups, recentLanguages) = recentSignals(recentChannels)
        val hiddenKeys = habitProfile.hiddenShowKeys
        val picks = ArrayList<Pick>()
        val seen = HashSet<String>()
        for (ch in channels) {
            if (!isChannelAllowed(ch, hideSubscription, hdOnly, catchupOnly)) continue
            val prog = nextLookup(ch) ?: continue
            if (prog.startMs < nowMs || prog.startMs > nowMs + withinMs) continue
            if (isGenericTitle(prog.title) || !moodMatches(mood, ch, prog)) continue
            if (!matchesSearch(ch, prog, searchQuery)) continue
            val titleKey = showKey(prog.title)
            if (titleKey in hiddenKeys || !seen.add(titleKey)) continue
            val (score, _) = scoreFor(
                channel = ch,
                program = prog,
                recentChannelIds = recentIds,
                recentGroups = recentGroups,
                recentLanguages = recentLanguages,
                habitProfile = habitProfile,
                defaultAudioLanguage = defaultAudioLanguage,
                timeSlot = timeSlot,
                nowMs = nowMs
            )
            val minsAway = ((prog.startMs - nowMs) / 60_000L).coerceAtLeast(1L)
            picks.add(Pick(ch, prog, score, "Starts in ${minsAway}m"))
        }
        return picks
            .sortedWith(compareByDescending<Pick> { it.score }.thenBy { it.program.startMs })
            .take(limit)
    }

    /**
     * Group past catch-up programs by normalized show title so all episodes of a
     * serial/movie land in one place. Only programs already in the local EPG window
     * on catch-up-capable channels are considered, with srno present for Jio channels.
     */
    fun groupCatchup(
        channels: List<Channel>,
        programsFor: (Channel) -> List<EpgProgram>,
        recentChannels: List<Channel> = emptyList(),
        hideSubscription: Boolean = false,
        mood: Mood = Mood.CATCHUP,
        nowMs: Long = System.currentTimeMillis(),
        lookbackHours: Int = EpgCatchupPolicy.DEFAULT_LOOKBACK_HOURS,
        limit: Int = 14,
        habitProfile: WatchHabitProfile = WatchHabitProfile(),
        defaultAudioLanguage: String = "auto",
        timeSlot: TimeSlot? = null,
        searchQuery: String = "",
        hdOnly: Boolean = false
    ): List<Show> {
        val (recentIds, recentGroups, recentLanguages) = recentSignals(recentChannels)
        val hiddenKeys = habitProfile.hiddenShowKeys
        val windowStart = nowMs - lookbackHours * 3600_000L
        val groups = LinkedHashMap<String, MutableList<Episode>>()

        for (ch in channels) {
            if (!isChannelAllowed(ch, hideSubscription, hdOnly = hdOnly, catchupOnly = true)) continue
            val candidates = programsFor(ch)
            for (prog in candidates) {
                if (prog.endMs > nowMs || prog.startMs < windowStart) continue
                if (isGenericTitle(prog.title) || !moodMatches(mood, ch, prog)) continue
                if (!matchesSearch(ch, prog, searchQuery)) continue
                if (ch.isJioChannel && CatchupLogic.normalizeSrno(prog.srno).isEmpty()) continue
                val key = showKey(prog.title)
                if (key in hiddenKeys) continue
                groups.getOrPut(key) { ArrayList() }.add(Episode(ch, prog))
            }
        }

        return groups.map { (_, episodes) ->
            val sorted = episodes.sortedByDescending { it.program.startMs }
            val latest = sorted.first()
            val (bestScore, reason) = sorted.fold(Int.MIN_VALUE to "") { acc, ep ->
                val (s, r) = scoreFor(
                    channel = ep.channel,
                    program = ep.program,
                    recentChannelIds = recentIds,
                    recentGroups = recentGroups,
                    recentLanguages = recentLanguages,
                    habitProfile = habitProfile,
                    defaultAudioLanguage = defaultAudioLanguage,
                    timeSlot = timeSlot,
                    nowMs = nowMs
                )
                if (s > acc.first) s to r else acc
            }
            val showScore = bestScore + minOf(sorted.size, 5) * 3
            Show(
                title = latest.program.title,
                posterUrl = sorted.firstNotNullOfOrNull { it.program.posterUrl.takeIf(String::isNotBlank) }.orEmpty(),
                episodes = sorted,
                score = showScore,
                reason = reason
            )
        }.sortedWith(
            compareByDescending<Show> { it.score }
                .thenByDescending { it.episodes.first().program.startMs }
        ).take(limit)
    }

    /** Catch-up shows that match shows or channels the user actually spent time watching. */
    fun rankContinueWatching(
        shows: List<Show>,
        habitProfile: WatchHabitProfile,
        limit: Int = 8
    ): List<Show> {
        if (shows.isEmpty() || (habitProfile.shows.isEmpty() && habitProfile.channels.isEmpty())) {
            return emptyList()
        }
        return shows.filter { show ->
            val key = showKey(show.title)
            habitProfile.shows.containsKey(key) ||
                show.episodes.any { habitProfile.channels.containsKey(it.channel.id) }
        }.sortedByDescending { show ->
            val key = showKey(show.title)
            (habitProfile.shows[key]?.score ?: 0.0) * 2.0 +
                show.episodes.maxOfOrNull { habitProfile.channels[it.channel.id]?.score ?: 0.0 }.let { it ?: 0.0 }
        }.take(limit)
    }
}

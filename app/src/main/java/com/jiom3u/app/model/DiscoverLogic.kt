package com.jiom3u.app.model

import java.util.Locale

/**
 * Pure Kotlin ranking/grouping helpers for the Discover screen.
 * No Android framework classes so ranking can be verified by JVM unit tests.
 * All inputs come from data the app already holds in memory (EPG maps + channel list).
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

    fun isChannelAllowed(channel: Channel, hideSubscription: Boolean): Boolean {
        return !channel.isHidden && !(hideSubscription && channel.isJioChannel && channel.requiresSubscription)
    }

    /** Filter channels to the selected language; "All" (or blank) keeps everything. */
    fun filterByLanguage(channels: List<Channel>, language: String): List<Channel> {
        val target = language.trim()
        if (target.isEmpty() || target.equals("All", ignoreCase = true)) return channels
        return channels.filter { it.language.equals(target, ignoreCase = true) }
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
        nowMs: Long
    ): Pair<Int, String> {
        var score = 0
        var reason = "Live now"
        if (channel.isFavorite) {
            score += 50
            reason = "On your favorite channel"
        }
        if (recentChannelIds.contains(channel.id)) {
            score += 30
            if (reason == "Live now") reason = "You watched this channel"
        }
        val affinity = recentAffinity(channel, recentGroups, recentLanguages)
        score += affinity
        if (affinity > 0 && reason == "Live now") reason = "Matches your taste"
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

    /** Rank currently-live programs, deduplicating repeated titles so one show never fills the row. */
    fun rankLive(
        channels: List<Channel>,
        nowLookup: (Channel) -> EpgProgram?,
        recentChannels: List<Channel> = emptyList(),
        hideSubscription: Boolean = false,
        mood: Mood = Mood.FOR_YOU,
        nowMs: Long = System.currentTimeMillis(),
        limit: Int = 18
    ): List<Pick> {
        val (recentIds, recentGroups, recentLanguages) = recentSignals(recentChannels)
        val bestByTitle = LinkedHashMap<String, Pick>()
        for (ch in channels) {
            if (!isChannelAllowed(ch, hideSubscription)) continue
            val prog = nowLookup(ch) ?: continue
            if (!prog.isLiveAt(nowMs) || isGenericTitle(prog.title)) continue
            if (!moodMatches(mood, ch, prog)) continue
            val (score, reason) = scoreFor(ch, prog, recentIds, recentGroups, recentLanguages, nowMs)
            val pick = Pick(ch, prog, score, reason)
            val titleKey = showKey(prog.title)
            val existing = bestByTitle[titleKey]
            if (existing == null || pick.score > existing.score) {
                bestByTitle[titleKey] = pick
            }
        }
        return bestByTitle.values
            .sortedWith(compareByDescending<Pick> { it.score }.thenByDescending { it.program.startMs })
            .take(limit)
    }

    /** Live picks related to channels/groups/languages the user recently watched. */
    fun rankAffinity(
        channels: List<Channel>,
        nowLookup: (Channel) -> EpgProgram?,
        recentChannels: List<Channel> = emptyList(),
        hideSubscription: Boolean = false,
        mood: Mood = Mood.FOR_YOU,
        nowMs: Long = System.currentTimeMillis(),
        limit: Int = 8
    ): List<Pick> {
        if (recentChannels.isEmpty()) return emptyList()
        val (ids, groups, languages) = recentSignals(recentChannels)
        return rankLive(channels, nowLookup, recentChannels, hideSubscription, mood, nowMs, limit = 60)
            .filter { pick ->
                ids.contains(pick.channel.id) ||
                    (pick.channel.group.isNotBlank() && groups.contains(pick.channel.group.lowercase(Locale.ROOT))) ||
                    (pick.channel.language.isNotBlank() && languages.contains(pick.channel.language.lowercase(Locale.ROOT)))
            }
            .take(limit)
    }

    /** Programs starting within [withinMs] — a quick look at what is coming up next. */
    fun rankUpcoming(
        channels: List<Channel>,
        nextLookup: (Channel) -> EpgProgram?,
        recentChannels: List<Channel> = emptyList(),
        hideSubscription: Boolean = false,
        mood: Mood = Mood.FOR_YOU,
        nowMs: Long = System.currentTimeMillis(),
        withinMs: Long = 30L * 60_000L,
        limit: Int = 10
    ): List<Pick> {
        val (recentIds, recentGroups, recentLanguages) = recentSignals(recentChannels)
        val picks = ArrayList<Pick>()
        val seen = HashSet<String>()
        for (ch in channels) {
            if (!isChannelAllowed(ch, hideSubscription)) continue
            val prog = nextLookup(ch) ?: continue
            if (prog.startMs < nowMs || prog.startMs > nowMs + withinMs) continue
            if (isGenericTitle(prog.title) || !moodMatches(mood, ch, prog)) continue
            val titleKey = showKey(prog.title)
            if (!seen.add(titleKey)) continue
            val (score, reason) = scoreFor(ch, prog, recentIds, recentGroups, recentLanguages, nowMs)
            picks.add(Pick(ch, prog, score, "Starting soon • $reason"))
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
        lookbackHours: Int = com.jiom3u.app.model.EpgCatchupPolicy.DEFAULT_LOOKBACK_HOURS,
        limit: Int = 12
    ): List<Show> {
        val (recentIds, recentGroups, recentLanguages) = recentSignals(recentChannels)
        val windowStart = nowMs - lookbackHours * 3600_000L
        val groups = LinkedHashMap<String, MutableList<Episode>>()

        for (ch in channels) {
            if (!isChannelAllowed(ch, hideSubscription)) continue
            if (!ch.isCatchupAvailable && ch.catchupSource.isBlank()) continue
            val candidates = programsFor(ch)
            for (prog in candidates) {
                if (prog.endMs > nowMs || prog.startMs < windowStart) continue
                if (isGenericTitle(prog.title) || !moodMatches(mood, ch, prog)) continue
                if (ch.isJioChannel && CatchupLogic.normalizeSrno(prog.srno).isEmpty()) continue
                val key = showKey(prog.title)
                groups.getOrPut(key) { ArrayList() }.add(Episode(ch, prog))
            }
        }

        return groups.map { (_, episodes) ->
            val sorted = episodes.sortedByDescending { it.program.startMs }
            val latest = sorted.first()
            val (bestScore, reason) = sorted.fold(Int.MIN_VALUE to "") { acc, ep ->
                val (s, r) = scoreFor(ep.channel, ep.program, recentIds, recentGroups, recentLanguages, nowMs)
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
        }.sortedWith(compareByDescending<Show> { it.score }
            .thenByDescending { it.episodes.first().program.startMs })
            .take(limit)
    }
}

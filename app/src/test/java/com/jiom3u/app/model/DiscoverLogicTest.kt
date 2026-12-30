package com.jiom3u.app.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DiscoverLogicTest {
    private val now = 1_760_000_000_000L

    private fun channel(
        id: String,
        name: String = "Star Plus",
        group: String = "Entertainment",
        language: String = "",
        isFavorite: Boolean = false,
        isHd: Boolean = false,
        isJioChannel: Boolean = false,
        requiresSubscription: Boolean = false,
        isCatchupAvailable: Boolean = false,
        catchupSource: String = "",
        lastPlayedAt: Long = 0L
    ) = Channel(
        id = id,
        playlistId = "jio",
        name = name,
        streamUrl = "http://127.0.0.1:5001/live/$id",
        group = group,
        language = language,
        isFavorite = isFavorite,
        isHd = isHd,
        isJioChannel = isJioChannel,
        requiresSubscription = requiresSubscription,
        isCatchupAvailable = isCatchupAvailable,
        catchupSource = catchupSource,
        lastPlayedAt = lastPlayedAt
    )

    private fun program(
        title: String,
        startMs: Long = now - 20 * 60_000L,
        endMs: Long = now + 30 * 60_000L,
        posterUrl: String = "",
        srno: String = ""
    ) = EpgProgram(
        channelKey = "key",
        title = title,
        startMs = startMs,
        endMs = endMs,
        posterUrl = posterUrl,
        srno = srno
    )

    @Test
    fun favoriteRanksAboveNonFavoriteAndReasonMentionsFavorite() {
        val fav = channel("fav", isFavorite = true)
        val other = channel("other")
        val picks = DiscoverLogic.rankLive(
            channels = listOf(other, fav),
            nowLookup = { program("Some Show") },
            nowMs = now
        )
        assertEquals("fav", picks.first().channel.id)
        assertTrue(picks.first().reason.contains("favorite", ignoreCase = true))
    }

    @Test
    fun duplicateTitlesAreCollapsedToOnePick() {
        val channels = listOf(channel("a"), channel("b"), channel("c"))
        val picks = DiscoverLogic.rankLive(
            channels = channels,
            nowLookup = { program("News Live") },
            nowMs = now
        )
        assertEquals(1, picks.size)
    }

    @Test
    fun hiddenAndSubscriptionChannelsAreExcludedWhenSettingOn() {
        val hidden = channel("hidden", isFavorite = true).copy(isHidden = true)
        val sub = channel("sub", isFavorite = true, isJioChannel = true, requiresSubscription = true)
        val ok = channel("ok")
        val picks = DiscoverLogic.rankLive(
            channels = listOf(hidden, sub, ok),
            nowLookup = { program("A Show") },
            hideSubscription = true,
            nowMs = now
        )
        assertEquals(listOf("ok"), picks.map { it.channel.id })
    }

    @Test
    fun programsEndingSoonAreRankedLower() {
        val endingSoon = channel("soon", isFavorite = true)
        val fresh = channel("fresh")
        val picks = DiscoverLogic.rankLive(
            channels = listOf(endingSoon, fresh),
            nowLookup = { ch -> if (ch.id == "soon") program("Show", endMs = now + 60_000L) else program("Show") },
            nowMs = now
        )
        assertEquals("fresh", picks.first().channel.id)
    }

    @Test
    fun moodFiltersByCategory() {
        val channels = listOf(
            channel("sports", group = "Sports"),
            channel("news", group = "News")
        )
        val picks = DiscoverLogic.rankLive(
            channels = channels,
            nowLookup = { ch -> program("Live ${ch.group}") },
            mood = DiscoverLogic.Mood.SPORTS,
            nowMs = now
        )
        assertEquals(listOf("sports"), picks.map { it.channel.id })
    }

    @Test
    fun catchupGroupsEpisodesByTitleAndSkipsMissingSrnoForJio() {
        val ch = channel(
            "jio1",
            isJioChannel = true,
            isCatchupAvailable = true,
            isFavorite = true
        )
        val noSrno = channel("jio2", isJioChannel = true, isCatchupAvailable = true)
        val day1 = now - 24 * 3600_000L
        val day2 = now - 48 * 3600_000L
        val episodes = listOf(
            program("Taarak Mehta Episode 1", startMs = day2, endMs = day2 + 30 * 60_000L, srno = "111"),
            program("Taarak Mehta Episode 2", startMs = day1, endMs = day1 + 30 * 60_000L, srno = "222"),
            program("Taarak Mehta Episode 1", startMs = day2, endMs = day2 + 30 * 60_000L, srno = "123456.0"),
            program("No Srno Show", startMs = day1, endMs = day1 + 30 * 60_000L)
        )
        val shows = DiscoverLogic.groupCatchup(
            channels = listOf(ch, noSrno),
            programsFor = { if (it.id == "jio1") episodes else listOf(episodes.last()) },
            nowMs = now,
            lookbackHours = 72
        )
        assertEquals(1, shows.size)
        assertEquals("Taarak Mehta Episode 2", shows.first().title)
        assertEquals(3, shows.first().episodes.size)
        assertFalse(shows.first().episodes.any { it.program.title == "No Srno Show" })
    }

    @Test
    fun filterByLanguageKeepsOnlySelectedLanguage() {
        val hindi = channel("h1", language = "Hindi")
        val tamil = channel("t1", language = "Tamil")
        val unknown = channel("u1", language = "")
        val list = listOf(hindi, tamil, unknown)
        assertEquals(listOf("h1"), DiscoverLogic.filterByLanguage(list, "hindi").map { it.id })
        assertEquals(list, DiscoverLogic.filterByLanguage(list, "All"))
        assertEquals(emptyList<String>(), DiscoverLogic.filterByLanguage(list, "Bengali").map { it.id })
    }

    @Test
    fun nonCatchupChannelsAreExcludedFromCatchupGroups() {
        val ch = channel("plain", isCatchupAvailable = false)
        val shows = DiscoverLogic.groupCatchup(
            channels = listOf(ch),
            programsFor = { listOf(program("Old Show", startMs = now - 3600_000L, endMs = now - 1800_000L, srno = "9")) },
            nowMs = now
        )
        assertTrue(shows.isEmpty())
    }

    @Test
    fun hiddenShowsAreFilteredFromLiveAndCatchup() {
        val ch = channel("c1", isCatchupAvailable = true)
        val profile = WatchHabitLogic.hideShow(WatchHabitProfile(), "Secret Show Ep 1", now)
        val live = DiscoverLogic.rankLive(
            channels = listOf(ch),
            nowLookup = { program("Secret Show Ep 2") },
            nowMs = now,
            habitProfile = profile
        )
        assertTrue(live.isEmpty())
    }

    @Test
    fun searchAndHdOnlyFilterLivePicks() {
        val hdCricket = channel("hd", isHd = true)
        val sdCricket = channel("sd", isHd = false)
        val hdMovie = channel("mov", isHd = true)
        val picks = DiscoverLogic.rankLive(
            channels = listOf(sdCricket, hdMovie, hdCricket),
            nowLookup = { ch ->
                when (ch.id) {
                    "mov" -> program("Blockbuster Movie")
                    else -> program("Live Cricket Match")
                }
            },
            nowMs = now,
            searchQuery = "cricket",
            hdOnly = true
        )
        assertEquals(listOf("hd"), picks.map { it.channel.id })
    }

    @Test
    fun defaultAudioLanguageSoftBoostsMatchingChannels() {
        val hindi = channel("hi", language = "Hindi")
        val tamil = channel("ta", language = "Tamil")
        val picks = DiscoverLogic.rankLive(
            channels = listOf(tamil, hindi),
            nowLookup = { ch -> program("Show on ${ch.id}") },
            nowMs = now,
            defaultAudioLanguage = "hi"
        )
        assertEquals("hi", picks.first().channel.id)
    }

    @Test
    fun continueWatchingReturnsOnlyWatchedShows() {
        val watchedCh = channel("w1", isCatchupAvailable = true)
        val otherCh = channel("o1", isCatchupAvailable = true)
        val shows = DiscoverLogic.groupCatchup(
            channels = listOf(watchedCh, otherCh),
            programsFor = { ch ->
                val title = if (ch.id == "w1") "Daily Serial Ep 10" else "Random Show Ep 1"
                listOf(program(title, startMs = now - 3600_000L, endMs = now - 1800_000L, srno = "123"))
            },
            nowMs = now
        )
        val profile = WatchHabitLogic.recordWatch(
            profile = WatchHabitProfile(),
            channelId = "w1",
            channelGroup = "Entertainment",
            channelLanguage = "Hindi",
            programTitle = "Daily Serial Ep 9",
            programCategory = "Serial",
            durationMs = 20 * 60_000L,
            nowMs = now,
            hourOfDay = 20,
            dayKey = 2026364
        )
        val cw = DiscoverLogic.rankContinueWatching(shows, profile)
        assertEquals(1, cw.size)
        assertEquals("Daily Serial Ep 10", cw.first().title)
    }
}

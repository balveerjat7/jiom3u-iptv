package com.jiom3u.app.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class WatchHabitLogicTest {

    private val dayMs = 86_400_000L
    private val baseMs = 1_700_000_000_000L

    @Test
    fun ignoresShortZapsUnderThirtySeconds() {
        val updated = WatchHabitLogic.recordWatch(
            profile = WatchHabitProfile(),
            channelId = "ch_1",
            channelGroup = "News",
            channelLanguage = "Hindi",
            programTitle = "Prime News",
            programCategory = "News",
            durationMs = 15_000L,
            nowMs = baseMs,
            hourOfDay = 9,
            dayKey = 2026364
        )
        assertTrue(updated.channels.isEmpty())
        assertTrue(updated.shows.isEmpty())
    }

    @Test
    fun appliesSevenDayHalfLifeDecayAndPrunesOldEntries() {
        var profile = WatchHabitLogic.recordWatch(
            profile = WatchHabitProfile(),
            channelId = "ch_1",
            channelGroup = "Movies",
            channelLanguage = "Hindi",
            programTitle = "Sholay",
            programCategory = "Movies",
            durationMs = 30 * 60_000L,
            nowMs = baseMs,
            hourOfDay = 21,
            dayKey = 2026364
        )
        val initialScore = profile.channels["ch_1"]!!.score
        val after7Days = WatchHabitLogic.pruneAndDecay(profile, baseMs + 7 * dayMs)
        assertEquals(initialScore * 0.5, after7Days.channels["ch_1"]!!.score, 0.05)

        val after22Days = WatchHabitLogic.pruneAndDecay(profile, baseMs + 22 * dayMs)
        assertTrue(after22Days.channels.isEmpty())
        assertTrue(after22Days.shows.isEmpty())
    }

    @Test
    fun enforcesHardChannelAndShowCaps() {
        var profile = WatchHabitProfile()
        for (i in 1..60) {
            profile = WatchHabitLogic.recordWatch(
                profile = profile,
                channelId = "ch_$i",
                channelGroup = "Group$i",
                channelLanguage = "Lang$i",
                programTitle = "Show Number $i",
                programCategory = "Cat$i",
                durationMs = 10 * 60_000L,
                nowMs = baseMs + i * 1000L,
                hourOfDay = 20,
                dayKey = 2026364
            )
        }
        assertTrue(profile.channels.size <= WatchHabitLogic.MAX_CHANNELS)
        assertTrue(profile.shows.size <= WatchHabitLogic.MAX_SHOWS)
        assertTrue(profile.groups.size <= WatchHabitLogic.MAX_GROUPS)
        assertTrue(profile.languages.size <= WatchHabitLogic.MAX_LANGUAGES)
    }

    @Test
    fun capsSingleDayBingeOnOneChannel() {
        var profile = WatchHabitProfile()
        repeat(10) {
            profile = WatchHabitLogic.recordWatch(
                profile = profile,
                channelId = "ch_binge",
                channelGroup = "Entertainment",
                channelLanguage = "Hindi",
                programTitle = "Long Serial",
                programCategory = "Drama",
                durationMs = 60 * 60_000L,
                nowMs = baseMs + it * 1000L,
                hourOfDay = 20,
                dayKey = 2026364
            )
        }
        assertTrue(profile.channels["ch_binge"]!!.score <= WatchHabitLogic.MAX_DAILY_GAIN_PER_KEY + 0.001)
    }

    @Test
    fun hideAndUnhideShowWorksAndCapsAtFifty() {
        var profile = WatchHabitLogic.hideShow(WatchHabitProfile(), "Boring Show Ep 12", baseMs)
        val key = DiscoverLogic.showKey("Boring Show Ep 12")
        assertTrue(key in profile.hiddenShowKeys)

        profile = WatchHabitLogic.unhideShow(profile, key)
        assertFalse(key in profile.hiddenShowKeys)

        var many = WatchHabitProfile()
        for (i in 1..65) {
            many = WatchHabitLogic.hideShow(many, "Hidden Show $i", baseMs + i)
        }
        assertEquals(WatchHabitLogic.MAX_HIDDEN_SHOWS, many.hiddenShows.size)
    }
}

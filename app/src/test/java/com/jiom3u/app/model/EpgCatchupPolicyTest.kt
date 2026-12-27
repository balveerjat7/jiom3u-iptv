package com.jiom3u.app.model

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class EpgCatchupPolicyTest {
    private val now = 1_700_000_000_000L

    private fun jioChannel(catchup: Boolean, days: Int = 7) = Channel(
        id = "jio_143",
        playlistId = "builtin_jiotv_go",
        name = "Colors HD",
        streamUrl = "http://127.0.0.1:5001/live/143",
        isJioChannel = true,
        jioChannelId = "143",
        isCatchupAvailable = catchup,
        catchupDays = days
    )

    private fun prog(startOffsetMs: Long, endOffsetMs: Long) = EpgProgram(
        channelKey = "jio:143",
        title = "Show",
        startMs = now + startOffsetMs,
        endMs = now + endOffsetMs
    )

    @Test
    fun pastJioCatchupProgram_isPlayable() {
        assertTrue(EpgCatchupPolicy.isPlayableCatchup(jioChannel(true), prog(-7200_000L, -3600_000L), now))
    }

    @Test
    fun pastNonCatchupProgram_isNotPlayable() {
        assertFalse(EpgCatchupPolicy.isPlayableCatchup(jioChannel(false), prog(-7200_000L, -3600_000L), now))
    }

    @Test
    fun liveOrFutureProgram_isNotCatchup() {
        assertFalse(EpgCatchupPolicy.isPlayableCatchup(jioChannel(true), prog(-1800_000L, 1800_000L), now))
        assertFalse(EpgCatchupPolicy.isPlayableCatchup(jioChannel(true), prog(3600_000L, 7200_000L), now))
    }

    @Test
    fun expiredCatchupProgram_isNotPlayable() {
        val tenDaysMs = 10L * 86_400_000L
        assertFalse(EpgCatchupPolicy.isPlayableCatchup(jioChannel(true, days = 7), prog(-tenDaysMs, -tenDaysMs + 3600_000L), now))
    }
}

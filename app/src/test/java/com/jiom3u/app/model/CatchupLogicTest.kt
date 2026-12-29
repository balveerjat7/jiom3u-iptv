package com.jiom3u.app.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.text.SimpleDateFormat
import java.util.TimeZone

class CatchupLogicTest {
    private val ist = TimeZone.getTimeZone("Asia/Kolkata")
    private val utc = TimeZone.getTimeZone("UTC")

    private fun istMs(s: String): Long {
        return SimpleDateFormat("yyyy-MM-dd HH:mm:ss", java.util.Locale.US).apply {
            timeZone = ist
        }.parse(s)!!.time
    }

    private fun utcMs(s: String): Long {
        return SimpleDateFormat("yyyy-MM-dd HH:mm:ss", java.util.Locale.US).apply {
            timeZone = utc
        }.parse(s)!!.time
    }

    @Test
    fun normalizeSrnoHandlesFloatStringsAndWhitespace() {
        assertEquals("261228143000", CatchupLogic.normalizeSrno("261228143000.0"))
        assertEquals("261228143000", CatchupLogic.normalizeSrno(" 261228143000 "))
        assertEquals("261228143000", CatchupLogic.normalizeSrno("261228143000"))
        assertEquals("", CatchupLogic.normalizeSrno(null))
        assertEquals("", CatchupLogic.normalizeSrno("   "))
        assertEquals("12.50", CatchupLogic.normalizeSrno("12.50"))
    }

    @Test
    fun istDayOffsetUsesCalendarDayNotTruncated24hBlocks() {
        val now = istMs("2026-12-29 14:00:00")
        // Yesterday 23:30 IST is only 14.5 hours ago: integer (start-now)/dayMs truncates to 0!
        val yesterdayLateNight = istMs("2026-12-28 23:30:00")
        assertEquals(-1, CatchupLogic.istDayOffset(yesterdayLateNight, now))

        val todayEarlyMorning = istMs("2026-12-29 00:05:00")
        assertEquals(0, CatchupLogic.istDayOffset(todayEarlyMorning, now))

        val twoDaysAgo = istMs("2026-12-27 09:00:00")
        assertEquals(-2, CatchupLogic.istDayOffset(twoDaysAgo, now))
    }

    @Test
    fun istDayBoundsStartAtMidnightIst() {
        val now = istMs("2026-12-29 14:00:00")
        val (yStart, yEnd) = CatchupLogic.istDayBounds(now, -1)
        assertEquals(istMs("2026-12-28 00:00:00"), yStart)
        assertEquals(istMs("2026-12-29 00:00:00"), yEnd)

        val (tStart, tEnd) = CatchupLogic.istDayBounds(now, 0)
        assertEquals(istMs("2026-12-29 00:00:00"), tStart)
        assertEquals(istMs("2026-12-30 00:00:00"), tEnd)
    }

    @Test
    fun candidateDayOffsetsAreBoundedAndPrioritizeExactIstDay() {
        val now = istMs("2026-12-29 14:00:00")
        val target = istMs("2026-12-28 21:00:00")
        val offsets = CatchupLogic.candidateDayOffsets(target, now, maxDaysBack = 7)
        assertEquals(-1, offsets.first())
        assertTrue(offsets.all { it in -7..0 })

        // Program 30 days ago -> clamped to nothing positive and within range
        val old = CatchupLogic.candidateDayOffsets(istMs("2026-11-28 21:00:00"), now, maxDaysBack = 7)
        assertTrue(old.all { it in -7..0 })
    }

    @Test
    fun catchupTemplateExpandsTokensInsteadOfDeletingYear() {
        val start = utcMs("2026-12-27 20:05:09")
        val end = utcMs("2026-12-27 21:05:09")
        val out = CatchupLogic.CatchupTemplate.expand(
            template = "https://x.test/timeshift/{Y}/{M}/{D}/{H}{m}{s}.ts?start=\${start}&end=\${end}&dur={duration}",
            startMs = start,
            endMs = end,
            tz = utc
        )
        assertEquals(
            "https://x.test/timeshift/2026/12/27/200509.ts?start=${start / 1000L}&end=${end / 1000L}&dur=3600",
            out
        )
    }

    @Test
    fun matchPolicyMatchesByTitleAndTimeAndIgnoresBlankSrno() {
        val target = EpgProgram(
            channelKey = "norm:news",
            title = "Aaj Tak Special",
            startMs = utcMs("2026-12-28 18:30:00"),
            endMs = utcMs("2026-12-28 19:00:00")
        )
        val candidates = listOf(
            EpgProgram("jio:1", "Other Show", startMs = target.startMs + 120_000L, endMs = target.endMs, srno = "111"),
            EpgProgram("jio:1", "Aaj Tak Special", startMs = target.startMs, endMs = target.endMs, srno = ""),
            EpgProgram("jio:1", "AajTak Special", startMs = target.startMs + 30_000L, endMs = target.endMs + 30_000L, srno = "999.0")
        )
        val match = CatchupLogic.CatchupMatchPolicy.findBestMatch(candidates, target)
        assertEquals("999.0", match?.srno)
        val merged = CatchupLogic.CatchupMatchPolicy.mergeTargetWithMatch(target, match!!)
        assertEquals("999", merged.srno)
        assertEquals(target.startMs + 30_000L, merged.startMs)
    }

    @Test
    fun matchPolicyRejectsWrongTimeOrWrongShow() {
        val target = EpgProgram(
            channelKey = "jio:1",
            title = "Marathi News",
            startMs = utcMs("2026-12-28 18:30:00"),
            endMs = utcMs("2026-12-28 19:00:00")
        )
        val farAway = listOf(
            EpgProgram("jio:1", "Marathi News", startMs = target.startMs + 45 * 60_000L, endMs = target.endMs, srno = "555")
        )
        assertNull(CatchupLogic.CatchupMatchPolicy.findBestMatch(farAway, target))

        val differentShowNearby = listOf(
            EpgProgram("jio:1", "Cricket Match Live", startMs = target.startMs + 3 * 60_000L, endMs = target.endMs, srno = "666")
        )
        assertNull(CatchupLogic.CatchupMatchPolicy.findBestMatch(differentShowNearby, target))
    }

    @Test
    fun retryBackoffPolicyIsBoundedAndRespectsNonRetryableCodes() {
        val p = CatchupLogic.RetryBackoffPolicy
        assertEquals(5_000L, p.delayMsForAttempt(1))
        assertEquals(15_000L, p.delayMsForAttempt(2))
        assertEquals(30_000L, p.delayMsForAttempt(3))
        assertEquals(30_000L, p.delayMsForAttempt(10))

        assertTrue(p.shouldRetry(true, "ERROR_CODE_IO_NETWORK_CONNECTION_FAILED", false, 0))
        assertTrue(p.shouldRetry(true, "ERROR_CODE_IO_NETWORK_CONNECTION_FAILED", false, 2))
        assertFalse(p.shouldRetry(true, "ERROR_CODE_IO_NETWORK_CONNECTION_FAILED", false, 3))
        assertFalse(p.shouldRetry(false, "ERROR_CODE_IO_NETWORK_CONNECTION_FAILED", false, 0))
        assertFalse(p.shouldRetry(true, "ERROR_CODE_PARSING_MANIFEST_MALFORMED", false, 0))
        assertFalse(p.shouldRetry(true, "ERROR_CODE_IO_BAD_HTTP_STATUS", false, 0))
        assertFalse(p.shouldRetry(true, null, false, 0))
    }
}

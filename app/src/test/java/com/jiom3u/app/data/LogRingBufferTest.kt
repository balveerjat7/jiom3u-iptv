package com.jiom3u.app.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LogRingBufferTest {

    private fun line(sec: Int, level: String, tag: String, msg: String): String {
        val hh = sec / 3600
        val mm = (sec % 3600) / 60
        val ss = sec % 60
        val ts = String.format(java.util.Locale.US, "2026-12-29 %02d:%02d:%02d", hh, mm, ss)
        return "$ts [$level/$tag] $msg"
    }

    @Test
    fun jioGoSpamCannotEvictCriticalAppAndPlayerLines() {
        val ring = LogRingBuffer(totalCapacity = 1000, noisyTagCapacity = 100)
        ring.addFormatted(line(0, "I", "App", "Started app"), "App")
        ring.addFormatted(line(1, "E", "Player", "Playback error"), "Player")
        ring.addFormatted(line(2, "E", "CRASH", "OutOfMemoryError"), "CRASH")

        // Simulate 10,000 lines of JioGo stdout spam flooding the logger.
        for (i in 0 until 10_000) {
            ring.addFormatted(line(10 + i, "I", "JioGo", "Fetching catchup URL attempt $i"), "JioGo")
        }
        val snap = ring.snapshot()
        assertTrue(snap.any { it.contains("Started app") })
        assertTrue(snap.any { it.contains("Playback error") })
        assertTrue(snap.any { it.contains("OutOfMemoryError") })
        val jioCount = snap.count { it.contains("[I/JioGo]") }
        assertTrue("JioGo lines should be capped ($jioCount)", jioCount <= 100)
        // Also bounded well below 10,000 overall lines.
        assertTrue(ring.size < 1000)
    }

    @Test
    fun collapsesConsecutiveDuplicateMessagesWithCounterSuffix() {
        val ring = LogRingBuffer(totalCapacity = 100, noisyTagCapacity = 20)
        ring.addFormatted(line(0, "E", "Player", "Stream error 400"), "Player")
        ring.addFormatted(line(3, "E", "Player", "Stream error 400"), "Player")
        ring.addFormatted(line(6, "E", "Player", "Stream error 400"), "Player")
        ring.addFormatted(line(9, "I", "App", "Different line"), "App")
        ring.addFormatted(line(12, "E", "Player", "Stream error 400"), "Player")

        val snap = ring.snapshot()
        assertEquals(3, snap.size)
        assertTrue(snap[0].endsWith("Stream error 400 (x3)"))
        assertTrue(snap[1].endsWith("Different line"))
        assertTrue(snap[2].endsWith("Stream error 400"))
    }

    @Test
    fun mainBudgetIsSeparateFromNoisyBudgetAndClearResets() {
        val ring = LogRingBuffer(totalCapacity = 100, noisyTagCapacity = 20)
        // Main capacity = 100 - 20 = 80
        for (i in 0 until 200) {
            ring.addFormatted(line(i, "I", "App", "msg $i"), "App")
        }
        for (i in 0 until 50) {
            ring.addFormatted(line(500 + i, "I", "JioGo", "spam $i"), "JioGo")
        }
        val snap = ring.snapshot()
        assertEquals(100, snap.size)
        // Oldest lines evicted within their own budget; newest retained.
        assertTrue(snap.any { it.contains("msg 199") })
        assertFalse(snap.any { it.contains("msg 0]") || it.endsWith("msg 0") })
        assertTrue(snap.last().contains("spam 49"))

        ring.clear()
        assertEquals(0, ring.size)
        assertTrue(ring.snapshot().isEmpty())
    }

    @Test
    fun rawLoadedLinesKeepChronologicalOrder() {
        val ring = LogRingBuffer()
        ring.addRawLoadedLine("2026-12-29 10:00:00 [I/App] boot")
        ring.addRawLoadedLine("2026-12-29 10:00:01 [I/JioGo] go start")
        ring.addFormatted("2026-12-29 10:00:02 [I/App] ready", "App")
        val snap = ring.snapshot()
        assertEquals(3, snap.size)
        assertTrue(snap[0].endsWith("boot"))
        assertTrue(snap[1].endsWith("go start"))
        assertTrue(snap[2].endsWith("ready"))
    }
}

package com.jiom3u.app.data

import com.jiom3u.app.model.ProgramReminder
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ProgramReminderTest {

    @Test
    fun buildReminderIdAndRequestCodeAreDeterministicAndNonNegative() {
        val id = ProgramReminderManager.buildReminderId("jio_143", 1_700_000_000_000L)
        assertEquals("jio_143_1700000000000", id)
        val req = ProgramReminderManager.requestCodeFor(id)
        assertTrue(req >= 0)
        assertEquals(req, ProgramReminderManager.requestCodeFor(id))
    }

    @Test
    fun computeTriggerMsHandlesLeadTimeInsideWindowAndPastShows() {
        val now = 1_000_000L
        // Show starts in 30 min with 5 min lead -> triggers in 25 min
        val futureStart = now + 30 * 60_000L
        assertEquals(futureStart - 5 * 60_000L, ProgramReminderManager.computeTriggerMs(futureStart, 5, now))

        // Lead time 0 -> triggers right at start
        assertEquals(futureStart, ProgramReminderManager.computeTriggerMs(futureStart, 0, now))

        // Show starts in 2 min with 15 min lead -> triggers soon (now + 2s)
        val soonStart = now + 2 * 60_000L
        assertEquals(now + 2_000L, ProgramReminderManager.computeTriggerMs(soonStart, 15, now))

        // Show already started -> returns null
        assertNull(ProgramReminderManager.computeTriggerMs(now - 1_000L, 5, now))
        assertNull(ProgramReminderManager.computeTriggerMs(now, 5, now))
    }

    @Test
    fun pruneExpiredFiltersEndedRemindersAndSortsByStart() {
        val now = 10_000L
        val ended = ProgramReminder("a", "ch1", "Ch1", "Old", 1_000L, 9_000L, 5)
        val later = ProgramReminder("c", "ch2", "Ch2", "Later", 20_000L, 25_000L, 5)
        val sooner = ProgramReminder("b", "ch3", "Ch3", "Sooner", 12_000L, 18_000L, 0)

        val result = ProgramReminderManager.pruneExpired(listOf(later, ended, sooner), now)
        assertEquals(listOf("b", "c"), result.map { it.id })
    }
}

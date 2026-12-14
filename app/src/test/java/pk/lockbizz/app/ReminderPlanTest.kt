package pk.lockbizz.app

import java.time.Instant
import org.junit.Assert.*
import org.junit.Test

class ReminderPlanTest {
    // Installment due 14 Dec 2026 (Pakistan); the phone locks at 12:00 am when that day starts.
    private val due = Instant.parse("2026-12-13T19:00:00Z").toEpochMilli()
    private val lockAt = due
    private fun pk(s: String) = Instant.parse(s + "+05:00").toEpochMilli()

    @Test fun nothingBeforeTwoDaysAhead() {
        assertNull(ReminderPlan.current(due, pk("2026-12-12T09:59:00"), lockAt))
    }
    @Test fun firstReminderTwoDaysBefore() {
        assertEquals(2L, ReminderPlan.current(due, pk("2026-12-12T10:00:00"), lockAt))
    }
    @Test fun secondReminderOneDayBefore() {
        assertEquals(2L, ReminderPlan.current(due, pk("2026-12-13T09:59:00"), lockAt))
        assertEquals(1L, ReminderPlan.current(due, pk("2026-12-13T10:00:00"), lockAt))
    }
    @Test fun noReminderOnceThePhoneLocks() {
        assertEquals(1L, ReminderPlan.current(due, pk("2026-12-13T23:59:00"), lockAt))
        assertNull(ReminderPlan.current(due, pk("2026-12-14T00:00:00"), lockAt))
    }
    @Test fun missingDueDateGivesNoReminder() {
        assertNull(ReminderPlan.current(0L, pk("2026-12-13T10:00:00"), lockAt))
    }
    @Test fun serverListIsUsedAndBadValuesFallBack() {
        assertEquals(listOf(2L, 1L), ReminderPlan.days("1,2"))
        assertEquals(listOf(2L, 1L), ReminderPlan.days(""))
        assertEquals(listOf(3L), ReminderPlan.days("3,x,0"))
    }
}

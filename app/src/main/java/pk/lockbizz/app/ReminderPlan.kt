package pk.lockbizz.app

/**
 * When payment reminders appear. Pure maths on the due timestamp (midnight Pakistan time at the start of
 * the due date), so it behaves the same whatever time zone the phone is set to.
 */
object ReminderPlan {
    const val DAY = 86_400_000L
    /** Reminders appear at 10:00 am Pakistan time, not at midnight. */
    const val SHOW_AFTER_MIDNIGHT = 10 * 3_600_000L
    val DEFAULT_DAYS = listOf(2L, 1L)

    /** Days-before-due list sent by the shop server ("2,1"); falls back to 2 days and 1 day before. */
    fun days(csv: String): List<Long> =
        csv.split(",").mapNotNull { it.trim().toLongOrNull() }.filter { it in 1..30 }.distinct()
            .sortedDescending().take(4).ifEmpty { DEFAULT_DAYS }

    /** Moment the reminder for [daysBefore] should appear. */
    fun at(dueMillis: Long, daysBefore: Long): Long = dueMillis - daysBefore * DAY + SHOW_AFTER_MIDNIGHT

    /**
     * Which reminder should have been shown by [now]: the days-before value of the latest one whose time
     * has passed, or null when none has yet, the phone is past its lock time, or there is no due date.
     */
    fun current(dueMillis: Long, now: Long, lockAt: Long, days: List<Long> = DEFAULT_DAYS): Long? =
        if (dueMillis <= 0L || now >= lockAt) null
        else days.filter { now >= at(dueMillis, it) }.minOrNull()
}

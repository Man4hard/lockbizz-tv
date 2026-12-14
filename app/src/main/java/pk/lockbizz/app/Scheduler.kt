package pk.lockbizz.app

import android.app.*
import android.content.*
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.work.*
import java.util.concurrent.TimeUnit

/** Exact alarm at lock time + reminder alarms (2 days and 1 day before due), with WorkManager as fallback. */
object Scheduler {
    private const val RC_LOCK = 1; private const val RC_REMIND = 10; private const val MAX_REMINDERS = 4
    private const val NOTIFICATION_ID = 42

    /** Runs one immediate check-in after enrollment or when the owner opens the app. */
    fun checkInNow(ctx: Context) {
        WorkManager.getInstance(ctx).enqueueUniqueWork(
            "heartbeat-now",
            ExistingWorkPolicy.KEEP,
            OneTimeWorkRequestBuilder<HeartbeatWorker>()
                .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
                .build(),
        )
    }

    fun scheduleAll(ctx: Context) {
        val s = SecureStore(ctx)
        val wm = WorkManager.getInstance(ctx)
        wm.enqueueUniquePeriodicWork("heartbeat", ExistingPeriodicWorkPolicy.KEEP,
            PeriodicWorkRequestBuilder<HeartbeatWorker>(15, TimeUnit.MINUTES)
                .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build()).build())
        wm.enqueueUniquePeriodicWork("evaluate", ExistingPeriodicWorkPolicy.KEEP,
            PeriodicWorkRequestBuilder<EvaluateWorker>(15, TimeUnit.MINUTES).build())
        if (s.released || s.dueDateMillis == 0L) return
        setExact(ctx, RC_LOCK, LockManager.lockAt(s), "lock")
        ReminderPlan.days(s.reminderDaysCsv).forEachIndexed { i, n ->
            setExact(ctx, RC_REMIND + i, ReminderPlan.at(s.dueDateMillis, n), "remind")
        }
        remindIfDue(ctx) // catches a reminder whose time passed while the phone was off
    }

    fun cancelAll(ctx: Context) {
        WorkManager.getInstance(ctx).cancelAllWork()
        val am = ctx.getSystemService(AlarmManager::class.java)
        am.cancel(pi(ctx, RC_LOCK, "lock"))
        (0 until MAX_REMINDERS).forEach { am.cancel(pi(ctx, RC_REMIND + it, "remind")) }
    }

    private fun setExact(ctx: Context, rc: Int, at: Long, action: String) {
        if (at <= System.currentTimeMillis()) { if (action == "lock") LockManager.evaluate(ctx); return }
        val am = ctx.getSystemService(AlarmManager::class.java)
        val p = pi(ctx, rc, action)
        if (Build.VERSION.SDK_INT < 31 || am.canScheduleExactAlarms()) am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, p)
        else am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, p)
    }

    private fun pi(ctx: Context, rc: Int, action: String) = PendingIntent.getBroadcast(ctx, rc,
        Intent(ctx, AlarmReceiver::class.java).setAction(action), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)

    /** Shows each reminder once per installment; clears an old one after the due date moves on. */
    fun remindIfDue(ctx: Context) {
        val s = SecureStore(ctx)
        val nm = ctx.getSystemService(NotificationManager::class.java)
        if (s.released || s.dueDateMillis == 0L) return
        val n = if (s.locked) null else ReminderPlan.current(
            s.dueDateMillis, ClockGuard.trustedNow(ctx), LockManager.lockAt(s), ReminderPlan.days(s.reminderDaysCsv))
        if (n == null) {
            if (s.reminderShown.isNotEmpty() && !s.reminderShown.startsWith("${s.dueDateMillis}:")) {
                nm.cancel(NOTIFICATION_ID); s.reminderShown = ""
            }
            return
        }
        val key = "${s.dueDateMillis}:$n"
        if (s.reminderShown == key) return
        s.reminderShown = key
        showReminder(ctx)
    }

    fun showReminder(ctx: Context) {
        val s = SecureStore(ctx)
        val date = InstallmentDate.inPakistan(s.dueDateMillis)
            ?.format(java.time.format.DateTimeFormatter.ofPattern("d MMM", java.util.Locale.ENGLISH))
        val text = (if (date != null) "Rs ${s.dueAmount} due on $date." else "Rs ${s.dueAmount} due.") +
            " Pay on time to avoid lock. / قسط وقت پر ادا کریں ورنہ ٹی وی لاک ہو جائے گا"
        val full = PendingIntent.getActivity(ctx, 9, Intent(ctx, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE)
        val n = NotificationCompat.Builder(ctx, LockbizzApp.CH_REMINDER)
            .setSmallIcon(android.R.drawable.ic_dialog_alert)
            .setContentTitle("Installment reminder / قسط کی یاد دہانی")
            .setContentText(text).setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setPriority(NotificationCompat.PRIORITY_HIGH).setFullScreenIntent(full, true).build()
        ctx.getSystemService(NotificationManager::class.java).notify(NOTIFICATION_ID, n)
    }
}

class AlarmReceiver : BroadcastReceiver() {
    override fun onReceive(ctx: Context, i: Intent) {
        when (i.action) { "lock" -> LockManager.evaluate(ctx); "remind" -> Scheduler.remindIfDue(ctx) }
    }
}

class EvaluateWorker(c: Context, p: WorkerParameters) : Worker(c, p) {
    override fun doWork(): Result {
        LockManager.evaluate(applicationContext); Scheduler.remindIfDue(applicationContext); return Result.success()
    }
}

class SystemReceiver : BroadcastReceiver() {
    override fun onReceive(ctx: Context, i: Intent) {
        when (i.action) {
            Intent.ACTION_TIME_CHANGED, Intent.ACTION_TIMEZONE_CHANGED ->
                EventQueue.add(ctx, "tamper", mapOf("reason" to "time_changed"))
            else -> EventQueue.add(ctx, "boot", emptyMap())
        }
        LockbizzForegroundService.start(ctx)
        Scheduler.scheduleAll(ctx)
        LockManager.evaluate(ctx)
    }
}

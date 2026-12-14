package pk.lockbizz.app

import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager

class LockbizzApp : Application() {
    override fun onCreate() {
        super.onCreate()
        val nm = getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(NotificationChannel(CH_SERVICE, "Lockbizz service", NotificationManager.IMPORTANCE_MIN))
        nm.createNotificationChannel(NotificationChannel(CH_REMINDER, "Payment reminders", NotificationManager.IMPORTANCE_HIGH))
        Scheduler.scheduleAll(this)
        LockbizzForegroundService.start(this)
    }
    companion object { const val CH_SERVICE = "svc"; const val CH_REMINDER = "reminder" }
}

package pk.lockbizz.app

import android.app.Service
import android.content.*
import android.content.pm.ServiceInfo
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat

class LockbizzForegroundService : Service() {
    // Check in every minute while running, so shop commands (lock/unlock) arrive quickly.
    private val handler = android.os.Handler(android.os.Looper.getMainLooper())
    private val tick = object : Runnable {
        override fun run() {
            Scheduler.checkInNow(this@LockbizzForegroundService)
            handler.postDelayed(this, CHECK_IN_MS)
        }
    }

    override fun onStartCommand(i: Intent?, f: Int, id: Int): Int {
        val n = NotificationCompat.Builder(this, LockbizzApp.CH_SERVICE).setSmallIcon(android.R.drawable.ic_lock_lock)
            .setContentTitle("Lockbizz active").setContentText("TV installment status and check-in")
            .setOngoing(true).build()
        ServiceCompat.startForeground(this, 1, n,
            if (Build.VERSION.SDK_INT >= 29) ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC else 0)
        LockManager.evaluate(this)
        handler.removeCallbacks(tick); handler.post(tick)
        return START_STICKY
    }
    override fun onDestroy() { handler.removeCallbacks(tick); super.onDestroy() }
    override fun onBind(i: Intent?) = null
    companion object {
        private const val CHECK_IN_MS = 60_000L
        fun start(ctx: Context) = runCatching {
            androidx.core.content.ContextCompat.startForegroundService(ctx, Intent(ctx, LockbizzForegroundService::class.java))
        }
    }
}

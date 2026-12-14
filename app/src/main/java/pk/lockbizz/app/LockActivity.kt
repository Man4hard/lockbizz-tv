package pk.lockbizz.app

import android.app.ActivityManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.WindowManager
import androidx.activity.OnBackPressedCallback
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat

/** Full-screen TV lock. Stays in front until the shop unlocks it or a valid offline code is entered. */
class LockActivity : AppCompatActivity() {
    private lateinit var screen: TvUi.Screen
    private val handler = Handler(Looper.getMainLooper())
    private val refresh = object : Runnable {
        override fun run() {
            if (!SecureStore(this@LockActivity).locked) { leave(); return }
            screen.refresh(this@LockActivity)
            handler.postDelayed(this, REFRESH_MS)
        }
    }
    private val finisher = object : BroadcastReceiver() {
        override fun onReceive(c: Context, i: Intent) { leave() }
    }

    override fun onCreate(state: Bundle?) {
        super.onCreate(state)
        // Without this the TV screensaver replaces the lock screen after a few idle minutes.
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        render()
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {}
        })
        ContextCompat.registerReceiver(this, finisher, IntentFilter(ACTION_FINISH), ContextCompat.RECEIVER_NOT_EXPORTED)
    }

    private fun render() {
        screen = TvUi.screen(
            this, true,
            { TvUi.keypad(this, TvUi.text(this, "Enter unlock code", "اَن لاک کوڈ درج کریں"), "1234567890", 8) { tryCode(it) } },
            {},
            { TvUi.toggle(this); render() },
        )
    }

    override fun onResume() {
        super.onResume()
        visible = true
        if (!SecureStore(this).locked) { leave(); return }
        screen.refresh(this)
        LockManager.ensureKiosk(this)
        pin()
        handler.removeCallbacks(refresh)
        handler.postDelayed(refresh, REFRESH_MS)
    }

    override fun onPause() {
        visible = false
        handler.removeCallbacks(refresh)
        super.onPause()
    }

    /** Pins once; asking again while already pinned restarts the screen and makes it flash. */
    private fun pin() {
        if (!LockManager.isOwner(this)) return
        val pinned = getSystemService(ActivityManager::class.java).lockTaskModeState != ActivityManager.LOCK_TASK_MODE_NONE
        if (!pinned) runCatching { startLockTask() }
    }

    private fun leave() {
        runCatching { stopLockTask() }
        finish()
        @Suppress("DEPRECATION") overridePendingTransition(0, 0)
    }

    private fun tryCode(code: String): Boolean {
        val s = SecureStore(this)
        val nowHour = ClockGuard.trustedNow(this) / 3_600_000L
        val r = OfflineCode.verify(OfflineCode.hex(s.deviceSecretHex), s.deviceId, code, s.lastUsedCounter, nowHour)
        if (r == null) return false
        s.lastUsedCounter = r.counter
        EventQueue.add(this, "unlock", mapOf("method" to "offline_code", "counter" to r.counter, "action" to r.action))
        when (r.action) {
            "release" -> LockManager.release(this)
            "extend" -> { s.dueDateMillis = ClockGuard.trustedNow(this) + 3 * 86_400_000L; LockManager.unlock(this, "extend_code") }
            else -> LockManager.unlock(this, "offline_code")
        }
        Scheduler.scheduleAll(this)
        return true
    }

    override fun onDestroy() {
        visible = false
        unregisterReceiver(finisher)
        super.onDestroy()
    }

    companion object {
        const val ACTION_FINISH = "pk.lockbizz.tv.FINISH_LOCK"
        private const val REFRESH_MS = 5000L
        /** True while the lock screen is in front, so a repeated lock request does not restart it. */
        @Volatile var visible = false
    }
}

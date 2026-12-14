package pk.lockbizz.app

import android.content.Context
import android.os.SystemClock

/** Detects date rollback. Trusted time = last server time + elapsed since then (monotonic, survives clock edits). */
object ClockGuard {
    fun onServerTime(ctx: Context, serverMillis: Long) {
        val s = SecureStore(ctx)
        s.trustedServerTime = serverMillis; s.trustedElapsed = SystemClock.elapsedRealtime()
        s.lastWallClock = System.currentTimeMillis()
    }

    /** Best estimate of real time. After reboot elapsedRealtime resets, so fall back to max(wall, last seen wall). */
    fun trustedNow(ctx: Context): Long {
        val s = SecureStore(ctx)
        val el = SystemClock.elapsedRealtime()
        val wall = System.currentTimeMillis()
        val est = if (s.trustedServerTime > 0 && el >= s.trustedElapsed) s.trustedServerTime + (el - s.trustedElapsed) else 0L
        return maxOf(est, wall, s.lastWallClock)
    }

    /** Returns true if tampering detected (wall clock more than 10 min behind trusted). */
    fun check(ctx: Context): Boolean {
        val s = SecureStore(ctx)
        val wall = System.currentTimeMillis()
        val tampered = trustedNow(ctx) - wall > 10 * 60_000L
        if (!tampered) s.lastWallClock = maxOf(s.lastWallClock, wall)
        else EventQueue.add(ctx, "tamper", mapOf("reason" to "time_rollback", "wall" to wall))
        return tampered
    }
}

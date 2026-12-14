package pk.lockbizz.app

import android.content.Context
import org.json.JSONObject

/** Server command types: lock, unlock, hide_app, show_message, locate, release, wipe_policy, update_contract. */
object Commands {
    fun handle(ctx: Context, c: JSONObject) {
        val id = c.optString("id"); val p = c.optJSONObject("payload") ?: JSONObject()
        if (c.optLong("expires_at", Long.MAX_VALUE) < ClockGuard.trustedNow(ctx)) { ack(ctx, id, "expired"); return }
        val s = SecureStore(ctx)
        val ok = runCatching {
            when (c.optString("type")) {
                "lock" -> LockManager.lock(ctx, "remote")
                "unlock" -> LockManager.unlock(ctx, "remote")
                "release" -> LockManager.release(ctx)
                "hide_app" -> { s.blockedPackages = p.optJSONArray("packages")?.let { a ->
                        (0 until a.length()).joinToString(",") { a.getString(it) } } ?: ""; LockManager.applyAppPolicy(ctx) }
                "show_message" -> Scheduler.showReminder(ctx)
                "locate" -> error("Location is not supported by the TV app")
                "wipe_policy" -> { s.blockedPackages = ""; LockManager.applyAppPolicy(ctx) }
                else -> error("unknown")
            }
        }.isSuccess
        ack(ctx, id, if (ok) "acked" else "failed")
    }

    private fun ack(ctx: Context, id: String, status: String) =
        EventQueue.add(ctx, "command_ack", mapOf("command_id" to id, "status" to status))
}

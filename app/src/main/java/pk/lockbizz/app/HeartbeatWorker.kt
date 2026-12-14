package pk.lockbizz.app

import android.content.*
import android.os.BatteryManager
import android.provider.Settings
import androidx.work.*
import org.json.JSONObject

class HeartbeatWorker(c: Context, p: WorkerParameters) : CoroutineWorker(c, p) {
    override suspend fun doWork(): Result = runCatching {
        val ctx = applicationContext; val s = SecureStore(ctx)
        if (s.deviceId.isEmpty()) return Result.success()
        val bm = ctx.getSystemService(BatteryManager::class.java)
        val usbDebug = Settings.Global.getInt(ctx.contentResolver, Settings.Global.ADB_ENABLED, 0) == 1
        val body = JSONObject()
            .put("app_version", BuildConfig.VERSION_NAME)
            .put("lock_state", if (s.locked) "locked" else "unlocked")
            .put("device_owner", LockManager.isOwner(ctx))
            .put("tamper", JSONObject().put("usb_debugging", usbDebug).put("flags", s.tamperFlags))
            .put("last_used_counter", s.lastUsedCounter)
        Api.sendEvents(ctx)
        Api.applyState(ctx, Api.post(ctx, "device/v1/heartbeat", body))
        Result.success()
    }.getOrElse { Result.retry() }
}

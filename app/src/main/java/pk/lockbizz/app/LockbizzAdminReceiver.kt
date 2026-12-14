package pk.lockbizz.app

import android.app.admin.DeviceAdminReceiver
import android.content.Context
import android.content.Intent

class LockbizzAdminReceiver : DeviceAdminReceiver() {
    override fun onProfileProvisioningComplete(ctx: Context, intent: Intent) {
        // QR admin extras bundle: device_id, enroll_token (see README)
        Provisioning.save(ctx, Provisioning.extrasOf(intent))
        runCatching { LockManager.applyBasePolicy(ctx) }
        ctx.startActivity(Intent(ctx, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }
    override fun onDisableRequested(ctx: Context, intent: Intent): CharSequence {
        EventQueue.add(ctx, "tamper", mapOf("reason" to "admin_disable_attempt"))
        return "This phone is under an installment agreement. Contact your shop."
    }
}

/** Saves the QR admin extras. Called from every provisioning path, since Android 10+ hands them to the activities, not always to the receiver. */
object Provisioning {
    /** Reads a value whatever type Android stored it as (some phones turn every QR value into text). */
    @Suppress("DEPRECATION")
    private fun text(b: android.os.BaseBundle, k: String): String = b.get(k)?.toString()?.trim() ?: ""

    fun save(ctx: Context, extras: android.os.PersistableBundle?) {
        if (extras == null) return
        val id = text(extras, "device_id")
        if (id.isEmpty()) return
        saveValues(ctx, id, text(extras, "enroll_token"), text(extras, "device_secret"), text(extras, "shop_name"),
            text(extras, "support_phone"), text(extras, "due_amount"),
            text(extras, "due_date_millis").toDoubleOrNull()?.toLong() ?: 0L,
            text(extras, "grace_days").toDoubleOrNull()?.toLong() ?: 0L)
    }

    /** Shared by the QR path and the link-code path. */
    fun saveValues(ctx: Context, deviceId: String, token: String, secret: String, shop: String, phone: String,
                   dueAmount: String, dueMillis: Long, graceDays: Long) {
        if (deviceId.isEmpty() || token.isEmpty() || secret.isEmpty()) return
        val m = mutableMapOf<String, Any>("device_id" to deviceId, "auth_token" to token, "device_secret" to secret,
            "grace_days" to graceDays)
        if (shop.isNotEmpty()) m["shop_name"] = shop
        if (phone.isNotEmpty()) m["support_phone"] = phone
        if (dueAmount.isNotEmpty()) m["due_amount"] = dueAmount
        if (dueMillis > 0) m["due_date"] = dueMillis
        runCatching { SecureStore(ctx).saveNow(m) }
        runCatching { Scheduler.scheduleAll(ctx) }
        runCatching { Scheduler.checkInNow(ctx) }
    }

    /** Finds the admin extras: the standard key first, then any bundle in the intent that carries a device_id. */
    @Suppress("DEPRECATION")
    fun extrasOf(i: android.content.Intent): android.os.PersistableBundle? {
        runCatching { i.getParcelableExtra<android.os.PersistableBundle>(android.app.admin.DevicePolicyManager.EXTRA_PROVISIONING_ADMIN_EXTRAS_BUNDLE) }
            .getOrNull()?.let { return it }
        val all = i.extras ?: return null
        for (k in all.keySet()) {
            val v = runCatching { all.get(k) }.getOrNull()
            if (v is android.os.PersistableBundle && v.containsKey("device_id")) return v
            if (v is android.os.Bundle && v.containsKey("device_id")) {
                val pb = android.os.PersistableBundle()
                for (kk in v.keySet()) pb.putString(kk, v.get(kk)?.toString() ?: "")
                return pb
            }
        }
        return null
    }
}

package pk.lockbizz.app

import android.content.Context
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey

/** Encrypted offline state. Everything needed to lock/unlock without internet. */
class SecureStore(ctx: Context) {
    private val p = EncryptedSharedPreferences.create(
        ctx, "lockbizz_secure",
        MasterKey.Builder(ctx).setKeyScheme(MasterKey.KeyScheme.AES256_GCM).build(),
        EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
        EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
    )
    var deviceId by str("device_id")
    var deviceSecretHex by str("device_secret")      // per-device HMAC key from enrollment
    var authToken by str("auth_token")
    var shopName by str("shop_name")
    var supportPhone by str("support_phone")
    var dueAmount by str("due_amount")
    var dueDateMillis by long("due_date")             // epoch millis of next due date
    var graceDays by long("grace_days")               // days after the due date starts at which the phone locks (server sends 0: no grace)
    var reminderDaysCsv by str("reminder_days_csv")   // days before due to remind, e.g. "2,1"
    var reminderShown by str("reminder_shown")        // "<due millis>:<days before>" of the last reminder shown
    var locked by bool("locked")
    var released by bool("released")
    var offlineUnlockUntil by long("offline_unlock_until") // signed temporary permission, independent of contract dates
    var lastUsedCounter by long("last_counter", -1)   // replay protection for offline codes
    var trustedServerTime by long("trusted_time")     // last server epoch millis
    var trustedElapsed by long("trusted_elapsed")     // SystemClock.elapsedRealtime at that moment
    var lastWallClock by long("last_wall")
    var simSerial by str("sim_serial")
    var tamperFlags by str("tamper_flags")
    var consentAccepted by bool("consent")
    var blockedPackages by str("blocked_pkgs")       // comma separated, from server policy
    var installmentsTotal by long("inst_total")
    var installmentsPaid by long("inst_paid")
    var progress by str("progress")                   // comma separated: paid / overdue / pending
    var overdueSince by str("overdue_since")          // YYYY-MM-DD or empty
    var walletsJson by str("wallets")                 // JSON array of {label,title,number}

    /** Writes the given values to disk right away (setup may kill the app before a background write finishes). */
    fun saveNow(values: Map<String, Any>): Boolean {
        val e = p.edit()
        for ((k, v) in values) when (v) {
            is String -> e.putString(k, v); is Long -> e.putLong(k, v); is Int -> e.putLong(k, v.toLong()); is Boolean -> e.putBoolean(k, v)
        }
        return e.commit()
    }

    private fun str(k: String) = Delegate({ p.getString(k, "") ?: "" }, { p.edit().putString(k, it).apply() })
    private fun long(k: String, d: Long = 0) = Delegate({ p.getLong(k, d) }, { p.edit().putLong(k, it).apply() })
    private fun bool(k: String) = Delegate({ p.getBoolean(k, false) }, { p.edit().putBoolean(k, it).apply() })

    class Delegate<T>(val g: () -> T, val s: (T) -> Unit) {
        operator fun getValue(r: Any?, prop: kotlin.reflect.KProperty<*>) = g()
        operator fun setValue(r: Any?, prop: kotlin.reflect.KProperty<*>, v: T) = s(v)
    }
}

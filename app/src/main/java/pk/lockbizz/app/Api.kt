package pk.lockbizz.app

import android.content.Context
import okhttp3.*
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec

/**
 * Device API client. Every request carries:
 *   X-Device-Id, X-Timestamp, X-Nonce, X-Signature = HMAC-SHA256(secret, "$ts|$nonce|$method|$path|$body")
 * plus Bearer token. Certificate pinning on the API host.
 */
object Api {
    private val JSON = "application/json".toMediaType()
    private val http by lazy {
        val b = OkHttpClient.Builder()
        // Skip pinning until a real pin is set; the placeholder would crash the app.
        if (!BuildConfig.CERT_PIN.contains("REPLACE"))
            b.certificatePinner(CertificatePinner.Builder()
                .add(BuildConfig.API_BASE.toHttpUrl().host, BuildConfig.CERT_PIN).build())
        b.build()
    }

    fun post(ctx: Context, path: String, body: JSONObject): JSONObject {
        val s = SecureStore(ctx)
        val raw = body.toString(); val ts = System.currentTimeMillis().toString()
        val nonce = java.util.UUID.randomUUID().toString()
        val sig = hmac(OfflineCode.hex(s.deviceSecretHex), "$ts|$nonce|POST|/$path|$raw")
        val req = Request.Builder().url(BuildConfig.API_BASE + path).post(raw.toRequestBody(JSON))
            .header("Authorization", "Bearer ${s.authToken}").header("X-Device-Id", s.deviceId)
            .header("X-Timestamp", ts).header("X-Nonce", nonce).header("X-Signature", sig).build()
        http.newCall(req).execute().use { r ->
            if (!r.isSuccessful) throw java.io.IOException("HTTP ${r.code}")
            return JSONObject(r.body?.string() ?: "{}")
        }
    }

    /** Backup enrollment: trades the one-time link code from the shop dashboard for this phone's details. */
    fun link(ctx: Context, code: String): Boolean {
        val raw = JSONObject().put("code", code).put("device_type", "tv").toString()
        val req = Request.Builder().url(BuildConfig.API_BASE + "device/v1/link").post(raw.toRequestBody(JSON)).build()
        http.newCall(req).execute().use { r ->
            if (!r.isSuccessful) return false
            val j = JSONObject(r.body?.string() ?: "{}")
            if (j.optString("device_type") != "tv") return false
            Provisioning.saveValues(ctx, j.optString("device_id"), j.optString("enroll_token"), j.optString("device_secret"),
                j.optString("shop_name"), j.optString("support_phone"), j.optString("due_amount"), j.optLong("due_date_millis"), j.optLong("grace_days", 0))
            val s=SecureStore(ctx)
            j.optJSONArray("wallets")?.let {s.walletsJson=it.toString()}
            j.optJSONArray("reminder_days")?.let {arr->s.reminderDaysCsv=(0 until arr.length()).joinToString(","){arr.optInt(it).toString()}}
            return s.deviceId.isNotEmpty()
        }
    }

    fun sendEvents(ctx: Context) {
        val events = EventQueue.drain(ctx); if (events.length() == 0) return
        post(ctx, "device/v1/events", JSONObject().put("events", events))
        EventQueue.clear(ctx, events.length())
    }

    /** Applies the server's heartbeat response: time sync, contract state, commands. */
    fun applyState(ctx: Context, r: JSONObject) {
        val s = SecureStore(ctx)
        r.optLong("server_time").takeIf { it > 0 }?.let { ClockGuard.onServerTime(ctx, it) }
        r.optJSONObject("contract")?.let {
            s.dueDateMillis = it.optLong("due_date", s.dueDateMillis)
            s.dueAmount = it.optString("due_amount", s.dueAmount)
            s.graceDays = it.optLong("grace_days", s.graceDays)
            it.optJSONArray("reminder_days")?.let { a -> s.reminderDaysCsv = (0 until a.length()).joinToString(",") { i -> a.optLong(i).toString() } }
            s.shopName = it.optString("shop_name", s.shopName)
            s.supportPhone = it.optString("support_phone").trim().ifEmpty { s.supportPhone }
            s.installmentsTotal = it.optLong("installments_total", s.installmentsTotal)
            s.installmentsPaid = it.optLong("installments_paid", s.installmentsPaid)
            it.optJSONArray("progress")?.let { a -> s.progress = (0 until a.length()).joinToString(",") { i -> a.optString(i) } }
            s.overdueSince = it.optString("overdue_since", "")
        }
        r.optJSONArray("wallets")?.let { s.walletsJson = it.toString() }
        r.optJSONArray("commands")?.let { arr -> for (i in 0 until arr.length()) Commands.handle(ctx, arr.getJSONObject(i)) }
        Scheduler.scheduleAll(ctx); LockManager.evaluate(ctx)
    }

    fun hmac(key: ByteArray, msg: String): String =
        Mac.getInstance("HmacSHA256").apply { init(SecretKeySpec(key, "HmacSHA256")) }
            .doFinal(msg.toByteArray()).joinToString("") { "%02x".format(it) }
}

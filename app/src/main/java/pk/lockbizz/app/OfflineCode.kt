package pk.lockbizz.app

import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec

/**
 * Offline unlock code (8 digits). Server and app share the per-device secret.
 *   message = "$deviceId|$counter|$expiryHour|$action"
 *   code    = 2-digit counter tag + 6 digits of HMAC-SHA256 (dynamic truncation)
 * The counter tag (counter % 100) lets the app find the counter without the
 * user typing it; the app tries counters lastUsed+1 .. lastUsed+20.
 * expiryHour = epochHours when the code stops working (server issues codes valid up to 48h).
 * Must stay byte-identical to the backend implementation.
 */
object OfflineCode {
    const val WINDOW = 20
    const val MAX_HOURS = 48

    fun generate(secret: ByteArray, deviceId: String, counter: Long, expiryHour: Long, action: String = "unlock"): String {
        val mac = Mac.getInstance("HmacSHA256").apply { init(SecretKeySpec(secret, "HmacSHA256")) }
        val h = mac.doFinal("$deviceId|$counter|$expiryHour|$action".toByteArray())
        val off = h[h.size - 1].toInt() and 0x0f
        val bin = ((h[off].toInt() and 0x7f) shl 24) or ((h[off + 1].toInt() and 0xff) shl 16) or
                ((h[off + 2].toInt() and 0xff) shl 8) or (h[off + 3].toInt() and 0xff)
        return "%02d%06d".format(counter % 100, bin % 1_000_000)
    }

    data class Result(val counter: Long, val action: String)

    /** Returns the matched counter/action, or null. nowHour should come from ClockGuard.trustedNow(). */
    fun verify(secret: ByteArray, deviceId: String, code: String, lastUsed: Long, nowHour: Long): Result? {
        if (code.length != 8 || !code.all { it.isDigit() }) return null
        val tag = code.substring(0, 2).toInt()
        for (c in (lastUsed + 1)..(lastUsed + WINDOW)) {
            if (c % 100 != tag.toLong()) continue
            for (exp in nowHour..(nowHour + MAX_HOURS)) for (a in listOf("unlock", "release", "extend")) {
                if (constantEq(generate(secret, deviceId, c, exp, a), code)) return Result(c, a)
            }
        }
        return null
    }

    private fun constantEq(a: String, b: String): Boolean {
        if (a.length != b.length) return false
        var r = 0; for (i in a.indices) r = r or (a[i].code xor b[i].code); return r == 0
    }

    fun hex(s: String) = ByteArray(s.length / 2) { s.substring(it * 2, it * 2 + 2).toInt(16).toByte() }
}

package pk.lockbizz.app

/** TV-only application policy; the shared eight-digit code protocol stays unchanged. */
object OfflineUnlock {
    const val HOUR = 3_600_000L
    private const val DAY = 86_400_000L
    data class Grant(val counter: Long, val action: String, val until: Long)

    fun normalize(input: String): String? {
        val out = StringBuilder()
        for (ch in input) {
            if (ch.isWhitespace() || ch == '-') continue
            val digit = Character.digit(ch, 10)
            if (digit < 0) return null
            out.append(('0'.code + digit).toChar())
        }
        return out.toString().takeIf { it.length == 8 }
    }

    fun verify(secretHex: String, deviceId: String, input: String, lastUsed: Long, now: Long): Grant? {
        if (deviceId.isBlank() || secretHex.length != 64 || !secretHex.all { Character.digit(it, 16) >= 0 }) return null
        val code = normalize(input) ?: return null
        val secret = OfflineCode.hex(secretHex)
        val hour = now / HOUR
        val result = OfflineCode.verify(secret, deviceId, code, lastUsed, hour) ?: return null
        // Recover the already authenticated expiry without altering OfflineCode or its wire format.
        val expiry = (hour..hour + OfflineCode.MAX_HOURS).firstOrNull {
            java.security.MessageDigest.isEqual(
                OfflineCode.generate(secret, deviceId, result.counter, it, result.action).toByteArray(),
                code.toByteArray()
            )
        } ?: return null
        if (now >= expiry * HOUR) return null
        val until = if (result.action == "extend") now + 3 * DAY else expiry * HOUR
        return Grant(result.counter, result.action, until)
    }

    fun lockAt(dueAt: Long, authorizedUntil: Long): Long = maxOf(dueAt, authorizedUntil)
    fun isActive(now: Long, authorizedUntil: Long): Boolean = now < authorizedUntil
}

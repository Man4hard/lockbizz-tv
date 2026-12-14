package pk.lockbizz.app

import org.junit.Assert.*
import org.junit.Test

class OfflineCodeTest {
    private val secret = OfflineCode.hex("00112233445566778899aabbccddeeff00112233445566778899aabbccddeeff")
    private val now = 490_000L

    @Test fun codeIsEightDigits() = assertEquals(8, OfflineCode.generate(secret, "dev1", 5, now + 10).length)

    @Test fun validCodeVerifies() {
        val c = OfflineCode.generate(secret, "dev1", 3, now + 24)
        assertEquals(3L, OfflineCode.verify(secret, "dev1", c, 2, now)?.counter)
    }
    @Test fun replayRejected() {
        val c = OfflineCode.generate(secret, "dev1", 3, now + 24)
        assertNull(OfflineCode.verify(secret, "dev1", c, 3, now))
    }
    @Test fun expiredRejected() {
        val c = OfflineCode.generate(secret, "dev1", 3, now - 1)
        assertNull(OfflineCode.verify(secret, "dev1", c, 2, now))
    }
    @Test fun otherDeviceRejected() {
        val c = OfflineCode.generate(secret, "dev1", 3, now + 24)
        assertNull(OfflineCode.verify(secret, "dev2", c, 2, now))
    }
    @Test fun releaseActionDetected() {
        val c = OfflineCode.generate(secret, "dev1", 4, now + 5, "release")
        assertEquals("release", OfflineCode.verify(secret, "dev1", c, 3, now)?.action)
    }
}

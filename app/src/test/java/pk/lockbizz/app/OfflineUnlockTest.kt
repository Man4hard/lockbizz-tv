package pk.lockbizz.app

import org.junit.Assert.*
import org.junit.Test

class OfflineUnlockTest {
    private val hex = "00112233445566778899aabbccddeeff00112233445566778899aabbccddeeff"
    private val secret = OfflineCode.hex(hex)
    private val hour = 490_000L
    private val now = hour * OfflineUnlock.HOUR + 1234L
    private fun code(action: String = "unlock", expiry: Long = hour + 24, counter: Long = 3) =
        OfflineCode.generate(secret, "dev1", counter, expiry, action)
    private fun verify(input: String, last: Long = 2, at: Long = now) = OfflineUnlock.verify(hex, "dev1", input, last, at)

    @Test fun existingReferenceVectorUnchanged() = assertEquals("03802651", code())
    @Test fun validUnlockUsesSignedExpiry() = assertEquals((hour + 24) * OfflineUnlock.HOUR, verify(code())?.until)
    @Test fun overdueCheckDoesNotImmediatelyRelock() {
        val until = verify(code())!!.until
        assertTrue(OfflineUnlock.isActive(now, until))
        assertEquals(until, OfflineUnlock.lockAt(now - 86_400_000L, until))
    }
    @Test fun heartbeatOldDateDoesNotShortenPermission() {
        val until = verify(code())!!.until
        assertEquals(until, OfflineUnlock.lockAt(now - 172_800_000L, until))
    }
    @Test fun expiryRestoresDueLocking() {
        val until = verify(code())!!.until
        assertFalse(OfflineUnlock.isActive(until, until))
    }
    @Test fun laterPaidDueDateIsNotShortened() {
        val until = verify(code())!!.until
        assertEquals(until + 86_400_000L, OfflineUnlock.lockAt(until + 86_400_000L, until))
    }
    @Test fun extendLastsThreeDaysWithoutChangingContractDate() =
        assertEquals(now + 3 * 86_400_000L, verify(code("extend"))?.until)
    @Test fun releaseRemainsDistinct() = assertEquals("release", verify(code("release"))?.action)
    @Test fun replayRejected() = assertNull(verify(code(), last = 3))
    @Test fun expiredCodeRejected() = assertNull(verify(code(expiry = hour - 1)))
    @Test fun exactExpiryRejected() = assertNull(verify(code(), at = (hour + 24) * OfflineUnlock.HOUR))
    @Test fun wrongDeviceRejected() = assertNull(OfflineUnlock.verify(hex, "dev2", code(), 2, now))
    @Test fun unlinkedDeviceRejected() = assertNull(OfflineUnlock.verify(hex, "", code(), 2, now))
    @Test fun missingSecretRejectedWithoutCrash() = assertNull(OfflineUnlock.verify("", "dev1", code(), 2, now))
    @Test fun malformedSecretRejectedWithoutCrash() = assertNull(OfflineUnlock.verify("Z".repeat(64), "dev1", code(), 2, now))
    @Test fun incompleteCodeRejected() = assertNull(verify("1234"))
    @Test fun separatorsAndUrduDigitsAccepted() {
        assertEquals(verify(code()), verify("۰۳ ۸۰-۲۶۵۱"))
    }
    @Test fun invalidCharactersRejected() = assertNull(verify("038O2651"))
    @Test fun counterWindowNotWidened() = assertNull(verify(code(counter = 23)))
    @Test fun revokedPermissionIsNotActive() = assertFalse(OfflineUnlock.isActive(now, 0))
}

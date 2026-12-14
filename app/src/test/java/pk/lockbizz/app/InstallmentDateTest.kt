package pk.lockbizz.app

import java.time.Instant
import org.junit.Assert.*
import org.junit.Test

class InstallmentDateTest {
    @Test fun monthUsesPakistanAtYearBoundary() {
        val date = InstallmentDate.inPakistan(Instant.parse("2026-12-31T19:00:00Z").toEpochMilli())
        assertEquals(2027, date?.year)
        assertEquals(1, date?.monthValue)
        assertEquals(1, date?.dayOfMonth)
    }
    @Test fun previousMinuteStillBelongsToDecember() {
        val date = InstallmentDate.inPakistan(Instant.parse("2026-12-31T18:59:00Z").toEpochMilli())
        assertEquals(12, date?.monthValue)
        assertEquals(31, date?.dayOfMonth)
    }
    @Test fun missingDueDateDoesNotInventAMonth() {
        assertNull(InstallmentDate.inPakistan(0L))
        assertNull(InstallmentDate.inPakistan(-1L))
    }
}

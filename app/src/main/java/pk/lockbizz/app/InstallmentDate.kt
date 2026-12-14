package pk.lockbizz.app

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/** Calendar display only; does not change payment or lock eligibility. */
object InstallmentDate {
    fun inPakistan(epochMillis: Long): LocalDate? =
        if (epochMillis <= 0L) null
        else Instant.ofEpochMilli(epochMillis).atZone(ZoneId.of("Asia/Karachi")).toLocalDate()
}

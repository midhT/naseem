package app.naseem.ui

import java.time.LocalDate
import java.time.chrono.HijrahDate
import java.time.temporal.ChronoField

/** Umm al-Qura Hijri dates from the platform calendar, with a user day offset for local moon sighting. */
object Hijri {
    val months = listOf(
        "Muharram", "Safar", "Rabi’ al-awwal", "Rabi’ al-thani", "Jumada al-ula", "Jumada al-thani",
        "Rajab", "Sha’ban", "Ramadan", "Shawwal", "Dhu al-Qi’dah", "Dhu al-Hijjah",
    )

    data class Day(val year: Int, val month: Int, val day: Int) {
        val monthName: String get() = months[(month - 1).coerceIn(0, 11)]
        override fun toString() = "$day $monthName $year AH"
    }

    fun of(date: LocalDate, offsetDays: Int): Day {
        val h = HijrahDate.from(date.plusDays(offsetDays.toLong()))
        return Day(h.get(ChronoField.YEAR), h.get(ChronoField.MONTH_OF_YEAR), h.get(ChronoField.DAY_OF_MONTH))
    }

    /** Gregorian date of a Hijri date, or null when out of the platform calendar's range. */
    fun toGregorian(year: Int, month: Int, day: Int, offsetDays: Int): LocalDate? = try {
        LocalDate.from(HijrahDate.of(year, month, day)).minusDays(offsetDays.toLong())
    } catch (e: Exception) { null }

    fun monthLength(year: Int, month: Int): Int = try { HijrahDate.of(year, month, 1).lengthOfMonth() } catch (e: Exception) { 30 }

    /** Dates worth marking. Dates of some observances differ between scholars and communities. */
    fun occasion(month: Int, day: Int): String? = when {
        month == 1 && day == 1 -> "Islamic New Year"
        month == 1 && day == 10 -> "Day of Ashura"
        month == 7 && day == 27 -> "Isra’ and Mi’raj (commonly observed)"
        month == 8 && day == 15 -> "Mid-Sha’ban (observed by many)"
        month == 9 && day == 1 -> "First day of Ramadan"
        month == 9 && day in listOf(21, 23, 25, 27, 29) -> "Odd night of the last ten (seek Laylat al-Qadr)"
        month == 10 && day == 1 -> "Eid al-Fitr"
        month == 12 && day == 9 -> "Day of Arafah"
        month == 12 && day == 10 -> "Eid al-Adha"
        else -> null
    }
}

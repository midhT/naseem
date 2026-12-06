package app.naseem.core

import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime

enum class Prayer(val label: String, val arabic: String, val fard: Boolean) {
    FAJR("Fajr", "الفجر", true),
    SUNRISE("Sunrise", "الشروق", false),
    DHUHR("Dhuhr", "الظهر", true),
    ASR("Asr", "العصر", true),
    MAGHRIB("Maghrib", "المغرب", true),
    ISHA("Isha", "العشاء", true),
}

data class Place(
    val name: String,
    val lat: Double,
    val lng: Double,
    val zoneId: String,
    val elevation: Double = 0.0,
) {
    val zone: ZoneId
        get() = try { ZoneId.of(zoneId) } catch (e: Exception) { ZoneId.systemDefault() }
}

/** Calculation settings. method -1 = by location; highLat -1 = by latitude, else 0 none, 1 middle, 2 seventh, 3 angle. */
data class PrayerConfig(
    val method: Int = -1,
    val hanafi: Boolean = false,
    val highLat: Int = -1,
    val adjust: List<Int> = List(6) { 0 },
)

data class NextInfo(val prayer: Prayer, val at: ZonedDateTime, val prevAt: ZonedDateTime, val prev: Prayer)

object Methods {
    val names = listOf(
        "Muslim World League", "ISNA (North America)", "Egyptian General Authority", "Umm al-Qura (Makkah)",
        "University of Islamic Sciences, Karachi", "Tehran (Jafari)", "Jafari (Leva, Qom)", "Gulf Region",
        "Kuwait", "Qatar", "Singapore (MUIS)", "Turkey (Diyanet)", "Russia",
    )
    val angles = listOf(
        "Fajr 18° · Isha 17°", "Fajr 15° · Isha 15°", "Fajr 19.5° · Isha 17.5°", "Fajr 18.5° · Isha 90 min",
        "Fajr 18° · Isha 18°", "Fajr 17.7° · Isha 14° · Maghrib 4.5°", "Fajr 16° · Isha 14° · Maghrib 4°", "Fajr 19.5° · Isha 90 min",
        "Fajr 18° · Isha 17.5°", "Fajr 18° · Isha 90 min", "Fajr 20° · Isha 18°", "Fajr 18° · Isha 17°", "Fajr 16° · Isha 15°",
    )
    fun resolve(method: Int, place: Place): Int = if (method < 0) Native.autoMethod(place.lat, place.lng) else method
}

object PrayerEngine {
    private val memo = HashMap<String, List<ZonedDateTime?>>()

    /** The six times of [date] at [place], local to the place's time zone; null where they cannot be computed. */
    @Synchronized
    fun schedule(date: LocalDate, place: Place, cfg: PrayerConfig): List<ZonedDateTime?> {
        val key = "$date|${place.lat}|${place.lng}|${place.zoneId}|${place.elevation}|${cfg.method}|${cfg.hanafi}|${cfg.highLat}|${cfg.adjust}"
        memo[key]?.let { return it }
        val zone = place.zone
        val tz = zone.rules.getOffset(date.atTime(12, 0)).totalSeconds / 3600.0
        val start = date.atStartOfDay(zone)
        val out = List(6) { i ->
            val m = Native.prayerMinute(
                date.year, date.monthValue, date.dayOfMonth, place.lat, place.lng, tz,
                cfg.method, if (cfg.hanafi) 0 else 1, cfg.highLat, place.elevation, i,
            )
            if (m < 0) null else start.plusMinutes((m + cfg.adjust.getOrElse(i) { 0 }).toLong())
        }
        if (memo.size > 64) memo.clear()
        memo[key] = out
        return out
    }

    /** The next obligatory prayer after [now] and the one before it. */
    fun next(now: ZonedDateTime, place: Place, cfg: PrayerConfig): NextInfo? {
        val local = now.withZoneSameInstant(place.zone)
        val d = local.toLocalDate()
        val events = ArrayList<Pair<Prayer, ZonedDateTime>>()
        for (off in -1L..1L) {
            val s = schedule(d.plusDays(off), place, cfg)
            for (p in Prayer.entries) if (p.fard) s[p.ordinal]?.let { events.add(p to it) }
        }
        events.sortBy { it.second }
        val idx = events.indexOfFirst { it.second.isAfter(local) }
        if (idx <= 0) return null
        return NextInfo(events[idx].first, events[idx].second, events[idx - 1].second, events[idx - 1].first)
    }

    /** Islamic midnight and the start of the last third of the night after [date]'s Maghrib. */
    fun night(date: LocalDate, place: Place, cfg: PrayerConfig): Pair<ZonedDateTime, ZonedDateTime>? {
        val maghrib = schedule(date, place, cfg)[Prayer.MAGHRIB.ordinal] ?: return null
        val fajr = schedule(date.plusDays(1), place, cfg)[Prayer.FAJR.ordinal] ?: return null
        val len = java.time.Duration.between(maghrib, fajr).seconds
        if (len <= 0) return null
        return maghrib.plusSeconds(len / 2) to maghrib.plusSeconds(len * 2 / 3)
    }
}

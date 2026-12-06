package app.naseem.core

/** Bridge to the Rust core (core-rs). Only ints and doubles cross the boundary. */
object Native {
    init {
        System.loadLibrary("naseem_core")
    }

    /** Minute of day of prayer [index] (0 fajr, 1 sunrise, 2 dhuhr, 3 asr, 4 maghrib, 5 isha); -1 if unavailable. */
    external fun prayerMinute(
        y: Int, m: Int, d: Int, lat: Double, lng: Double, tz: Double,
        method: Int, standardAsr: Int, highLat: Int, elev: Double, index: Int,
    ): Int

    external fun autoMethod(lat: Double, lng: Double): Int
    external fun qiblaBearing(lat: Double, lng: Double): Double
    external fun qiblaDistanceKm(lat: Double, lng: Double): Double
}

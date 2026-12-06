package app.naseem.location

import android.annotation.SuppressLint
import android.content.Context
import android.location.Geocoder
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Build
import android.os.Bundle
import android.os.Looper
import androidx.core.content.ContextCompat
import app.naseem.core.Place
import app.naseem.data.Http
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import org.json.JSONObject
import java.net.URLEncoder
import java.time.ZoneId
import java.util.Locale
import kotlin.coroutines.resume

object Locator {
    /** One position fix from the device: the newest last-known fix if it is fresh, otherwise a new one (15 s limit). */
    @SuppressLint("MissingPermission")
    suspend fun fix(ctx: Context): Location? {
        val lm = ctx.getSystemService(Context.LOCATION_SERVICE) as LocationManager
        val providers = lm.getProviders(true)
        val last = providers.mapNotNull { runCatching { lm.getLastKnownLocation(it) }.getOrNull() }.maxByOrNull { it.time }
        if (last != null && System.currentTimeMillis() - last.time < 10 * 60_000) return last
        val provider = when {
            LocationManager.GPS_PROVIDER in providers -> LocationManager.GPS_PROVIDER
            LocationManager.NETWORK_PROVIDER in providers -> LocationManager.NETWORK_PROVIDER
            providers.isNotEmpty() -> providers.first()
            else -> return last
        }
        val fresh = withTimeoutOrNull(15_000) {
            suspendCancellableCoroutine<Location?> { cont ->
                if (Build.VERSION.SDK_INT >= 30) {
                    val signal = android.os.CancellationSignal()
                    cont.invokeOnCancellation { signal.cancel() }
                    lm.getCurrentLocation(provider, signal, ContextCompat.getMainExecutor(ctx)) { loc -> if (cont.isActive) cont.resume(loc) }
                } else {
                    val l = object : LocationListener {
                        override fun onLocationChanged(location: Location) { lm.removeUpdates(this); if (cont.isActive) cont.resume(location) }
                        @Deprecated("Deprecated in Java") override fun onStatusChanged(p: String?, s: Int, e: Bundle?) {}
                        override fun onProviderEnabled(p: String) {}
                        override fun onProviderDisabled(p: String) {}
                    }
                    cont.invokeOnCancellation { lm.removeUpdates(l) }
                    @Suppress("DEPRECATION")
                    lm.requestSingleUpdate(provider, l, Looper.getMainLooper())
                }
            }
        }
        return fresh ?: last
    }

    /** A readable name for a position, from the on-device geocoder when available. */
    @Suppress("DEPRECATION")
    suspend fun nameFor(ctx: Context, lat: Double, lng: Double): String = withContext(Dispatchers.IO) {
        val fallback = String.format(Locale.US, "%.3f°, %.3f°", lat, lng)
        if (!Geocoder.isPresent()) return@withContext fallback
        runCatching {
            val a = Geocoder(ctx, Locale.getDefault()).getFromLocation(lat, lng, 1)?.firstOrNull()
            listOfNotNull(a?.locality ?: a?.subAdminArea, a?.countryName).joinToString(", ").ifBlank { fallback }
        }.getOrDefault(fallback)
    }

    suspend fun placeFromFix(ctx: Context, loc: Location): Place {
        val name = nameFor(ctx, loc.latitude, loc.longitude)
        val elev = if (loc.hasAltitude() && loc.altitude > 0 && loc.altitude < 6000) loc.altitude else 0.0
        return Place(name, loc.latitude, loc.longitude, ZoneId.systemDefault().id, elev)
    }

    /** Search any city in the world (Open-Meteo geocoding: gives coordinates, elevation and time zone). Needs internet. */
    suspend fun search(query: String): List<Place> = withContext(Dispatchers.IO) {
        val q = query.trim()
        if (q.length < 2) return@withContext emptyList()
        val url = "https://geocoding-api.open-meteo.com/v1/search?count=10&language=en&format=json&name=" + URLEncoder.encode(q, "UTF-8")
        val arr = JSONObject(Http.get(url)).optJSONArray("results") ?: return@withContext emptyList()
        (0 until arr.length()).mapNotNull { i ->
            val o = arr.getJSONObject(i)
            if (!o.has("latitude") || !o.has("longitude")) return@mapNotNull null
            val label = listOf(o.optString("name"), o.optString("admin1"), o.optString("country")).filter { it.isNotBlank() }.distinct().joinToString(", ")
            Place(label, o.getDouble("latitude"), o.getDouble("longitude"), o.optString("timezone").ifBlank { ZoneId.systemDefault().id }, o.optDouble("elevation", 0.0).let { if (it.isNaN() || it < 0) 0.0 else it })
        }
    }
}

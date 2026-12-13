package app.naseem.data

import android.content.Context
import android.graphics.Typeface
import androidx.compose.ui.text.font.FontFamily
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

/**
 * The printed Madani Mushaf is drawn with one font per page (the King Fahd Complex "QCF" fonts, as on quran.com and in the original Naseem).
 * Android cannot read the web's woff2 files, so each page's TrueType font is downloaded once from Quran.com's font server
 * (with the project's GitHub copy as a second source), kept on the device, and loaded from there.
 */
object QcfFonts {
    private val loaded = HashMap<Int, FontFamily>()
    private val paints = HashMap<Int, android.graphics.Paint>()

    private fun dir(ctx: Context) = File(ctx.filesDir, "qcf").also { it.mkdirs() }
    private fun file(ctx: Context, page: Int) = File(dir(ctx), "p$page.ttf")

    private val SOURCES = listOf(
        "https://verses.quran.com/fonts/quran/hafs/v1/ttf/p%d.ttf",
        "https://raw.githubusercontent.com/quran/quran.com-frontend-next/master/public/fonts/quran/hafs/v1/ttf/p%d.ttf",
    )

    fun saved(ctx: Context): Int = (1..604).count { file(ctx, it).let { f -> f.exists() && f.length() > 2000 } }

    private fun download(url: String, to: File) {
        val c = URL(url).openConnection() as HttpURLConnection
        try {
            c.connectTimeout = 15_000; c.readTimeout = 30_000
            c.setRequestProperty("User-Agent", "Naseem/5.0 (Android)")
            if (c.responseCode !in 200..299) throw java.io.IOException("HTTP ${c.responseCode}")
            val tmp = File(to.parentFile, to.name + ".part")
            c.inputStream.use { i -> tmp.outputStream().use { o -> i.copyTo(o) } }
            // a real TrueType file starts 00 01 00 00 (or "true"); anything else is an error page
            val head = tmp.inputStream().use { s -> ByteArray(4).also { s.read(it) } }
            val ok = tmp.length() > 2000 && ((head[0].toInt() == 0 && head[1].toInt() == 1) || String(head) == "true" || String(head) == "OTTO")
            if (!ok) { tmp.delete(); throw java.io.IOException("Not a font file") }
            if (!tmp.renameTo(to)) { tmp.copyTo(to, true); tmp.delete() }
        } finally { c.disconnect() }
    }

    /** The font for one Mushaf page, or null if it could not be fetched. Cached after the first time. */
    suspend fun family(ctx: Context, page: Int): FontFamily? = withContext(Dispatchers.IO) {
        synchronized(loaded) { loaded[page] }?.let { return@withContext it }
        val f = file(ctx, page)
        if (!(f.exists() && f.length() > 2000)) {
            var last: Exception? = null
            for (src in SOURCES) {
                try { download(src.format(page), f); last = null; break } catch (e: Exception) { last = e }
            }
            if (last != null) return@withContext null
        }
        val tf = try { Typeface.createFromFile(f) } catch (e: Exception) { f.delete(); return@withContext null }
        val fam = FontFamily(tf)
        synchronized(loaded) { loaded[page] = fam; paints[page] = android.graphics.Paint().also { it.typeface = tf; it.textSize = 40f } }
        fam
    }

    /** Width of [text] at 40px in the page's font, for fitting a printed line to the screen. Call after [family]. */
    fun width40(page: Int, text: String): Float = synchronized(loaded) { paints[page] }?.measureText(text) ?: (text.length * 24f)
}

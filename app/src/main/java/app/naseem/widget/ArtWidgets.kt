package app.naseem.widget

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Paint
import androidx.compose.runtime.Composable
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.LocalSize
import androidx.glance.action.Action
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.provideContent
import androidx.glance.layout.ContentScale
import androidx.glance.layout.fillMaxSize
import app.naseem.core.Prayer
import app.naseem.core.PrayerEngine
import app.naseem.data.Content
import app.naseem.data.SettingsRepo
import app.naseem.ui.Hijri
import app.naseem.ui.clock
import java.time.Duration
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

/** The whole widget is one painted image (see WidgetCanvas), so what you see in the picker is what you get on the home screen. */
@Composable
internal fun ArtImage(bmp: Bitmap, action: Action) {
    Image(
        provider = ImageProvider(bmp), contentDescription = null,
        modifier = GlanceModifier.fillMaxSize().clickable(action), contentScale = ContentScale.FillBounds,
    )
}

private fun hm(from: ZonedDateTime, to: ZonedDateTime): String {
    val m = Duration.between(from, to).toMinutes().coerceAtLeast(0)
    return "${m / 60}:${"%02d".format(m % 60)}"
}

// ───────────── Next prayer ─────────────

class NextPrayerWidget : GlanceAppWidget() {
    override val sizeMode = SizeMode.Exact

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val s = SettingsRepo(context).current()
        val light = !widgetPalette(context, s).dark
        val place = s.place
        val now = ZonedDateTime.now()
        val next = place?.let { runCatching { PrayerEngine.next(now, it, s.config) }.getOrNull() }
        val today = place?.let { PrayerEngine.schedule(now.withZoneSameInstant(it.zone).toLocalDate(), it, s.config) }
        provideContent {
            val size = LocalSize.current
            val bmp = WidgetCanvas.render(context, size.width.value, size.height.value, light, Art.NONE, 0f, panel = size.width.value > size.height.value * 1.6f) { sh ->
                val u = sh.u
                if (place == null || next == null || today == null) {
                    sh.text("Open Naseem", 18f * u, sh.h / 2f, 20f * u, sh.ink.fg)
                    sh.text("Set your location to see times.", 18f * u, sh.h / 2f + 22f * u, 12f * u, sh.ink.muted, false, maxWidth = sh.w - 36f * u)
                } else {
                    val wide = sh.w > sh.h * 1.6f
                    val tall = sh.h > 150f * u
                    sh.text("NEXT PRAYER", 18f * u, 34f * u, 11f * u, sh.ink.muted, maxWidth = sh.w * .5f)
                    sh.text(next.prayer.label, 18f * u, 70f * u, 30f * u, sh.ink.fg, maxWidth = if (wide) sh.w - 200f * u else sh.w - 36f * u)
                    if (wide) {
                        sh.text(hm(now, next.at), sh.w - 90f * u, 56f * u, 30f * u, sh.ink.fg, align = Paint.Align.CENTER, maxWidth = 140f * u)
                        sh.text(clock(next.at, s.use24), sh.w - 90f * u, 80f * u, 14f * u, sh.ink.muted, align = Paint.Align.CENTER, maxWidth = 140f * u)
                    } else {
                        sh.text("in ${hm(now, next.at)} · ${clock(next.at, s.use24)}", 18f * u, 94f * u, 13f * u, sh.ink.muted, false, maxWidth = sh.w - 36f * u)
                    }
                    val fard = Prayer.entries.filter { it.fard }
                    if (tall) {
                        val f = today[Prayer.FAJR.ordinal]; val i = today[Prayer.ISHA.ordinal]
                        val prog = if (f != null && i != null) (Duration.between(f, now).seconds.toFloat() / Duration.between(f, i).seconds.coerceAtLeast(1)).coerceIn(0f, 1f) else 0f
                        sh.arc(28f * u, sh.w - 28f * u, sh.h - 56f * u, (sh.h - 56f * u - 112f * u).coerceAtLeast(16f * u), prog)
                    }
                    val colW = (sh.w - 24f * u) / fard.size
                    fard.forEachIndexed { k, pr ->
                        val on = pr == next.prayer
                        val cx = 12f * u + colW * (k + .5f)
                        sh.text(pr.label, cx, sh.h - 30f * u, 11f * u, if (on) sh.ink.fg else sh.ink.muted, on, Paint.Align.CENTER, colW - 4f * u)
                        sh.text(clock(today[pr.ordinal], s.use24).replace(" AM", "").replace(" PM", ""), cx, sh.h - 12f * u, 12f * u, if (on) sh.ink.fg else sh.ink.muted, on, Paint.Align.CENTER, colW - 4f * u)
                    }
                }
            }
            ArtImage(bmp, openApp())
        }
    }
}

// ───────────── Suhoor and Iftar ─────────────

class MealWidget : GlanceAppWidget() {
    override val sizeMode = SizeMode.Exact

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val s = SettingsRepo(context).current()
        val light = !widgetPalette(context, s).dark
        val place = s.place
        val now = ZonedDateTime.now()
        val times = place?.let { PrayerEngine.schedule(now.withZoneSameInstant(it.zone).toLocalDate(), it, s.config) }
        val fajr = times?.get(Prayer.FAJR.ordinal)
        val maghrib = times?.get(Prayer.MAGHRIB.ordinal)
        val beforeFajr = fajr != null && now.isBefore(fajr)
        val dua = runCatching { Content.chosenDuas(context, if (beforeFajr) "suhoor" else "iftar", if (beforeFajr) s.suhoorDuas else s.iftarDuas).firstOrNull() }.getOrNull()
        provideContent {
            val size = LocalSize.current
            val bmp = WidgetCanvas.render(context, size.width.value, size.height.value, light, Art.NONE, 0f, panel = size.width.value > size.height.value * 1.6f) { sh ->
                val u = sh.u
                if (place == null || times == null) {
                    sh.text("Open Naseem", 18f * u, sh.h / 2f, 20f * u, sh.ink.fg)
                } else {
                    val target = if (beforeFajr) fajr else maghrib
                    val label = if (beforeFajr) "Suhoor" else "Iftar"
                    sh.text("SUHOOR ${clock(fajr, s.use24)}", 18f * u, 34f * u, 11f * u, sh.ink.muted, maxWidth = sh.w - 200f * u)
                    sh.text(label, 18f * u, 72f * u, 30f * u, sh.ink.fg, maxWidth = sh.w - 200f * u)
                    if (target != null && now.isBefore(target)) {
                        sh.text(hm(now, target), sh.w - 90f * u, 56f * u, 30f * u, sh.ink.fg, align = Paint.Align.CENTER, maxWidth = 140f * u)
                        sh.text(clock(target, s.use24), sh.w - 90f * u, 80f * u, 14f * u, sh.ink.muted, align = Paint.Align.CENTER, maxWidth = 140f * u)
                    } else {
                        sh.text("Fast ended", sh.w - 90f * u, 62f * u, 16f * u, sh.ink.fg, align = Paint.Align.CENTER, maxWidth = 140f * u)
                    }
                    if (dua != null && sh.h > 130f * u) {
                        var y = 120f * u
                        y = sh.wrap(dua.arabic, sh.w / 2f, y, 20f * u, sh.ink.fg, sh.w - 36f * u, 2, true, Paint.Align.CENTER)
                        y = sh.wrap(dua.meaning, sh.w / 2f, y + 4f * u, 13f * u, sh.ink.muted, sh.w - 36f * u, 2, true, Paint.Align.CENTER)
                        sh.text("${dua.source}${if (dua.grade.isNotBlank()) " · ${dua.grade}" else ""}", sh.w / 2f, (y + 8f * u).coerceAtMost(sh.h - 12f * u), 11f * u, sh.ink.muted, false, Paint.Align.CENTER, sh.w - 36f * u)
                    }
                }
            }
            ArtImage(bmp, openApp())
        }
    }
}

// ───────────── Daily quote ─────────────

class QuoteWidget : GlanceAppWidget() {
    override val sizeMode = SizeMode.Exact

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val s = SettingsRepo(context).current()
        val light = !widgetPalette(context, s).dark
        val q = runCatching { Content.quoteOfDay(context) }.getOrNull()
        provideContent {
            val size = LocalSize.current
            val bmp = WidgetCanvas.render(context, size.width.value, size.height.value, light, Art.QUOTE, 0f, panel = false) { sh ->
                val u = sh.u
                if (q == null) sh.text("Open Naseem", 30f * u, sh.h / 2f, 18f * u, sh.ink.fg)
                else {
                    sh.text("DAILY QUOTE", 30f * u, 30f * u, 11f * u, sh.ink.fg, maxWidth = sh.w - 50f * u)
                    val y = sh.wrap(q.text, 30f * u, 58f * u, 17f * u, sh.ink.fg, sh.w - 50f * u, ((sh.h - 100f * u) / (17f * u * 1.28f)).toInt().coerceIn(2, 6))
                    sh.text("${q.author} · ${q.source}", 30f * u, (y + 8f * u).coerceAtMost(sh.h - 16f * u), 11f * u, sh.ink.muted, true, maxWidth = sh.w - 50f * u)
                }
            }
            ArtImage(bmp, openApp())
        }
    }
}

// ───────────── Countdown ─────────────

class CountdownWidget : GlanceAppWidget() {
    override val sizeMode = SizeMode.Exact

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val s = SettingsRepo(context).current()
        val light = !widgetPalette(context, s).dark
        val place = s.place
        val now = ZonedDateTime.now()
        val next = place?.let { runCatching { PrayerEngine.next(now, it, s.config) }.getOrNull() }
        provideContent {
            val size = LocalSize.current
            val total = next?.let { Duration.between(it.prevAt, it.at).seconds.toFloat() } ?: 1f
            val done = next?.let { Duration.between(it.prevAt, now).seconds.toFloat() } ?: 0f
            val bmp = WidgetCanvas.render(context, size.width.value, size.height.value, light, Art.WAVE, if (total > 0f) done / total else 0f, panel = false) { sh ->
                val u = sh.u
                val cx = sh.w / 2f
                if (next == null) sh.text("Open Naseem", cx, sh.h / 2f, 18f * u, sh.ink.fg, align = Paint.Align.CENTER)
                else {
                    sh.text("UP NEXT", cx, sh.h * .22f, 12f * u, sh.ink.muted, align = Paint.Align.CENTER)
                    sh.text(next.prayer.label, cx, sh.h * .36f, 24f * u, sh.ink.fg, align = Paint.Align.CENTER, maxWidth = sh.w - 30f * u)
                    sh.text(hm(now, next.at), cx, sh.h * .57f, 40f * u, sh.ink.fg, align = Paint.Align.CENTER, maxWidth = sh.w - 30f * u)
                    sh.text(clock(next.at, s.use24), cx, sh.h * .70f, 14f * u, sh.ink.fg, align = Paint.Align.CENTER)
                }
            }
            ArtImage(bmp, openApp())
        }
    }
}

// ───────────── Tasbeeh ─────────────

class TasbeehWidget : GlanceAppWidget() {
    override val sizeMode = SizeMode.Exact

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val s = SettingsRepo(context).current()
        val light = !widgetPalette(context, s).dark
        val preset = tasbeehPresets[s.tasbeehPreset.coerceIn(0, tasbeehPresets.size - 1)]
        val target = s.tasbeehTarget.coerceAtLeast(1)
        val count = s.tasbeehCount.coerceIn(0, target)
        provideContent {
            val size = LocalSize.current
            val bmp = WidgetCanvas.render(context, size.width.value, size.height.value, light, Art.WAVE, count / target.toFloat(), panel = false) { sh ->
                val u = sh.u
                val cx = sh.w / 2f
                sh.text(preset.first, 18f * u, 34f * u, 16f * u, sh.ink.fg, maxWidth = sh.w - 36f * u)
                sh.text("$count", cx, sh.h * .56f, 58f * u, sh.ink.fg, align = Paint.Align.CENTER, maxWidth = sh.w - 30f * u)
                sh.text("of $target · tap to count", cx, sh.h * .70f, 13f * u, sh.ink.muted, false, Paint.Align.CENTER, sh.w - 30f * u)
            }
            ArtImage(bmp, actionRunCallback<TasbeehTapAction>())
        }
    }
}

// ───────────── Hijri date ─────────────

class HijriWidget : GlanceAppWidget() {
    override val sizeMode = SizeMode.Exact

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val s = SettingsRepo(context).current()
        val light = !widgetPalette(context, s).dark
        val zone = s.place?.zone ?: ZoneId.systemDefault()
        val today = LocalDate.now(zone)
        val h = Hijri.of(today, s.hijriOffset)
        val len = Hijri.monthLength(h.year, h.month)
        val greg = today.format(DateTimeFormatter.ofPattern("EEE, d MMM", Locale.getDefault()))
        provideContent {
            val size = LocalSize.current
            val bmp = WidgetCanvas.render(context, size.width.value, size.height.value, light, Art.ROUTE, (h.day / len.toFloat()).coerceIn(0f, 1f), panel = false) { sh ->
                val u = sh.u
                sh.text("ISLAMIC CALENDAR", 18f * u, 34f * u, 11f * u, sh.ink.muted, maxWidth = sh.w - 36f * u)
                sh.text("${h.day}", 18f * u, sh.h * .47f, 64f * u, sh.ink.fg, maxWidth = sh.w - 36f * u)
                sh.text("${h.monthName} ${h.year} AH", 18f * u, sh.h * .62f, 17f * u, sh.ink.fg, maxWidth = sh.w - 36f * u)
                sh.text(greg, 18f * u, sh.h * .73f, 13f * u, sh.ink.muted, false, maxWidth = sh.w - 36f * u)
            }
            ArtImage(bmp, openApp())
        }
    }
}

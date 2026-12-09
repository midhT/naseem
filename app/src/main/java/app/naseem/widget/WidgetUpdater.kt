package app.naseem.widget

import android.content.Context
import android.content.res.Configuration
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import android.content.Intent
import androidx.glance.GlanceId
import androidx.glance.LocalContext
import androidx.glance.GlanceModifier
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.appwidget.updateAll
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import app.naseem.MainActivity
import app.naseem.core.Prayer
import app.naseem.core.PrayerEngine
import app.naseem.data.Content
import app.naseem.data.SettingsRepo
import app.naseem.data.UserSettings
import app.naseem.ui.Palette
import app.naseem.ui.clock
import app.naseem.ui.palette
import java.time.Duration
import java.time.ZonedDateTime

object WidgetUpdater {
    suspend fun updateAll(ctx: Context) {
        NextPrayerWidget().updateAll(ctx)
        MealWidget().updateAll(ctx)
        QuoteWidget().updateAll(ctx)
        CountdownWidget().updateAll(ctx)
        TasbeehWidget().updateAll(ctx)
        HijriWidget().updateAll(ctx)
        CustomWidget().updateAll(ctx)
        WidgetSchedule.schedule(ctx)
    }
}

internal fun widgetPalette(ctx: Context, s: UserSettings): Palette {
    val dark = when (s.theme) {
        1 -> true
        2 -> false
        else -> (ctx.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES
    }
    return palette(dark, s.accent, s.amoled, s.accentHue)
}

internal fun cp(c: Color) = ColorProvider(c)

internal fun style(c: Color, size: Int, bold: Boolean = true) =
    TextStyle(color = cp(c), fontSize = size.sp, fontWeight = if (bold) FontWeight.Bold else FontWeight.Medium)

internal fun relative(from: ZonedDateTime, to: ZonedDateTime): String {
    val m = Duration.between(from, to).toMinutes().coerceAtLeast(0)
    return if (m >= 60) "in ${m / 60} h ${m % 60} min" else "in $m min"
}

@Composable
internal fun Shell(p: Palette, content: @Composable () -> Unit) {
    val ctx = LocalContext.current
    Column(
        GlanceModifier.fillMaxSize().background(cp(p.surface)).cornerRadius(18.dp).padding(14.dp)
            .clickable(actionStartActivity(Intent(ctx, MainActivity::class.java))),
        verticalAlignment = Alignment.Vertical.CenterVertically,
    ) { content() }
}

@Composable
internal fun NoPlace(p: Palette) = Shell(p) {
    Text("Open Naseem", style = style(p.text, 16))
    Text("Set your location to see times.", style = style(p.muted, 12, false))
}

// ───────────── Next prayer ─────────────

class NextPrayerWidget : GlanceAppWidget() {
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val s = SettingsRepo(context).current()
        val p = widgetPalette(context, s)
        val place = s.place
        val now = ZonedDateTime.now()
        val next = place?.let { runCatching { PrayerEngine.next(now, it, s.config) }.getOrNull() }
        val today = place?.let { PrayerEngine.schedule(now.withZoneSameInstant(it.zone).toLocalDate(), it, s.config) }
        provideContent {
            if (place == null || next == null || today == null) {
                NoPlace(p)
            } else Shell(p) {
                Text("NEXT PRAYER", style = style(p.muted, 10))
                Row(GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.Vertical.Bottom) {
                    Text(next.prayer.label, style = style(p.text, 22))
                    Spacer(GlanceModifier.defaultWeight())
                    Text(clock(next.at, s.use24), style = style(p.text, 22))
                }
                Text(relative(now, next.at), style = style(p.muted, 13))
                Spacer(GlanceModifier.height(8.dp))
                Row(GlanceModifier.fillMaxWidth()) {
                    Prayer.entries.filter { it.fard }.forEach { pr ->
                        val on = pr == next.prayer
                        Column(GlanceModifier.defaultWeight(), horizontalAlignment = Alignment.Horizontal.CenterHorizontally) {
                            Text(pr.label.take(3), style = style(if (on) p.text else p.muted, 10))
                            Text(clock(today[pr.ordinal], s.use24).replace(" ", "\n").lines().first(), style = style(if (on) p.text else p.muted, 11, on))
                        }
                    }
                }
            }
        }
    }
}

class NextPrayerWidgetReceiver : NaseemWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = NextPrayerWidget()
}

// ───────────── Suhoor & Iftar ─────────────

class MealWidget : GlanceAppWidget() {
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val s = SettingsRepo(context).current()
        val p = widgetPalette(context, s)
        val place = s.place
        val now = ZonedDateTime.now()
        val times = place?.let { PrayerEngine.schedule(now.withZoneSameInstant(it.zone).toLocalDate(), it, s.config) }
        val fajr = times?.get(Prayer.FAJR.ordinal)
        val maghrib = times?.get(Prayer.MAGHRIB.ordinal)
        val dua = runCatching { Content.chosenDuas(context, if (fajr != null && now.isBefore(fajr)) "suhoor" else "iftar", if (fajr != null && now.isBefore(fajr)) s.suhoorDuas else s.iftarDuas).firstOrNull() }.getOrNull()
        provideContent {
            if (place == null || times == null) NoPlace(p) else Shell(p) {
                Row(GlanceModifier.fillMaxWidth()) {
                    Column(GlanceModifier.defaultWeight()) {
                        Text("SUHOOR ENDS", style = style(p.muted, 10))
                        Text(clock(fajr, s.use24), style = style(p.text, 22))
                    }
                    Column(horizontalAlignment = Alignment.Horizontal.End) {
                        Text("IFTAR", style = style(p.muted, 10))
                        Text(clock(maghrib, s.use24), style = style(p.text, 22))
                    }
                }
                val line = when {
                    fajr != null && now.isBefore(fajr) -> "Suhoor ends ${relative(now, fajr)}"
                    maghrib != null && now.isBefore(maghrib) -> "Iftar ${relative(now, maghrib)}"
                    else -> "Today's fast has ended"
                }
                Spacer(GlanceModifier.height(4.dp))
                Text(line, style = style(p.text, 13))
                if (dua != null) {
                    Spacer(GlanceModifier.height(4.dp))
                    Text(dua.arabic, style = style(p.text, 15, false), maxLines = 2)
                }
            }
        }
    }
}

class MealWidgetReceiver : NaseemWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = MealWidget()
}

// ───────────── Daily quote ─────────────

class QuoteWidget : GlanceAppWidget() {
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val s = SettingsRepo(context).current()
        val p = widgetPalette(context, s)
        val q = runCatching { Content.quoteOfDay(context) }.getOrNull()
        provideContent {
            if (q == null) NoPlace(p) else Shell(p) {
                Text("TODAY", style = style(p.muted, 10))
                Spacer(GlanceModifier.height(4.dp))
                Text("“${q.text}”", style = style(p.text, 14), maxLines = 6)
                Spacer(GlanceModifier.height(4.dp))
                Text("${q.author} · ${q.source}", style = style(p.muted, 11, false), maxLines = 2)
            }
        }
    }
}

class QuoteWidgetReceiver : NaseemWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = QuoteWidget()
}

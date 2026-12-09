package app.naseem.widget

import android.content.Context
import android.content.Intent
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.LocalContext
import androidx.glance.action.ActionParameters
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.LinearProgressIndicator
import androidx.glance.appwidget.action.ActionCallback
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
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
import androidx.glance.text.TextAlign
import androidx.glance.text.TextStyle
import app.naseem.MainActivity
import app.naseem.core.PrayerEngine
import app.naseem.data.Keys
import app.naseem.data.SettingsRepo
import app.naseem.ui.Hijri
import app.naseem.ui.Palette
import app.naseem.ui.clock
import java.time.Duration
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

/** Same presets as the in-app Tasbeeh screen (name, Arabic, target), so the widget and the app count the same thing. */
internal val tasbeehPresets = listOf(
    Triple("SubhanAllah", "سُبْحَانَ ٱللَّٰهِ", 33),
    Triple("Alhamdulillah", "ٱلْحَمْدُ لِلَّٰهِ", 33),
    Triple("Allahu Akbar", "ٱللَّٰهُ أَكْبَرُ", 34),
    Triple("La ilaha illa Allah", "لَا إِلَٰهَ إِلَّا ٱللَّٰهُ", 100),
    Triple("Astaghfirullah", "أَسْتَغْفِرُ ٱللَّٰهَ", 100),
    Triple("Salawat", "ٱللَّٰهُمَّ صَلِّ عَلَىٰ مُحَمَّدٍ", 100),
)

/** A flat card that does not open the app by itself (the caller decides what is tappable). */
@Composable
internal fun PlainCard(p: Palette, content: @Composable () -> Unit) {
    Column(
        GlanceModifier.fillMaxSize().background(cp(p.surface)).cornerRadius(18.dp).padding(14.dp),
        verticalAlignment = Alignment.Vertical.CenterVertically,
    ) { content() }
}

@Composable
internal fun openApp(): androidx.glance.action.Action = actionStartActivity(Intent(LocalContext.current, MainActivity::class.java))

private fun mm(c: Color) = cp(c)

// ───────────── Countdown ─────────────

class CountdownWidget : GlanceAppWidget() {
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val s = SettingsRepo(context).current()
        val p = widgetPalette(context, s)
        val place = s.place
        val now = ZonedDateTime.now()
        val next = place?.let { runCatching { PrayerEngine.next(now, it, s.config) }.getOrNull() }
        provideContent {
            if (place == null || next == null) NoPlace(p) else {
                val total = Duration.between(next.prevAt, next.at).seconds.toFloat()
                val done = Duration.between(next.prevAt, now).seconds.toFloat()
                val frac = if (total > 0f) (done / total).coerceIn(0f, 1f) else 0f
                Column(
                    GlanceModifier.fillMaxSize().background(cp(p.surface)).cornerRadius(18.dp).padding(14.dp).clickable(openApp()),
                    verticalAlignment = Alignment.Vertical.CenterVertically,
                    horizontalAlignment = Alignment.Horizontal.CenterHorizontally,
                ) {
                    Text("NEXT PRAYER", style = style(p.muted, 10))
                    Text(next.prayer.label, style = style(p.text, 18))
                    Spacer(GlanceModifier.height(2.dp))
                    Text(relative(now, next.at).removePrefix("in "), style = style(p.text, 26))
                    Text(clock(next.at, s.use24), style = style(p.accent, 13))
                    Spacer(GlanceModifier.height(8.dp))
                    LinearProgressIndicator(progress = frac, modifier = GlanceModifier.fillMaxWidth().height(4.dp), color = mm(p.accent), backgroundColor = mm(p.line))
                }
            }
        }
    }
}

class CountdownWidgetReceiver : NaseemWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = CountdownWidget()
}

// ───────────── Tasbeeh ─────────────

/** Adds one to the shared counter (the same DataStore value the Tasbeeh screen uses) and wraps to 0 at the target, like the app. */
class TasbeehTapAction : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        SettingsRepo(context).update { pr ->
            val target = (pr[Keys.TASBEEH_TARGET] ?: 33).coerceAtLeast(1)
            val n = (pr[Keys.TASBEEH_COUNT] ?: 0) + 1
            pr[Keys.TASBEEH_COUNT] = if (n >= target) 0 else n
        }
        WidgetUpdater.updateAll(context)
    }
}

class TasbeehWidget : GlanceAppWidget() {
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val s = SettingsRepo(context).current()
        val p = widgetPalette(context, s)
        val preset = tasbeehPresets[s.tasbeehPreset.coerceIn(0, tasbeehPresets.size - 1)]
        val target = s.tasbeehTarget.coerceAtLeast(1)
        val count = s.tasbeehCount.coerceIn(0, target)
        provideContent {
            PlainCard(p) {
                Text(preset.first, style = style(p.muted, 11), modifier = GlanceModifier.clickable(openApp()))
                Column(
                    GlanceModifier.fillMaxWidth().clickable(actionRunCallback<TasbeehTapAction>()),
                    horizontalAlignment = Alignment.Horizontal.CenterHorizontally,
                ) {
                    Text(preset.second, style = TextStyle(color = cp(p.text), fontSize = 16.sp, textAlign = TextAlign.Center), maxLines = 1)
                    Text("$count", style = style(p.text, 40))
                    Text("of $target · tap to count", style = style(p.muted, 11, false))
                    Spacer(GlanceModifier.height(6.dp))
                    LinearProgressIndicator(progress = count / target.toFloat(), modifier = GlanceModifier.fillMaxWidth().height(4.dp), color = mm(p.accent), backgroundColor = mm(p.line))
                }
            }
        }
    }
}

class TasbeehWidgetReceiver : NaseemWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = TasbeehWidget()
}

// ───────────── Hijri date ─────────────

class HijriWidget : GlanceAppWidget() {
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val s = SettingsRepo(context).current()
        val p = widgetPalette(context, s)
        val zone = s.place?.zone ?: ZoneId.systemDefault()
        val today = LocalDate.now(zone)
        val h = Hijri.of(today, s.hijriOffset)
        val len = Hijri.monthLength(h.year, h.month)
        val occasion = Hijri.occasion(h.month, h.day)
        val greg = today.format(DateTimeFormatter.ofPattern("EEEE, d MMMM", Locale.getDefault()))
        provideContent {
            Column(
                GlanceModifier.fillMaxSize().background(cp(p.surface)).cornerRadius(18.dp).padding(14.dp).clickable(openApp()),
                verticalAlignment = Alignment.Vertical.CenterVertically,
            ) {
                Text("HIJRI DATE", style = style(p.muted, 10))
                Text("${h.day}", style = style(p.text, 38))
                Text("${h.monthName} ${h.year} AH", style = style(p.accent, 14))
                Text(greg, style = style(p.muted, 11, false))
                if (occasion != null) Text(occasion, style = style(p.text, 11, false), maxLines = 2)
                Spacer(GlanceModifier.height(6.dp))
                LinearProgressIndicator(progress = (h.day / len.toFloat()).coerceIn(0f, 1f), modifier = GlanceModifier.fillMaxWidth().height(4.dp), color = mm(p.accent), backgroundColor = mm(p.line))
            }
        }
    }
}

class HijriWidgetReceiver : NaseemWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = HijriWidget()
}

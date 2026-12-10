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

class TasbeehWidgetReceiver : NaseemWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = TasbeehWidget()
}

// ───────────── Hijri date ─────────────

class HijriWidgetReceiver : NaseemWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = HijriWidget()
}

package app.naseem.widget

import android.appwidget.AppWidgetManager
import android.content.Context
import androidx.compose.ui.unit.dp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Column
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.text.Text
import app.naseem.core.PrayerEngine
import app.naseem.data.SettingsRepo
import app.naseem.ui.Hijri
import app.naseem.ui.clock
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime

/** One placed Custom widget's own settings (kept per widget id, like the original). */
data class CustomConfig(
    val blocks: String = "prayer,tasbeeh,hijri",
    val layout: String = "comfortable",
    val dua: String = "Read a daily dua in Naseem",
    val action: String = "open",
) {
    fun has(block: String) = blocks.split(",").any { it.trim() == block }
}

object CustomStore {
    private fun prefs(ctx: Context) = ctx.applicationContext.getSharedPreferences("naseem_widgets", Context.MODE_PRIVATE)
    private fun key(id: Int, f: String) = "cw_${id}_$f"

    fun load(ctx: Context, id: Int): CustomConfig {
        val p = prefs(ctx)
        val d = CustomConfig()
        return CustomConfig(
            blocks = p.getString(key(id, "blocks"), d.blocks) ?: d.blocks,
            layout = p.getString(key(id, "layout"), d.layout) ?: d.layout,
            dua = p.getString(key(id, "dua"), d.dua) ?: d.dua,
            action = p.getString(key(id, "action"), d.action) ?: d.action,
        )
    }

    fun save(ctx: Context, id: Int, c: CustomConfig) {
        prefs(ctx).edit().putString(key(id, "blocks"), c.blocks).putString(key(id, "layout"), c.layout)
            .putString(key(id, "dua"), c.dua).putString(key(id, "action"), c.action).apply()
    }

    fun delete(ctx: Context, ids: IntArray) {
        val e = prefs(ctx).edit()
        for (id in ids) e.remove(key(id, "blocks")).remove(key(id, "layout")).remove(key(id, "dua")).remove(key(id, "action"))
        e.apply()
    }
}

class CustomWidget : GlanceAppWidget() {
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val widgetId = runCatching { GlanceAppWidgetManager(context).getAppWidgetId(id) }.getOrDefault(AppWidgetManager.INVALID_APPWIDGET_ID)
        val cfg = CustomStore.load(context, widgetId)
        val s = SettingsRepo(context).current()
        val p = widgetPalette(context, s)
        val compact = cfg.layout == "compact"
        val place = s.place
        val now = ZonedDateTime.now()
        val next = place?.let { runCatching { PrayerEngine.next(now, it, s.config) }.getOrNull() }
        val zone = place?.zone ?: ZoneId.systemDefault()
        val h = Hijri.of(LocalDate.now(zone), s.hijriOffset)
        val preset = tasbeehPresets[s.tasbeehPreset.coerceIn(0, tasbeehPresets.size - 1)]
        val target = s.tasbeehTarget.coerceAtLeast(1)
        val counts = cfg.action == "count" && cfg.has("tasbeeh")
        val size = if (compact) 12 else 14
        provideContent {
            Column(
                GlanceModifier.fillMaxSize().background(cp(p.surface)).cornerRadius(18.dp).padding(if (compact) 11.dp else 16.dp).clickable(openApp()),
                verticalAlignment = Alignment.Vertical.CenterVertically,
            ) {
                Text("NASEEM", style = style(p.accent, 10))
                Spacer(GlanceModifier.height(4.dp))
                if (cfg.has("prayer")) {
                    Text(
                        if (next != null) "Next · ${next.prayer.label}  ${clock(next.at, s.use24)}" else "Prayer times · set your location in Naseem",
                        style = style(p.text, size), maxLines = 1,
                    )
                }
                if (cfg.has("tasbeeh")) {
                    val mod = if (counts) GlanceModifier.fillMaxWidth().clickable(actionRunCallback<TasbeehTapAction>()) else GlanceModifier.fillMaxWidth()
                    Text("${preset.first} · ${s.tasbeehCount.coerceIn(0, target)} / $target", style = style(p.text, size), modifier = mod, maxLines = 1)
                }
                if (cfg.has("hijri")) Text("${h.day} ${h.monthName} ${h.year} AH", style = style(p.text, size), maxLines = 1)
                if (cfg.has("dua")) Text(cfg.dua, style = style(p.text, size, false), maxLines = 3)
                Spacer(GlanceModifier.height(4.dp))
                Text(if (counts) "Tap the tasbeeh line to count" else "Tap to open Naseem", style = style(p.muted, 10, false))
            }
        }
    }
}

class CustomWidgetReceiver : NaseemWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = CustomWidget()

    override fun onDeleted(context: Context, appWidgetIds: IntArray) {
        super.onDeleted(context, appWidgetIds)
        CustomStore.delete(context, appWidgetIds)
    }
}

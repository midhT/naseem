package app.naseem.widget

import android.app.AlarmManager
import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import app.naseem.core.PrayerEngine
import app.naseem.data.SettingsRepo
import java.time.ZonedDateTime
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/**
 * Keeps the home-screen widgets fresh without a foreground service: while at least one Naseem widget is placed, an
 * inexact alarm fires at the next prayer boundary or in five minutes, whichever is sooner. Android may delay it a little
 * in Doze, so "in 12 min" style text can lag by a few minutes; the clock times shown are always exact.
 */
object WidgetSchedule {
    private const val ACTION = "app.naseem.widget.REFRESH"
    private const val REQUEST = 7101
    private const val MAX_GAP_MS = 5 * 60_000L

    private val receivers = listOf(
        NextPrayerWidgetReceiver::class.java, MealWidgetReceiver::class.java, QuoteWidgetReceiver::class.java,
        CountdownWidgetReceiver::class.java, TasbeehWidgetReceiver::class.java, HijriWidgetReceiver::class.java, CustomWidgetReceiver::class.java,
    )

    private fun pending(ctx: Context): PendingIntent {
        val i = Intent(ctx, WidgetRefreshReceiver::class.java).setAction(ACTION)
        return PendingIntent.getBroadcast(ctx, REQUEST, i, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
    }

    private fun anyPlaced(ctx: Context): Boolean {
        val m = AppWidgetManager.getInstance(ctx)
        return receivers.any { c -> m.getAppWidgetIds(ComponentName(ctx, c)).isNotEmpty() }
    }

    /** Called when a widget is first added or updated by the system: refresh again in about a minute, then take over precisely. */
    fun kick(ctx: Context) {
        val am = ctx.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        am.setAndAllowWhileIdle(AlarmManager.RTC, System.currentTimeMillis() + 60_000L, pending(ctx))
    }

    suspend fun schedule(ctx: Context) {
        val am = ctx.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        if (!anyPlaced(ctx)) { am.cancel(pending(ctx)); return }
        val now = System.currentTimeMillis()
        var at = now + MAX_GAP_MS
        val s = SettingsRepo(ctx).current()
        val place = s.place
        if (place != null) {
            val next = runCatching { PrayerEngine.next(ZonedDateTime.now(place.zone), place, s.config) }.getOrNull()
            if (next != null) {
                val boundary = next.at.toInstant().toEpochMilli() + 2_000L
                if (boundary > now && boundary < at) at = boundary
            }
        }
        am.setAndAllowWhileIdle(AlarmManager.RTC, at, pending(ctx))
    }
}

class WidgetRefreshReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val pr = goAsync()
        val app = context.applicationContext
        CoroutineScope(Dispatchers.Default).launch {
            try { WidgetUpdater.updateAll(app) } finally { pr.finish() }
        }
    }
}

/** Base for every Naseem widget receiver: starts the refresh schedule when a widget is placed or updated by the system. */
abstract class NaseemWidgetReceiver : GlanceAppWidgetReceiver() {
    override fun onEnabled(context: Context) {
        super.onEnabled(context)
        WidgetSchedule.kick(context)
    }

    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        super.onUpdate(context, appWidgetManager, appWidgetIds)
        WidgetSchedule.kick(context)
    }
}

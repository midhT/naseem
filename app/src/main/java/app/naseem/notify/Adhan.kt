package app.naseem.notify

import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import app.naseem.MainActivity
import app.naseem.R
import app.naseem.core.Prayer
import app.naseem.core.PrayerEngine
import app.naseem.data.SettingsRepo
import app.naseem.widget.WidgetUpdater
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.time.ZonedDateTime

object Adhan {
    const val CHANNEL = "prayers"
    private const val ACTION = "app.naseem.PRAYER_ALARM"

    fun createChannel(ctx: Context) {
        if (Build.VERSION.SDK_INT >= 26) {
            val ch = NotificationChannel(CHANNEL, "Prayer reminders", NotificationManager.IMPORTANCE_HIGH)
            ch.description = "A reminder when a prayer time begins"
            (ctx.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager).createNotificationChannel(ch)
        }
    }

    private fun pending(ctx: Context, index: Int, whenMs: Long): PendingIntent {
        val i = Intent(ctx, AdhanReceiver::class.java).setAction(ACTION).putExtra("index", index).putExtra("when", whenMs)
        return PendingIntent.getBroadcast(ctx, 7001, i, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
    }

    /** Schedules one alarm for the next enabled prayer; the receiver reschedules after it fires. */
    suspend fun reschedule(ctx: Context) {
        val s = SettingsRepo(ctx).current()
        val am = ctx.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val place = s.place
        if (place == null || s.notify == 0) {
            am.cancel(pending(ctx, 0, 0))
            return
        }
        val now = ZonedDateTime.now(place.zone)
        var best: Pair<Int, ZonedDateTime>? = null
        for (off in 0L..2L) {
            val day = PrayerEngine.schedule(now.toLocalDate().plusDays(off), place, s.config)
            for (p in Prayer.entries) {
                if (s.notify and (1 shl p.ordinal) == 0) continue
                val t = day[p.ordinal] ?: continue
                if (t.isAfter(now) && (best == null || t.isBefore(best.second))) best = p.ordinal to t
            }
            if (best != null) break
        }
        val b = best ?: return
        val whenMs = b.second.toInstant().toEpochMilli()
        val pi = pending(ctx, b.first, whenMs)
        val exact = Build.VERSION.SDK_INT < 31 || am.canScheduleExactAlarms()
        if (exact) am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, whenMs, pi) else am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, whenMs, pi)
    }

    fun notifyPrayer(ctx: Context, index: Int) {
        val p = Prayer.entries.getOrNull(index) ?: return
        if (Build.VERSION.SDK_INT >= 33 &&
            ctx.checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS) != android.content.pm.PackageManager.PERMISSION_GRANTED) return
        createChannel(ctx)
        val open = PendingIntent.getActivity(ctx, 0, Intent(ctx, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE)
        val n = NotificationCompat.Builder(ctx, CHANNEL)
            .setSmallIcon(R.drawable.ic_stat_moon)
            .setContentTitle(if (p == Prayer.SUNRISE) "Sunrise" else "Time for ${p.label}")
            .setContentText(p.arabic)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(open)
            .build()
        NotificationManagerCompat.from(ctx).notify(2000 + index, n)
    }
}

class AdhanReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val pr = goAsync()
        val app = context.applicationContext
        CoroutineScope(Dispatchers.Default).launch {
            try {
                // Ignore alarms that fire long after their time (for example after the phone was off).
                val at = intent.getLongExtra("when", 0L)
                if (at == 0L || System.currentTimeMillis() - at < 10 * 60_000) Adhan.notifyPrayer(app, intent.getIntExtra("index", -1))
                Adhan.reschedule(app)
                WidgetUpdater.updateAll(app)
            } finally {
                pr.finish()
            }
        }
    }
}

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val pr = goAsync()
        val app = context.applicationContext
        CoroutineScope(Dispatchers.Default).launch {
            try {
                Adhan.reschedule(app)
                WidgetUpdater.updateAll(app)
            } finally {
                pr.finish()
            }
        }
    }
}

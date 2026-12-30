package app.liegestuetze.reminder

import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import app.liegestuetze.L
import java.util.Calendar

/** Plant den nächsten Erinnerungstermin per AlarmManager (ohne Exakt-Alarm-Berechtigung). */
object ReminderScheduler {
    const val CHANNEL_ID = "daily_reminder"
    private const val REQUEST = 4711

    fun apply(ctx: Context, s: ReminderSettings) {
        s.save(ctx)
        cancel(ctx)
        scheduleNext(ctx, s)
    }

    fun scheduleNext(ctx: Context, s: ReminderSettings) {
        if (!s.enabled || !s.anyDay()) return
        val at = nextTrigger(System.currentTimeMillis(), s) ?: return
        // Inexakt: kann ein paar Minuten später kommen, reicht für eine Erinnerung.
        alarms(ctx).setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pending(ctx))
    }

    fun cancel(ctx: Context) = alarms(ctx).cancel(pending(ctx))

    /** Nächster Zeitpunkt nach nowMillis an einem eingeschalteten Wochentag. */
    internal fun nextTrigger(nowMillis: Long, s: ReminderSettings): Long? {
        for (offset in 0..7) {
            val c = Calendar.getInstance().apply {
                timeInMillis = nowMillis
                add(Calendar.DAY_OF_MONTH, offset)
                set(Calendar.HOUR_OF_DAY, s.hour)
                set(Calendar.MINUTE, s.minute)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }
            if (c.timeInMillis > nowMillis && s.isDayOn(mondayIndex(c))) return c.timeInMillis
        }
        return null
    }

    /** Calendar-Wochentag zu 0 = Montag ... 6 = Sonntag. */
    private fun mondayIndex(c: Calendar) = (c.get(Calendar.DAY_OF_WEEK) + 5) % 7

    private fun alarms(ctx: Context) = ctx.getSystemService(Context.ALARM_SERVICE) as AlarmManager

    private fun pending(ctx: Context): PendingIntent = PendingIntent.getBroadcast(ctx, REQUEST,
        Intent(ctx, ReminderReceiver::class.java), PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)

    internal fun ensureChannel(ctx: Context) {
        val nm = ctx.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        nm.createNotificationChannel(NotificationChannel(CHANNEL_ID, L.t("Tägliche Erinnerung", "Daily reminder"), NotificationManager.IMPORTANCE_DEFAULT))
    }
}

package app.liegestuetze.reminder

import android.app.Notification
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import app.liegestuetze.L
import app.liegestuetze.data.Exercise
import app.liegestuetze.data.ProgramStore
import app.liegestuetze.data.Schedule
import app.liegestuetze.data.SessionRepository
import app.liegestuetze.data.Settings
import app.liegestuetze.stats.Stats
import java.time.LocalDate

/** Feuert zur eingestellten Zeit, zeigt die Benachrichtigung und plant den nächsten Termin. */
class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        val ctx = context.applicationContext
        val s = ReminderSettings.load(ctx)
        if (s.enabled && !(s.skipIfTrainedToday && trainedToday(ctx)) && trainingDay(ctx)) notify(ctx)
        ReminderScheduler.scheduleNext(ctx, s)
    }

    private fun trainedToday(ctx: Context): Boolean = try {
        Stats.pushupsToday(SessionRepository.get(ctx).getSessions(), System.currentTimeMillis()) > 0
    } catch (e: RuntimeException) {
        false
    }

    /** Nur an Trainingstagen des aktiven Plans erinnern (Plan ohne feste Tage: immer). */
    private fun trainingDay(ctx: Context): Boolean = try {
        val ex = Settings(ctx).exercise()
        val schedule = ProgramStore.get(ctx).active(ex).schedule
        schedule.mode == Schedule.FREE || schedule.status(LocalDate.now(),
            Schedule.trainedDays(Exercise.filter(SessionRepository.get(ctx).getSessions(), ex))) == Schedule.TRAIN
    } catch (e: RuntimeException) {
        true
    }

    private fun notify(ctx: Context) {
        ReminderScheduler.ensureChannel(ctx)
        val b = Notification.Builder(ctx, ReminderScheduler.CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_popup_reminder)
            .setContentTitle(L.t("Zeit für deine Session", "Time for your session"))
            .setContentText(L.t("Heute noch keine Session. Deine Sets warten.", "No session yet today. Your sets are waiting."))
            .setAutoCancel(true)
        ctx.packageManager.getLaunchIntentForPackage(ctx.packageName)?.let {
            b.setContentIntent(PendingIntent.getActivity(ctx, 0, it, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE))
        }
        try {
            (ctx.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager).notify(1, b.build())
        } catch (ignored: SecurityException) {
            // Benachrichtigungen nicht erlaubt
        }
    }
}

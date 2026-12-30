package app.liegestuetze.reminder

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/** Nach Neustart, App-Update oder Zeitänderung den Alarm neu setzen. */
class ReminderBootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        val ctx = context.applicationContext
        ReminderScheduler.cancel(ctx)
        ReminderScheduler.scheduleNext(ctx, ReminderSettings.load(ctx))
    }
}

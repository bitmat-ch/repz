package app.liegestuetze.reminder

import android.content.Context
import app.liegestuetze.data.ProgramStore
import app.liegestuetze.data.Schedule
import app.liegestuetze.data.Settings
import java.time.LocalDate

/** Einstellungen der täglichen Erinnerung (SharedPreferences "reminder"). Standard: aus, jeden Tag 18:00 Uhr. */
class ReminderSettings internal constructor(
    var enabled: Boolean,
    var hour: Int,
    var minute: Int,
    /** Bit 0 = Montag ... Bit 6 = Sonntag. */
    private var dayMask: Int,
    var skipIfTrainedToday: Boolean,
) {
    fun save(ctx: Context) = prefs(ctx).edit()
        .putBoolean("enabled", enabled).putInt("hour", hour).putInt("minute", minute)
        .putInt("days", dayMask).putBoolean("skip", skipIfTrainedToday).apply()

    /** dayIndex: 0 = Montag ... 6 = Sonntag. */
    fun isDayOn(dayIndex: Int): Boolean = dayMask and (1 shl dayIndex) != 0

    /** Erinnern an diesem Tag? Trainingstage im Plan gehen vor, die eigenen Wochentage gelten nur ohne sie. */
    fun dueOn(day: LocalDate, plan: Schedule, trained: Set<LocalDate>): Boolean =
        if (plan.mode == Schedule.FREE) isDayOn(day.dayOfWeek.value - 1) else plan.status(day, trained) == Schedule.TRAIN

    fun setDay(dayIndex: Int, on: Boolean) {
        val bit = 1 shl dayIndex
        dayMask = if (on) dayMask or bit else dayMask and bit.inv()
    }

    companion object {
        private fun prefs(ctx: Context) = ctx.getSharedPreferences("reminder", Context.MODE_PRIVATE)

        fun load(ctx: Context): ReminderSettings = with(prefs(ctx)) {
            ReminderSettings(getBoolean("enabled", false), getInt("hour", 18), getInt("minute", 0), getInt("days", 0x7F), getBoolean("skip", true))
        }

        /** Trainingstage des aktiven Plans der gewählten Übung. */
        fun planDays(ctx: Context): Schedule = ProgramStore.get(ctx).active(Settings(ctx).exercise()).schedule

        /** Auf den Standard zurücksetzen. */
        fun clear(ctx: Context) = prefs(ctx).edit().clear().apply()
    }
}

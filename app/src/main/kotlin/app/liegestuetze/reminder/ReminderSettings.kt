package app.liegestuetze.reminder

import android.content.Context

/** Einstellungen der täglichen Erinnerung (SharedPreferences "reminder"). Standard: aus, jeden Tag 18:00 Uhr. */
class ReminderSettings private constructor(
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

    fun anyDay(): Boolean = dayMask != 0

    /** dayIndex: 0 = Montag ... 6 = Sonntag. */
    fun isDayOn(dayIndex: Int): Boolean = dayMask and (1 shl dayIndex) != 0

    fun setDay(dayIndex: Int, on: Boolean) {
        val bit = 1 shl dayIndex
        dayMask = if (on) dayMask or bit else dayMask and bit.inv()
    }

    companion object {
        private fun prefs(ctx: Context) = ctx.getSharedPreferences("reminder", Context.MODE_PRIVATE)

        fun load(ctx: Context): ReminderSettings = with(prefs(ctx)) {
            ReminderSettings(getBoolean("enabled", false), getInt("hour", 18), getInt("minute", 0), getInt("days", 0x7F), getBoolean("skip", true))
        }

        /** Auf den Standard zurücksetzen. */
        fun clear(ctx: Context) = prefs(ctx).edit().clear().apply()
    }
}

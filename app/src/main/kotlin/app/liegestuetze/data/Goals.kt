package app.liegestuetze.data

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/** Kalendertag der Session in der lokalen Zeitzone. */
internal fun Session.day(): LocalDate = Instant.ofEpochMilli(startedAt).atZone(ZoneId.systemDefault()).toLocalDate()

/** Fortschritt zu Monats- und Jahreszielen und der nötige Tagesschnitt bis zum Periodenende. */
object Goals {
    class Progress internal constructor(
        @JvmField val goal: Int,
        @JvmField val done: Int,
        @JvmField val daysLeft: Int,
        @JvmField val expected: Int,
    ) {
        @JvmField
        val perDay: Int = max(0, goal - done).let { if (daysLeft <= 0) it else ceil(it / daysLeft.toDouble()).toInt() }

        /** Vorsprung (+) oder Rückstand (-) gegenüber gleichmäßigem Verlauf bis einschließlich heute. */
        fun delta(): Int = done - expected

        fun percent(): Int = if (goal <= 0) 0 else min(999, (done * 100f / goal).roundToInt())
    }

    @JvmStatic
    fun month(sessions: List<Session>, goal: Int, today: LocalDate): Progress {
        val done = sessions.filter { it.day().let { d -> d.year == today.year && d.monthValue == today.monthValue } }.sumOf { it.total() }
        return progress(goal, done, today.dayOfMonth, today.lengthOfMonth())
    }

    @JvmStatic
    fun year(sessions: List<Session>, goal: Int, today: LocalDate): Progress {
        val done = sessions.filter { it.day().year == today.year }.sumOf { it.total() }
        return progress(goal, done, today.dayOfYear, today.lengthOfYear())
    }

    /** [day] = heutiger Tag in der Periode ab 1; daysLeft zählt heute mit. */
    private fun progress(goal: Int, done: Int, day: Int, length: Int) =
        Progress(goal, done, length - day + 1, (goal * day / length.toFloat()).roundToInt())
}

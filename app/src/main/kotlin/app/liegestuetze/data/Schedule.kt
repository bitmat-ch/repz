package app.liegestuetze.data

import app.liegestuetze.L
import org.json.JSONObject
import java.time.LocalDate
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Trainingstage eines Plans: feste Wochentage, eine Anzahl Tage pro Woche oder pro Monat, oder frei.
 * Bei "pro Woche/Monat" wird ein Ruhetag empfohlen, wenn gestern trainiert wurde und die restlichen
 * Tage der Periode trotzdem reichen (Muskeln brauchen ca. 48 h, ACSM-Empfehlung 2-3 Tage pro Woche).
 */
class Schedule(@JvmField val mode: Int, mask: Int, count: Int) {
    /** FIXED: Bit 0 = Montag ... Bit 6 = Sonntag. */
    @JvmField
    val mask: Int = mask and 0x7F

    /** PER_WEEK / PER_MONTH: Anzahl Trainingstage. */
    @JvmField
    val count: Int = max(1, count)

    fun dayOn(monIndex: Int): Boolean = mask and (1 shl monIndex) != 0

    /** Ungefähre Trainingstage pro Woche, für die Planberechnung. */
    fun perWeek(): Int = when (mode) {
        FIXED -> max(1, mask.countOneBits())
        PER_WEEK -> min(7, count)
        PER_MONTH -> (count * 7f / 30f).roundToInt().coerceIn(1, 7)
        else -> 3
    }

    /** Status eines Tages: Trainingstag, Ruhetag oder (bei Woche/Monat) Soll schon erfüllt. */
    fun status(day: LocalDate, trained: Set<LocalDate>): Int = when (mode) {
        FIXED -> if (dayOn(monday(day))) TRAIN else REST
        PER_WEEK -> day.minusDays(monday(day).toLong()).let { periodStatus(day, it, it.plusDays(6), trained) }
        PER_MONTH -> periodStatus(day, day.withDayOfMonth(1), day.withDayOfMonth(day.lengthOfMonth()), trained)
        else -> TRAIN
    }

    private fun periodStatus(day: LocalDate, start: LocalDate, end: LocalDate, trained: Set<LocalDate>): Int {
        val done = trained.count { it >= start && it < day }
        if (done >= count) return DONE
        val needed = count - done
        val left = (end.toEpochDay() - day.toEpochDay()).toInt() + 1 // inkl. heute
        if (needed >= left) return TRAIN
        // Ruhetag empfehlen, wenn gestern trainiert wurde und danach noch genug Tage bleiben.
        if (day.minusDays(1) in trained) {
            // Mit Pause dazwischen braucht man für n Einheiten 2n-1 Tage; morgen geht es frühestens weiter.
            return if (2 * needed - 1 <= left - 1) REST else TRAIN
        }
        // Gleichmäßig verteilen: trainieren, sobald der Rückstand gegenüber dem Soll da ist.
        val length = end.toEpochDay() - start.toEpochDay() + 1
        val share = count * ((day.toEpochDay() - start.toEpochDay() + 1) / length.toDouble())
        return if (done < ceil(share - 1e-9) || 2 * needed - 1 >= left) TRAIN else REST
    }

    /** Nächster Trainingstag ab morgen (Annahme: heute wird so trainiert wie empfohlen). */
    fun nextTrainingDay(today: LocalDate, trained: Set<LocalDate>): LocalDate? {
        if (mode == FREE) return today.plusDays(1)
        val sim = if (status(today, trained) == TRAIN) trained + today else trained
        return (1L..62L).map { today.plusDays(it) }.firstOrNull { status(it, sim) == TRAIN }
    }

    fun describe(): String = when (mode) {
        FIXED -> dayNames().filterIndexed { i, _ -> dayOn(i) }.joinToString(", ").ifEmpty { L.t("keine Tage gewählt", "no days chosen") }
        PER_WEEK -> L.t("$count× pro Woche", "$count× per week")
        PER_MONTH -> L.t("$count× pro Monat", "$count× per month")
        else -> L.t("ohne feste Tage", "no fixed days")
    }

    internal fun toJson(): JSONObject = JSONObject().put("mode", mode).put("mask", mask).put("count", count)

    companion object {
        const val FREE = 0
        const val FIXED = 1
        const val PER_WEEK = 2
        const val PER_MONTH = 3

        // Ergebnis für einen Tag
        const val TRAIN = 0
        const val REST = 1
        const val DONE = 2

        @JvmStatic
        fun free(): Schedule = Schedule(FREE, 0, 3)

        /** Standard für neue Pläne: Mo, Mi, Fr (wie das 100-Pushups-Programm). */
        @JvmStatic
        fun standard(): Schedule = Schedule(FIXED, 1 or 4 or 16, 3)

        private fun monday(d: LocalDate): Int = d.dayOfWeek.value - 1

        /** Tage mit einer Session (Training oder Max-Check). Veränderbar, die Startseite ergänzt geplante Tage. */
        @JvmStatic
        fun trainedDays(sessions: List<Session>): MutableSet<LocalDate> =
            sessions.filter { it.type != Session.PRAXIS }.mapTo(mutableSetOf()) { it.day() }

        @JvmStatic
        fun dayNames(): Array<String> =
            if (L.en()) arrayOf("Mo", "Tu", "We", "Th", "Fr", "Sa", "Su")
            else arrayOf("Mo", "Di", "Mi", "Do", "Fr", "Sa", "So")

        @JvmStatic
        fun dayLabel(d: LocalDate, today: LocalDate): String {
            val name = dayNames()[monday(d)]
            return when (val diff = d.toEpochDay() - today.toEpochDay()) {
                0L -> L.t("heute", "today")
                1L -> L.t("morgen", "tomorrow")
                else -> if (diff < 7) name else "$name ${d.dayOfMonth}.${d.monthValue}."
            }
        }

        internal fun fromJson(o: JSONObject?, def: Schedule): Schedule =
            if (o == null) def
            else Schedule(o.optInt("mode", def.mode), o.optInt("mask", def.mask), o.optInt("count", def.count))
    }
}

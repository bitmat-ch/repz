package app.liegestuetze.stats

import app.liegestuetze.data.Session
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.time.temporal.ChronoUnit
import java.util.Locale
import java.util.TreeMap
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Rechnet aus den gespeicherten Sessions die Zahlen für Startseite und Statistik.
 * Ein "Tag" ist ein Kalendertag in der lokalen Zeitzone, Training + Praxis zusammen.
 */
class Stats private constructor(
    @JvmField val recordPerDay: Int,
    @JvmField val total: Int,
    @JvmField val averagePerDay: Int,
) {
    companion object {
        /** Anzahl Farbsegmente: Satz 1..5, Satz 6+ und Praxis. */
        const val SEGMENTS = 7
        const val SEG_PRAXIS = 6

        private fun date(epochMillis: Long): LocalDate = Instant.ofEpochMilli(epochMillis).atZone(ZoneId.systemDefault()).toLocalDate()

        /** Tagesschlüssel yyyymmdd. */
        @JvmStatic
        fun dayKey(epochMillis: Long): Int = date(epochMillis).let { it.year * 10000 + it.monthValue * 100 + it.dayOfMonth }

        /** Summe je Tag, sortiert nach Tag. */
        @JvmStatic
        fun dailyTotals(sessions: List<Session>): TreeMap<Int, Int> {
            val map = TreeMap<Int, Int>()
            for (s in sessions) if (s.total() > 0) map.merge(dayKey(s.startedAt), s.total(), Int::plus)
            return map
        }

        /**
         * ANNAHME: Durchschnitt = Gesamt / Kalendertage seit dem ersten Training (inkl. heute),
         * Tage ohne Training zählen mit. Passt zur alten App (11795 gesamt, 34/Tag).
         */
        @JvmStatic
        fun compute(sessions: List<Session>, nowMillis: Long): Stats {
            val counted = sessions.filter { it.total() > 0 }
            if (counted.isEmpty()) return Stats(0, 0, 0)
            val total = counted.sumOf { it.total() }
            val days = max(1, ChronoUnit.DAYS.between(date(counted.minOf { it.startedAt }), date(nowMillis)) + 1)
            return Stats(dailyTotals(counted).values.max(), total, (total.toFloat() / days).roundToInt())
        }

        @JvmStatic
        fun pushupsToday(sessions: List<Session>, nowMillis: Long): Int = dailyTotals(sessions)[dayKey(nowMillis)] ?: 0

        /** Werte pro Tag des Monats (Index 0 = Tag 1), mal factor (1 oder kcal pro Wdh.). 0 = kein Training. */
        @JvmStatic
        fun monthValues(sessions: List<Session>, year: Int, month1: Int, factor: Float): FloatArray {
            val totals = dailyTotals(sessions)
            return FloatArray(YearMonth.of(year, month1).lengthOfMonth()) {
                (totals[year * 10000 + month1 * 100 + it + 1] ?: 0) * factor
            }
        }

        /** Rechnet eine Session in Segmente (Satz 1..5, 6+, Praxis) auf und addiert sie in seg. */
        private fun addSegments(s: Session, seg: FloatArray, factor: Float) {
            if (s.type == Session.PRAXIS || s.type == Session.TEST) seg[SEG_PRAXIS] += s.total() * factor
            else s.sets.forEachIndexed { i, reps -> seg[min(i, 5)] += reps * factor }
        }

        /** Pro Tag des Monats die Wiederholungen je Segment. [Tag-1][Segment] */
        @JvmStatic
        fun monthStacked(sessions: List<Session>, year: Int, month1: Int, factor: Float): Array<FloatArray> {
            val out = Array(YearMonth.of(year, month1).lengthOfMonth()) { FloatArray(SEGMENTS) }
            for (s in sessions) {
                val d = date(s.startedAt)
                if (d.year == year && d.monthValue == month1) addSegments(s, out[d.dayOfMonth - 1], factor)
            }
            return out
        }

        /** Pro Monat des Jahres die Wiederholungen je Segment. [Monat-1][Segment] */
        @JvmStatic
        fun yearStacked(sessions: List<Session>, year: Int, factor: Float): Array<FloatArray> {
            val out = Array(12) { FloatArray(SEGMENTS) }
            for (s in sessions) {
                val d = date(s.startedAt)
                if (d.year == year) addSegments(s, out[d.monthValue - 1], factor)
            }
            return out
        }

        @JvmStatic
        fun sum(v: Array<FloatArray>): Float = v.fold(0f) { t, row -> row.fold(t, Float::plus) }

        @JvmStatic
        fun fmt(v: Float): String = if (v == v.toInt().toFloat()) v.toInt().toString() else String.format(Locale.GERMANY, "%.1f", v)
    }
}

package app.liegestuetze.stats

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.widget.HorizontalScrollView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import app.liegestuetze.L
import app.liegestuetze.MATCH
import app.liegestuetze.Ui
import app.liegestuetze.WRAP
import app.liegestuetze.card
import app.liegestuetze.data.Exercise
import app.liegestuetze.data.Session
import app.liegestuetze.data.SessionRepository
import app.liegestuetze.data.Settings
import app.liegestuetze.fillWidth
import app.liegestuetze.horizontal
import app.liegestuetze.label
import app.liegestuetze.onClick
import app.liegestuetze.pad
import app.liegestuetze.params
import app.liegestuetze.pill
import app.liegestuetze.pillGroup
import app.liegestuetze.rounded
import app.liegestuetze.roundButton
import app.liegestuetze.showIf
import app.liegestuetze.stylePill
import app.liegestuetze.title
import app.liegestuetze.topBar
import app.liegestuetze.vertical
import app.liegestuetze.weight
import java.util.Calendar
import kotlin.math.roundToInt
import kotlin.math.roundToLong

/**
 * Logbuch: Monat als Kalender-Heatmap (Tag antippen = Details) und Balken nach Sets,
 * oder Jahr mit Balken pro Monat. Wiederholungen oder Kalorien, je Übung.
 */
class StatsActivity : Activity(), SessionRepository.Listener {
    private var year = 0
    private var month1 = 0
    private var calories = false
    private var yearView = false
    private lateinit var exercise: String

    private lateinit var exTabs: List<TextView>
    private lateinit var tabMonth: TextView
    private lateinit var tabYear: TextView
    private lateinit var tabReps: TextView
    private lateinit var tabCalories: TextView
    private lateinit var periodLabel: TextView
    private lateinit var sum: Tile
    private lateinit var days: Tile
    private lateinit var time: Tile
    private lateinit var heatCard: LinearLayout
    private lateinit var heatmap: HeatmapView
    private lateinit var bestCard: LinearLayout
    private lateinit var bestLabel: TextView
    private lateinit var bestValue: TextView
    private lateinit var chartTitle: TextView
    private lateinit var chart: MonthChartView
    private lateinit var legend: LinearLayout
    private lateinit var info: TextView

    private class Tile(val value: TextView, val label: TextView)

    override fun onCreate(b: Bundle?) {
        Ui.init(this)
        super.onCreate(b)
        val now = Calendar.getInstance()
        year = now.get(Calendar.YEAR)
        month1 = now.get(Calendar.MONTH) + 1
        exercise = Settings(this).exercise()

        val root = vertical().apply { pad(20, 8, 20, 24) }
        addTabs(root)
        addPeriod(root)
        addTiles(root)
        addHeatmap(root)
        addBestDay(root)
        addChart(root)
        info = label("", 13, Ui.MUTED).apply { pad(4, 12, 4, 0) }
        root.addView(info)

        setContentView(vertical().apply {
            addView(topBar(L.t("Logbuch", "Logbook")))
            addView(ScrollView(context).apply { addView(root) }, params(MATCH, 0, 1f))
        })
        refresh()
    }

    /** Übung und Ansicht. */
    private fun addTabs(root: LinearLayout) {
        exTabs = Exercise.all().map { ex ->
            pill(Exercise.shortName(ex)).apply { contentDescription = Exercise.name(ex) }.onClick {
                exercise = ex
                refresh()
            }
        }
        root.addView(pillGroup().apply { exTabs.forEach { addView(it, params(0, 38, 1f)) } })

        val views = pillGroup()
        tabMonth = tab(views, L.t("Monat", "Month")) { yearView = false }
        tabYear = tab(views, L.t("Jahr", "Year")) { yearView = true }
        root.addView(horizontal().apply {
            addView(View(context), weight())
            addView(views)
        }, fillWidth(0, 10))
    }

    private fun tab(group: LinearLayout, s: String, select: () -> Unit): TextView {
        val t = pill(s).onClick {
            select()
            refresh()
        }
        group.addView(t, params(WRAP, 38))
        return t
    }

    private fun addPeriod(root: LinearLayout) {
        periodLabel = title("", 18, Ui.TEXT, heavy = false).apply { gravity = Gravity.CENTER }
        root.addView(horizontal().apply {
            addView(roundButton("‹", L.t("Zurück", "Previous"), 24).onClick { move(-1) })
            addView(periodLabel, weight())
            addView(roundButton("›", L.t("Weiter", "Next"), 24).onClick { move(1) })
        }, fillWidth(0, 14))
    }

    /** Einen Monat bzw. ein Jahr vor oder zurück. */
    private fun move(delta: Int) {
        if (yearView) {
            year += delta
        } else {
            val months = year * 12 + month1 - 1 + delta
            year = months / 12
            month1 = months % 12 + 1
        }
        refresh()
    }

    private fun addTiles(root: LinearLayout) {
        val row = horizontal()
        sum = tile(row, 8)
        days = tile(row, 8)
        time = tile(row, 0)
        time.label.text = L.t("Trainingszeit", "Training time")
        root.addView(row, fillWidth(0, 14))
    }

    private fun tile(row: LinearLayout, gapRight: Int): Tile {
        val t = Tile(title("", 20, Ui.TEXT).apply { isSingleLine = true }, label("", 12, Ui.MUTED))
        row.addView(vertical().apply {
            background = rounded(Ui.SURFACE, 18)
            pad(14, 12, 10, 12)
            addView(t.value)
            addView(t.label)
        }, params(0, WRAP, 1f, right = gapRight))
        return t
    }

    /** Nur in der Monatsansicht. */
    private fun addHeatmap(root: LinearLayout) {
        heatmap = HeatmapView(this).apply { onDayTapped = ::openDay }
        heatCard = card().apply {
            addView(heatmap)
            addView(label(L.t("Tag antippen für Details", "Tap a day for details"), 12, Ui.MUTED).apply { gravity = Gravity.CENTER }, fillWidth(0, 10))
        }
        root.addView(heatCard, fillWidth(0, 12))
    }

    private fun addBestDay(root: LinearLayout) {
        bestLabel = label("", 15, Ui.TEXT, true)
        bestValue = title("", 24, Ui.ACCENT_TEXT)
        bestCard = horizontal().apply {
            background = rounded(Ui.SURFACE, 20)
            pad(16, 12, 16, 12)
            addView(vertical().apply {
                addView(label(L.t("Bester Tag", "Best day"), 12, Ui.MUTED))
                addView(bestLabel)
            }, weight())
            addView(bestValue)
        }
        root.addView(bestCard, fillWidth(0, 10))
    }

    /** Balken nach Sets. */
    private fun addChart(root: LinearLayout) {
        val units = pillGroup().apply { background = rounded(Ui.BG, 20) }
        tabReps = tab(units, L.t("Wdh.", "Reps")) { calories = false }
        tabCalories = tab(units, "kcal") { calories = true }
        chartTitle = label("", 13, Ui.MUTED)
        chart = MonthChartView(this).apply {
            onBarTapped = { i ->
                if (yearView) {
                    month1 = i + 1
                    yearView = false
                    refresh()
                } else {
                    openDay(i + 1)
                }
            }
        }
        legend = horizontal().apply { pad(0, 10, 0, 0) }
        root.addView(card().apply {
            addView(horizontal().apply {
                addView(chartTitle, weight())
                addView(units)
            })
            addView(chart, fillWidth(220, 10))
            addView(HorizontalScrollView(context).apply {
                isHorizontalScrollBarEnabled = false
                addView(legend)
            })
        }, fillWidth(0, 12))
    }

    override fun onStart() {
        super.onStart()
        SessionRepository.get(this).addListener(this)
        refresh()
    }

    override fun onStop() {
        SessionRepository.get(this).removeListener(this)
        super.onStop()
    }

    override fun onChanged() = runOnUiThread(::refresh)

    private fun openDay(day: Int) = startActivity(Intent(this, DayActivity::class.java)
        .putExtra(DayActivity.EXTRA_DAY, year * 10000 + month1 * 100 + day)
        .putExtra(DayActivity.EXTRA_EXERCISE, exercise))

    private fun factor(): Float = when {
        calories -> Exercise.kcal(exercise)
        Exercise.timed(exercise) -> 1 / 60f // Planks in Minuten
        else -> 1f
    }

    private fun refresh() {
        val sessions = Exercise.filter(SessionRepository.get(this).getSessions(), exercise)
        val timed = Exercise.timed(exercise)
        Exercise.all().forEachIndexed { i, ex -> exTabs[i].stylePill(ex == exercise) }
        tabMonth.stylePill(!yearView)
        tabYear.stylePill(yearView)
        tabReps.text = if (timed) "min" else L.t("Wdh.", "Reps")
        tabReps.stylePill(!calories)
        tabCalories.stylePill(calories)

        val values: Array<FloatArray>
        if (yearView) {
            periodLabel.text = year.toString()
            values = Stats.yearStacked(sessions, year, factor())
            chart.setValues(values, MONTHS_SHORT, 1)
            chartTitle.text = L.t("Pro Monat, nach Sets", "Per month, by set")
        } else {
            periodLabel.text = "${monthName(month1)} $year"
            values = Stats.monthStacked(sessions, year, month1, factor())
            chart.setValues(values, null, 5)
            chartTitle.text = L.t("Pro Tag, nach Sets", "Per day, by set")
            heatmap.setMonth(year, month1, Stats.monthValues(sessions, year, month1, factor()))
        }
        heatCard.showIf(!yearView)

        val totals = values.map { it.sum() }
        sum.value.text = rounded1(Stats.sum(values))
        sum.label.text = if (calories) "kcal" else if (timed) L.t("Minuten", "Minutes") else L.t("Wiederholungen", "Reps")
        days.value.text = totals.count { it > 0 }.toString()
        days.label.text = if (yearView) L.t("Monate aktiv", "Active months") else L.t("Tage aktiv", "Active days")
        time.value.text = hm(sessions.filter { inPeriod(Stats.dayKey(it.startedAt)) }.sumOf { it.durationMs() })

        val bestSum = totals.maxOrNull() ?: 0f
        bestCard.showIf(bestSum > 0)
        if (bestSum > 0) {
            val best = totals.indexOf(bestSum) + 1
            bestLabel.text = if (yearView) "${monthName(best)} $year" else dayLabel(year, month1, best)
            bestValue.text = rounded1(bestSum)
        }
        info.text = timeLine(sessions)
        buildLegend(values)
    }

    /** Höchstens eine Nachkommastelle. */
    private fun rounded1(v: Float) = Stats.fmt((v * 10).roundToInt() / 10f)

    private fun inPeriod(dayKey: Int) = dayKey / 10000 == year && (yearView || dayKey / 100 % 100 == month1)

    /** Trainingszeit gesamt und Schnitt pro Wiederholung. */
    private fun timeLine(sessions: List<Session>): String {
        val reps = sessions.flatMap { it.repDurations() }
        return L.t("Trainingszeit gesamt: ", "Total training time: ") + hm(sessions.sumOf { it.durationMs() }) + if (reps.isEmpty()) "" else
            String.format(L.locale(), L.t("  ·  Ø %.1f s pro Wiederholung", "  ·  Ø %.1f s per rep"), reps.sum() / 1000.0 / reps.size)
    }

    private fun hm(ms: Long): String {
        val m = (ms / 60000.0).roundToLong()
        return if (m >= 60) "${m / 60} h ${m % 60} min" else "$m min"
    }

    private fun buildLegend(values: Array<FloatArray>) {
        legend.removeAllViews()
        for (k in 0 until Stats.SEGMENTS) {
            if (values.none { it[k] > 0 }) continue
            legend.addView(View(this).apply { background = rounded(MonthChartView.segColor(k), 3) }, params(10, 10, right = 5))
            legend.addView(label(MonthChartView.segName(k), 12, Ui.MUTED).apply { pad(0, 0, 12, 0) })
        }
    }

    private fun monthName(month1: Int) = (if (L.en()) MONTHS_EN else MONTHS_DE)[month1 - 1]

    companion object {
        private val MONTHS_DE = arrayOf("Januar", "Februar", "März", "April", "Mai", "Juni", "Juli",
            "August", "September", "Oktober", "November", "Dezember")
        private val MONTHS_EN = arrayOf("January", "February", "March", "April", "May", "June", "July",
            "August", "September", "October", "November", "December")
        private val MONTHS_SHORT = arrayOf("J", "F", "M", "A", "M", "J", "J", "A", "S", "O", "N", "D")
        private val DAYS_DE = arrayOf("So", "Mo", "Di", "Mi", "Do", "Fr", "Sa")
        private val DAYS_EN = arrayOf("Sun", "Mon", "Tue", "Wed", "Thu", "Fri", "Sat")

        internal fun dayLabel(y: Int, m: Int, d: Int): String {
            val c = Calendar.getInstance().apply {
                clear()
                set(y, m - 1, d)
            }
            val i = c.get(Calendar.DAY_OF_WEEK) - 1
            return if (L.en()) "${DAYS_EN[i]} $m/$d" else "${DAYS_DE[i]} $d.$m."
        }
    }
}

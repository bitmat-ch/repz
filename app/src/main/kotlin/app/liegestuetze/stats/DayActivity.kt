package app.liegestuetze.stats

import android.app.Activity
import android.os.Bundle
import android.view.Gravity
import android.widget.LinearLayout
import android.widget.ScrollView
import app.liegestuetze.L
import app.liegestuetze.MATCH
import app.liegestuetze.Ui
import app.liegestuetze.WRAP
import app.liegestuetze.card
import app.liegestuetze.data.Exercise
import app.liegestuetze.data.PlanStore
import app.liegestuetze.data.Session
import app.liegestuetze.data.SessionRepository
import app.liegestuetze.duration
import app.liegestuetze.fillWidth
import app.liegestuetze.horizontal
import app.liegestuetze.label
import app.liegestuetze.metricsText
import app.liegestuetze.pad
import app.liegestuetze.params
import app.liegestuetze.plainValue
import app.liegestuetze.rounded
import app.liegestuetze.title
import app.liegestuetze.topBar
import app.liegestuetze.vertical
import app.liegestuetze.weight
import java.text.SimpleDateFormat
import java.util.Date
import kotlin.math.roundToInt

/** Tagesdetails aus dem Logbuch: alle Sessions, freien Sets und Max-Checks eines Tages. */
class DayActivity : Activity() {
    private lateinit var ex: String

    override fun onCreate(b: Bundle?) {
        Ui.init(this)
        super.onCreate(b)
        val key = intent.getIntExtra(EXTRA_DAY, Stats.dayKey(System.currentTimeMillis()))
        ex = intent.getStringExtra(EXTRA_EXERCISE) ?: Exercise.PUSHUP
        val year = key / 10000
        val day = Exercise.filter(SessionRepository.get(this).getSessions(), ex)
            .filter { Stats.dayKey(it.startedAt) == key && it.total() > 0 }
            .sortedBy { it.startedAt }

        val root = vertical().apply { pad(20, 8, 20, 24) }
        root.addView(summary(day))
        if (day.isEmpty()) {
            root.addView(label(L.t("An diesem Tag gibt es keine Einträge.", "No entries on this day."), 15, Ui.MUTED).apply { pad(0, 24, 0, 0) })
        }
        for (s in day) root.addView(sessionCard(s), fillWidth(0, 14))

        setContentView(vertical().apply {
            addView(topBar(StatsActivity.dayLabel(year, key / 100 % 100, key % 100) + if (L.en()) " $year" else "$year"))
            addView(ScrollView(context).apply { addView(root) }, params(MATCH, 0, 1f))
        })
    }

    private fun summary(day: List<Session>): LinearLayout {
        val total = day.sumOf { it.total() }
        val time = day.sumOf { it.durationMs() }
        val entries = "${day.size}" + if (day.size == 1) L.t(" Eintrag", " entry") else L.t(" Einträge", " entries")
        val kcal = Stats.fmt((total * Exercise.kcal(ex) * 10).roundToInt() / 10f) + " kcal"
        return horizontal().apply {
            addView(title(Exercise.value(ex, total), if (Exercise.timed(ex)) 32 else 44, Ui.ACCENT_TEXT))
            addView(vertical().apply {
                pad(14, 0, 0, 0)
                addView(label(Exercise.name(ex), 15, Ui.TEXT, true))
                addView(label("$entries  ·  $kcal" + if (time > 0) "  ·  ${duration(time)}" else "", 13, Ui.MUTED))
            }, weight())
        }
    }

    private fun sessionCard(s: Session): LinearLayout = card().apply {
        val training = s.type == Session.TRAINING

        // Kopf: Uhrzeit, Art, Summe
        addView(horizontal().apply {
            addView(vertical().apply {
                addView(label(SimpleDateFormat(if (L.en()) "h:mm a" else "HH:mm", L.locale()).format(Date(s.startedAt)), 12, Ui.MUTED))
                addView(title(typeName(s), 17, Ui.TEXT))
            }, weight())
            addView(title(Exercise.value(ex, s.total()), if (Exercise.timed(ex)) 20 else 26, Ui.ACCENT_TEXT))
        })

        // Sets als Chips (mit Ziel darunter), viele Sets als Text
        if (s.sets.size in 1..8) {
            addView(horizontal().apply {
                s.sets.forEachIndexed { i, v ->
                    addView(chip(v, if (training) s.targets.getOrElse(i) { 0 } else 0), params(0, WRAP, 1f, left = 3, right = 3))
                }
            }, fillWidth(0, 12))
        } else if (s.sets.isNotEmpty()) {
            addView(label(s.sets.joinToString("  ") { plainValue(ex, it) }, 15, Ui.TEXT), fillWidth(0, 12))
        }

        val times = setTimes(s)
        if (times.isNotEmpty()) addView(label(times, 13, Ui.TEXT), fillWidth(0, 12))
        if (s.durationMs() > 0) addView(label(metricsText(s), 12, Ui.MUTED), fillWidth(0, 8))
        if (training) {
            addView(if (s.allTargetsMet()) label(L.t("Alle Ziele erreicht", "All goals reached"), 12, Ui.ACCENT_TEXT, true)
                else label(L.t("Nicht alle Ziele erreicht", "Not all goals reached"), 12, Ui.WARN, true), fillWidth(0, 6))
        }
    }

    /** target 0 = ohne Ziel. */
    private fun chip(value: Int, target: Int): LinearLayout = vertical().apply {
        val met = value >= target
        gravity = Gravity.CENTER
        background = rounded(if (met) Ui.ACCENT_SOFT else Ui.WARN_SOFT, 12)
        pad(0, 6, 0, 6)
        addView(title(plainValue(ex, value), 16, if (met) Ui.ACCENT_TEXT else Ui.WARN).apply { gravity = Gravity.CENTER })
        if (target > 0) {
            addView(label(L.t("Ziel ", "goal ") + plainValue(ex, target), 10, Ui.MUTED).apply { gravity = Gravity.CENTER })
        }
    }

    /** Eine Zeile pro Set: Dauer und Schnitt pro Wiederholung. */
    private fun setTimes(s: Session): String {
        if (Exercise.timed(ex)) return ""
        return s.sets.indices.mapNotNull { i ->
            val start = s.setStart.getOrNull(i) ?: return@mapNotNull null
            val end = s.setEnd.getOrNull(i) ?: return@mapNotNull null
            if (end <= start) return@mapNotNull null
            val reps = s.repTimes.getOrNull(i)?.takeIf { it.size > 1 }
            "Set ${i + 1}: ${s.sets[i]} in ${duration(end - start)}" + if (reps == null) "" else
                String.format(L.locale(), L.t("  ·  Ø %.1f s/Wdh.", "  ·  Ø %.1f s/rep"), (reps.last() - start) / 1000.0 / reps.size)
        }.joinToString("\n")
    }

    private fun typeName(s: Session): String = when (s.type) {
        Session.PRAXIS -> L.t("Freies Set", "Open set")
        Session.TEST -> L.t("Max-Check", "Max check")
        else -> (s.planName ?: PlanStore.get(this).find(ex, s.planId)?.name).let { if (it == null) "Session" else "Session · $it" }
    }

    companion object {
        const val EXTRA_DAY = "day" // yyyymmdd
        const val EXTRA_EXERCISE = "exercise"
    }
}

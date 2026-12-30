package app.liegestuetze

import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.os.Bundle
import android.text.InputType
import android.view.Gravity
import android.view.View
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import app.liegestuetze.data.Exercise
import app.liegestuetze.data.Goals
import app.liegestuetze.data.Plan
import app.liegestuetze.data.Schedule
import app.liegestuetze.data.Session
import app.liegestuetze.data.SessionRepository
import app.liegestuetze.data.Settings
import app.liegestuetze.reminder.ReminderDialog
import app.liegestuetze.reminder.ReminderSettings
import app.liegestuetze.stats.Stats
import app.liegestuetze.stats.StatsActivity
import java.time.LocalDate
import java.util.Calendar
import kotlin.math.max
import kotlin.math.roundToInt

/** Startseite: heute (Ring), Peak/Ø/Gesamt, Ziele, Woche, Session starten und Kacheln. */
class MainActivity : Activity() {
    private lateinit var settings: Settings
    private lateinit var bell: TextView
    private lateinit var tabs: List<TextView>
    private lateinit var ring: RingView
    private lateinit var todayLine: TextView
    private lateinit var statsLine: TextView
    private lateinit var totalLine: TextView
    private lateinit var goalView: TextView
    private lateinit var week: LinearLayout
    private lateinit var startSub: TextView
    private lateinit var tileLogSub: TextView
    private lateinit var tilePlanSub: TextView
    private lateinit var tileMaxSub: TextView

    override fun onCreate(b: Bundle?) {
        Ui.init(this)
        super.onCreate(b)
        settings = Settings(this)

        val root = vertical().apply { pad(20, 18, 20, 24) }
        addHeader(root)
        addToday(root)
        addWeek(root)
        addStart(root)
        addTiles(root)
        setContentView(ScrollView(this).apply {
            isFillViewport = true
            addView(root)
        })
    }

    /** Name, Erinnerung, Einstellungen und Auswahl der Übung. */
    private fun addHeader(root: LinearLayout) {
        bell = roundButton("◔", L.t("Erinnerung", "Reminder")).onClick { ReminderDialog.show(this, ::refresh) }
        root.addView(horizontal().apply {
            addView(title("repz", 24, Ui.TEXT), weight())
            addView(bell, params(44, 44, left = 8))
            addView(roundButton("⚙", L.t("Einstellungen", "Settings")).onClick { open(SettingsActivity::class.java) }, params(44, 44, left = 6))
        })

        tabs = Exercise.all().map { ex ->
            pill(Exercise.shortName(ex)).apply { contentDescription = Exercise.name(ex) }.onClick {
                settings.setExercise(ex)
                refresh()
            }
        }
        root.addView(pillGroup().apply { tabs.forEach { addView(it, params(0, 40, 1f)) } }, fillWidth(0, 14))
    }

    /** Ring und Kennzahlen, darunter die Ziele (antippen = bearbeiten). */
    private fun addToday(root: LinearLayout) {
        ring = RingView(this)
        todayLine = title("", 20, Ui.TEXT)
        statsLine = label("", 13, Ui.MUTED)
        totalLine = label("", 13, Ui.MUTED)
        root.addView(card().apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            addView(ring, params(108, 108))
            addView(vertical().apply {
                pad(18, 0, 0, 0)
                addView(label(L.t("Heute", "Today"), 13, Ui.MUTED))
                addView(todayLine)
                addView(statsLine, fillWidth(0, 4))
                addView(totalLine)
            }, weight())
        }, fillWidth(0, 18))

        goalView = label("", 14, Ui.TEXT).apply {
            background = rounded(Ui.SURFACE, 18)
            pad(16, 12, 16, 12)
            minHeight = dp(48)
            gravity = Gravity.CENTER_VERTICAL
        }.onClick(::editGoals)
        root.addView(goalView, fillWidth(0, 10))
    }

    private fun addWeek(root: LinearLayout) {
        week = horizontal().apply { gravity = Gravity.BOTTOM }
        root.addView(card().apply {
            addView(label(L.t("Diese Woche", "This week"), 13, Ui.MUTED))
            addView(week, fillWidth(92, 10))
        }.onClick { open(StatsActivity::class.java) }, fillWidth(0, 10))
    }

    private fun addStart(root: LinearLayout) {
        startSub = label("", 13, Ui.ON_ACCENT)
        root.addView(horizontal().apply {
            background = rounded(Ui.ACCENT, 24)
            pad(22, 18, 18, 18)
            minimumHeight = dp(92)
            contentDescription = L.t("Session starten", "Start session")
            addView(vertical().apply {
                addView(title(L.t("Session starten", "Start session"), 22, Ui.ON_ACCENT))
                addView(startSub)
            }, weight())
            addView(title("→", 28, Ui.ON_ACCENT))
        }.onClick { Programs.startNext(this, settings) }, fillWidth(0, 14))
    }

    private fun addTiles(root: LinearLayout) {
        val row1 = horizontal()
        tile(row1, L.t("Freies Set", "Open set"), PracticeActivity::class.java, first = true).text = L.t("ohne Vorgabe", "no targets")
        tileLogSub = tile(row1, L.t("Logbuch", "Logbook"), StatsActivity::class.java, first = false)
        root.addView(row1, fillWidth(0, 10))
        val row2 = horizontal()
        tilePlanSub = tile(row2, "Plan", TrainingActivity::class.java, first = true)
        tileMaxSub = tile(row2, L.t("Max-Check", "Max check"), MaxTestActivity::class.java, first = false)
        root.addView(row2, fillWidth(0, 10))
    }

    /** Liefert die Unterzeile der Kachel. */
    private fun tile(row: LinearLayout, name: String, target: Class<out Activity>, first: Boolean): TextView {
        val sub = label("", 12, Ui.MUTED)
        row.addView(vertical().apply {
            gravity = Gravity.CENTER_VERTICAL
            background = rounded(Ui.SURFACE, 20).apply { setStroke(dp(1), Ui.LINE) }
            pad(16, 12, 12, 12)
            minimumHeight = dp(84)
            contentDescription = name
            addView(title(name, 16, Ui.TEXT, heavy = false))
            addView(sub)
        }.onClick { open(target) }, params(0, WRAP, 1f, left = if (first) 0 else 5, right = if (first) 5 else 0))
        return sub
    }

    private fun open(target: Class<out Activity>) = startActivity(Intent(this, target))

    override fun onResume() {
        super.onResume()
        refresh()
    }

    private fun refresh() {
        val ex = settings.exercise()
        Exercise.all().forEachIndexed { i, e -> tabs[i].stylePill(e == ex) }
        bell.alpha = if (ReminderSettings.load(this).enabled) 1f else 0.45f

        val sessions = Exercise.filter(SessionRepository.get(this).getSessions(), ex)
        val now = System.currentTimeMillis()
        val stats = Stats.compute(sessions, now)
        val today = Stats.pushupsToday(sessions, now)
        val plan = Programs.currentPlan(this, settings)
        val target = dailyTarget(ex, sessions, plan, today)
        ring.set(if (target > 0) today / target.toFloat() else 0f, plainValue(ex, today))
        todayLine.text = Exercise.value(ex, today) + L.t(" von ", " of ") + Exercise.value(ex, target)
        statsLine.text = "Peak ${Exercise.value(ex, stats.recordPerDay)}  ·  Ø ${Exercise.value(ex, stats.averagePerDay)}" + L.t(" pro Tag", " per day")
        totalLine.text = L.t("Gesamt ", "Total ") + if (Exercise.timed(ex)) Exercise.amount(ex, stats.total)
            else String.format(L.locale(), "%,d", stats.total) + " " + Exercise.name(ex)

        val next = if (Programs.testDue(this, settings)) L.t("Max-Check laut Plan", "Max check due") else "${plan.name}  ·  ${plan.targetsText()}"
        val day = Programs.dayStatus(this, settings)
        startSub.text = if (day.isEmpty()) next else "$next\n$day"
        val prog = Programs.active(this, settings)
        tilePlanSub.text = if (prog.standard()) "Level " + plan.name.replace("Level ", "") else prog.name
        val max = settings.maxReps(ex)
        tileMaxSub.text = if (max > 0) L.t("zuletzt ", "last ") + Exercise.value(ex, max) else L.t("noch keiner", "none yet")
        val c = Calendar.getInstance()
        val month = Stats.sum(Stats.monthStacked(sessions, c.get(Calendar.YEAR), c.get(Calendar.MONTH) + 1, 1f))
        tileLogSub.text = Exercise.value(ex, month.roundToInt()) + L.t(" diesen Monat", " this month")

        renderWeek(sessions)
        renderGoals(ex, sessions)
    }

    /** Tagesziel für den Ring: Bedarf pro Tag aus dem Monatsziel, sonst die Summe des aktuellen Levels. */
    private fun dailyTarget(ex: String, sessions: List<Session>, plan: Plan, doneToday: Int): Int {
        val goal = settings.monthGoal(ex)
        val perDay = if (goal > 0) Goals.month(sessions, goal, LocalDate.now()).perDay else 0
        return if (perDay > 0) perDay + doneToday else plan.total()
    }

    private fun renderWeek(sessions: List<Session>) {
        week.removeAllViews()
        val daily = Stats.dailyTotals(sessions)
        val today = LocalDate.now()
        val monday = today.minusDays(today.dayOfWeek.value - 1L)
        val days = List(7) { monday.plusDays(it.toLong()) }
        val values = days.map { daily[it.year * 10000 + it.monthValue * 100 + it.dayOfMonth] ?: 0 }
        val max = max(1, values.max())
        val planned = plannedDays(days.filter { it >= today }, sessions)
        val names = if (L.en()) DAYS_EN else DAYS_DE
        for ((i, day) in days.withIndex()) {
            val v = values[i]
            val isToday = day == today
            val isPlanned = day in planned
            val color = if (v == 0) Ui.LINE else if (isToday) Ui.ACCENT else Ui.ACCENT_MID
            val barHeight = if (v == 0) dp(4) else max(dp(6), dp(44) * v / max)
            val textColor = if (isPlanned) Ui.ACCENT_TEXT else if (isToday) Ui.TEXT else Ui.MUTED
            week.addView(vertical().apply {
                gravity = Gravity.CENTER_HORIZONTAL or Gravity.BOTTOM
                addView(View(context).apply { background = rounded(color, 6) }, LinearLayout.LayoutParams(MATCH, barHeight))
                addView(label(names[i] + if (isPlanned) "\n•" else "\n ", 11, textColor, isToday || isPlanned).apply { gravity = Gravity.CENTER },
                    fillWidth(0, 4))
            }, params(0, MATCH, 1f, left = 4, right = 4))
        }
    }

    /** Welche dieser Tage laut aktivem Plan Trainingstage sind. */
    private fun plannedDays(days: List<LocalDate>, sessions: List<Session>): Set<LocalDate> {
        val schedule = Programs.active(this, settings).schedule
        if (schedule.mode == Schedule.FREE) return emptySet()
        val trained = Schedule.trainedDays(sessions)
        val planned = mutableSetOf<LocalDate>()
        for (d in days) if (d !in trained && schedule.status(d, trained + planned) == Schedule.TRAIN) planned += d
        return planned
    }

    private fun renderGoals(ex: String, sessions: List<Session>) {
        val month = settings.monthGoal(ex)
        val year = settings.yearGoal(ex)
        val today = LocalDate.now()
        val lines = listOfNotNull(
            if (month > 0) goalText(ex, L.t("Monatsziel", "Month goal"), Goals.month(sessions, month, today)) else null,
            if (year > 0) goalText(ex, L.t("Jahresziel", "Year goal"), Goals.year(sessions, year, today)) else null,
        )
        goalView.text = if (lines.isEmpty()) L.t("+ Ziel setzen (Monat / Jahr)", "+ Set a goal (month / year)") else lines.joinToString("\n")
        goalView.setTextColor(if (lines.isEmpty()) Ui.ACCENT_TEXT else Ui.TEXT)
    }

    private fun goalText(ex: String, name: String, p: Goals.Progress): String {
        val line = "$name: ${Exercise.value(ex, p.done)} / ${Exercise.value(ex, p.goal)} (${p.percent()} %)"
        if (p.done >= p.goal) return line + L.t("  ✓ erreicht", "  ✓ reached")
        val d = p.delta()
        return line + "\n" + L.t("noch ", "") + Exercise.value(ex, p.perDay) + L.t(" pro Tag", " per day to go") + "  ·  " +
            if (d >= 0) "+" + Exercise.value(ex, d) + L.t(" vor Plan", " ahead") else "−" + Exercise.value(ex, -d) + L.t(" hinter Plan", " behind")
    }

    private fun editGoals() {
        val ex = settings.exercise()
        val unit = if (Exercise.timed(ex)) 60 else 1 // Planks: Eingabe in Minuten
        val none = if (unit > 1) L.t(" in Minuten (0 = keins)", " in minutes (0 = none)") else L.t(" (0 = keins)", " (0 = none)")
        val month = goalInput(settings.monthGoal(ex) / unit)
        val year = goalInput(settings.yearGoal(ex) / unit)
        AlertDialog.Builder(this)
            .setTitle(L.t("Ziele: ", "Goals: ") + Exercise.name(ex))
            .setView(vertical().apply {
                pad(20, 10, 20, 0)
                addView(label(L.t("Monatsziel", "Monthly goal") + none, 14, Ui.MUTED))
                addView(month)
                addView(label(L.t("Jahresziel", "Yearly goal") + none, 14, Ui.MUTED))
                addView(year)
            })
            .setPositiveButton(L.t("Speichern", "Save")) { _, _ ->
                settings.setGoals(ex, month.number().coerceIn(0, 1000000) * unit, year.number().coerceIn(0, 1000000) * unit)
                refresh()
            }
            .setNegativeButton(L.t("Abbrechen", "Cancel"), null)
            .show()
    }

    private fun goalInput(v: Int) = EditText(this).apply {
        inputType = InputType.TYPE_CLASS_NUMBER
        setText(if (v > 0) v.toString() else "")
        setTextColor(Ui.TEXT)
    }

    private companion object {
        val DAYS_DE = arrayOf("Mo", "Di", "Mi", "Do", "Fr", "Sa", "So")
        val DAYS_EN = arrayOf("Mo", "Tu", "We", "Th", "Fr", "Sa", "Su")
    }
}

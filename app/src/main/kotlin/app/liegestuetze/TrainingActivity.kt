package app.liegestuetze

import android.app.Activity
import android.content.Intent
import android.content.res.ColorStateList
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.TextView
import app.liegestuetze.data.Exercise
import app.liegestuetze.data.Plan
import app.liegestuetze.data.PlanStore
import app.liegestuetze.data.ProgramStore
import app.liegestuetze.data.Session
import app.liegestuetze.data.SessionRepository
import app.liegestuetze.data.Settings
import app.liegestuetze.data.day
import java.time.LocalDate

/** Trainingsübersicht: aktueller Pegel, Niveau-Punkte, Fortschritt, heutige Sätze. */
class TrainingActivity : Activity() {
    private lateinit var settings: Settings
    private lateinit var progName: TextView
    private lateinit var progInfo: TextView
    private lateinit var planName: TextView
    private lateinit var planTargets: TextView
    private lateinit var levelLabel: TextView
    private lateinit var dots: LinearLayout
    private lateinit var progressLabel: TextView
    private lateinit var progress: ProgressBar
    private lateinit var today: TextView
    private lateinit var todayTotal: TextView
    private lateinit var note: TextView
    private lateinit var start: Button
    private lateinit var pick: Button

    override fun onCreate(b: Bundle?) {
        Ui.init(this)
        super.onCreate(b)
        settings = Settings(this)
        progName = label("", 15, Ui.ACCENT_TEXT, true)
        progInfo = label("", 13, Ui.MUTED)
        planName = title("", 26, Ui.TEXT)
        planTargets = label("", 14, Ui.MUTED)
        levelLabel = label(L.t("Level 1 bis 8", "Levels 1 to 8"), 12, Ui.MUTED)
        dots = horizontal()
        progressLabel = label("", 13, Ui.MUTED)
        progress = ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal).apply {
            progressTintList = ColorStateList.valueOf(Ui.ACCENT)
            progressBackgroundTintList = ColorStateList.valueOf(Ui.LINE)
        }
        today = title("", 18, Ui.TEXT, heavy = false)
        todayTotal = title("", 22, Ui.ACCENT_TEXT)
        note = label("", 13, Ui.MUTED)
        start = primary(L.t("Session starten", "Start session"), 19).onClick { Programs.startNext(this, settings) }
        pick = secondary(L.t("Level wählen", "Choose level")).onClick { startActivity(Intent(this, LevelActivity::class.java)) }

        val card = card().apply {
            addView(horizontal().apply {
                addView(vertical().apply {
                    addView(progName)
                    addView(progInfo)
                }, weight())
                addView(label(L.t("Pläne ›", "Plans ›"), 15, Ui.ACCENT_TEXT, true).apply { pad(12, 6, 0, 6) }.onClick(::openPrograms))
            }.onClick(::openPrograms))
            addView(divider(), fillWidth(1, 12))
            addView(planName, fillWidth(0, 12))
            addView(planTargets, fillWidth(0, 4))
            addView(levelLabel, fillWidth(0, 18))
            addView(dots, fillWidth(0, 8))
            addView(progressLabel, fillWidth(0, 16))
            addView(progress, fillWidth(10, 8))
            addView(divider(), fillWidth(1, 18))
            addView(horizontal().apply {
                addView(label(L.t("Letzte Session heute", "Last session today"), 13, Ui.MUTED), weight())
                addView(label(L.t("Heute gesamt", "Today total"), 13, Ui.MUTED))
            }, fillWidth(0, 14))
            addView(horizontal().apply {
                addView(today, weight())
                addView(todayTotal)
            }, fillWidth(0, 4))
            addView(note, fillWidth(0, 10))
        }
        setContentView(vertical().apply {
            setBackgroundColor(Ui.BG)
            addView(topBar(L.t("Dein Plan · ", "Your plan · ") + Exercise.name(settings.exercise())))
            addView(card, params(MATCH, WRAP, left = 20, top = 12, right = 20))
            addView(View(context), params(MATCH, 0, 1f))
            addView(vertical().apply {
                pad(20, 0, 20, 28)
                addView(start, fillWidth(60, 0))
                addView(pick, fillWidth(56, 10))
            })
        })
    }

    private fun openPrograms() = startActivity(Intent(this, ProgramActivity::class.java))

    override fun onResume() {
        super.onResume()
        val ex = settings.exercise()
        val plan = Programs.currentPlan(this, settings)
        val prog = Programs.active(this, settings)
        val std = prog.standard()
        val test = Programs.testDue(this, settings)

        val day = Programs.dayStatus(this, settings)
        progName.text = prog.name + if (prog.goal > 0) L.t(" · Ziel ", " · goal ") + Exercise.value(ex, prog.goal) else ""
        progInfo.text = listOf(
            if (std) L.t("Steigt nach jeder geschafften Session eine Stufe", "Moves up a step after each completed session") else Programs.progressText(this, prog),
            L.t("Trainingstage: ", "Training days: ") + prog.schedule.describe(),
            day,
        ).filter { it.isNotEmpty() }.joinToString("\n")

        start.text = if (test) L.t("Max-Check starten", "Start max check") else L.t("Session starten", "Start session")
        pick.showIf(std)
        planName.text = if (test) L.t("Heute: Max-Check", "Today: max check") else plan.name
        planTargets.text = when {
            test && Exercise.timed(ex) -> L.t("Ein Plank, so lange wie möglich. Danach passt sich der Rest des Plans an.",
                "One plank, as long as you can. The rest of the plan adapts afterwards.")
            test -> L.t("Ein Set, so viele saubere Wiederholungen wie möglich. Danach passt sich der Rest des Plans an.",
                "One set, as many clean reps as possible. The rest of the plan adapts afterwards.")
            else -> L.t("Ziel: ", "Goal: ") + "${plan.targetsText()}  (${Exercise.value(ex, plan.total())})  ·  " +
                L.t("Pause ", "Rest ") + Plan.restText(plan.restSeconds) +
                if (settings.guided() && !Exercise.timed(ex)) "  ·  Tempo ${plan.tempoText()}" else ""
        }

        renderLevels(plan)
        if (!std && prog.steps.isNotEmpty()) {
            progress.showIf(true)
            progress.max = prog.steps.size
            progress.progress = ProgramStore.get(this).position(prog)
        }

        val sessions = Exercise.filter(SessionRepository.get(this).getSessions(), ex).filter { it.day() == LocalDate.now() }
        val last = sessions.filter { it.type == Session.TRAINING }.maxByOrNull { it.startedAt }
        today.text = if (last == null) "–" else last.sets.joinToString(" ") + Exercise.suffix(ex)
        todayTotal.text = Exercise.value(ex, sessions.sumOf { it.total() })
        note.text = when {
            plan.estimated -> L.t("Die Zielwerte dieses Levels sind geschätzt. Du kannst sie unter „Level wählen“ anpassen.",
                "This level's targets are estimated. You can adjust them under “Choose level”.")
            plan.modified -> L.t("Von dir angepasstes Level.", "Level modified by you.")
            else -> ""
        }
        note.showIf(note.text.isNotEmpty())
    }

    /** Level 1 bis 8 und die Stufe im Level, nur bei eingebauten Leveln. */
    private fun renderLevels(plan: Plan) {
        dots.removeAllViews()
        for (v in listOf(levelLabel, dots, progressLabel, progress)) v.showIf(plan.builtin())
        if (!plan.builtin()) return
        for (l in 1..PlanStore.LEVELS) {
            val (bg, fg) = when {
                l == plan.level -> Ui.ACCENT to Ui.ON_ACCENT
                l < plan.level -> Ui.ACCENT_SOFT to Ui.ACCENT_TEXT
                else -> Ui.BG to Ui.MUTED
            }
            dots.addView(title(l.toString(), 13, fg).apply {
                gravity = Gravity.CENTER
                background = rounded(bg, 10)
            }, params(0, 34, 1f, left = 2, right = 2))
        }
        progress.max = 3
        progress.progress = plan.step
        progressLabel.text = L.t("Stufe ${plan.step} von 3 in Level ${plan.level}", "Step ${plan.step} of 3 in level ${plan.level}")
    }
}

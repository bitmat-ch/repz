package app.liegestuetze

import android.app.Activity
import android.content.Context
import android.content.Intent
import app.liegestuetze.data.Exercise
import app.liegestuetze.data.Plan
import app.liegestuetze.data.PlanStore
import app.liegestuetze.data.Program
import app.liegestuetze.data.ProgramStore
import app.liegestuetze.data.Schedule
import app.liegestuetze.data.SessionRepository
import app.liegestuetze.data.Settings
import java.time.LocalDate
import kotlin.math.min

/** Verbindet den aktiven Trainingsplan mit Startseite, Session und Max-Check. */
internal object Programs {
    private const val PLAN_PREFIX = "PRG:"

    fun active(c: Context, s: Settings): Program = ProgramStore.get(c).active(s.exercise())

    /** Die Session, die als Nächstes dran ist: Einheit des eigenen Plans oder aktuelles Level. */
    fun currentPlan(c: Context, s: Settings): Plan {
        val ex = s.exercise()
        val store = PlanStore.get(c)
        return programPlan(c, active(c, s)) ?: store.find(ex, s.planId(ex)) ?: store.plans(ex)[0]
    }

    private fun programPlan(c: Context, prog: Program): Plan? {
        if (prog.standard() || prog.steps.isEmpty()) return null
        var idx = min(ProgramStore.get(c).position(prog), prog.steps.size - 1)
        // Bei einem Max-Check oder am Planende die letzte normale Einheit davor verwenden.
        while (idx > 0 && prog.steps[idx].test) idx--
        return if (prog.steps[idx].test) null else PlanStore.get(c).find(prog.exercise, "$PLAN_PREFIX${prog.id}:$idx")
    }

    /** true, wenn als Nächstes ein Max-Check des Plans dran ist. */
    fun testDue(c: Context, s: Settings): Boolean {
        val prog = active(c, s)
        return !prog.standard() && ProgramStore.get(c).current(prog)?.test == true
    }

    /** Öffnet die nächste Einheit: Session oder Max-Check. */
    fun startNext(a: Activity, s: Settings) =
        a.startActivity(Intent(a, if (testDue(a, s)) MaxTestActivity::class.java else WorkoutActivity::class.java))

    /** Kurze Zeile: heute Trainingstag/Ruhetag und nächster Trainingstag. Leer bei Plan ohne feste Tage. */
    fun dayStatus(c: Context, s: Settings): String {
        val schedule = active(c, s).schedule
        if (schedule.mode == Schedule.FREE) return ""
        val today = LocalDate.now()
        val trained = Schedule.trainedDays(Exercise.filter(SessionRepository.get(c).getSessions(), s.exercise()))
        val status = schedule.status(today, trained)
        val head = when {
            today in trained -> L.t("Heute erledigt", "Done today")
            status == Schedule.TRAIN -> return L.t("Heute ist Trainingstag", "Today is a training day")
            status != Schedule.DONE -> L.t("Heute Ruhetag", "Rest day today")
            schedule.mode == Schedule.PER_WEEK -> L.t("Wochensoll erfüllt", "Weekly target met")
            else -> L.t("Monatssoll erfüllt", "Monthly target met")
        }
        val next = schedule.nextTrainingDay(today, trained) ?: return head
        return head + L.t(" · nächste Session ", " · next session ") + Schedule.dayLabel(next, today)
    }

    /** Fortschritt im eigenen Plan, z. B. "Einheit 4 von 36 · Woche 2 von 12". */
    fun progressText(c: Context, prog: Program): String {
        val pos = ProgramStore.get(c).position(prog)
        val n = prog.steps.size
        if (pos >= n) return L.t("Plan abgeschlossen", "Plan completed")
        val week = prog.steps[pos].week
        return L.t("Einheit ${pos + 1} von $n · Woche $week von ${prog.weeks()}", "Unit ${pos + 1} of $n · week $week of ${prog.weeks()}")
    }

    /** Nach einer Session im eigenen Plan weiterschalten; liefert den Text für das Ergebnis oder null (kein Plan). */
    fun afterSession(c: Context, plan: Plan, met: Boolean): String? {
        if (!plan.id.startsWith(PLAN_PREFIX)) return null
        val ps = ProgramStore.get(c)
        val prog = ps.find(plan.exercise, plan.id.removePrefix(PLAN_PREFIX).substringBeforeLast(':')) ?: return null
        val moved = ps.afterSession(prog, met)
        val head = when {
            met -> L.t("Alle Ziele geschafft! ", "All goals reached! ")
            moved -> L.t("Nicht alle Ziele erreicht, weiter im Plan. ", "Not all goals reached, moving on in the plan. ")
            else -> L.t("Nicht alle Ziele erreicht. Die Einheit wird wiederholt. ", "Not all goals reached. The unit will be repeated. ")
        }
        val next = ps.current(prog)
            ?: return head + L.t("Der Plan ist abgeschlossen. Mach einen Max-Check!", "The plan is complete. Do a max check!")
        return head + L.t("Nächstes Mal: ", "Next time: ") + next.kindName() + if (next.test) "" else " " + next.targetsText(plan.exercise)
    }
}

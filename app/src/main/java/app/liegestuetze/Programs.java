package app.liegestuetze;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;

import java.time.LocalDate;
import java.util.List;
import java.util.Set;

import app.liegestuetze.data.Exercise;
import app.liegestuetze.data.Plan;
import app.liegestuetze.data.PlanStore;
import app.liegestuetze.data.Program;
import app.liegestuetze.data.ProgramStore;
import app.liegestuetze.data.Schedule;
import app.liegestuetze.data.Session;
import app.liegestuetze.data.SessionRepository;
import app.liegestuetze.data.Settings;

/** Verbindet den aktiven Trainingsplan mit Startseite, Session und Max-Check. */
final class Programs {
    static final String PLAN_PREFIX = "PRG:";

    static Program active(Context c, Settings s) { return ProgramStore.get(c).active(s.exercise()); }

    /** Die Session, die als Nächstes dran ist: Einheit des eigenen Plans oder aktuelles Level. */
    static Plan currentPlan(Context c, Settings s) {
        String ex = s.exercise();
        ProgramStore ps = ProgramStore.get(c);
        Program prog = ps.active(ex);
        if (!prog.standard() && !prog.steps.isEmpty()) {
            int pos = ps.position(prog);
            int idx = Math.min(pos, prog.steps.size() - 1);
            // Bei einem Max-Check oder am Planende die letzte normale Einheit davor verwenden.
            while (idx > 0 && prog.steps.get(idx).test) idx--;
            Program.Step st = prog.steps.get(idx);
            if (!st.test) {
                Plan p = stepPlan(c, prog, idx);
                if (p != null) return p;
            }
        }
        PlanStore store = PlanStore.get(c);
        Plan p = store.find(ex, s.planId(ex));
        if (p == null) p = store.plans(ex).get(0);
        return p;
    }

    static Plan stepPlan(Context c, Program prog, int idx) {
        return PlanStore.get(c).find(prog.exercise, PLAN_PREFIX + prog.id + ":" + idx);
    }

    /** true, wenn als Nächstes ein Max-Check des Plans dran ist. */
    static boolean testDue(Context c, Settings s) {
        Program prog = active(c, s);
        if (prog.standard()) return false;
        Program.Step st = ProgramStore.get(c).current(prog);
        return st != null && st.test;
    }

    /** Öffnet die nächste Einheit: Session oder Max-Check. */
    static void startNext(Activity a, Settings s) {
        a.startActivity(new Intent(a, testDue(a, s) ? MaxTestActivity.class : WorkoutActivity.class));
    }

    static Set<LocalDate> trained(Context c, String ex) {
        List<Session> sessions = Exercise.filter(SessionRepository.get(c).getSessions(), ex);
        return Schedule.trainedDays(sessions);
    }

    /** Kurze Zeile: heute Trainingstag/Ruhetag und nächster Trainingstag. Leer bei Plan ohne feste Tage. */
    static String dayStatus(Context c, Settings s) {
        Program prog = active(c, s);
        Schedule sch = prog.schedule;
        if (sch.mode == Schedule.FREE) return "";
        LocalDate today = LocalDate.now();
        Set<LocalDate> tr = trained(c, s.exercise());
        if (tr.contains(today)) {
            LocalDate n = sch.nextTrainingDay(today, tr);
            return L.t("Heute erledigt", "Done today") + (n != null ? L.t(" · nächste Session ", " · next session ") + Schedule.dayLabel(n, today) : "");
        }
        int st = sch.status(today, tr);
        if (st == Schedule.TRAIN) return L.t("Heute ist Trainingstag", "Today is a training day");
        LocalDate n = sch.nextTrainingDay(today, tr);
        String next = n != null ? L.t(" · nächste Session ", " · next session ") + Schedule.dayLabel(n, today) : "";
        if (st == Schedule.DONE) {
            return (sch.mode == Schedule.PER_WEEK ? L.t("Wochensoll erfüllt", "Weekly target met") : L.t("Monatssoll erfüllt", "Monthly target met")) + next;
        }
        return L.t("Heute Ruhetag", "Rest day today") + next;
    }

    /** Fortschritt im eigenen Plan, z. B. "Einheit 4 von 36 · Woche 2 von 12". */
    static String progressText(Context c, Program prog) {
        int pos = ProgramStore.get(c).position(prog);
        int n = prog.steps.size();
        if (pos >= n) return L.t("Plan abgeschlossen", "Plan completed");
        Program.Step st = prog.steps.get(pos);
        return L.t("Einheit " + (pos + 1) + " von " + n + " · Woche " + st.week + " von " + prog.weeks(),
                "Unit " + (pos + 1) + " of " + n + " · week " + st.week + " of " + prog.weeks());
    }

    /** Nach einer Session im eigenen Plan weiterschalten; liefert den Text für das Ergebnis oder null (kein Plan). */
    static String afterSession(Context c, Plan plan, boolean met) {
        if (!plan.id.startsWith(PLAN_PREFIX)) return null;
        ProgramStore ps = ProgramStore.get(c);
        Program prog = ps.find(plan.exercise, plan.id.substring(PLAN_PREFIX.length(), plan.id.lastIndexOf(':')));
        if (prog == null) return null;
        boolean moved = ps.afterSession(prog, met);
        String head = met ? L.t("Alle Ziele geschafft! ", "All goals reached! ")
                : moved ? L.t("Nicht alle Ziele erreicht, weiter im Plan. ", "Not all goals reached, moving on in the plan. ")
                : L.t("Nicht alle Ziele erreicht. Die Einheit wird wiederholt. ", "Not all goals reached. The unit will be repeated. ");
        Program.Step next = ps.current(prog);
        if (next == null) return head + L.t("Der Plan ist abgeschlossen. Mach einen Max-Check!", "The plan is complete. Do a max check!");
        return head + L.t("Nächstes Mal: ", "Next time: ") + next.kindName() + (next.test ? "" : " " + next.targetsText(plan.exercise));
    }

    private Programs() {}
}

package app.liegestuetze.data;

import java.util.ArrayList;
import java.util.List;

import app.liegestuetze.L;

/**
 * Schlägt einen Trainingsplan aus aktuellem Maximum (am Stück), Ziel und Trainingstagen vor.
 *
 * Faustregeln aus der Recherche (Dez. 2026):
 * - Trainingssets bei ca. 30 bis 75 % vom Maximum, letztes Set "so viele wie möglich"
 *   (hundredpushups.com: 3 Tage/Woche, Tag 1 5 Sets 60 s, Tag 2/3 mehr Sets 45 s; Test alle 2 Wochen).
 * - Nicht ständig bis zum Versagen, Volumen langsam steigern, Maximum höchstens alle 2 bis 4 Wochen testen
 *   (USMC "Secret to pull-ups": Sets unter 50 % vom Maximum, Test max. 1× im Monat;
 *   StrongFirst: 2-Wochen-Blöcke, dann neu testen und neu berechnen).
 * - Wechsel der Reize über die Woche: Stufen-, Volumen-, Pyramiden- und Kraft-Tag (Armstrong-Programm, USMC).
 * - 2 bis 3 Tage pro Woche reichen für Kraft- und Muskelzuwachs (Kikuchi & Nakazato 2017, PMC5812864:
 *   Liegestütze 2×/Woche, 3 Sets bis Versagen, 8 Wochen ≈ Bankdrücken bei 40 % 1RM).
 * - Jede 4. Woche leichter (ca. 70 % Volumen) zur Erholung, danach Max-Check.
 *
 * ANNAHME (Schätzung, keine Studienwerte): Zuwachs des Maximums pro Woche bei 3 Trainingstagen
 * 10 % (Max unter 15), 8 % (unter 30), 6 % (unter 50), 4 % darüber; Klimmzüge × 0,75, Sit-ups wie Liegestütze;
 * Planks mit den Grenzen 45, 90 und 150 s, mindestens +5 s pro Woche, auf 5 s gerundet;
 * 1-2 Tage × 0,7, 4 Tage × 1,1, 5+ Tage × 1,2. Max-Checks im Plan passen den Rest an.
 */
public final class ProgramGenerator {
    /** Stil 0 = gemischt (empfohlen), 1..5 = nur eine Vorlage aus {@link Presets} (Index stil-1). */
    public static final int STYLES = 6;
    public static final int MAX_WEEKS = 26;

    public static String[] styleNames() {
        String[] p = Presets.names();
        String[] out = new String[p.length + 1];
        out[0] = L.t("Gemischt: Stufen, Volumen, Pyramide, Kraft (empfohlen)", "Mixed: steps, volume, pyramid, strength (recommended)");
        System.arraycopy(p, 0, out, 1, p.length);
        return out;
    }

    public static String styleDescription(int style) {
        if (style == 0) {
            return L.t("Wechselt über die Woche zwischen Stufen-, Volumen-, Pyramiden- und Kraft-Tag. Jede 4. Woche leichter, danach Max-Check. Die Werte wachsen von Woche zu Woche bis zum Ziel.",
                    "Rotates through step, volume, pyramid and strength days. Every 4th week is lighter, followed by a max check. Values grow week by week toward your goal.");
        }
        return Presets.descriptions()[style - 1];
    }

    /** Geschätzter Zuwachs des Maximums pro Woche. */
    public static double weeklyGain(int max, String exercise, int perWeek) {
        double m = Exercise.timed(exercise) ? max / 3.0 : max; // 3 s Plank ≈ 1 Liegestütz
        double r = m < 15 ? 0.10 : m < 30 ? 0.08 : m < 50 ? 0.06 : 0.04;
        if (Exercise.PULLUP.equals(exercise)) r *= 0.75;
        if (perWeek <= 2) r *= 0.7;
        else if (perWeek == 4) r *= 1.1;
        else if (perWeek >= 5) r *= 1.2;
        return r;
    }

    /** Mindestzuwachs des Maximums pro Woche. */
    private static double minGain(String exercise) { return Exercise.PULLUP.equals(exercise) ? 0.34 : Exercise.step(exercise); }

    /** Geschätzte Wochen bis zum Ziel, ohne Obergrenze (inkl. leichter Wochen). */
    public static int weeksToGoal(int max, int goal, String exercise, int perWeek) {
        max = Math.max(1, max);
        if (goal <= max) return 1;
        double r = weeklyGain(max, exercise, perWeek);
        int build = 0;
        double e = max;
        while (e < goal && build < 400) {
            // mindestens eine Wiederholung (Planks: 5 s) pro Woche mehr, sonst dauern kleine Maxima ewig
            e = Math.max(e * (1 + r), e + minGain(exercise));
            build++;
        }
        return build + build / 3; // nach je 3 Aufbauwochen eine leichtere Woche
    }

    /** Rotation der Session-Arten je nach Trainingstagen pro Woche (Index in Presets). */
    static int[] rotation(int perWeek) {
        switch (perWeek) {
            case 1: return new int[]{0};
            case 2: return new int[]{0, 2};
            case 3: return new int[]{0, 2, 1};
            case 4: return new int[]{0, 2, 3, 1};
            case 5: return new int[]{0, 1, 2, 3, 2};
            case 6: return new int[]{0, 1, 2, 3, 2, 1};
            default: return new int[]{0, 1, 2, 3, 2, 1, 2};
        }
    }

    public static Program generate(String id, String exercise, int max, int goal, int style, Schedule schedule, String name) {
        max = Math.max(1, max);
        if (goal <= max) goal = max + Math.max(1, Math.round(max * 0.2f));
        int perWeek = schedule.perWeek();
        double r = weeklyGain(max, exercise, perWeek);
        int weeks = Math.min(MAX_WEEKS, Math.max(2, weeksToGoal(max, goal, exercise, perWeek)));
        int[] rot = rotation(perWeek);
        // Bei 5+ Tagen pro Woche etwas weniger Volumen je Session.
        double vol = perWeek >= 5 ? 0.85 : 1.0;
        double minStep = minGain(exercise);

        List<Program.Step> steps = new ArrayList<Program.Step>();
        double e = max;
        for (int w = 1; w <= weeks; w++) {
            boolean last = w == weeks;
            boolean light = !last && w % 4 == 0;
            double startE = e;
            double endE = light ? e : Math.max(e * (1 + r), e + minStep);
            for (int i = 0; i < perWeek; i++) {
                // Kein Max-Check in der leichten Woche direkt vor der letzten Woche (die endet ohnehin mit einem).
                boolean testNow = i == perWeek - 1 && (last || (light && w + 1 < weeks));
                if (testNow) {
                    steps.add(Program.Step.maxCheck(w, (int) Math.round(Math.min(goal, startE))));
                    continue;
                }
                double cur = startE + (endE - startE) * i / perWeek;
                int kind = style == 0 ? rot[i % rot.length] : style - 1;
                double f = light ? 0.7 : 1.0;
                int base = Math.max(1, (int) Math.round(cur * vol));
                Presets.Result pr = Presets.build(kind, base, exercise);
                int[] t = pr.targets.clone();
                if (f != 1.0) for (int k = 0; k < t.length; k++) t[k] = Exercise.round(exercise, t[k] * f);
                steps.add(new Program.Step(w, t, pr.rest, pr.open && !light, false, kind, (int) Math.round(cur)));
            }
            e = endE;
        }
        // Ein Plan mit nur einer Einheit pro Woche endet trotzdem mit einem Max-Check.
        if (steps.isEmpty() || !steps.get(steps.size() - 1).test) steps.add(Program.Step.maxCheck(weeks, goal));
        return new Program(id, exercise, name, schedule, steps, goal, max, true);
    }

    /** Erwartetes Maximum am Ende des Plans (Etappenziel, wenn das Ziel länger als MAX_WEEKS braucht). */
    public static int reachable(Program p) {
        int best = 0;
        for (Program.Step s : p.steps) best = Math.max(best, s.expect);
        return best;
    }

    private ProgramGenerator() {}
}

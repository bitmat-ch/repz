package app.liegestuetze.data;

/**
 * Vorlagen für eigene Pegel, berechnet aus dem Maximaltest (Wiederholungen am Stück).
 * Quellen der Faustregeln: hundredpushups.com (5 Sätze, 60 s, letzter Satz "mindestens"),
 * StrongFirst (Grease the Groove: Sätze à 50 % vom Maximum, >= 10 min Pause;
 * viele kleine Sätze à ca. 30 % im Minutentakt), Pull-up Training Guide des US Marine Corps
 * (Trainingssatz 1/4 bis 1/3 vom Maximum, Pyramiden mit kurzen Pausen, Gerade Sätze ca. 1 min Pause).
 */
public final class Presets {
    public static String[] names() { return app.liegestuetze.L.en() ? NAMES_EN : NAMES; }

    /** Kurznamen der Vorlagen, für die Einheiten eines Trainingsplans. */
    public static final String[] SHORT_DE = {"Stufen", "Pyramide", "Volumen", "Kraft", "Grease the Groove"};
    private static final String[] SHORT_EN = {"Steps", "Pyramid", "Volume", "Strength", "Grease the groove"};

    public static String shortName(int i) { return app.liegestuetze.L.en() ? SHORT_EN[i] : SHORT_DE[i]; }

    public static String[] descriptions() { return app.liegestuetze.L.en() ? DESCRIPTIONS_EN : DESCRIPTIONS; }

    private static final String[] NAMES_EN = {
            "Step plan: 5 sets, last set open",
            "Pyramid: up and back down",
            "Volume: 10 sets every minute",
            "Strength: 4 heavy sets",
            "Grease the groove: through the day",
    };

    private static final String[] DESCRIPTIONS_EN = {
            "Like the hundred push-ups program: 5 sets at 50 to 75 % of your max, the last one as many as possible. 60 s rest, 3 days a week.",
            "Count up to about a third of your max and back down. Short rests (20 to 30 s), lots of volume without failure.",
            "10 small sets at about 30 % of your max, one per minute. Good for technique and endurance.",
            "4 sets at 55 to 65 % of your max, the last one as many as possible. 90 s rest (pull-ups 2 min). For strength and muscle.",
            "5 sets at 50 % of your max with 15 min rest, e.g. spread over the workday. Never to failure.",
    };

    public static final String[] NAMES = {
            "Stufenplan: 5 Sets, letztes Set offen",
            "Pyramide: hoch und wieder runter",
            "Volumen: 10 Sets im Minutentakt",
            "Kraft: 4 schwere Sets",
            "Grease the Groove: über den Tag",
    };

    public static final String[] DESCRIPTIONS = {
            "Wie das 100-Pushups-Programm: 5 Sets um 50 bis 75 % vom Maximum, das letzte so viele wie möglich. 60 s Pause, 3 Tage pro Woche.",
            "Hochzählen bis etwa ein Drittel vom Maximum und wieder runter. Kurze Pausen (20 bis 30 s), viel Volumen ohne Muskelversagen.",
            "10 kleine Sets à ca. 30 % vom Maximum, jede Minute eines. Gut für Technik und Ausdauer.",
            "4 Sets bei 55 bis 65 % vom Maximum, das letzte so viele wie möglich. 90 s Pause (Klimmzüge 2 min). Für Kraft und Muskelaufbau.",
            "5 Sets à 50 % vom Maximum mit 15 min Pause, z. B. verteilt über den Arbeitstag. Nie bis zum Versagen.",
    };

    public static final class Result {
        public final int[] targets;
        public final int rest;
        public final boolean open;

        Result(int[] t, int rest, boolean open) { this.targets = t; this.rest = rest; this.open = open; }
    }

    private static int pct(String ex, int max, double f) { return Exercise.round(ex, max * f); }

    public static Result build(int preset, int max, String exercise) {
        boolean pull = Exercise.PULLUP.equals(exercise);
        max = Math.max(1, max);
        switch (preset) {
            case 0:
                return new Result(new int[]{pct(exercise, max, 0.7), pct(exercise, max, 0.75), pct(exercise, max, 0.5), pct(exercise, max, 0.5), pct(exercise, max, 0.6)},
                        pull ? 90 : 60, true);
            case 1: {
                int unit = Exercise.step(exercise);
                int peak = Math.max(2 * unit, pct(exercise, max, 0.34));
                int stepSize = Math.max(1, (int) Math.ceil(peak / 5.0 / unit)) * unit;
                java.util.List<Integer> l = new java.util.ArrayList<Integer>();
                for (int v = stepSize; v < peak; v += stepSize) l.add(v);
                l.add(peak);
                for (int i = l.size() - 2; i >= 0; i--) l.add(l.get(i));
                int[] t = new int[l.size()];
                for (int i = 0; i < t.length; i++) t[i] = l.get(i);
                return new Result(t, pull ? 20 : 30, false);
            }
            case 2: {
                int[] t = new int[10];
                for (int i = 0; i < t.length; i++) t[i] = pct(exercise, max, 0.3);
                return new Result(t, pull ? 45 : 40, false);
            }
            case 3:
                return new Result(new int[]{pct(exercise, max, 0.65), pct(exercise, max, 0.6), pct(exercise, max, 0.55), pct(exercise, max, 0.55)}, pull ? 120 : 90, true);
            default: {
                int[] t = new int[5];
                for (int i = 0; i < t.length; i++) t[i] = pct(exercise, max, 0.5);
                return new Result(t, 15 * 60, false);
            }
        }
    }

    private Presets() {}
}

package app.liegestuetze.data;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

/**
 * Ein Pegel (Trainingsplan): beliebig viele Sätze mit Zielwerten, eine Pause zwischen den Sätzen.
 * Eingebaute Pegel haben Niveau/Stufe/Schwierigkeit; eigene Pegel nicht (level = 0).
 */
public final class Plan {
    public static final String[] DIFF_KEY = {"E", "N", "H"};
    public static final String[] DIFF_NAME = {"Basis", "Plus", "Max"};

    public static String diffName(int d) {
        return app.liegestuetze.L.en() ? new String[]{"Base", "Plus", "Max"}[d] : DIFF_NAME[d];
    }

    public final String id;
    public final String exercise;
    public final String name;
    public final int[] targets;
    public final int restSeconds;
    public final boolean lastSetOpen;  // letzter Satz "mindestens", nach oben offen
    public final int level, step, difficulty; // nur eingebaut, sonst 0
    public final boolean estimated;    // Zielwerte geschätzt (nicht aus der alten App)
    public final boolean modified;     // eingebauter Pegel, vom Nutzer geändert
    /** Tempo für den geführten Modus in Sekunden: {runter, unten halten, hoch, oben halten}. */
    public final int[] tempo;

    public Plan(String id, String exercise, String name, int[] targets, int restSeconds, boolean lastSetOpen,
                int level, int step, int difficulty, boolean estimated, boolean modified) {
        this(id, exercise, name, targets, restSeconds, lastSetOpen, level, step, difficulty, estimated, modified,
                defaultTempo(exercise, level));
    }

    public Plan(String id, String exercise, String name, int[] targets, int restSeconds, boolean lastSetOpen,
                int level, int step, int difficulty, boolean estimated, boolean modified, int[] tempo) {
        this.tempo = tempo == null || tempo.length != 4 ? defaultTempo(exercise, level) : tempo;
        this.id = id;
        this.exercise = exercise;
        this.name = name;
        this.targets = targets;
        this.restSeconds = restSeconds;
        this.lastSetOpen = lastSetOpen;
        this.level = level;
        this.step = step;
        this.difficulty = difficulty;
        this.estimated = estimated;
        this.modified = modified;
    }

    public boolean builtin() { return level > 0; }

    public boolean custom() { return level == 0; }

    public Plan withValues(String newName, int[] t, int rest, boolean open, boolean mod) {
        return new Plan(id, exercise, newName, t, rest, open, level, step, difficulty, estimated && !mod, mod, tempo);
    }

    public Plan withTempo(int[] newTempo, boolean mod) {
        return new Plan(id, exercise, name, targets, restSeconds, lastSetOpen, level, step, difficulty,
                estimated && !mod, mod, newTempo);
    }

    /**
     * Standard-Tempo für den geführten Modus {runter, unten, hoch, oben} in Sekunden.
     * Grundlage: Übersichtsarbeit zu Bewegungstempo im Krafttraining (Wilk et al. 2021, PMC8310485):
     * langsameres Absenken + zügiges Hochdrücken ist am günstigsten; Spannungsdauer je Satz
     * ca. 20-40 s (Kraft/Aufbau) bzw. 40-70 s (Muskelaufbau).
     * Liegestütze: Niveau 1-3 (Sätze ~5-15 Wdh.) 3-1-1-0 = 5 s/Wdh. für saubere Technik,
     * Niveau 4-6 (~10-25 Wdh.) 2-0-1-0 = 3 s/Wdh., Niveau 7-8 (~20-50 Wdh.) 1-0-1-0 = 2 s/Wdh. (Ausdauer).
     * Klimmzüge: 2 s ablassen, 0 s unten, 1 s hoch, 1 s oben halten (Kinn über der Stange).
     * Sit-ups: 1 s hoch, 2 s abrollen.
     * Eigene Pegel (level 0): 2-0-1-0.
     */
    public static int[] defaultTempo(String exercise, int level) {
        if (Exercise.PULLUP.equals(exercise)) return new int[]{2, 0, 1, 1};
        if (Exercise.SITUP.equals(exercise)) return new int[]{2, 0, 1, 0};
        if (level >= 1 && level <= 3) return new int[]{3, 1, 1, 0};
        if (level >= 7) return new int[]{1, 0, 1, 0};
        return new int[]{2, 0, 1, 0};
    }

    public String tempoText() { return tempo[0] + "-" + tempo[1] + "-" + tempo[2] + "-" + tempo[3]; }

    public String targetsText() {
        StringBuilder b = new StringBuilder();
        for (int i = 0; i < targets.length; i++) {
            if (i > 0) b.append('-');
            b.append(targets[i]);
        }
        if (lastSetOpen && targets.length > 0) b.append('+');
        return b.append(Exercise.suffix(exercise)).toString();
    }

    public int total() {
        int t = 0;
        for (int v : targets) t += v;
        return t;
    }

    public static String restText(int secs) {
        if (secs < 60) return secs + " s";
        if (secs % 60 == 0) return (secs / 60) + " min";
        return (secs / 60) + ":" + String.format(java.util.Locale.GERMANY, "%02d", secs % 60) + " min";
    }

    JSONObject toJson() throws JSONException {
        JSONObject o = new JSONObject();
        o.put("id", id);
        o.put("exercise", exercise);
        o.put("name", name);
        JSONArray a = new JSONArray();
        for (int v : targets) a.put(v);
        o.put("targets", a);
        o.put("rest", restSeconds);
        o.put("open", lastSetOpen);
        JSONArray tp = new JSONArray();
        for (int v : tempo) tp.put(v);
        o.put("tempo", tp);
        return o;
    }

    static int[] tempoFrom(JSONObject o) {
        JSONArray a = o.optJSONArray("tempo");
        if (a == null || a.length() != 4) return null;
        int[] t = new int[4];
        for (int i = 0; i < 4; i++) t[i] = Math.max(0, a.optInt(i));
        return t;
    }

    static int[] targetsFrom(JSONObject o) {
        JSONArray a = o.optJSONArray("targets");
        if (a == null) return new int[0];
        int[] t = new int[a.length()];
        for (int i = 0; i < t.length; i++) t[i] = a.optInt(i);
        return t;
    }
}

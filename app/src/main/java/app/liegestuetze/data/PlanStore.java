package app.liegestuetze.data;

import android.content.Context;
import android.content.SharedPreferences;
import android.util.Log;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

/**
 * Alle Pegel je Übung: eingebaute Niveaus (mit optionalen Änderungen des Nutzers) und eigene Pegel.
 * Liegestütze: 8 Niveaus x 3 Stufen x 3 Schwierigkeiten, Werte aus der alten App.
 * Pausen: Stufe x-1 = 60 s, x-2 = 90 s, x-3 = 120 s.
 */
public final class PlanStore {
    /** Liegestütze, Reihenfolge: Niveau 1-1 E, N, H, 1-2 E, N, H, ... 8-3 H (aus der alten App). */
    private static final int[][] PUSHUP_LEVELS = {
            {2, 2, 2, 2, 3}, {6, 6, 5, 4, 5}, {9, 9, 8, 6, 7},
            {4, 3, 2, 2, 4}, {8, 8, 6, 5, 7}, {11, 11, 9, 9, 10},
            {5, 4, 4, 3, 5}, {9, 8, 8, 5, 9}, {14, 12, 10, 10, 14},
            {4, 5, 4, 4, 5}, {8, 7, 5, 4, 6}, {11, 11, 8, 6, 9},
            {6, 5, 3, 4, 6}, {10, 8, 6, 7, 9}, {12, 12, 10, 10, 12},
            {5, 6, 4, 5, 6}, {9, 9, 7, 7, 9}, {14, 14, 11, 11, 10},
            {9, 8, 10, 8, 10}, {14, 10, 9, 11, 8}, {16, 14, 12, 11, 13},
            {13, 10, 11, 11, 10}, {15, 15, 13, 13, 10}, {18, 15, 14, 13, 17},
            {15, 11, 14, 10, 11}, {20, 14, 14, 12, 18}, {21, 15, 16, 14, 20},
            {14, 11, 11, 9, 13}, {14, 12, 14, 12, 15}, {20, 16, 18, 15, 22},
            {14, 12, 12, 10, 13}, {20, 12, 14, 13, 16}, {22, 18, 17, 16, 23},
            {18, 11, 13, 12, 13}, {20, 17, 14, 15, 19}, {25, 19, 18, 18, 24},
            {21, 18, 14, 13, 19}, {22, 21, 16, 20, 22}, {26, 22, 18, 21, 25},
            {18, 11, 13, 12, 13}, {13, 12, 10, 8, 28}, {15, 14, 12, 10, 32},
            {14, 11, 11, 9, 13}, {10, 10, 8, 7, 28}, {14, 12, 10, 8, 33},
            {25, 21, 20, 18, 25}, {29, 25, 21, 20, 30}, {34, 26, 24, 21, 32},
            {13, 12, 10, 8, 28}, {15, 14, 12, 10, 33}, {16, 14, 11, 10, 36},
            {10, 10, 8, 7, 28}, {14, 12, 10, 8, 33}, {14, 12, 10, 8, 36},
            {30, 21, 26, 18, 25}, {34, 25, 21, 25, 35}, {41, 26, 33, 25, 35},
            {25, 14, 10, 8, 23}, {13, 14, 11, 10, 33}, {20, 18, 11, 10, 28},
            {19, 12, 10, 8, 28}, {14, 12, 10, 8, 30}, {14, 12, 10, 18, 36},
            {36, 28, 25, 24, 33}, {46, 36, 32, 34, 46}, {52, 41, 38, 36, 52},
            {18, 16, 13, 11, 38}, {21, 18, 18, 14, 46}, {26, 21, 21, 18, 52},
            {20, 17, 15, 14, 42}, {23, 20, 20, 16, 50}, {27, 23, 23, 20, 56},
    };

    /** ANNAHME: Sit-up-Niveaus = Liegestütz-Niveaus x 1,0. Geschätzt, frei änderbar. */
    private static final double SITUP_FACTOR = 1.0;

    /** ANNAHME: Plank-Niveaus = Liegestütz-Niveaus x 3 Sekunden, auf 5 s gerundet, mind. 10 s. */
    private static final double PLANK_FACTOR = 3.0;
    private static final int PLANK_MIN = 10;

    /** ANNAHME: Klimmzug-Niveaus = Liegestütz-Niveaus x 0,35 (mind. 1). Geschätzt, frei änderbar. */
    private static final double PULLUP_FACTOR = 0.35;

    public static final int LEVELS = 8;
    public static final int PER_LEVEL = 9;

    private static PlanStore instance;

    public static synchronized PlanStore get(Context c) {
        if (instance == null) instance = new PlanStore(c.getApplicationContext());
        return instance;
    }

    private final SharedPreferences prefs;
    private final Context ctx;

    private PlanStore(Context c) {
        ctx = c;
        prefs = c.getSharedPreferences("plans", Context.MODE_PRIVATE);
    }

    public static int restForStep(int step) { return step == 1 ? 60 : step == 2 ? 90 : 120; }

    private static String prefix(String ex) { return Exercise.PULLUP.equals(ex) ? "Z:" : Exercise.SITUP.equals(ex) ? "S:" : Exercise.PLANK.equals(ex) ? "H:" : "P:"; }

    public static String builtinId(String ex, int level, int step, int diff) {
        return prefix(ex) + level + "-" + step + "-" + Plan.DIFF_KEY[diff];
    }

    private static List<Plan> builtins(String ex) {
        List<Plan> list = new ArrayList<Plan>();
        double factor = Exercise.PULLUP.equals(ex) ? PULLUP_FACTOR : Exercise.SITUP.equals(ex) ? SITUP_FACTOR
                : Exercise.PLANK.equals(ex) ? PLANK_FACTOR : 1.0;
        int min = Exercise.timed(ex) ? PLANK_MIN : 1;
        boolean estimated = !Exercise.PUSHUP.equals(ex);
        int i = 0;
        for (int l = 1; l <= LEVELS; l++) {
            for (int s = 1; s <= 3; s++) {
                for (int d = 0; d < 3; d++) {
                    int[] src = PUSHUP_LEVELS[i++];
                    int[] t = new int[src.length];
                    for (int k = 0; k < t.length; k++) {
                        t[k] = Math.max(min, Exercise.round(ex, src[k] * factor));
                    }
                    String name = "Level " + l + "." + s + " \u00b7 " + Plan.diffName(d);
                    list.add(new Plan(builtinId(ex, l, s, d), ex, name, t, restForStep(s), true, l, s, d, estimated, false));
                }
            }
        }
        return list;
    }

    /** Eigene Pegel zuerst, dann die eingebauten Niveaus. */
    public synchronized List<Plan> plans(String ex) {
        List<Plan> out = new ArrayList<Plan>();
        JSONArray custom = readArray("custom_" + ex);
        for (int i = 0; i < custom.length(); i++) {
            JSONObject o = custom.optJSONObject(i);
            if (o == null) continue;
            out.add(new Plan(o.optString("id"), ex, o.optString("name", "Eigenes Level"), Plan.targetsFrom(o),
                    o.optInt("rest", 60), o.optBoolean("open", true), 0, 0, 0, false, false, Plan.tempoFrom(o)));
        }
        JSONObject overrides = readObject("overrides_" + ex);
        for (Plan p : builtins(ex)) {
            JSONObject o = overrides.optJSONObject(p.id);
            if (o != null) {
                p = p.withValues(p.name, Plan.targetsFrom(o), o.optInt("rest", p.restSeconds),
                        o.optBoolean("open", p.lastSetOpen), true);
                int[] tp = Plan.tempoFrom(o);
                if (tp != null) p = p.withTempo(tp, true);
            }
            out.add(p);
        }
        return out;
    }

    public Plan find(String ex, String id) {
        if (id == null) return null;
        if (id.startsWith("PRG:")) return programStep(ex, id);
        for (Plan p : plans(ex)) if (p.id.equals(id)) return p;
        return null;
    }

    /** Einheit eines eigenen Trainingsplans ("PRG:<plan>:<index>"), z. B. für Logbuch und Export. */
    private Plan programStep(String ex, String id) {
        int c = id.lastIndexOf(':');
        if (c <= 4) return null;
        Program prog = ProgramStore.get(ctx).find(ex, id.substring(4, c));
        if (prog == null) return null;
        int idx;
        try { idx = Integer.parseInt(id.substring(c + 1)); } catch (NumberFormatException e) { return null; }
        if (idx < 0 || idx >= prog.steps.size()) return null;
        Program.Step st = prog.steps.get(idx);
        String name = prog.name + " \u00b7 " + app.liegestuetze.L.t("Woche ", "Week ") + st.week + " \u00b7 " + st.kindName();
        return new Plan(id, ex, name, st.targets, st.rest, st.open, 0, 0, 0, false, false);
    }

    /** Speichert einen eigenen Pegel (neu oder geändert) oder die Änderung eines eingebauten Niveaus. */
    public synchronized void save(Plan p) {
        try {
            if (p.custom()) {
                JSONArray arr = readArray("custom_" + p.exercise);
                JSONArray out = new JSONArray();
                boolean replaced = false;
                for (int i = 0; i < arr.length(); i++) {
                    JSONObject o = arr.optJSONObject(i);
                    if (o != null && p.id.equals(o.optString("id"))) { out.put(p.toJson()); replaced = true; }
                    else if (o != null) out.put(o);
                }
                if (!replaced) out.put(p.toJson());
                prefs.edit().putString("custom_" + p.exercise, out.toString()).apply();
            } else {
                JSONObject ov = readObject("overrides_" + p.exercise);
                ov.put(p.id, p.toJson());
                prefs.edit().putString("overrides_" + p.exercise, ov.toString()).apply();
            }
        } catch (JSONException e) {
            Log.e("PlanStore", "save", e);
        }
    }

    /** Löscht einen eigenen Pegel bzw. setzt ein eingebautes Niveau auf die Originalwerte zurück. */
    public synchronized void delete(Plan p) {
        if (p.custom()) {
            JSONArray arr = readArray("custom_" + p.exercise);
            JSONArray out = new JSONArray();
            for (int i = 0; i < arr.length(); i++) {
                JSONObject o = arr.optJSONObject(i);
                if (o != null && !p.id.equals(o.optString("id"))) out.put(o);
            }
            prefs.edit().putString("custom_" + p.exercise, out.toString()).apply();
        } else {
            JSONObject ov = readObject("overrides_" + p.exercise);
            ov.remove(p.id);
            prefs.edit().putString("overrides_" + p.exercise, ov.toString()).apply();
        }
    }

    /** Eigene Pegel und alle Änderungen an eingebauten Niveaus löschen. */
    public synchronized void clear() { prefs.edit().clear().apply(); }

    public static String newCustomId() { return "C:" + System.currentTimeMillis(); }

    /**
     * Nächster Pegel nach erfülltem Training: gleiche Schwierigkeit, nächste Stufe
     * (x-1 -> x-2 -> x-3 -> (x+1)-1). Eigene Pegel und das letzte Niveau bleiben.
     */
    public Plan next(Plan p) {
        if (!p.builtin()) return null;
        int l = p.level, s = p.step + 1;
        if (s > 3) { s = 1; l++; }
        if (l > LEVELS) return null;
        return find(p.exercise, builtinId(p.exercise, l, s, p.difficulty));
    }

    private JSONArray readArray(String key) {
        try { return new JSONArray(prefs.getString(key, "[]")); } catch (JSONException e) { return new JSONArray(); }
    }

    private JSONObject readObject(String key) {
        try { return new JSONObject(prefs.getString(key, "{}")); } catch (JSONException e) { return new JSONObject(); }
    }
}

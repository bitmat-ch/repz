package app.liegestuetze.data;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

import app.liegestuetze.L;

/**
 * Ein Trainingsplan: eine Folge von Einheiten (Sessions oder Max-Checks) mit Trainingstagen.
 * Der Standardplan (id {@link #STANDARD}) hat keine eigenen Einheiten, er führt durch die eingebauten Level.
 */
public final class Program {
    public static final String STANDARD = "STD";

    /** Eine Einheit des Plans. test = Max-Check statt Session. */
    public static final class Step {
        public final int week;
        public final int[] targets;
        public final int rest;
        public final boolean open;
        public final boolean test;
        /** Art der Einheit (Index in {@link Presets}), -1 = frei/unbekannt. */
        public final int kind;
        /** Geschätztes Maximum am Stück zu dieser Einheit (0 = unbekannt), für die Anpassung nach Max-Checks. */
        public final int expect;

        public Step(int week, int[] targets, int rest, boolean open, boolean test, int kind) {
            this(week, targets, rest, open, test, kind, 0);
        }

        public Step(int week, int[] targets, int rest, boolean open, boolean test, int kind, int expect) {
            this.expect = Math.max(0, expect);
            this.week = Math.max(1, week);
            this.targets = targets == null ? new int[0] : targets;
            this.rest = rest;
            this.open = open;
            this.test = test;
            this.kind = kind;
        }

        public static Step maxCheck(int week, int expect) { return new Step(week, new int[0], 0, false, true, -1, expect); }

        public int total() {
            int t = 0;
            for (int v : targets) t += v;
            return t;
        }

        public String targetsText(String exercise) {
            if (test) return L.t("Max-Check", "Max check");
            StringBuilder b = new StringBuilder();
            for (int i = 0; i < targets.length; i++) {
                if (i > 0) b.append('-');
                b.append(targets[i]);
            }
            if (open && targets.length > 0) b.append('+');
            return b.append(Exercise.suffix(exercise)).toString();
        }

        public String kindName() {
            if (test) return L.t("Max-Check", "Max check");
            return kind >= 0 && kind < Presets.SHORT_DE.length ? Presets.shortName(kind) : L.t("Session", "Session");
        }

        JSONObject toJson() throws JSONException {
            JSONObject o = new JSONObject();
            o.put("week", week);
            JSONArray a = new JSONArray();
            for (int v : targets) a.put(v);
            o.put("targets", a);
            o.put("rest", rest);
            o.put("open", open);
            o.put("test", test);
            o.put("kind", kind);
            o.put("expect", expect);
            return o;
        }

        static Step fromJson(JSONObject o) {
            return new Step(o.optInt("week", 1), Plan.targetsFrom(o), o.optInt("rest", 60), o.optBoolean("open", false),
                    o.optBoolean("test", false), o.optInt("kind", -1), o.optInt("expect", 0));
        }

        public Step scaled(double f, String exercise) {
            if (f == 1.0) return this;
            int e = expect > 0 ? Math.max(1, (int) Math.round(expect * f)) : 0;
            if (test) return new Step(week, targets, rest, open, true, kind, e);
            int[] t = new int[targets.length];
            for (int i = 0; i < t.length; i++) t[i] = Exercise.round(exercise, targets[i] * f);
            return new Step(week, t, rest, open, false, kind, e);
        }
    }

    public final String id;
    public final String exercise;
    public final String name;
    public final Schedule schedule;
    public final List<Step> steps;
    /** Ziel: Wiederholungen bzw. Sekunden am Stück (0 = keins). */
    public final int goal;
    /** Maximum, auf dem der Plan berechnet wurde (0 = unbekannt). */
    public final int baseMax;
    /** Einheit wiederholen, wenn nicht alle Ziele erreicht wurden. */
    public final boolean repeatOnFail;

    public Program(String id, String exercise, String name, Schedule schedule, List<Step> steps, int goal, int baseMax,
                   boolean repeatOnFail) {
        this.id = id;
        this.exercise = exercise;
        this.name = name;
        this.schedule = schedule == null ? Schedule.standard() : schedule;
        this.steps = steps == null ? new ArrayList<Step>() : steps;
        this.goal = goal;
        this.baseMax = baseMax;
        this.repeatOnFail = repeatOnFail;
    }

    public boolean standard() { return STANDARD.equals(id); }

    public int weeks() {
        int w = 0;
        for (Step s : steps) w = Math.max(w, s.week);
        return w;
    }

    public Program with(String newName, Schedule s, List<Step> st, int g, int max, boolean repeat) {
        return new Program(id, exercise, newName, s, st, g, max, repeat);
    }

    JSONObject toJson() throws JSONException {
        JSONObject o = new JSONObject();
        o.put("id", id);
        o.put("name", name);
        o.put("schedule", schedule.toJson());
        JSONArray a = new JSONArray();
        for (Step s : steps) a.put(s.toJson());
        o.put("steps", a);
        o.put("goal", goal);
        o.put("baseMax", baseMax);
        o.put("repeat", repeatOnFail);
        return o;
    }

    static Program fromJson(String exercise, JSONObject o) {
        List<Step> steps = new ArrayList<Step>();
        JSONArray a = o.optJSONArray("steps");
        if (a != null) {
            for (int i = 0; i < a.length(); i++) {
                JSONObject so = a.optJSONObject(i);
                if (so != null) steps.add(Step.fromJson(so));
            }
        }
        return new Program(o.optString("id"), exercise, o.optString("name", L.t("Mein Plan", "My plan")),
                Schedule.fromJson(o.optJSONObject("schedule"), Schedule.standard()), steps, o.optInt("goal", 0),
                o.optInt("baseMax", 0), o.optBoolean("repeat", true));
    }
}

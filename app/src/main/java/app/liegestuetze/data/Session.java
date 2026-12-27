package app.liegestuetze.data;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

/** Ein abgeschlossener Trainings- oder Praxis-Lauf. */
public final class Session {
    public static final String TRAINING = "TRAINING";
    public static final String PRAXIS = "PRAXIS";
    public static final String TEST = "TEST";

    public final long id;
    public final long startedAt;     // epoch millis
    public final String type;        // TRAINING | PRAXIS
    public final String planId;      // z.B. "4-1-H", null bei PRAXIS
    /** Name des Levels bzw. der Plan-Einheit zum Zeitpunkt der Session (seit 0.6.0, sonst null). */
    public String planName;
    public final int[] sets;         // tatsächlich geschaffte Wiederholungen (Planks: Sekunden) je Satz
    public final int[] targets;      // Zielwerte je Satz (leer bei PRAXIS)
    public final String exercise;    // siehe Exercise.all()
    // Metriken (ab 0.4; bei älteren Daten 0 bzw. leer)
    public final long endedAt;       // epoch millis, 0 = unbekannt
    public final long[] setStart;    // Beginn je Satz (epoch millis)
    public final long[] setEnd;      // Ende je Satz
    public final long[][] repTimes;  // Zeitstempel jeder gezählten Wiederholung je Satz (leer bei manueller Eingabe)

    public Session(long id, long startedAt, String type, String planId, int[] sets, int[] targets) {
        this(id, startedAt, type, planId, sets, targets, Exercise.PUSHUP);
    }

    public Session(long id, long startedAt, String type, String planId, int[] sets, int[] targets, String exercise) {
        this(id, startedAt, type, planId, sets, targets, exercise, 0, new long[0], new long[0], new long[0][]);
    }

    public Session(long id, long startedAt, String type, String planId, int[] sets, int[] targets, String exercise,
                   long endedAt, long[] setStart, long[] setEnd, long[][] repTimes) {
        this.endedAt = endedAt;
        this.setStart = setStart;
        this.setEnd = setEnd;
        this.repTimes = repTimes;
        this.exercise = exercise == null ? Exercise.PUSHUP : exercise;
        this.id = id;
        this.startedAt = startedAt;
        this.type = type;
        this.planId = planId;
        this.sets = sets;
        this.targets = targets;
    }

    public int total() {
        int t = 0;
        for (int s : sets) t += s;
        return t;
    }

    /** Dauer der Session in ms (Beginn bis Ende, inkl. Pausen), 0 = unbekannt. */
    public long durationMs() { return endedAt > startedAt ? endedAt - startedAt : 0; }

    /** Aktive Zeit in ms: Summe der Satzdauern, bei Planks die gehaltene (ggf. korrigierte) Zeit. */
    public long activeMs() {
        if (Exercise.timed(exercise)) return total() * 1000L;
        long t = 0;
        for (int i = 0; i < Math.min(setStart.length, setEnd.length); i++) if (setEnd[i] > setStart[i]) t += setEnd[i] - setStart[i];
        return t;
    }

    /** Alle Wiederholungsdauern in ms (Abstand zur vorherigen Wdh, erste ab Satzbeginn). */
    public java.util.List<Long> repDurations() {
        java.util.List<Long> out = new java.util.ArrayList<Long>();
        for (int i = 0; i < repTimes.length; i++) {
            long prev = i < setStart.length ? setStart[i] : 0;
            for (long t : repTimes[i]) {
                if (prev > 0 && t > prev) out.add(t - prev);
                prev = t;
            }
        }
        return out;
    }

    /** true, wenn jeder Satz sein Ziel erreicht hat. */
    public boolean allTargetsMet() {
        if (targets.length == 0 || sets.length < targets.length) return false;
        for (int i = 0; i < targets.length; i++) if (sets[i] < targets[i]) return false;
        return true;
    }

    JSONObject toJson() throws JSONException {
        JSONObject o = new JSONObject();
        o.put("id", id);
        o.put("startedAt", startedAt);
        o.put("type", type);
        if (planId != null) o.put("planId", planId);
        if (planName != null) o.put("planName", planName);
        o.put("sets", toArray(sets));
        o.put("targets", toArray(targets));
        o.put("exercise", exercise);
        if (endedAt > 0) o.put("endedAt", endedAt);
        o.put("setStart", toArray(setStart));
        o.put("setEnd", toArray(setEnd));
        JSONArray reps = new JSONArray();
        for (long[] r : repTimes) reps.put(toArray(r));
        o.put("repTimes", reps);
        return o;
    }

    static Session fromJson(JSONObject o) throws JSONException {
        Session s = new Session(o.getLong("id"), o.getLong("startedAt"), o.getString("type"),
                o.has("planId") ? o.getString("planId") : null,
                fromArray(o.optJSONArray("sets")), fromArray(o.optJSONArray("targets")),
                o.optString("exercise", Exercise.PUSHUP), o.optLong("endedAt", 0),
                fromLongArray(o.optJSONArray("setStart")), fromLongArray(o.optJSONArray("setEnd")), repsFrom(o.optJSONArray("repTimes")));
        if (o.has("planName")) s.planName = o.optString("planName");
        return s;
    }

    private static JSONArray toArray(int[] a) {
        JSONArray j = new JSONArray();
        for (int v : a) j.put(v);
        return j;
    }

    private static JSONArray toArray(long[] a) {
        JSONArray j = new JSONArray();
        for (long v : a) j.put(v);
        return j;
    }

    private static long[] fromLongArray(JSONArray j) {
        if (j == null) return new long[0];
        long[] a = new long[j.length()];
        for (int i = 0; i < a.length; i++) a[i] = j.optLong(i);
        return a;
    }

    private static long[][] repsFrom(JSONArray j) {
        if (j == null) return new long[0][];
        long[][] a = new long[j.length()][];
        for (int i = 0; i < a.length; i++) a[i] = fromLongArray(j.optJSONArray(i));
        return a;
    }

    private static int[] fromArray(JSONArray j) {
        if (j == null) return new int[0];
        int[] a = new int[j.length()];
        for (int i = 0; i < a.length; i++) a[i] = j.optInt(i);
        return a;
    }
}

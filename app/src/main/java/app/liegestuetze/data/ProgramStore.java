package app.liegestuetze.data;

import android.content.Context;
import android.content.SharedPreferences;
import android.util.Log;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

import app.liegestuetze.L;

/**
 * Trainingspläne je Übung (SharedPreferences "programs"): der Standardplan (eingebaute Level) und eigene Pläne,
 * dazu der aktive Plan und der Fortschritt (aktuelle Einheit) je Plan.
 */
public final class ProgramStore {
    private static ProgramStore instance;

    public static synchronized ProgramStore get(Context c) {
        if (instance == null) instance = new ProgramStore(c.getApplicationContext());
        return instance;
    }

    private final SharedPreferences prefs;

    private ProgramStore(Context c) {
        prefs = c.getSharedPreferences("programs", Context.MODE_PRIVATE);
    }

    public static String newId() { return "T" + System.currentTimeMillis(); }

    /** Standardplan: führt durch die eingebauten Level; nur die Trainingstage sind einstellbar. */
    public Program standard(String ex) {
        Schedule s;
        try {
            s = Schedule.fromJson(new JSONObject(prefs.getString("std_schedule_" + ex, "{}")).optJSONObject("s"), Schedule.free());
        } catch (JSONException e) {
            s = Schedule.free();
        }
        return new Program(Program.STANDARD, ex, L.t("Standard-Level", "Standard levels"), s, new ArrayList<Program.Step>(), 0, 0, true);
    }

    /** Standardplan zuerst, dann eigene Pläne. */
    public synchronized List<Program> all(String ex) {
        List<Program> out = new ArrayList<Program>();
        out.add(standard(ex));
        JSONArray a = readArray(ex);
        for (int i = 0; i < a.length(); i++) {
            JSONObject o = a.optJSONObject(i);
            if (o != null) out.add(Program.fromJson(ex, o));
        }
        return out;
    }

    public Program find(String ex, String id) {
        if (id == null) return null;
        for (Program p : all(ex)) if (p.id.equals(id)) return p;
        return null;
    }

    public synchronized void save(Program p) {
        try {
            if (p.standard()) {
                JSONObject o = new JSONObject();
                o.put("s", p.schedule.toJson());
                prefs.edit().putString("std_schedule_" + p.exercise, o.toString()).apply();
                return;
            }
            JSONArray a = readArray(p.exercise);
            JSONArray out = new JSONArray();
            boolean replaced = false;
            for (int i = 0; i < a.length(); i++) {
                JSONObject o = a.optJSONObject(i);
                if (o == null) continue;
                if (p.id.equals(o.optString("id"))) { out.put(p.toJson()); replaced = true; }
                else out.put(o);
            }
            if (!replaced) out.put(p.toJson());
            prefs.edit().putString("list_" + p.exercise, out.toString()).apply();
        } catch (JSONException e) {
            Log.e("ProgramStore", "save", e);
        }
    }

    public synchronized void delete(Program p) {
        if (p.standard()) return;
        JSONArray a = readArray(p.exercise);
        JSONArray out = new JSONArray();
        for (int i = 0; i < a.length(); i++) {
            JSONObject o = a.optJSONObject(i);
            if (o != null && !p.id.equals(o.optString("id"))) out.put(o);
        }
        SharedPreferences.Editor ed = prefs.edit().putString("list_" + p.exercise, out.toString()).remove("pos_" + p.id);
        if (p.id.equals(activeId(p.exercise))) ed.remove("active_" + p.exercise);
        ed.apply();
    }

    public String activeId(String ex) { return prefs.getString("active_" + ex, Program.STANDARD); }

    public Program active(String ex) {
        Program p = find(ex, activeId(ex));
        return p != null ? p : standard(ex);
    }

    public void setActive(String ex, String id) { prefs.edit().putString("active_" + ex, id).apply(); }

    /** Index der aktuellen Einheit (0-basiert); gleich steps.size() = Plan abgeschlossen. */
    public int position(Program p) {
        return Math.max(0, Math.min(p.steps.size(), prefs.getInt("pos_" + p.id, 0)));
    }

    public void setPosition(Program p, int pos) {
        prefs.edit().putInt("pos_" + p.id, Math.max(0, Math.min(p.steps.size(), pos))).apply();
    }

    public Program.Step current(Program p) {
        int i = position(p);
        return i < p.steps.size() ? p.steps.get(i) : null;
    }

    public boolean finished(Program p) { return !p.standard() && position(p) >= p.steps.size(); }

    /** Nach einer Session: weiter zur nächsten Einheit, außer sie soll bei verfehltem Ziel wiederholt werden. */
    public boolean afterSession(Program p, boolean met) {
        if (p.standard()) return false;
        if (!met && p.repeatOnFail) return false;
        setPosition(p, position(p) + 1);
        return true;
    }

    /**
     * Nach einem Max-Check: die restlichen Einheiten an das neue Maximum anpassen
     * (Faktor neues Maximum / erwartetes Maximum, begrenzt auf 0,8 bis 1,25) und,
     * wenn die aktuelle Einheit ein Max-Check ist, weitergehen. Gibt den Faktor zurück.
     */
    public double afterMaxCheck(Program p, int count) {
        if (p.standard() || p.steps.isEmpty()) return 1.0;
        int pos = position(p);
        int expect = 0;
        for (int i = Math.min(pos, p.steps.size() - 1); i >= 0 && expect == 0; i--) expect = p.steps.get(i).expect;
        if (expect <= 0) expect = p.baseMax;
        double f = expect > 0 ? count / (double) expect : 1.0;
        f = Math.max(0.8, Math.min(1.25, f));
        if (Math.abs(f - 1.0) < 0.03) f = 1.0;
        boolean onTest = pos < p.steps.size() && p.steps.get(pos).test;
        int from = onTest ? pos + 1 : pos;
        List<Program.Step> st = new ArrayList<Program.Step>(p.steps);
        for (int i = from; i < st.size(); i++) st.set(i, st.get(i).scaled(f, p.exercise));
        // Das gemessene Maximum ist die neue Basis, damit ein zweiter Max-Check mit gleichem Wert nichts mehr ändert.
        save(p.with(p.name, p.schedule, st, p.goal, count, p.repeatOnFail));
        if (onTest) setPosition(p, pos + 1);
        return f;
    }

    public synchronized void clear() { prefs.edit().clear().apply(); }

    private JSONArray readArray(String ex) {
        try { return new JSONArray(prefs.getString("list_" + ex, "[]")); } catch (JSONException e) { return new JSONArray(); }
    }
}

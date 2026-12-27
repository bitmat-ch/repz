package app.liegestuetze.data;

import android.content.Context;
import android.content.SharedPreferences;

/** Einstellungen, gewählte Übung und aktueller Pegel je Übung (SharedPreferences). */
public final class Settings {
    public static final int MODE_BOTH = 0, MODE_TOUCH = 1, MODE_SENSOR = 2;
    public static final int THEME_SYSTEM = 0, THEME_DARK = 1, THEME_LIGHT = 2;

    private final SharedPreferences p;

    public Settings(Context c) {
        p = c.getApplicationContext().getSharedPreferences("settings", Context.MODE_PRIVATE);
    }

    public int countMode() { return p.getInt("countMode", MODE_BOTH); }
    public void setCountMode(int m) { p.edit().putInt("countMode", m).apply(); }

    /** Sit-ups über die Bewegung zählen (sonst Eingabe von Hand). */
    public boolean situpMotion() { return p.getBoolean("situpMotion", true); }
    public void setSitupMotion(boolean b) { p.edit().putBoolean("situpMotion", b).apply(); }

    /** Planks: Ton jede Sekunde, z. B. um die Beine abwechselnd zu heben. */
    public boolean plankBeat() { return p.getBoolean("plankBeat", false); }
    public void setPlankBeat(boolean b) { p.edit().putBoolean("plankBeat", b).apply(); }

    public boolean sound() { return p.getBoolean("sound", true); }
    public void setSound(boolean b) { p.edit().putBoolean("sound", b).apply(); }

    public boolean vibrate() { return p.getBoolean("vibrate", true); }
    public void setVibrate(boolean b) { p.edit().putBoolean("vibrate", b).apply(); }

    /** Nach Erreichen des Satzziels automatisch in die Pause wechseln (nicht beim letzten Satz). */
    public boolean autoAdvance() { return p.getBoolean("autoAdvance", true); }
    public void setAutoAdvance(boolean b) { p.edit().putBoolean("autoAdvance", b).apply(); }

    public String exercise() { return p.getString("exercise", Exercise.PUSHUP); }
    public void setExercise(String ex) { p.edit().putString("exercise", ex).apply(); }

    /** Aktueller Pegel je Übung. Standard: Niveau 4-1 (Hart) bei Liegestützen, 1-1 (Normal) bei den anderen Übungen. */
    public String planId(String ex) {
        String def;
        if (!Exercise.PUSHUP.equals(ex)) {
            def = PlanStore.builtinId(ex, 1, 1, 1);
        } else {
            def = PlanStore.builtinId(ex, 4, 1, 2);
            // Übernahme aus Version 0.1 (Index in der Niveau-Liste)
            if (p.contains("planIndex")) {
                int i = p.getInt("planIndex", 29);
                int l = i / 9 + 1, s = (i % 9) / 3 + 1, d = i % 3;
                if (l >= 1 && l <= 8) def = PlanStore.builtinId(ex, l, s, d);
            }
        }
        return p.getString("plan_" + ex, def);
    }

    public void setPlanId(String ex, String id) { p.edit().putString("plan_" + ex, id).apply(); }

    /** Geführter Modus (Tempo-Vorgabe) an/aus. */
    public boolean guided() { return p.getBoolean("guided", false); }
    public void setGuided(boolean b) { p.edit().putBoolean("guided", b).apply(); }

    /** Sprache: "" = Systemsprache, "de", "en". */
    public String language() { return p.getString("language", ""); }
    public void setLanguage(String l) { p.edit().putString("language", l).apply(); }

    /** Erscheinungsbild: wie System, immer dunkel oder immer hell. */
    public int theme() { return p.getInt("theme", THEME_SYSTEM); }
    public void setTheme(int t) { p.edit().putInt("theme", t).apply(); }

    /** Näherungssensor: Schwelle (Wert darunter = nah), 0 = Standard (Sensor-Maximum). */
    public float proxThreshold() { return p.getFloat("proxThreshold", 0f); }
    public void setProxThreshold(float v) { p.edit().putFloat("proxThreshold", v).apply(); }

    /** Mindestabstand zwischen zwei gezählten Wiederholungen in ms. */
    public int lockoutMs() { return p.getInt("lockoutMs", 600); }
    public void setLockoutMs(int v) { p.edit().putInt("lockoutMs", v).apply(); }

    /** Ziele je Übung (0 = kein Ziel). */
    public int monthGoal(String ex) { return p.getInt("goalMonth_" + ex, 0); }
    public int yearGoal(String ex) { return p.getInt("goalYear_" + ex, 0); }
    public void setGoals(String ex, int month, int year) {
        p.edit().putInt("goalMonth_" + ex, month).putInt("goalYear_" + ex, year).apply();
    }

    /** Automatischer Export: Ordner (SAF-Tree-URI) und was exportiert wird. */
    public String exportTree() { return p.getString("exportTree", null); }
    public void setExportTree(String uri) { p.edit().putString("exportTree", uri).apply(); }
    public boolean autoCsv() { return p.getBoolean("autoCsv", true); }
    public void setAutoCsv(boolean b) { p.edit().putBoolean("autoCsv", b).apply(); }
    public boolean autoDetail() { return p.getBoolean("autoDetail", false); }
    public void setAutoDetail(boolean b) { p.edit().putBoolean("autoDetail", b).apply(); }
    public boolean autoFit() { return p.getBoolean("autoFit", false); }
    public void setAutoFit(boolean b) { p.edit().putBoolean("autoFit", b).apply(); }

    public long exportTime() { return p.getLong("exportTime", 0); }
    public String exportError() { return p.getString("exportError", null); }
    public void setExportStatus(long time, String error) {
        p.edit().putLong("exportTime", time).putString("exportError", error).apply();
    }

    /** Alles außer Sprache und Erscheinungsbild zurücksetzen. */
    public void clearAll() {
        String lang = language();
        int theme = theme();
        p.edit().clear().putString("language", lang).putInt("theme", theme).apply();
    }

    /** Letzter Maximaltest je Übung (Wiederholungen bzw. Sekunden, 0 = noch keiner). */
    public int maxReps(String ex) { return p.getInt("max_" + ex, 0); }
    public long maxDate(String ex) { return p.getLong("maxDate_" + ex, 0); }
    public void setMax(String ex, int reps) {
        p.edit().putInt("max_" + ex, reps).putLong("maxDate_" + ex, System.currentTimeMillis()).apply();
    }
}

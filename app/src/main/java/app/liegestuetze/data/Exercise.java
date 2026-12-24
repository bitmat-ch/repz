package app.liegestuetze.data;

import java.util.ArrayList;
import java.util.List;

/** Übungen und ihre Eigenschaften: Liegestütze, Klimmzüge, Sit-ups und Planks. */
public final class Exercise {
    public static final String PUSHUP = "PUSHUP";
    public static final String PULLUP = "PULLUP";
    public static final String SITUP = "SITUP";

    /** Unterarmstütz: gezählt werden gehaltene Sekunden, nicht Wiederholungen (siehe {@link #timed}). */
    public static final String PLANK = "PLANK";

    private static final String[] ALL = {PUSHUP, PULLUP, SITUP, PLANK};

    /** Alle Übungen in der Reihenfolge der Auswahl. */
    public static String[] all() { return ALL.clone(); }

    /** Zählart: Nasentipp/Näherungssensor, Eingabe von Hand, Bewegung des Oberkörpers oder Zeit. */
    public static final int COUNT_FACE = 0, COUNT_HAND = 1, COUNT_MOTION = 2, COUNT_TIME = 3;

    public static int counting(String ex) {
        return PULLUP.equals(ex) ? COUNT_HAND : SITUP.equals(ex) ? COUNT_MOTION : timed(ex) ? COUNT_TIME : COUNT_FACE;
    }

    /** Sets, Ziele und Maximum sind Sekunden statt Wiederholungen. */
    public static boolean timed(String ex) { return PLANK.equals(ex); }

    /** Schrittweite zum Einstellen von Zielwerten und Korrekturen. */
    public static int step(String ex) { return timed(ex) ? 5 : 1; }

    /** Berechneten Zielwert runden: ganze Wiederholungen bzw. 5-Sekunden-Schritte, nie 0. */
    public static int round(String ex, double v) {
        int st = step(ex);
        return Math.max(st, (int) Math.round(v / st) * st);
    }

    /** Wert mit Einheit bei Zeit, z. B. "45 s" oder "1:30 min"; sonst nur die Zahl. */
    public static String value(String ex, int n) {
        if (!timed(ex)) return String.valueOf(n);
        if (n < 60) return n + " s";
        if (n < 3600) return clock(n) + " min";
        return n / 3600 + ":" + two((n / 60) % 60) + " h";
    }

    /** Laufende Zeit ohne Einheit: "45" oder "1:30". */
    public static String clock(int secs) { return secs < 60 ? String.valueOf(secs) : secs / 60 + ":" + two(secs % 60); }

    private static String two(int n) { return n < 10 ? "0" + n : String.valueOf(n); }

    /** Menge mit Übung, z. B. "45 Liegestütze" oder "1:30 min Planks". */
    public static String amount(String ex, int n) { return value(ex, n) + " " + name(ex); }

    /** Einheit hinter einer Liste von Zielwerten ("20-20-15 s"). */
    public static String suffix(String ex) { return timed(ex) ? " s" : ""; }

    /** Kurzname für die Auswahl. */
    public static String shortName(String ex) { return PULLUP.equals(ex) ? "Pull" : SITUP.equals(ex) ? "Sit-ups" : timed(ex) ? "Planks" : "Push"; }

    public static String name(String ex) {
        if (SITUP.equals(ex)) return "Sit-ups";
        if (PLANK.equals(ex)) return "Planks";
        return PULLUP.equals(ex) ? app.liegestuetze.L.t("Klimmzüge", "Pull-ups") : app.liegestuetze.L.t("Liegestütze", "Push-ups");
    }

    public static String singular(String ex) {
        if (SITUP.equals(ex)) return "Sit-up";
        if (PLANK.equals(ex)) return "Plank";
        return PULLUP.equals(ex) ? app.liegestuetze.L.t("Klimmzug", "Pull-up") : app.liegestuetze.L.t("Liegestütz", "Push-up");
    }

    /** Die Wiederholung beginnt unten (erst hoch, dann runter). */
    public static boolean startsAtBottom(String ex) { return PULLUP.equals(ex) || SITUP.equals(ex); }

    /** exercise_category aus dem FIT-Profil. */
    public static int fitCategory(String ex) { return PULLUP.equals(ex) ? 21 : SITUP.equals(ex) ? 27 : PLANK.equals(ex) ? 19 : 22; }

    /** Name in Dateinamen (Export). */
    public static String fileKey(String ex) { return PULLUP.equals(ex) ? "pullups" : SITUP.equals(ex) ? "situps" : PLANK.equals(ex) ? "planks" : "pushups"; }

    /**
     * ANNAHME: ca. 0,4 kcal pro Liegestütz, 1 kcal pro Klimmzug 0,3 kcal pro Sit-up und 0,06 kcal pro Sekunde Plank
     * (grobe Schätzwerte, abhängig vom Körpergewicht).
     */
    public static float kcal(String ex) { return PULLUP.equals(ex) ? 1.0f : SITUP.equals(ex) ? 0.3f : PLANK.equals(ex) ? 0.06f : 0.4f; }

    public static List<Session> filter(List<Session> all, String ex) {
        List<Session> out = new ArrayList<Session>();
        for (Session s : all) if (ex.equals(s.exercise)) out.add(s);
        return out;
    }

    private Exercise() {}
}

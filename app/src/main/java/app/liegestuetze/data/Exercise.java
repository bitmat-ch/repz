package app.liegestuetze.data;

import java.util.ArrayList;
import java.util.List;

/** Übungen und ihre Eigenschaften: Liegestütze, Klimmzüge und Sit-ups. */
public final class Exercise {
    public static final String PUSHUP = "PUSHUP";
    public static final String PULLUP = "PULLUP";
    public static final String SITUP = "SITUP";

    private static final String[] ALL = {PUSHUP, PULLUP, SITUP};

    /** Alle Übungen in der Reihenfolge der Auswahl. */
    public static String[] all() { return ALL.clone(); }

    /** Zählart: Nasentipp/Näherungssensor, Eingabe von Hand oder Bewegung des Oberkörpers. */
    public static final int COUNT_FACE = 0, COUNT_HAND = 1, COUNT_MOTION = 2;

    public static int counting(String ex) {
        return PULLUP.equals(ex) ? COUNT_HAND : SITUP.equals(ex) ? COUNT_MOTION : COUNT_FACE;
    }

    /** Kurzname für die Auswahl. */
    public static String shortName(String ex) { return PULLUP.equals(ex) ? "Pull" : SITUP.equals(ex) ? "Sit-ups" : "Push"; }

    public static String name(String ex) {
        if (SITUP.equals(ex)) return "Sit-ups";
        return PULLUP.equals(ex) ? app.liegestuetze.L.t("Klimmzüge", "Pull-ups") : app.liegestuetze.L.t("Liegestütze", "Push-ups");
    }

    public static String singular(String ex) {
        if (SITUP.equals(ex)) return "Sit-up";
        return PULLUP.equals(ex) ? app.liegestuetze.L.t("Klimmzug", "Pull-up") : app.liegestuetze.L.t("Liegestütz", "Push-up");
    }

    /** Die Wiederholung beginnt unten (erst hoch, dann runter). */
    public static boolean startsAtBottom(String ex) { return PULLUP.equals(ex) || SITUP.equals(ex); }

    /** exercise_category aus dem FIT-Profil. */
    public static int fitCategory(String ex) { return PULLUP.equals(ex) ? 21 : SITUP.equals(ex) ? 27 : 22; }

    /** Name in Dateinamen (Export). */
    public static String fileKey(String ex) { return PULLUP.equals(ex) ? "pullups" : SITUP.equals(ex) ? "situps" : "pushups"; }

    /**
     * ANNAHME: ca. 0,4 kcal pro Liegestütz, 1 kcal pro Klimmzug und 0,3 kcal pro Sit-up
     * (grobe Schätzwerte, abhängig vom Körpergewicht).
     */
    public static float kcal(String ex) { return PULLUP.equals(ex) ? 1.0f : SITUP.equals(ex) ? 0.3f : 0.4f; }

    public static List<Session> filter(List<Session> all, String ex) {
        List<Session> out = new ArrayList<Session>();
        for (Session s : all) if (ex.equals(s.exercise)) out.add(s);
        return out;
    }

    private Exercise() {}
}

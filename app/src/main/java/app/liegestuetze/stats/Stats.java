package app.liegestuetze.stats;

import java.util.Calendar;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

import app.liegestuetze.data.Session;

/**
 * Rechnet aus den gespeicherten Sessions die Zahlen für Startseite und Statistik.
 * Ein "Tag" ist ein Kalendertag in der lokalen Zeitzone, Training + Praxis zusammen.
 */
public final class Stats {

    public final int recordPerDay;
    public final int total;
    public final int averagePerDay;

    private Stats(int record, int total, int avg) {
        this.recordPerDay = record;
        this.total = total;
        this.averagePerDay = avg;
    }

    /** Tagesschlüssel yyyymmdd. */
    public static int dayKey(long epochMillis) {
        Calendar c = Calendar.getInstance();
        c.setTimeInMillis(epochMillis);
        return c.get(Calendar.YEAR) * 10000 + (c.get(Calendar.MONTH) + 1) * 100 + c.get(Calendar.DAY_OF_MONTH);
    }

    /** Summe je Tag, sortiert nach Tag. */
    public static TreeMap<Integer, Integer> dailyTotals(List<Session> sessions) {
        TreeMap<Integer, Integer> map = new TreeMap<Integer, Integer>();
        for (Session s : sessions) {
            int t = s.total();
            if (t <= 0) continue;
            int key = dayKey(s.startedAt);
            Integer old = map.get(key);
            map.put(key, (old == null ? 0 : old) + t);
        }
        return map;
    }

    /**
     * ANNAHME: Durchschnitt = Gesamt / Kalendertage seit dem ersten Training (inkl. heute),
     * Tage ohne Training zählen mit. Passt zur alten App (11795 gesamt, 34/Tag).
     */
    public static Stats compute(List<Session> sessions, long nowMillis) {
        int total = 0, record = 0;
        long first = Long.MAX_VALUE;
        for (Session s : sessions) {
            if (s.total() <= 0) continue;
            total += s.total();
            if (s.startedAt < first) first = s.startedAt;
        }
        for (Integer v : dailyTotals(sessions).values()) record = Math.max(record, v);
        if (total == 0) return new Stats(0, 0, 0);
        long days = daysBetween(first, nowMillis) + 1;
        if (days < 1) days = 1;
        return new Stats(record, total, Math.round((float) total / days));
    }

    public static int pushupsToday(List<Session> sessions, long nowMillis) {
        Integer v = dailyTotals(sessions).get(dayKey(nowMillis));
        return v == null ? 0 : v;
    }

    /** Werte pro Tag des Monats (Index 0 = Tag 1), mal factor (1 oder kcal pro Wdh.). 0 = kein Training. */
    public static float[] monthValues(List<Session> sessions, int year, int month1, float factor) {
        Calendar c = Calendar.getInstance();
        c.clear();
        c.set(year, month1 - 1, 1);
        int len = c.getActualMaximum(Calendar.DAY_OF_MONTH);
        float[] out = new float[len];
        for (Map.Entry<Integer, Integer> e : dailyTotals(sessions).entrySet()) {
            int k = e.getKey();
            if (k / 10000 == year && (k / 100) % 100 == month1) {
                out[k % 100 - 1] = e.getValue() * factor;
            }
        }
        return out;
    }

    private static long daysBetween(long fromMillis, long toMillis) {
        Calendar a = startOfDay(fromMillis), b = startOfDay(toMillis);
        // DST-sicher: über UTC-Datum zählen
        long da = Date0.utcDay(a), db = Date0.utcDay(b);
        return db - da;
    }

    private static Calendar startOfDay(long millis) {
        Calendar c = Calendar.getInstance();
        c.setTimeInMillis(millis);
        return c;
    }

    private static final class Date0 {
        static long utcDay(Calendar local) {
            Calendar u = Calendar.getInstance(java.util.TimeZone.getTimeZone("UTC"));
            u.clear();
            u.set(local.get(Calendar.YEAR), local.get(Calendar.MONTH), local.get(Calendar.DAY_OF_MONTH));
            return u.getTimeInMillis() / 86400000L;
        }
    }

    /** Anzahl Farbsegmente: Satz 1..5, Satz 6+ und Praxis. */
    public static final int SEGMENTS = 7;
    public static final int SEG_PRAXIS = 6;

    /** Rechnet eine Session in Segmente (Satz 1..5, 6+, Praxis) auf und addiert sie in seg. */
    static void addSegments(Session s, float[] seg, float factor) {
        if (Session.PRAXIS.equals(s.type) || Session.TEST.equals(s.type)) {
            seg[SEG_PRAXIS] += s.total() * factor;
            return;
        }
        for (int i = 0; i < s.sets.length; i++) seg[Math.min(i, 5)] += s.sets[i] * factor;
    }

    /** Pro Tag des Monats die Wiederholungen je Segment. [Tag-1][Segment] */
    public static float[][] monthStacked(List<Session> sessions, int year, int month1, float factor) {
        Calendar c = Calendar.getInstance();
        c.clear();
        c.set(year, month1 - 1, 1);
        int len = c.getActualMaximum(Calendar.DAY_OF_MONTH);
        float[][] out = new float[len][SEGMENTS];
        for (Session s : sessions) {
            int k = dayKey(s.startedAt);
            if (k / 10000 == year && (k / 100) % 100 == month1) addSegments(s, out[k % 100 - 1], factor);
        }
        return out;
    }

    /** Pro Monat des Jahres die Wiederholungen je Segment. [Monat-1][Segment] */
    public static float[][] yearStacked(List<Session> sessions, int year, float factor) {
        float[][] out = new float[12][SEGMENTS];
        for (Session s : sessions) {
            int k = dayKey(s.startedAt);
            if (k / 10000 == year) addSegments(s, out[(k / 100) % 100 - 1], factor);
        }
        return out;
    }

    public static float sum(float[][] v) {
        float t = 0;
        for (float[] row : v) for (float x : row) t += x;
        return t;
    }

    public static String fmt(float v) {
        if (v == (int) v) return String.valueOf((int) v);
        return String.format(java.util.Locale.GERMANY, "%.1f", v);
    }

}

package app.liegestuetze;

/**
 * Erkennt Sit-ups aus dem Beschleunigungssensor. Das Handy liegt flach auf der Brust, Bildschirm nach außen.
 * Ohne Android-Klassen, damit die Erkennung mit Testwerten prüfbar ist.
 *
 * Ablauf: Startlage merken (ruhig auf dem Rücken), Oberkörper über UP_DEG aufrichten, wieder unter DOWN_DEG
 * ablegen = eine Wiederholung. Gezählt wird erst beim Ablegen: So löst weder das Hinlegen vor dem Set
 * noch das Aufstehen danach eine Wiederholung aus. Handy weglegen oder vom Boden aufheben sieht in der Lage
 * gleich aus wie ein Sit-up, deshalb entscheidet dort die Zeit (setSlowest, takeBack).
 */
final class SitupDetector {
    static final int NONE = 0, READY = 1, REP = 2;

    /** ANNAHME: Startwerte, noch nicht mit vielen Personen und Handys abgeglichen. */
    static final double UP_DEG = 55, DOWN_DEG = 25;
    /** Rückenlage: Der Bildschirm zeigt höchstens so weit von oben weg. */
    static final double LYING_DEG = 35;
    /** Ruhig = Lage ändert sich in dieser Zeit um weniger als STEADY_DEG. */
    static final double STEADY_DEG = 6;
    static final long READY_MS = 1200, SETTLE_MS = 600;
    /** Unten umgekehrt: So weit geht es vom tiefsten Punkt wieder hoch. */
    static final double TURN_DEG = 10;
    /** ANNAHME: So lange darf es vom Aufrichten bis zum Ablegen dauern, sonst war es kein Sit-up. */
    static final long LONG_UP_MS = 5000;
    /** ANNAHME: Wird das Set so kurz nach dem Ablegen beendet, wurde das Handy weggelegt. */
    static final long PUT_DOWN_MS = 5000;
    private static final double FILTER_MS = 150;
    private static final long GAP_MS = 1000;

    private final double[] g = new double[3];      // geglättete Schwerkraft
    private final double[] steady = new double[3]; // Lage, seit der es ruhig ist
    private final double[] base = new double[3];   // Startlage
    private final double[] low = new double[3];    // tiefster Punkt seit dem Aufrichten
    private double lowDeg;
    private long last, steadySince, upSince, repAt;
    private long longUp = LONG_UP_MS;
    private boolean hasSample, ready, up, fresh;

    /** Neues Set: Startlage verwerfen. */
    void reset() { hasSample = false; ready = false; up = false; fresh = false; }

    /** Dauer des langsamsten Sit-ups ohne die Zeit unten (geführtes Tempo), 0 = kein Tempo vorgegeben. */
    void setSlowest(long ms) { longUp = Math.max(LONG_UP_MS, ms + 2000); }

    /** Anzahl von Hand korrigiert: die letzte Wiederholung gilt. */
    void keep() { fresh = false; }

    /**
     * Beim Beenden des Sets: true, wenn die letzte Wiederholung das Weglegen des Handys war und abgezogen
     * werden muss. Wer noch liegt, muss das Handy zum Lesen anheben, dann ist up gesetzt.
     */
    boolean takeBack() {
        boolean r = fresh && !up && last - repAt < PUT_DOWN_MS;
        fresh = false;
        return r;
    }

    /** Wieder abgelegt: Wiederholung, oder nach langem Aufrechtsein nur wieder bereit. */
    private int down(long ms) {
        up = false;
        if (ms - upSince > longUp) return READY;
        repAt = ms;
        fresh = true;
        return REP;
    }

    boolean ready() { return ready; }

    /** Messwert in m/s² (Achsen wie bei Android: z zeigt aus dem Bildschirm), Zeit in ms. */
    int add(double x, double y, double z, long ms) {
        if (hasSample && ms - last > GAP_MS) reset();
        if (!hasSample) {
            set(g, x, y, z);
            set(steady, x, y, z);
            steadySince = last = ms;
            hasSample = true;
            return NONE;
        }
        double k = 1 - Math.exp(-(ms - last) / FILTER_MS);
        last = ms;
        g[0] += (x - g[0]) * k;
        g[1] += (y - g[1]) * k;
        g[2] += (z - g[2]) * k;
        if (angle(g, steady) > STEADY_DEG) {
            set(steady, g[0], g[1], g[2]);
            steadySince = ms;
        }
        long calm = ms - steadySince;
        boolean lying = angle(g, new double[]{0, 0, 1}) < LYING_DEG;

        if (!ready) {
            if (!lying || calm < READY_MS) return NONE;
            set(base, g[0], g[1], g[2]);
            ready = true;
            up = false;
            return READY;
        }
        double a = angle(g, base);
        if (!up) {
            if (a > UP_DEG) { up = true; upSince = ms; lowDeg = 180; }
            else if (lying && calm >= SETTLE_MS) set(base, g[0], g[1], g[2]); // Handy leicht verrutscht
            return NONE;
        }
        if (a < DOWN_DEG || (lying && calm >= SETTLE_MS)) {
            return down(ms);
        }
        // Handy stark verrutscht und unten keine Pause: am Umkehrpunkt zählen und neue Startlage übernehmen
        if (lying && a < lowDeg) {
            lowDeg = a;
            set(low, g[0], g[1], g[2]);
        } else if (a > lowDeg + TURN_DEG) {
            set(base, low[0], low[1], low[2]);
            return down(ms);
        }
        return NONE;
    }

    private static void set(double[] v, double x, double y, double z) { v[0] = x; v[1] = y; v[2] = z; }

    private static double angle(double[] a, double[] b) {
        double la = Math.sqrt(a[0] * a[0] + a[1] * a[1] + a[2] * a[2]);
        double lb = Math.sqrt(b[0] * b[0] + b[1] * b[1] + b[2] * b[2]);
        if (la < 1e-6 || lb < 1e-6) return 180;
        double c = (a[0] * b[0] + a[1] * b[1] + a[2] * b[2]) / (la * lb);
        return Math.toDegrees(Math.acos(Math.max(-1, Math.min(1, c))));
    }
}

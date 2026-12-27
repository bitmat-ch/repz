package app.liegestuetze;

/**
 * Zeitmessung für einen Plank: Countdown, dann Halten. Rechnet nur mit Zeitpunkten (kein Mitzählen von Ticks),
 * darum driftet nichts. Ohne Android-Klassen, damit sie testbar ist.
 */
final class HoldClock {
    /** Signale von {@link #poll}, jedes kommt genau einmal (TICK und BEAT je Sekunde). */
    static final int NONE = 0, TICK = 1, GO = 2, HALF = 3, TARGET = 4, BEAT = 5;

    static final long COUNTDOWN_MS = 5000;
    /** So lange nach dem Start beendet ein Tippen den Plank noch nicht. */
    static final long GUARD_MS = 1000;

    private final long go;
    private final int target; // Sekunden, 0 = ohne Ziel
    private final boolean beats; // Ton jede Sekunde, z. B. zum abwechselnden Beinheben
    private long tick = 0, beat = 0;
    private boolean started, half, reached;

    HoldClock(long now, int target, boolean beats) {
        this.beats = beats;
        go = now + COUNTDOWN_MS;
        this.target = target;
        half = target < 10; // bei sehr kurzen Sets kein Signal zur Hälfte
    }

    boolean holding(long now) { return now >= go; }

    boolean canTap(long now) { return now >= go + GUARD_MS; }

    /** Gehaltene ganze Sekunden. */
    int seconds(long now) { return now < go ? 0 : (int) ((now - go) / 1000); }

    /** Anzeige: Countdown, dann Restzeit bis zum Ziel bzw. ohne Ziel (oder darüber hinaus) die gehaltene Zeit. */
    int shown(long now, boolean down) {
        if (now < go) return (int) ceil(go - now);
        long left = target * 1000L - (now - go);
        return down && left > 0 ? (int) ceil(left) : seconds(now);
    }

    /** Fortschritt bis zum Ziel (0 bis 1), -1 ohne Ziel oder im Countdown. */
    float progress(long now) {
        if (target <= 0 || now < go) return -1f;
        return Math.min(1f, (now - go) / (target * 1000f));
    }

    int poll(long now) {
        if (now < go) return ticked(ceil(go - now));
        if (!started) { started = true; tick = 0; return GO; }
        boolean due = seconds(now) > beat;
        beat = seconds(now);
        int cue = goalCue(now);
        return cue == NONE && due && beats ? BEAT : cue; // die übrigen Signale ersetzen den Ton dieser Sekunde
    }

    /** Hälfte, letzte 3 Sekunden und Ziel. */
    private int goalCue(long now) {
        if (target <= 0 || reached) return NONE;
        long left = target * 1000L - (now - go);
        if (left <= 0) { reached = true; return TARGET; }
        if (!half && left <= target * 500L) { half = true; return HALF; }
        return ticked(ceil(left));
    }

    /** Signal in den letzten 3 Sekunden. */
    private int ticked(long secs) {
        if (secs > 3 || secs == tick) return NONE;
        tick = secs;
        return TICK;
    }

    private static long ceil(long ms) { return (ms + 999) / 1000; }
}

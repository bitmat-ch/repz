package app.liegestuetze;

import android.media.ToneGenerator;
import android.os.Handler;
import android.os.SystemClock;

/**
 * Geführter Modus: gibt das Tempo jeder Wiederholung mit Text und Tönen vor.
 * Tempo {runter, unten halten, hoch, oben halten} in Sekunden. Liegestütze beginnen oben (runter zuerst),
 * Klimmzüge und Sit-ups unten (hoch zuerst).
 */
final class TempoGuide {
    interface Listener { void onGuide(String label, float progress, int cycle); }

    private final Handler handler;
    private final RepCounter sound;
    private final Listener listener;
    private int[] order;      // Indizes in tempo in Ablaufreihenfolge
    private int[] tempo;
    private String[] labels;
    private int phase;
    private long phaseStart;
    private int cycle;
    private boolean running;

    TempoGuide(Handler h, RepCounter sound, Listener l) {
        this.handler = h;
        this.sound = sound;
        this.listener = l;
    }

    static boolean usable(int[] tempo) {
        return tempo != null && tempo.length == 4 && tempo[0] + tempo[1] + tempo[2] + tempo[3] > 0;
    }

    void start(int[] tempo, boolean upFirst) {
        stop();
        if (!usable(tempo)) return;
        this.tempo = tempo;
        labels = new String[]{L.t("RUNTER", "DOWN"), L.t("UNTEN HALTEN", "HOLD"), L.t("HOCH", "UP"), L.t("OBEN HALTEN", "HOLD")};
        order = upFirst ? new int[]{2, 3, 0, 1} : new int[]{0, 1, 2, 3};
        phase = -1;
        cycle = 0;
        running = true;
        next();
    }

    void stop() {
        running = false;
        handler.removeCallbacks(tick);
    }

    boolean running() { return running; }

    private void next() {
        do {
            phase = (phase + 1) % 4;
            if (phase == 0) cycle++;
        } while (tempo[order[phase]] == 0);
        phaseStart = SystemClock.elapsedRealtime();
        int which = order[phase];
        if (which == 0) sound.beep(ToneGenerator.TONE_DTMF_1, 150);
        else if (which == 2) sound.beep(ToneGenerator.TONE_DTMF_D, 150);
        else sound.beep(ToneGenerator.TONE_PROP_BEEP2, 60);
        handler.removeCallbacks(tick);
        handler.post(tick);
    }

    private final Runnable tick = new Runnable() {
        @Override public void run() {
            if (!running) return;
            long dur = tempo[order[phase]] * 1000L;
            long el = SystemClock.elapsedRealtime() - phaseStart;
            if (el >= dur) { next(); return; }
            listener.onGuide(labels[order[phase]], el / (float) dur, cycle);
            handler.postDelayed(this, 50);
        }
    };
}

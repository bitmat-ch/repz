package app.liegestuetze;

import android.media.ToneGenerator;
import android.os.Handler;
import android.os.SystemClock;

import app.liegestuetze.data.Settings;

/** Führt einen Plank mit Tönen durch Countdown, Halten und Ziel ({@link HoldClock}). */
final class HoldTimer {
    interface Listener {
        /** Countdown vorbei, die Zeit läuft. */
        void onHoldStart();
        /** Anzeige aktualisieren. */
        void onHoldTick();
        /** Ziel erreicht; die Zeit läuft weiter, bis {@link #stop} aufgerufen wird. */
        void onHoldTarget();
    }

    private final Handler handler;
    private final RepCounter sound;
    private final Settings settings;
    private final Listener listener;
    private HoldClock clock; // null = läuft nicht

    HoldTimer(Handler h, RepCounter sound, Settings s, Listener l) {
        this.handler = h;
        this.sound = sound;
        this.settings = s;
        this.listener = l;
    }

    private static long now() { return SystemClock.elapsedRealtime(); }

    /** Beginnt mit dem Countdown. target in Sekunden, 0 = so lange wie möglich. */
    void start(int target) {
        stop();
        clock = new HoldClock(now(), target, settings.plankBeat());
        handler.post(tick);
    }

    void stop() {
        handler.removeCallbacks(tick);
        clock = null;
    }

    boolean running() { return clock != null; }

    /** Countdown vorbei, der Plank wird gehalten. */
    boolean holding() { return clock != null && clock.holding(now()); }

    /** Ein Tippen darf den Plank beenden. */
    boolean canTap() { return clock != null && clock.canTap(now()); }

    /** Bisher gehaltene Sekunden, mindestens 1, sobald gehalten wird. */
    int seconds() { return holding() ? Math.max(1, clock.seconds(now())) : 0; }

    int shown(boolean down) { return clock == null ? 0 : clock.shown(now(), down); }

    float progress() { return clock == null ? -1f : clock.progress(now()); }

    private final Runnable tick = new Runnable() {
        @Override public void run() {
            if (clock == null) return;
            int cue = clock.poll(now());
            if (cue == HoldClock.TICK) {
                sound.beep(ToneGenerator.TONE_PROP_BEEP2, 100);
            } else if (cue == HoldClock.BEAT) {
                sound.beep(ToneGenerator.TONE_DTMF_1, 80);
            } else if (cue == HoldClock.GO) {
                sound.beep(ToneGenerator.TONE_PROP_ACK, 300);
                sound.vibrate(100);
                listener.onHoldStart();
            } else if (cue == HoldClock.HALF) {
                sound.beep(ToneGenerator.TONE_PROP_BEEP, 200);
            } else if (cue == HoldClock.TARGET) {
                sound.beep(ToneGenerator.TONE_CDMA_ALERT_CALL_GUARD, 500);
                sound.vibrate(300);
                listener.onHoldTarget();
            }
            if (clock == null) return; // im Callback beendet
            listener.onHoldTick();
            handler.postDelayed(this, 50);
        }
    };
}

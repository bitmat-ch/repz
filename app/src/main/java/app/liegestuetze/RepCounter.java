package app.liegestuetze;

import android.content.Context;
import android.hardware.Sensor;
import android.hardware.SensorEvent;
import android.hardware.SensorEventListener;
import android.hardware.SensorManager;
import android.media.AudioManager;
import android.media.ToneGenerator;
import android.os.SystemClock;
import android.os.VibrationEffect;
import android.os.Vibrator;
import android.view.MotionEvent;
import android.view.View;
import android.widget.Toast;

import app.liegestuetze.data.Exercise;
import app.liegestuetze.data.Settings;

/**
 * Zählt Wiederholungen: Liegestütze über Berührung (Nasentipp) und/oder den Näherungssensor,
 * Sit-ups über die Bewegung ({@link SitupDetector}). Klimmzüge werden von Hand eingetragen,
 * Planks misst {@link HoldTimer}; hier kommen dann nur Ton und Vibration her.
 * Berührung und Näherungssensor teilen sich eine Sperrzeit, damit ein Tipp, bei dem das Gesicht
 * gleichzeitig den Sensor verdeckt, nur einmal zählt.
 */
final class RepCounter implements SensorEventListener {
    interface Callback { void onRep(); }


    private final Context ctx;
    private final Settings settings;
    private final Callback cb;
    private final SensorManager sm;
    private final Sensor proximity, accelerometer;
    private final int counting;
    private final SitupDetector situps = new SitupDetector();
    private final Vibrator vibrator;
    private ToneGenerator tone;
    private boolean enabled;
    private boolean near;
    private long lastRep;
    private boolean soundOn;

    RepCounter(Context c, Settings s, String ex, Callback cb) {
        this.ctx = c;
        this.settings = s;
        this.cb = cb;
        sm = (SensorManager) c.getSystemService(Context.SENSOR_SERVICE);
        proximity = sm == null ? null : sm.getDefaultSensor(Sensor.TYPE_PROXIMITY);
        accelerometer = sm == null ? null : sm.getDefaultSensor(Sensor.TYPE_ACCELEROMETER);
        int m = Exercise.counting(ex);
        counting = m == Exercise.COUNT_MOTION && (accelerometer == null || !s.situpMotion()) ? Exercise.COUNT_HAND : m;
        vibrator = (Vibrator) c.getSystemService(Context.VIBRATOR_SERVICE);
        soundOn = s.sound();
    }

    /** Wiederholungen werden von Hand eingetragen. */
    boolean manual() { return counting == Exercise.COUNT_HAND; }

    /** Kurzer Hinweis auf der Zählfläche. */
    static String motionHint() { return L.t("Handy an die Brust, Ton abwarten", "Phone on chest, wait for beep"); }

    /** Wiederholungen werden über die Bewegung gezählt. */
    boolean motion() { return counting == Exercise.COUNT_MOTION; }

    boolean isSoundOn() { return soundOn; }

    void setSoundOn(boolean on) {
        soundOn = on;
        settings.setSound(on);
    }

    /** Berührungsfläche: zählt beim Aufsetzen (ACTION_DOWN). */
    void attachTouch(View v) {
        if (counting != Exercise.COUNT_FACE) return; // Hände und Kleidung berühren sonst den Bildschirm
        v.setOnTouchListener(new View.OnTouchListener() {
            @Override public boolean onTouch(View view, MotionEvent e) {
                if (e.getActionMasked() == MotionEvent.ACTION_DOWN) {
                    int m = settings.countMode();
                    if (m == Settings.MODE_BOTH || m == Settings.MODE_TOUCH) rep();
                    return true;
                }
                return e.getActionMasked() == MotionEvent.ACTION_UP || e.getActionMasked() == MotionEvent.ACTION_MOVE;
            }
        });
    }

    void start() {
        if (tone == null) {
            try { tone = new ToneGenerator(AudioManager.STREAM_MUSIC, 90); } catch (RuntimeException ignored) { tone = null; }
        }
        if (motion()) {
            situps.reset();
            sm.registerListener(this, accelerometer, SensorManager.SENSOR_DELAY_GAME);
            return;
        }
        if (manual() || counting == Exercise.COUNT_TIME) return;
        int m = settings.countMode();
        if (proximity != null && (m == Settings.MODE_BOTH || m == Settings.MODE_SENSOR)) {
            sm.registerListener(this, proximity, SensorManager.SENSOR_DELAY_GAME);
        }
    }

    void stop() {
        if (sm != null) sm.unregisterListener(this);
        if (tone != null) { tone.release(); tone = null; }
    }

    void setEnabled(boolean e) {
        enabled = e;
        if (e) situps.reset();
    }

    /** Sit-ups: Dauer aus dem geführten Tempo, 0 = kein Tempo. */
    void setSlowest(long ms) { situps.setSlowest(ms); }

    /** Anzahl mit −1 / +1 korrigiert. */
    void corrected() { situps.keep(); }

    /** Set von Hand beendet: true, wenn die letzte Wiederholung nur das Weglegen des Handys war. */
    boolean takeBack() {
        if (!motion() || !enabled || !situps.takeBack()) return false;
        Toast.makeText(ctx, L.t("Weglegen des Handys nicht mitgezählt (−1)", "Putting the phone down was not counted (−1)"), Toast.LENGTH_LONG).show();
        return true;
    }

    private boolean rep() {
        if (!enabled) return false;
        long now = SystemClock.uptimeMillis();
        if (now - lastRep < settings.lockoutMs()) return false;
        lastRep = now;
        beep(ToneGenerator.TONE_PROP_BEEP, 80);
        cb.onRep();
        return true;
    }

    void beep(int toneType, int ms) {
        if (soundOn && tone != null) tone.startTone(toneType, ms);
    }

    void vibrate(long ms) {
        if (settings.vibrate() && vibrator != null && vibrator.hasVibrator()) {
            vibrator.vibrate(VibrationEffect.createOneShot(ms, VibrationEffect.DEFAULT_AMPLITUDE));
        }
    }

    @Override public void onSensorChanged(SensorEvent e) {
        if (e.sensor.getType() == Sensor.TYPE_ACCELEROMETER) {
            if (!enabled) return;
            int r = situps.add(e.values[0], e.values[1], e.values[2], e.timestamp / 1000000L);
            if (r == SitupDetector.READY) {
                beep(ToneGenerator.TONE_PROP_ACK, 250);
                vibrate(80);
            } else if (r == SitupDetector.REP) {
                if (!rep()) situps.keep();
            }
            return;
        }
        float v = e.values[0];
        float max = proximity.getMaximumRange();
        float th = settings.proxThreshold();
        boolean isNear = th > 0 ? v < th : (v < Math.min(max, 5f) && v < max);
        // Zählen beim Annähern (Gesicht/Brust kommt nah an das Handy)
        if (isNear && !near) rep();
        near = isNear;
    }

    @Override public void onAccuracyChanged(Sensor sensor, int accuracy) {}
}

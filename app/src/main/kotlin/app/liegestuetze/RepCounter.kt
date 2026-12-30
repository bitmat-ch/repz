package app.liegestuetze

import android.annotation.SuppressLint
import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.media.AudioManager
import android.media.ToneGenerator
import android.os.SystemClock
import android.os.VibrationEffect
import android.os.Vibrator
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.widget.TextView
import app.liegestuetze.data.Exercise
import app.liegestuetze.data.Settings
import kotlin.math.max
import kotlin.math.min

/**
 * Zählt Wiederholungen: Liegestütze über Berührung (Nasentipp) und/oder den Näherungssensor,
 * Sit-ups über die Bewegung ([SitupDetector]). Klimmzüge werden von Hand eingetragen,
 * Planks misst [HoldTimer]; hier kommen dann nur Ton und Vibration her.
 * Berührung und Näherungssensor wertet [FaceDetector] gemeinsam aus, damit ein Absenken nur einmal zählt.
 */
internal class RepCounter(
    private val ctx: Context,
    private val settings: Settings,
    ex: String,
    private val callback: Callback,
) : SensorEventListener {
    fun interface Callback {
        fun onRep()
    }

    private val sm = ctx.getSystemService(Context.SENSOR_SERVICE) as SensorManager?
    private val proximity = sm?.getDefaultSensor(Sensor.TYPE_PROXIMITY)
    private val accelerometer = sm?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
    private val vibrator = ctx.getSystemService(Context.VIBRATOR_SERVICE) as Vibrator?
    private val counting = Exercise.counting(ex).let {
        if (it == Exercise.COUNT_MOTION && (accelerometer == null || !settings.situpMotion())) Exercise.COUNT_HAND else it
    }
    private val situps = SitupDetector()
    private var tone: ToneGenerator? = null
    private var enabled = false
    private val face = FaceDetector().apply {
        enabled = false
        minGap = settings.lockoutMs().toLong()
    }
    private var lastRep = 0L

    var soundOn = settings.sound()
        set(on) {
            field = on
            settings.setSound(on)
        }

    /** Wiederholungen werden von Hand eingetragen. */
    fun manual(): Boolean = counting == Exercise.COUNT_HAND

    /** Wiederholungen werden über die Bewegung gezählt. */
    fun motion(): Boolean = counting == Exercise.COUNT_MOTION

    /** Kurzer Hinweis auf der Zählfläche, wenn das Handy selbst zählt. */
    fun hint(): String = if (motion()) L.t("Handy an die Brust, Ton abwarten", "Phone on chest, wait for beep")
        else L.t("Nase hier antippen", "Tap with your nose")

    /** Berührungsfläche: zählt beim Aufsetzen (ACTION_DOWN). */
    @SuppressLint("ClickableViewAccessibility")
    fun attachTouch(v: View) {
        if (counting != Exercise.COUNT_FACE) return // Hände und Kleidung berühren sonst den Bildschirm
        v.setOnTouchListener { _, e ->
            when (e.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    if ((proximity == null || settings.countMode() != Settings.MODE_SENSOR) && face.touch(SystemClock.uptimeMillis())) count()
                    true
                }
                MotionEvent.ACTION_UP -> {
                    face.release()
                    true
                }
                MotionEvent.ACTION_MOVE -> true
                MotionEvent.ACTION_CANCEL -> {
                    face.release()
                    false
                }
                else -> false
            }
        }
    }

    fun start() {
        if (tone == null) {
            tone = try { ToneGenerator(AudioManager.STREAM_MUSIC, 90) } catch (e: RuntimeException) { null }
        }
        if (motion()) {
            situps.reset()
            sm?.registerListener(this, accelerometer, SensorManager.SENSOR_DELAY_GAME)
        } else if (counting == Exercise.COUNT_FACE && proximity != null && settings.countMode() != Settings.MODE_TOUCH) {
            sm?.registerListener(this, proximity, SensorManager.SENSOR_DELAY_GAME)
        }
    }

    fun stop() {
        sm?.unregisterListener(this)
        tone?.release()
        tone = null
    }

    fun setEnabled(e: Boolean) {
        enabled = e
        face.enabled = e
        face.reset()
        if (e) situps.reset()
    }

    /** Geführtes Tempo {runter, unten, hoch, oben} in Sekunden, null = kein Tempo. */
    fun setTempo(t: IntArray?) {
        situps.setSlowest(if (t == null) 0 else (t[0] + t[2] + t[3]) * 1000L)
        // Im Tempo ist die nächste Wiederholung frühestens nach dem halben Durchgang möglich: Wackeln unten zählt nicht doppelt.
        face.minGap = max(settings.lockoutMs().toLong(), (t?.sum() ?: 0) * 500L)
    }

    private fun rep() {
        val now = SystemClock.uptimeMillis()
        if (now - lastRep < settings.lockoutMs()) return
        lastRep = now
        count()
    }

    private fun count() {
        if (soundOn && settings.repSound()) tone?.startTone(ToneGenerator.TONE_PROP_BEEP, 80)
        callback.onRep()
    }

    /** Signal, z. B. am Pausenende, beim Set-Ziel oder im geführten Tempo. */
    fun beep(toneType: Int, ms: Int) {
        if (soundOn && settings.signalSound()) tone?.startTone(toneType, ms)
    }

    fun vibrate(ms: Long) {
        if (settings.vibrate() && vibrator != null && vibrator.hasVibrator()) {
            vibrator.vibrate(VibrationEffect.createOneShot(ms, VibrationEffect.DEFAULT_AMPLITUDE))
        }
    }

    override fun onSensorChanged(e: SensorEvent) {
        if (e.sensor.type == Sensor.TYPE_ACCELEROMETER) onMotion(e) else onProximity(e.values[0], e.sensor.maximumRange)
    }

    private fun onMotion(e: SensorEvent) {
        if (!enabled) return
        when (situps.add(e.values[0].toDouble(), e.values[1].toDouble(), e.values[2].toDouble(), e.timestamp / 1000000L)) {
            SitupDetector.READY -> {
                beep(ToneGenerator.TONE_PROP_ACK, 250)
                vibrate(80)
            }
            SitupDetector.REP -> rep()
        }
    }

    /** Zählen beim Annähern (Gesicht/Brust kommt nah an das Handy). */
    private fun onProximity(v: Float, max: Float) {
        val threshold = settings.proxThreshold()
        val isNear = if (threshold > 0) v < threshold else v < min(max, 5f)
        if (face.sensor(isNear, SystemClock.uptimeMillis())) count()
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {}
}

/** Knopf „Ton an/aus“ in der Kopfzeile. */
internal fun Context.soundButton(counter: RepCounter): TextView = label("", 13, Ui.TEXT, true).apply {
    fun show() {
        text = if (counter.soundOn) L.t("Ton an", "Sound on") else L.t("Ton aus", "Sound off")
        setTextColor(if (counter.soundOn) Ui.TEXT else Ui.MUTED)
    }
    gravity = Gravity.CENTER
    pad(12, 0, 12, 0)
    background = rounded(Ui.SURFACE, 22)
    onClick {
        counter.soundOn = !counter.soundOn
        show()
    }
    show()
}

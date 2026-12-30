package app.liegestuetze

import android.app.Activity
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.Bundle
import android.os.SystemClock
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.SeekBar
import android.widget.TextView
import android.widget.Toast
import app.liegestuetze.data.Settings
import kotlin.math.min

/**
 * Näherungssensor kalibrieren: Live-Wert anzeigen, Werte für "fern" und "nah" messen,
 * daraus die Schaltschwelle setzen. Dazu die Zählsperre (Mindestabstand zwischen zwei Wdh.).
 * Viele Handys liefern nur zwei Werte (z. B. 0 und 5 cm): dann gibt es wenig zu kalibrieren.
 */
class CalibrationActivity : Activity(), SensorEventListener {
    private lateinit var settings: Settings
    private var sm: SensorManager? = null
    private var prox: Sensor? = null

    private var current: Float? = null
    private var far: Float? = null
    private var near: Float? = null
    private val seen = sortedSetOf<Float>()
    private var testCount = 0
    private var wasNear = false
    private var lastRep = 0L

    private lateinit var live: TextView
    private lateinit var info: TextView
    private lateinit var thresholdView: TextView
    private lateinit var testView: TextView
    private lateinit var lockoutView: TextView

    override fun onCreate(b: Bundle?) {
        Ui.init(this)
        super.onCreate(b)
        settings = Settings(this)
        sm = getSystemService(SENSOR_SERVICE) as SensorManager?
        prox = sm?.getDefaultSensor(Sensor.TYPE_PROXIMITY)

        val content = vertical().apply { pad(20, 20, 20, 20) }
        prox?.let { addSensor(content, it) }
            ?: content.addView(label(L.t("Dieses Gerät hat keinen Näherungssensor.", "This device has no proximity sensor."), 17, Ui.TEXT))
        addLockout(content)
        setContentView(vertical().apply {
            setBackgroundColor(Ui.BG)
            addView(topBar(L.t("Sensor kalibrieren", "Calibrate sensor")))
            addView(ScrollView(context).apply { addView(content) }, params(MATCH, 0, 1f))
        })
        update()
    }

    private fun addSensor(c: LinearLayout, sensor: Sensor) = with(c) {
        live = label("", 44, Ui.ACCENT_TEXT, true)
        info = label("", 15, Ui.TEXT)
        thresholdView = label("", 16, Ui.TEXT)
        testView = label("", 18, Ui.ACCENT_TEXT, true)
        addView(label(sensor.name + "  ·  " + L.t("Bereich 0 bis ", "range 0 to ") + fmt(sensor.maximumRange), 14, Ui.MUTED))
        addView(live, fillWidth(0, 12))
        addView(info, fillWidth(0, 8))
        addView(label(L.t("1. Nichts vor den Sensor halten (oben neben der Kamera) und „Fern messen“ tippen.\n2. Sensor mit der Hand oder dem Gesicht in Liegestütz-Abstand abdecken und „Nah messen“ tippen.",
            "1. Keep the sensor (top, next to the camera) uncovered and tap “Measure far”.\n2. Cover the sensor with your hand or face at push-up distance and tap “Measure near”."), 15, Ui.MUTED), fillWidth(0, 16))
        addView(horizontal().apply {
            addView(secondary(L.t("Fern messen", "Measure far")).onClick {
                far = current
                update()
            }, params(0, 52, 1f, right = 8))
            addView(secondary(L.t("Nah messen", "Measure near")).onClick {
                near = current
                update()
            }, params(0, 52, 1f))
        }, fillWidth(0, 10))
        addView(thresholdView, fillWidth(0, 12))
        addView(primary(L.t("Schwelle speichern", "Save threshold")).onClick(::saveThreshold), fillWidth(54, 8))
        addView(secondary(L.t("Auf Standard zurücksetzen", "Reset to default")).onClick {
            settings.setProxThreshold(0f)
            far = null
            near = null
            update()
            toast(L.t("Standard aktiv", "Default active"))
        }, fillWidth(50, 8))
        addView(testView, fillWidth(0, 18))
    }

    /** Zählsperre, einstellbar in Schritten von 50 ms. */
    private fun addLockout(c: LinearLayout) = with(c) {
        addView(label(L.t("Zählsperre (Mindestabstand zwischen zwei Wiederholungen)", "Lockout (minimum time between two reps)"), 15, Ui.MUTED, true), fillWidth(0, 24))
        lockoutView = label("", 18, Ui.ACCENT_TEXT, true)
        addView(lockoutView)
        addView(SeekBar(context).apply {
            max = (LOCKOUT_MAX - LOCKOUT_MIN) / LOCKOUT_STEP
            progress = (settings.lockoutMs() - LOCKOUT_MIN) / LOCKOUT_STEP
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(s: SeekBar?, v: Int, fromUser: Boolean) {
                    settings.setLockoutMs(LOCKOUT_MIN + v * LOCKOUT_STEP)
                    update()
                }
                override fun onStartTrackingTouch(s: SeekBar?) {}
                override fun onStopTrackingTouch(s: SeekBar?) {}
            })
        }, fillWidth(48, 4))
        addView(label(L.t("Höher, wenn doppelt gezählt wird; niedriger, wenn schnelle Wiederholungen fehlen. Standard 600 ms.",
            "Higher if reps are counted twice; lower if fast reps are missed. Default 600 ms."), 14, Ui.MUTED))
    }

    private fun fmt(v: Float?): String = if (v == null) "–" else String.format(L.locale(), "%.1f", v)

    /** Mitte zwischen fern und nah, null solange nicht beides gemessen ist. */
    private fun proposed(): Float? {
        val f = far ?: return null
        val n = near ?: return null
        return if (f > n) (f + n) / 2f else null
    }

    private fun effectiveThreshold(s: Sensor): Float = settings.proxThreshold().let { if (it > 0) it else min(s.maximumRange, 5f) }

    private fun saveThreshold() {
        val threshold = proposed()
        if (threshold == null) {
            Toast.makeText(this, L.t("Bitte erst fern und nah messen (fern muss größer sein).", "Measure far and near first (far must be larger)."), Toast.LENGTH_LONG).show()
            return
        }
        settings.setProxThreshold(threshold)
        toast(L.t("Schwelle gespeichert: ", "Threshold saved: ") + fmt(threshold))
        update()
    }

    private fun toast(s: String) = Toast.makeText(this, s, Toast.LENGTH_SHORT).show()

    private fun update() {
        lockoutView.text = "${settings.lockoutMs()} ms"
        val sensor = prox ?: return
        live.text = fmt(current)
        info.text = L.t("Gesehen: ", "Seen: ") + (if (seen.isEmpty()) "–" else fmt(seen.first()) + " … " + fmt(seen.last())) +
            if (seen.size == 2) L.t("\nDein Sensor meldet nur „nah“ oder „fern“. Eine Kalibrierung ändert dann kaum etwas; die Zählsperre hilft eher.",
                "\nYour sensor only reports “near” or “far”. Calibration changes little then; the lockout helps more.") else ""
        thresholdView.text = L.t("Fern: ", "Far: ") + fmt(far) + "   " + L.t("Nah: ", "Near: ") + fmt(near) +
            "\n" + L.t("Vorschlag: ", "Proposal: ") + fmt(proposed()) + "   " + L.t("Aktiv: ", "Active: ") + fmt(effectiveThreshold(sensor)) +
            if (settings.proxThreshold() > 0) "" else L.t(" (Standard)", " (default)")
        testView.text = L.t("Test: Sensor abdecken zählt hier mit → ", "Test: covering the sensor counts here → ") + testCount
    }

    override fun onSensorChanged(e: SensorEvent) {
        val v = e.values[0]
        current = v
        seen += v
        val isNear = v < effectiveThreshold(e.sensor)
        val now = SystemClock.uptimeMillis()
        if (isNear && !wasNear && now - lastRep >= settings.lockoutMs()) {
            testCount++
            lastRep = now
        }
        wasNear = isNear
        update()
    }

    override fun onAccuracyChanged(s: Sensor?, accuracy: Int) {}

    override fun onResume() {
        super.onResume()
        if (prox != null) sm?.registerListener(this, prox, SensorManager.SENSOR_DELAY_GAME)
    }

    override fun onPause() {
        super.onPause()
        sm?.unregisterListener(this)
    }

    private companion object {
        const val LOCKOUT_MIN = 200
        const val LOCKOUT_MAX = 1500
        const val LOCKOUT_STEP = 50
    }
}

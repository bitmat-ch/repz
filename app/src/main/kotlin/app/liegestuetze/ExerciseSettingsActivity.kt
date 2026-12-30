package app.liegestuetze

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.widget.LinearLayout
import app.liegestuetze.data.Exercise
import app.liegestuetze.data.Settings

/** Einstellungen einer Übung, für alle gleich aufgebaut: wie gezählt wird, kurze Hilfe, Ziele. */
class ExerciseSettingsActivity : Activity() {
    private lateinit var s: Settings
    private lateinit var ex: String
    private lateinit var goals: SettingsRow

    override fun onCreate(b: Bundle?) {
        Ui.init(this)
        super.onCreate(b)
        s = Settings(this)
        ex = intent.getStringExtra(EXTRA_EXERCISE) ?: Exercise.PUSHUP
        goals = SettingsRow(this, L.t("Monats- und Jahresziel", "Monthly and yearly goal")) { GoalDialog.show(this, ex, ::refresh) }
        settingsScreen(Exercise.name(ex), vertical().apply {
            addView(heading(L.t("Zählen", "Counting")))
            when (Exercise.counting(ex)) {
                Exercise.COUNT_FACE -> addFace(this)
                Exercise.COUNT_MOTION -> addMotion(this)
                Exercise.COUNT_TIME -> addTime(this)
                else -> addView(note(L.t("Du trägst die Wiederholungen nach jedem Set von Hand ein.", "You enter the reps by hand after each set.")))
            }
            addView(heading(L.t("Ziele", "Goals")))
            addView(rowGroup(listOf(goals)))
        })
    }

    override fun onResume() {
        super.onResume()
        refresh()
    }

    private fun refresh() = goals.value(GoalDialog.summary(s, ex).ifEmpty { L.t("Kein Ziel", "No goal") })

    private fun addFace(c: LinearLayout) = with(c) {
        val sensor = hasProximity()
        val modes = listOf(Settings.MODE_BOTH, Settings.MODE_TOUCH, Settings.MODE_SENSOR)
        addView(choice(listOf(L.t("Nasentipp und Näherungssensor", "Nose tap and proximity sensor"),
            L.t("Nur Nasentipp", "Nose tap only"), L.t("Nur Näherungssensor", "Proximity sensor only")),
            modes.indexOf(if (sensor) s.countMode() else Settings.MODE_TOUCH), enabled = { sensor || modes[it] == Settings.MODE_TOUCH }) { s.setCountMode(modes[it]) })
        addView(note(if (sensor)
            L.t("Der Sensor sitzt meist oben neben der Frontkamera. Leg das Handy so hin, dass Gesicht oder Brust ihn unten verdecken.",
                "The sensor usually sits at the top next to the front camera. Place the phone so your face or chest covers it at the bottom.")
            else L.t("Dieses Handy hat keinen Näherungssensor, es zählt nur per Nasentipp.", "This phone has no proximity sensor, it counts by nose tap only.")), fillWidth(0, 6))
        val calibrate = SettingsRow(context, L.t("Näherungssensor kalibrieren", "Calibrate proximity sensor")) {
            startActivity(Intent(context, CalibrationActivity::class.java))
        }
        calibrate.value(if (sensor) L.t("Wenn der Sensor zu früh oder gar nicht zählt", "If the sensor counts too early or not at all")
            else L.t("Kein Näherungssensor vorhanden", "No proximity sensor"))
        if (!sensor) calibrate.disable()
        addView(rowGroup(listOf(calibrate)), fillWidth(0, 14))
    }

    private fun addMotion(c: LinearLayout) = with(c) {
        val sensor = hasMotion()
        addView(choice(listOf(L.t("Bewegung (Handy an der Brust)", "Motion (phone on your chest)"), L.t("Von Hand pro Set", "By hand per set")),
            if (sensor && s.situpMotion()) 0 else 1, enabled = { sensor || it == 1 }) { s.setSitupMotion(it == 0) })
        addView(note(if (sensor)
            L.t("Halte das Handy an den Rändern flach an die Brust, Bildschirm nach außen. Bleib kurz ruhig liegen: Nach dem Ton zählt jede Wiederholung, sobald du wieder liegst.",
                "Hold the phone by its edges flat on your chest, screen facing out. Lie still for a moment: after the beep, each rep counts once you are back down.")
            else L.t("Dieses Handy hat keinen Bewegungssensor, du trägst Sit-ups von Hand ein.", "This phone has no motion sensor, you enter sit-ups by hand.")), fillWidth(0, 6))
    }

    private fun addTime(c: LinearLayout) = with(c) {
        addView(note(L.t("Gemessen wird die gehaltene Zeit, nach 5 Sekunden Countdown.", "The time you hold is measured, after a 5 second countdown.")))
        addView(toggle(L.t("Ton jede Sekunde", "Beep every second"), s.plankBeat(), s::setPlankBeat), fillWidth(0, 8))
        addView(note(L.t("Gibt den Takt vor, z. B. um die Beine abwechselnd zu heben. Nur hörbar, wenn die Töne in der Session an sind.",
            "Sets a rhythm, e.g. for alternating leg lifts. Only audible if sounds are on during the session.")))
    }

    companion object {
        private const val EXTRA_EXERCISE = "exercise"

        fun intent(c: Context, ex: String): Intent = Intent(c, ExerciseSettingsActivity::class.java).putExtra(EXTRA_EXERCISE, ex)
    }
}

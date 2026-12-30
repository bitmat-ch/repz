package app.liegestuetze

import android.app.Activity
import android.os.Bundle
import android.widget.LinearLayout
import android.widget.SeekBar
import app.liegestuetze.data.Settings

/** Einstellungen, die für jede Session gelten: Tempo, Auto-Pause, Ton, Vibration und Zählsperre. */
class SessionSettingsActivity : Activity() {
    private lateinit var s: Settings

    override fun onCreate(b: Bundle?) {
        Ui.init(this)
        super.onCreate(b)
        s = Settings(this)
        settingsScreen("Session", vertical().apply {
            addView(heading(L.t("Ablauf", "Flow")))
            addView(toggle(L.t("Geführtes Tempo", "Guided tempo"), s.guided(), s::setGuided))
            addView(note(L.t("Zeigt und tönt, wann es runter und hoch geht. Das Tempo stellst du beim Level ein (✎, Experten).",
                "Shows and beeps when to go down and up. Set the tempo in the level (✎, Expert).")))
            addView(toggle(L.t("Beim Set-Ziel automatisch in die Pause", "Go to rest automatically at set goal"), s.autoAdvance(), s::setAutoAdvance), fillWidth(0, 8))
            addView(note(L.t("Wie lang die Pause ist, stellst du beim Level ein.", "Set the length of the rest in the level.")))

            addView(heading(L.t("Rückmeldung", "Feedback")))
            addView(toggle(L.t("Töne", "Sounds"), s.sound(), s::setSound))
            addView(note(L.t("Beim Zählen, im geführten Tempo, am Pausenende und bei Planks.", "When counting, in guided tempo, at the end of a rest and for planks.")))
            addView(toggle("Vibration", s.vibrate(), s::setVibrate), fillWidth(0, 8))
            addView(note(L.t("Beim Set-Ziel und am Pausenende.", "At the set goal and at the end of a rest.")))
            addLockout(this)
        })
    }

    /** Zählsperre, einstellbar in Schritten von 50 ms. */
    private fun addLockout(c: LinearLayout) = with(c) {
        fun text() = "${s.lockoutMs()} ms"
        val name = L.t("Zählsperre", "Lockout")
        val value = label(text(), 18, Ui.ACCENT_TEXT, true)
        addView(heading(name))
        addView(value)
        addView(SeekBar(context).apply {
            contentDescription = name
            max = (LOCKOUT_MAX - LOCKOUT_MIN) / LOCKOUT_STEP
            progress = (s.lockoutMs() - LOCKOUT_MIN) / LOCKOUT_STEP
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(bar: SeekBar?, v: Int, fromUser: Boolean) {
                    if (fromUser) s.setLockoutMs(LOCKOUT_MIN + v * LOCKOUT_STEP)
                    value.text = text()
                }
                override fun onStartTrackingTouch(bar: SeekBar?) {}
                override fun onStopTrackingTouch(bar: SeekBar?) {}
            })
        }, fillWidth(48, 4))
        addView(note(L.t("Mindestabstand zwischen zwei Wiederholungen bei Liegestützen und Sit-ups. Höher, wenn doppelt gezählt wird; niedriger, wenn schnelle Wiederholungen fehlen. Standard 600 ms.",
            "Minimum time between two reps for push-ups and sit-ups. Higher if reps are counted twice; lower if fast reps are missed. Default 600 ms.")))
    }

    private companion object {
        const val LOCKOUT_MIN = 200
        const val LOCKOUT_MAX = 1500
        const val LOCKOUT_STEP = 50
    }
}

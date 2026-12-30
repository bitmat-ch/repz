package app.liegestuetze

import android.media.ToneGenerator
import android.os.Handler
import android.os.SystemClock

/**
 * Geführter Modus: gibt das Tempo jeder Wiederholung mit Text, Tönen und Höhe vor ([TempoClock]).
 * Tempo {runter, unten halten, hoch, oben halten} in Sekunden. Liegestütze beginnen oben (runter zuerst),
 * Klimmzüge und Sit-ups unten (hoch zuerst).
 */
internal class TempoGuide(private val handler: Handler, private val sound: RepCounter, private val listener: Listener) {
    fun interface Listener {
        /** Text der Phase mit Restsekunden, dazu die Höhe des Oberkörpers (1 = oben, 0 = unten). */
        fun onGuide(label: String, level: Float)
    }

    private var clock: TempoClock? = null // null = läuft nicht

    private val tick = object : Runnable {
        override fun run() {
            val c = clock ?: return
            var event = TempoClock.NONE
            while (true) event = c.poll(now()).takeIf { it != TempoClock.NONE } ?: break
            beep(event, c.phase)
            listener.onGuide("${name(c.phase)}  ${c.left(now())}", c.level(now()))
            // Bild für Bild bewegen, Töne aber genau zum Zeitpunkt
            if (clock != null) handler.postDelayed(this, (c.nextAt - now()).coerceIn(1, FRAME_MS))
        }
    }

    private fun now() = SystemClock.elapsedRealtime()

    private fun beep(event: Int, phase: Int) {
        if (event == TempoClock.SECOND) sound.beep(ToneGenerator.TONE_PROP_BEEP2, 40)
        if (event == TempoClock.PHASE) when (phase) {
            TempoClock.DOWN -> sound.beep(ToneGenerator.TONE_DTMF_1, 150)
            TempoClock.UP -> sound.beep(ToneGenerator.TONE_DTMF_D, 150)
            else -> sound.beep(ToneGenerator.TONE_DTMF_5, 100)
        }
    }

    private fun name(phase: Int) = when (phase) {
        TempoClock.DOWN -> L.t("RUNTER", "DOWN")
        TempoClock.BOTTOM -> L.t("UNTEN HALTEN", "HOLD LOW")
        TempoClock.UP -> L.t("HOCH", "UP")
        TempoClock.TOP -> L.t("OBEN HALTEN", "HOLD HIGH")
        else -> L.t("BEREIT", "READY")
    }

    fun start(tempo: IntArray, upFirst: Boolean) {
        stop()
        if (!usable(tempo)) return
        clock = TempoClock(now(), tempo, upFirst)
        handler.post(tick)
    }

    fun stop() {
        clock = null
        handler.removeCallbacks(tick)
    }

    fun running(): Boolean = clock != null

    companion object {
        private const val FRAME_MS = 16L

        fun usable(tempo: IntArray): Boolean = tempo.size == 4 && tempo.sum() > 0
    }
}

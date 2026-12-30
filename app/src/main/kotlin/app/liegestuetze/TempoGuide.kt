package app.liegestuetze

import android.media.ToneGenerator
import android.os.Handler
import android.os.SystemClock

/**
 * Geführter Modus: gibt das Tempo jeder Wiederholung mit Text und Tönen vor.
 * Tempo {runter, unten halten, hoch, oben halten} in Sekunden. Liegestütze beginnen oben (runter zuerst),
 * Klimmzüge und Sit-ups unten (hoch zuerst).
 */
internal class TempoGuide(private val handler: Handler, private val sound: RepCounter, private val listener: Listener) {
    fun interface Listener {
        fun onGuide(label: String, cycle: Int)
    }

    private var tempo = IntArray(4)
    private var order = DOWN_FIRST // Indizes in tempo in Ablaufreihenfolge
    private var labels = emptyArray<String>()
    private var phase = 0
    private var phaseStart = 0L
    private var cycle = 0
    private var running = false

    private val tick = object : Runnable {
        override fun run() {
            if (!running) return
            if (SystemClock.elapsedRealtime() - phaseStart >= tempo[order[phase]] * 1000L) {
                next()
                return
            }
            listener.onGuide(labels[order[phase]], cycle)
            handler.postDelayed(this, 50)
        }
    }

    fun start(tempo: IntArray, upFirst: Boolean) {
        stop()
        if (!usable(tempo)) return
        this.tempo = tempo
        labels = arrayOf(L.t("RUNTER", "DOWN"), L.t("UNTEN HALTEN", "HOLD"), L.t("HOCH", "UP"), L.t("OBEN HALTEN", "HOLD"))
        order = if (upFirst) UP_FIRST else DOWN_FIRST
        phase = -1
        cycle = 0
        running = true
        next()
    }

    fun stop() {
        running = false
        handler.removeCallbacks(tick)
    }

    fun running(): Boolean = running

    private fun next() {
        do {
            phase = (phase + 1) % 4
            if (phase == 0) cycle++
        } while (tempo[order[phase]] == 0)
        phaseStart = SystemClock.elapsedRealtime()
        when (order[phase]) {
            0 -> sound.beep(ToneGenerator.TONE_DTMF_1, 150)
            2 -> sound.beep(ToneGenerator.TONE_DTMF_D, 150)
            else -> sound.beep(ToneGenerator.TONE_PROP_BEEP2, 60)
        }
        handler.removeCallbacks(tick)
        handler.post(tick)
    }

    companion object {
        private val DOWN_FIRST = intArrayOf(0, 1, 2, 3)
        private val UP_FIRST = intArrayOf(2, 3, 0, 1)

        fun usable(tempo: IntArray): Boolean = tempo.size == 4 && tempo.sum() > 0
    }
}

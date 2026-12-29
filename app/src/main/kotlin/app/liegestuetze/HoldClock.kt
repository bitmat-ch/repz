package app.liegestuetze

import kotlin.math.min

/**
 * Zeitmessung für einen Plank: Countdown, dann Halten. Rechnet nur mit Zeitpunkten (kein Mitzählen von Ticks),
 * darum driftet nichts. Ohne Android-Klassen, damit sie testbar ist.
 */
internal class HoldClock(now: Long, private val target: Int, private val beats: Boolean) {
    private val go = now + COUNTDOWN_MS
    private var tick = 0L
    private var beat = 0L
    private var started = false
    private var half = target < 10 // bei sehr kurzen Sets kein Signal zur Hälfte
    private var reached = false

    fun holding(now: Long) = now >= go

    fun canTap(now: Long) = now >= go + GUARD_MS

    /** Gehaltene ganze Sekunden. */
    fun seconds(now: Long): Int = if (now < go) 0 else ((now - go) / 1000).toInt()

    /** Anzeige: Countdown, dann Restzeit bis zum Ziel bzw. ohne Ziel (oder darüber hinaus) die gehaltene Zeit. */
    fun shown(now: Long, down: Boolean): Int {
        if (now < go) return ceil(go - now).toInt()
        val left = target * 1000L - (now - go)
        return if (down && left > 0) ceil(left).toInt() else seconds(now)
    }

    /** Fortschritt bis zum Ziel (0 bis 1), -1 ohne Ziel oder im Countdown. */
    fun progress(now: Long): Float =
        if (target <= 0 || now < go) -1f else min(1f, (now - go) / (target * 1000f))

    fun poll(now: Long): Int {
        if (now < go) return ticked(ceil(go - now))
        if (!started) { started = true; tick = 0; return GO }
        val due = seconds(now) > beat
        beat = seconds(now).toLong()
        val cue = goalCue(now)
        return if (cue == NONE && due && beats) BEAT else cue // die übrigen Signale ersetzen den Ton dieser Sekunde
    }

    /** Hälfte, letzte 3 Sekunden und Ziel. */
    private fun goalCue(now: Long): Int {
        if (target <= 0 || reached) return NONE
        val left = target * 1000L - (now - go)
        if (left <= 0) { reached = true; return TARGET }
        if (!half && left <= target * 500L) { half = true; return HALF }
        return ticked(ceil(left))
    }

    /** Signal in den letzten 3 Sekunden. */
    private fun ticked(secs: Long): Int {
        if (secs > 3 || secs == tick) return NONE
        tick = secs
        return TICK
    }

    companion object {
        const val NONE = 0
        const val TICK = 1
        const val GO = 2
        const val HALF = 3
        const val TARGET = 4
        const val BEAT = 5
        const val COUNTDOWN_MS = 5000L
        /** So lange nach dem Start beendet ein Tippen den Plank noch nicht. */
        const val GUARD_MS = 1000L

        private fun ceil(ms: Long) = (ms + 999) / 1000
    }
}

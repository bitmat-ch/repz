package app.liegestuetze

/**
 * Zeitlicher Ablauf des geführten Modus, ohne Android-Klassen, damit er prüfbar ist.
 * Vorlauf von [LEAD_SECS] Sekunden, dann fortlaufend die vier Phasen. Jede Phase beginnt genau am Ende
 * der vorherigen und nicht erst, wenn [poll] es bemerkt. So summieren sich kleine Verspätungen nicht auf.
 */
internal class TempoClock(start: Long, private val tempo: IntArray, upFirst: Boolean) {
    private val order = if (upFirst) intArrayOf(UP, TOP, DOWN, BOTTOM) else intArrayOf(DOWN, BOTTOM, UP, TOP)
    private var index = -1 // Stelle in order, -1 = Vorlauf
    private var phaseStart = start
    private var ticks = -1 // gemeldete Sekunden der Phase

    /** DOWN, BOTTOM, UP, TOP oder LEAD. */
    val phase get() = if (index < 0) LEAD else order[index]
    private val phaseEnd get() = phaseStart + (if (index < 0) LEAD_SECS else tempo[phase]) * 1000L

    /** Zeitpunkt des nächsten Ereignisses. */
    val nextAt get() = minOf(phaseEnd, phaseStart + (ticks + 1) * 1000L)

    /** Nächstes fälliges Ereignis; so oft aufrufen, bis NONE kommt. */
    fun poll(now: Long): Int {
        if (now >= phaseEnd) {
            phaseStart = phaseEnd
            do index = (index + 1) % order.size while (tempo[phase] == 0)
            ticks = 0
            return PHASE
        }
        if (now < nextAt) return NONE
        ticks++
        return SECOND
    }

    /** Restliche Sekunden der Phase, aufgerundet. */
    fun left(now: Long): Int = ((phaseEnd - now + 999) / 1000).toInt()

    /** Höhe des Oberkörpers: 1 = oben, 0 = unten. */
    fun level(now: Long): Float {
        val done = if (index < 0) 0f else ((now - phaseStart).toFloat() / (phaseEnd - phaseStart)).coerceIn(0f, 1f)
        return when (phase) {
            DOWN -> 1 - done
            BOTTOM -> 0f
            UP -> done
            TOP -> 1f
            else -> if (order[0] == DOWN) 1f else 0f
        }
    }

    companion object {
        /** Phasen, zugleich Index in tempo. */
        const val DOWN = 0
        const val BOTTOM = 1
        const val UP = 2
        const val TOP = 3
        const val LEAD = 4

        /** Ereignisse. */
        const val NONE = 0
        const val SECOND = 1 // eine Sekunde innerhalb der Phase
        const val PHASE = 2 // neue Phase

        const val LEAD_SECS = 3
    }
}

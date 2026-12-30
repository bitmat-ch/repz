package app.liegestuetze.data

import kotlin.math.min

/** Zeichnet während eines Trainings Satzbeginn, Satzende und Zeitstempel jeder Wiederholung auf. */
class SetRecorder {
    private class Times(val start: Long) {
        var end = 0L
        val reps = mutableListOf<Long>()
    }

    private val startedAt = now()
    private val sets = mutableListOf<Times>()

    fun startedAt(): Long = startedAt

    /** Neuen Satz beginnen (Index = Anzahl bisheriger Sätze). */
    fun startSet() {
        sets.add(Times(now()))
    }

    fun rep() {
        if (sets.isEmpty()) startSet()
        sets.last().let { it.reps.add(if (it.end == 0L) now() else it.end) } // nach dem Set von Hand ergänzt
    }

    /** Korrektur -1: letzten Zeitstempel des letzten Satzes entfernen. */
    fun undoRep() {
        sets.lastOrNull()?.reps?.removeLastOrNull()
    }

    fun endSet() {
        sets.lastOrNull()?.let { if (it.end == 0L) it.end = now() }
    }

    fun setCount(): Int = sets.size

    /** Baut die Session; nur die ersten n Sätze werden übernommen. */
    fun build(type: String, planId: String?, reps: IntArray, targets: IntArray, exercise: String): Session {
        endSet()
        val used = sets.take(min(reps.size, sets.size))
        return Session(startedAt, startedAt, type, planId, reps, targets, exercise, now(),
            used.map { it.start }.toLongArray(), used.map { it.end }.toLongArray(),
            used.map { it.reps.toLongArray() }.toTypedArray())
    }

    private fun now() = System.currentTimeMillis()
}

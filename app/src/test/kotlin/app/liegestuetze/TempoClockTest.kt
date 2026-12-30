package app.liegestuetze

import org.junit.Assert.assertEquals
import org.junit.Test

class TempoClockTest {
    /** Beginn jeder Phase, wenn nur alle [step] ms nachgesehen wird. */
    private fun starts(tempo: IntArray, upFirst: Boolean, step: Long, until: Long): List<Pair<Int, Long>> {
        val c = TempoClock(0, tempo, upFirst)
        val out = mutableListOf<Pair<Int, Long>>()
        for (t in 0..until step step) while (true) {
            val e = c.poll(t)
            if (e == TempoClock.NONE) break
            if (e == TempoClock.PHASE) out += c.phase to t
        }
        return out
    }

    @Test fun `Verspätungen summieren sich nicht auf`() {
        val downs = starts(intArrayOf(2, 0, 1, 0), false, 37, 200_000).filter { it.first == TempoClock.DOWN }
        downs.forEachIndexed { i, (_, t) -> assertEquals(3000.0 + i * 3000, t.toDouble() - 18, 19.0) }
        assertEquals(66, downs.size)
    }

    @Test fun `Phasen in der richtigen Reihenfolge`() {
        val down = starts(intArrayOf(2, 1, 1, 1), false, 10, 8000)
        assertEquals(listOf(0 to 3000L, 1 to 5000L, 2 to 6000L, 3 to 7000L, 0 to 8000L), down)
        val up = starts(intArrayOf(2, 0, 1, 0), true, 10, 6000)
        assertEquals(listOf(2 to 3000L, 0 to 4000L, 2 to 6000L), up)
    }

    @Test fun `Höhe und Restsekunden`() {
        val c = TempoClock(0, intArrayOf(2, 1, 1, 0), false)
        fun at(t: Long): Pair<Float, Int> { while (c.poll(t) != TempoClock.NONE) Unit; return c.level(t) to c.left(t) }
        assertEquals(1f to 3, at(0))
        assertEquals(1f to 2, at(3000))
        assertEquals(0.5f to 1, at(4000))
        assertEquals(0f to 1, at(5500))
        assertEquals(0.5f to 1, at(6500))
        assertEquals(1f to 2, at(7000))
    }

    @Test fun `Ein Ton pro Sekunde`() {
        val c = TempoClock(0, intArrayOf(3, 0, 1, 0), false)
        val events = (0L..7000L step 10).flatMap { t -> generateSequence { c.poll(t).takeIf { it != TempoClock.NONE } }.map { it to t }.toList() }
        assertEquals((0L..7000L step 1000).toList(), events.map { it.second })
    }
}

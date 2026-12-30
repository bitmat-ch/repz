package app.liegestuetze

import org.junit.Assert.assertEquals
import org.junit.Test

class FaceDetectorTest {
    private val f = FaceDetector().apply { minGap = 600 }
    private var reps = 0
    private fun near(t: Long) { if (f.sensor(true, t)) reps++ }
    private fun far(t: Long) { if (f.sensor(false, t)) reps++ }
    private fun touch(t: Long, end: Long) { if (f.touch(t)) reps++; f.release() }

    @Test fun `langsames Absenken zählt einmal`() {
        for (i in 0L..9L) { val t = i * 5000; near(t); touch(t + 900, t + 1500); far(t + 2500) }
        assertEquals(10, reps)
    }

    @Test fun `schnelle Liegestütze zählen alle`() {
        for (i in 0L..19L) { val t = i * 900; near(t); touch(t + 80, t + 150); far(t + 350) }
        assertEquals(20, reps)
    }

    @Test fun `nur Nase oder nur Sensor`() {
        for (i in 0L..4L) touch(i * 1000, i * 1000 + 100)
        for (i in 5L..9L) { near(i * 1000); far(i * 1000 + 300) }
        assertEquals(10, reps)
    }

    @Test fun `verdeckter Sensor blockiert die Nase nicht`() {
        near(0)
        for (i in 1L..5L) touch(i * 1500, i * 1500 + 100)
        assertEquals(5, reps) // Sensor + erste Berührung = eine Wiederholung
    }

    @Test fun `Flackern an der Schwelle zählt nicht doppelt`() {
        near(0); far(700); near(850); touch(1100, 1300); far(2000)
        assertEquals(1, reps)
    }

    @Test fun `Sensor meldet sich während der Berührung`() {
        if (f.touch(0)) reps++
        near(800); f.release(); far(1500)
        assertEquals(1, reps)
    }

    @Test fun `nach der Pause zählt das erste Absenken`() {
        near(0); f.enabled = false; f.reset()
        far(500); near(5000); far(5500)
        f.enabled = true; f.reset()
        near(9000)
        assertEquals(2, reps)
    }

    @Test fun `Wackeln unten im geführten Tempo`() {
        f.minGap = 2000 // 2-1-1-0
        for (i in 0L..4L) { val t = i * 4000; touch(t, t + 200); touch(t + 900, t + 1000) }
        assertEquals(5, reps)
    }
}

package app.liegestuetze.data

import org.json.JSONObject
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

/** Gespeicherte Trainings älterer Versionen müssen nach einem Update unverändert lesbar bleiben. */
class SavedDataTest {
    @Test
    fun `Session aus Version 0_1 ohne Übung und Zeiten`() {
        val s = Session.fromJson(JSONObject("""{"id":5,"startedAt":1765200000000,"type":"TRAINING","planId":"4-1-H","sets":[20,16],"targets":[20,18]}"""))
        assertEquals(Exercise.PUSHUP, s.exercise)
        assertEquals("4-1-H", s.planId)
        assertArrayEquals(intArrayOf(20, 16), s.sets)
        assertEquals(36, s.total())
        assertEquals(0L, s.endedAt)
        assertEquals(0L, s.activeMs())
        assertTrue(s.repDurations().isEmpty())
        assertNull(s.planName)
    }

    @Test
    fun `Session aus Version 1_0 wird unverändert wieder gespeichert`() {
        val saved = JSONObject(
            """{"id":1798000000000,"startedAt":1798000000000,"type":"TRAINING","planId":"PRG:T1:3","planName":"Mein Plan","sets":[2,1],
            "targets":[2,2],"exercise":"SITUP","endedAt":1798000090000,"setStart":[1798000000000,1798000070000],
            "setEnd":[1798000010000,1798000075000],"repTimes":[[1798000004000,1798000009000],[]]}""",
        )
        val s = Session.fromJson(saved)
        assertEquals(saved.fields(), s.toJson().fields())
        assertEquals(15000L, s.activeMs())
        assertEquals(listOf(4000L, 5000L), s.repDurations())
    }

    /** Die Startseite trägt geplante Tage in dieses Set ein, auch wenn noch nie trainiert wurde. */
    @Test
    fun `Trainingstage sind auch ohne Sessions ergänzbar`() {
        assertTrue(Schedule.trainedDays(emptyList()).add(LocalDate.of(2026, 1, 1)))
    }

    /** Inhalt unabhängig von der Reihenfolge der Felder. */
    private fun JSONObject.fields() = keys().asSequence().associateWith { get(it).toString() }
}

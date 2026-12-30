package app.liegestuetze.reminder

import app.liegestuetze.data.Schedule
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId

class ReminderTest {
    private val monday = LocalDate.of(2026, 12, 28)
    private val monWed = ReminderSettings(true, 18, 0, 0b101, true)

    private fun days(s: ReminderSettings, plan: Schedule) =
        (0L..6L).filter { s.dueOn(monday.plusDays(it), plan, emptySet()) }

    @Test fun `eigene Wochentage gelten bei Plan ohne Trainingstage`() =
        assertEquals(listOf(0L, 2L), days(monWed, Schedule.free()))

    @Test fun `Trainingstage im Plan gehen vor`() =
        assertEquals(listOf(1L, 3L), days(monWed, Schedule(Schedule.FIXED, 0b1010, 1)))

    @Test fun `Wochensoll erfüllt heißt keine Erinnerung`() {
        val plan = Schedule(Schedule.PER_WEEK, 0, 1)
        assertTrue(monWed.dueOn(monday.plusDays(1), plan, emptySet()))
        assertFalse(monWed.dueOn(monday.plusDays(2), plan, setOf(monday)))
    }

    @Test fun `nächster Termin heute oder morgen`() {
        fun at(h: Int, day: Long = 0) = LocalDateTime.of(monday.plusDays(day), java.time.LocalTime.of(h, 0))
            .atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
        assertEquals(at(18), ReminderScheduler.nextTrigger(at(17), monWed))
        assertEquals(at(18, 1), ReminderScheduler.nextTrigger(at(18), monWed))
    }
}

package app.liegestuetze.data

import java.io.ByteArrayOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * Schreibt eine Session als FIT-Aktivität (Krafttraining mit Sätzen), z. B. für den Upload bei Strava,
 * Garmin Connect oder intervals.icu. Strava akzeptiert FIT-Dateien mit Sätzen ohne GPS-Punkte, solange
 * activity.timestamp und session.total_elapsed_time gesetzt sind (developers.strava.com/docs/uploads).
 * Aufbau: file_id, event(start), set (aktiv/Pause abwechselnd), event(stop), lap, session, activity.
 */
class FitWriter private constructor() {
    private val data = ByteArrayOutputStream()

    private fun u8(v: Int) = data.write(v and 0xFF)

    private fun u16(v: Int) {
        u8(v)
        u8(v shr 8)
    }

    private fun u32(v: Long) {
        u16(v.toInt())
        u16((v shr 16).toInt())
    }

    private class Field(val number: Int, val size: Int, val type: Int)

    private fun enum(number: Int) = Field(number, 1, 0x00)
    private fun uint8(number: Int) = Field(number, 1, 0x02)
    private fun uint16(number: Int) = Field(number, 2, 0x84)
    private fun uint32(number: Int) = Field(number, 4, 0x86)
    private fun uint32z(number: Int) = Field(number, 4, 0x8C)

    /** Definitionsnachricht */
    private fun define(local: Int, global: Int, vararg fields: Field) {
        u8(0x40 or local)
        u8(0) // reserviert
        u8(0) // little endian
        u16(global)
        u8(fields.size)
        for (f in fields) {
            u8(f.number)
            u8(f.size)
            u8(f.type)
        }
    }

    private fun build(s: Session): ByteArray {
        val start = s.startedAt
        var end = if (s.endedAt > start) s.endedAt else start + estimateMs(s)
        val activeMs = if (s.activeMs() > 0) s.activeMs() else end - start
        val timed = Exercise.timed(s.exercise)
        val category = Exercise.fitCategory(s.exercise)
        val kcal = (s.total() * Exercise.kcal(s.exercise)).roundToInt()

        define(0, MSG_FILE_ID, enum(0), uint16(1), uint16(2), uint32z(3), uint32(4))
        u8(0); u8(4); u16(255); u16(1); u32((s.id and 0xFFFFFFFFL) or 1L); u32(fitTime(start))

        // event (Timer Start / Stop)
        define(1, MSG_EVENT, uint32(253), enum(0), enum(1))
        u8(1); u32(fitTime(start)); u8(0); u8(0)

        // set: timestamp(254), duration(0, ms-Skala 1000), repetitions(3), set_type(5), start_time(6),
        //      category(7), message_index(10)
        define(2, MSG_SET, uint32(254), uint32(0), uint16(3), uint8(5), uint32(6), uint16(7), uint16(10))
        var idx = 0
        var cursor = start
        s.sets.forEachIndexed { i, reps ->
            val ss = s.setStart.getOrNull(i)?.takeIf { it > 0 } ?: cursor
            val se = when {
                timed -> ss + max(1, reps) * 1000L // gehaltene Zeit, auch nach einer Korrektur
                else -> s.setEnd.getOrNull(i)?.takeIf { it > ss } ?: (ss + max(1000L, reps * 2000L))
            }
            if (i > 0 && ss > cursor) { // Pause davor
                u8(2); u32(fitTime(ss)); u32(ss - cursor); u16(0); u8(0); u32(fitTime(cursor)); u16(0xFFFF); u16(idx++)
            }
            u8(2); u32(fitTime(se)); u32(se - ss); u16(if (timed) 0xFFFF else reps); u8(1); u32(fitTime(ss)); u16(category); u16(idx++)
            cursor = se
        }
        end = max(end, cursor)
        val elapsedMs = end - start

        u8(1); u32(fitTime(end)); u8(0); u8(4) // Timer stop_all

        define(3, MSG_LAP, uint32(253), uint32(2), uint32(7), uint32(8), enum(0), enum(1), enum(25), enum(39), uint16(11), uint16(254))
        u8(3); u32(fitTime(end)); u32(fitTime(start)); u32(elapsedMs); u32(activeMs)
        u8(9); u8(1); u8(10); u8(20); u16(kcal); u16(0)

        // session: sport 10 = training, sub_sport 20 = strength_training
        define(4, MSG_SESSION, uint32(253), uint32(2), uint32(7), uint32(8), enum(0), enum(1), enum(5), enum(6),
            uint16(11), uint16(25), uint16(26), uint16(254))
        u8(4); u32(fitTime(end)); u32(fitTime(start)); u32(elapsedMs); u32(activeMs)
        u8(8); u8(1); u8(10); u8(20); u16(kcal); u16(0); u16(1); u16(0)

        // activity
        val tzOffsetSec = TimeZone.getDefault().getOffset(end) / 1000
        define(5, MSG_ACTIVITY, uint32(253), uint32(0), uint16(1), enum(2), enum(3), enum(4), uint32(5))
        u8(5); u32(fitTime(end)); u32(activeMs); u16(1); u8(0); u8(26); u8(1); u32(fitTime(end) + tzOffsetSec)

        return file(data.toByteArray())
    }

    /** Kopf und Prüfsummen um die Nachrichten legen. */
    private fun file(body: ByteArray): ByteArray {
        data.reset()
        u8(14)
        u8(0x20)   // Protokoll 2.0
        u16(2132)  // Profilversion 21.32
        u32(body.size.toLong())
        ".FIT".forEach { u8(it.code) }
        u16(crc(data.toByteArray()))
        data.write(body, 0, body.size)
        u16(crc(data.toByteArray()))
        return data.toByteArray()
    }

    companion object {
        private const val FIT_EPOCH_OFFSET = 631065600L // 1989-12-31T00:00:00Z in Unix-Sekunden

        // Globale Nachrichtennummern
        private const val MSG_FILE_ID = 0
        private const val MSG_SESSION = 18
        private const val MSG_LAP = 19
        private const val MSG_EVENT = 21
        private const val MSG_ACTIVITY = 34
        private const val MSG_SET = 225

        private val CRC_TABLE = intArrayOf(
            0x0000, 0xCC01, 0xD801, 0x1400, 0xF001, 0x3C00, 0x2800, 0xE401,
            0xA001, 0x6C00, 0x7800, 0xB401, 0x5000, 0x9C01, 0x8801, 0x4400,
        )

        @JvmStatic
        fun write(s: Session): ByteArray = FitWriter().build(s)

        private fun fitTime(epochMillis: Long) = epochMillis / 1000L - FIT_EPOCH_OFFSET

        /** Schätzung für alte Sessions ohne Zeitmessung: 2 s pro Wdh. (Planks: gehaltene Zeit) plus 60 s Pause je Satzwechsel. */
        private fun estimateMs(s: Session): Long =
            s.total() * (if (Exercise.timed(s.exercise)) 1000L else 2000L) + max(0, s.sets.size - 1) * 60000L

        private fun crc(bytes: ByteArray): Int {
            var crc = 0
            for (b in bytes) {
                for (nibble in intArrayOf(b.toInt() and 0xF, (b.toInt() shr 4) and 0xF)) {
                    crc = (crc shr 4) xor CRC_TABLE[crc and 0xF] xor CRC_TABLE[nibble]
                }
            }
            return crc
        }

        @JvmStatic
        fun fileName(s: Session): String {
            val time = SimpleDateFormat("yyyyMMdd-HHmm", Locale.US).format(Date(s.startedAt))
            return "$time-${Exercise.fileKey(s.exercise)}-${s.type.lowercase(Locale.US)}.fit"
        }
    }
}

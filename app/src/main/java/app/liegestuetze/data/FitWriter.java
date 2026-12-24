package app.liegestuetze.data;

import java.io.ByteArrayOutputStream;

/**
 * Schreibt eine Session als FIT-Aktivität (Krafttraining mit Sätzen), z. B. für den Upload bei Strava,
 * Garmin Connect oder intervals.icu. Strava akzeptiert FIT-Dateien mit Sätzen ohne GPS-Punkte, solange
 * activity.timestamp und session.total_elapsed_time gesetzt sind (developers.strava.com/docs/uploads).
 * Aufbau: file_id, event(start), set (aktiv/Pause abwechselnd), event(stop), lap, session, activity.
 */
public final class FitWriter {
    private static final long FIT_EPOCH_OFFSET = 631065600L; // 1989-12-31T00:00:00Z in Unix-Sekunden

    // Basistypen
    private static final int ENUM = 0x00, UINT8 = 0x02, UINT16 = 0x84, UINT32 = 0x86, UINT32Z = 0x8C;

    // Globale Nachrichtennummern
    private static final int MSG_FILE_ID = 0, MSG_SESSION = 18, MSG_LAP = 19, MSG_EVENT = 21,
            MSG_ACTIVITY = 34, MSG_SET = 225;

    private final ByteArrayOutputStream data = new ByteArrayOutputStream();

    private static long fitTime(long epochMillis) { return epochMillis / 1000L - FIT_EPOCH_OFFSET; }

    private void u8(int v) { data.write(v & 0xFF); }

    private void u16(int v) { u8(v); u8(v >> 8); }

    private void u32(long v) { u8((int) v); u8((int) (v >> 8)); u8((int) (v >> 16)); u8((int) (v >> 24)); }

    /** Definitionsnachricht: fields = {Feldnummer, Größe, Basistyp}... */
    private void define(int local, int global, int[][] fields) {
        u8(0x40 | local);
        u8(0);      // reserviert
        u8(0);      // little endian
        u16(global);
        u8(fields.length);
        for (int[] f : fields) { u8(f[0]); u8(f[1]); u8(f[2]); }
    }

    public static byte[] write(Session s) {
        return new FitWriter().build(s);
    }

    private byte[] build(Session s) {
        long start = s.startedAt;
        long end = s.endedAt > start ? s.endedAt : start + estimateMs(s);
        long elapsedMs = end - start;
        long activeMs = s.activeMs() > 0 ? s.activeMs() : elapsedMs;
        boolean timed = Exercise.timed(s.exercise);
        int category = Exercise.fitCategory(s.exercise);
        int kcal = Math.round(s.total() * Exercise.kcal(s.exercise));

        // file_id
        define(0, MSG_FILE_ID, new int[][]{{0, 1, ENUM}, {1, 2, UINT16}, {2, 2, UINT16}, {3, 4, UINT32Z}, {4, 4, UINT32}});
        u8(0); u8(4); u16(255); u16(1); u32(s.id & 0xFFFFFFFFL | 1); u32(fitTime(start));

        // event (Timer Start / Stop)
        define(1, MSG_EVENT, new int[][]{{253, 4, UINT32}, {0, 1, ENUM}, {1, 1, ENUM}});
        u8(1); u32(fitTime(start)); u8(0); u8(0);

        // set: timestamp(254), duration(0, ms-Skala 1000), repetitions(3), set_type(5), start_time(6),
        //      category(7), message_index(10)
        define(2, MSG_SET, new int[][]{{254, 4, UINT32}, {0, 4, UINT32}, {3, 2, UINT16}, {5, 1, UINT8},
                {6, 4, UINT32}, {7, 2, UINT16}, {10, 2, UINT16}});
        int idx = 0;
        long cursor = start;
        int n = s.sets.length;
        for (int i = 0; i < n; i++) {
            long ss = i < s.setStart.length && s.setStart[i] > 0 ? s.setStart[i] : cursor;
            long se = i < s.setEnd.length && s.setEnd[i] > ss ? s.setEnd[i] : ss + Math.max(1000L, s.sets[i] * 2000L);
            if (timed) se = ss + Math.max(1, s.sets[i]) * 1000L; // gehaltene Zeit, auch nach einer Korrektur
            if (i > 0 && ss > cursor) { // Pause davor
                u8(2); u32(fitTime(ss)); u32(ss - cursor); u16(0); u8(0); u32(fitTime(cursor)); u16(0xFFFF); u16(idx++);
            }
            u8(2); u32(fitTime(se)); u32(se - ss); u16(timed ? 0xFFFF : s.sets[i]); u8(1); u32(fitTime(ss)); u16(category); u16(idx++);
            cursor = se;
        }
        if (end < cursor) end = cursor;
        elapsedMs = end - start;

        u8(1); u32(fitTime(end)); u8(0); u8(4); // Timer stop_all

        // lap
        define(3, MSG_LAP, new int[][]{{253, 4, UINT32}, {2, 4, UINT32}, {7, 4, UINT32}, {8, 4, UINT32},
                {0, 1, ENUM}, {1, 1, ENUM}, {25, 1, ENUM}, {39, 1, ENUM}, {11, 2, UINT16}, {254, 2, UINT16}});
        u8(3); u32(fitTime(end)); u32(fitTime(start)); u32(elapsedMs); u32(activeMs);
        u8(9); u8(1); u8(10); u8(20); u16(kcal); u16(0);

        // session: sport 10 = training, sub_sport 20 = strength_training
        define(4, MSG_SESSION, new int[][]{{253, 4, UINT32}, {2, 4, UINT32}, {7, 4, UINT32}, {8, 4, UINT32},
                {0, 1, ENUM}, {1, 1, ENUM}, {5, 1, ENUM}, {6, 1, ENUM}, {11, 2, UINT16}, {25, 2, UINT16},
                {26, 2, UINT16}, {254, 2, UINT16}});
        u8(4); u32(fitTime(end)); u32(fitTime(start)); u32(elapsedMs); u32(activeMs);
        u8(8); u8(1); u8(10); u8(20); u16(kcal); u16(0); u16(1); u16(0);

        // activity
        int tzOffsetSec = java.util.TimeZone.getDefault().getOffset(end) / 1000;
        define(5, MSG_ACTIVITY, new int[][]{{253, 4, UINT32}, {0, 4, UINT32}, {1, 2, UINT16}, {2, 1, ENUM},
                {3, 1, ENUM}, {4, 1, ENUM}, {5, 4, UINT32}});
        u8(5); u32(fitTime(end)); u32(activeMs); u16(1); u8(0); u8(26); u8(1); u32(fitTime(end) + tzOffsetSec);

        byte[] body = data.toByteArray();
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        byte[] header = new byte[14];
        header[0] = 14;
        header[1] = 0x20;                 // Protokoll 2.0
        header[2] = (byte) (2132 & 0xFF); // Profilversion 21.32
        header[3] = (byte) (2132 >> 8);
        header[4] = (byte) body.length;
        header[5] = (byte) (body.length >> 8);
        header[6] = (byte) (body.length >> 16);
        header[7] = (byte) (body.length >> 24);
        header[8] = '.'; header[9] = 'F'; header[10] = 'I'; header[11] = 'T';
        int hc = crc(0, header, 0, 12);
        header[12] = (byte) hc;
        header[13] = (byte) (hc >> 8);
        out.write(header, 0, 14);
        out.write(body, 0, body.length);
        int c = crc(0, header, 0, 14);
        c = crc(c, body, 0, body.length);
        out.write(c & 0xFF);
        out.write((c >> 8) & 0xFF);
        return out.toByteArray();
    }

    /** Schätzung für alte Sessions ohne Zeitmessung: 2 s pro Wdh. (Planks: gehaltene Zeit) plus 60 s Pause je Satzwechsel. */
    private static long estimateMs(Session s) {
        return s.total() * (Exercise.timed(s.exercise) ? 1000L : 2000L) + Math.max(0, s.sets.length - 1) * 60000L;
    }

    private static final int[] CRC_TABLE = {0x0000, 0xCC01, 0xD801, 0x1400, 0xF001, 0x3C00, 0x2800, 0xE401,
            0xA001, 0x6C00, 0x7800, 0xB401, 0x5000, 0x9C01, 0x8801, 0x4400};

    static int crc(int crc, byte[] b, int off, int len) {
        for (int i = off; i < off + len; i++) {
            int byt = b[i] & 0xFF;
            int tmp = CRC_TABLE[crc & 0xF];
            crc = (crc >> 4) & 0x0FFF;
            crc = crc ^ tmp ^ CRC_TABLE[byt & 0xF];
            tmp = CRC_TABLE[crc & 0xF];
            crc = (crc >> 4) & 0x0FFF;
            crc = crc ^ tmp ^ CRC_TABLE[(byt >> 4) & 0xF];
        }
        return crc & 0xFFFF;
    }

    public static String fileName(Session s) {
        java.text.SimpleDateFormat f = new java.text.SimpleDateFormat("yyyyMMdd-HHmm", java.util.Locale.US);
        String ex = Exercise.fileKey(s.exercise);
        return f.format(new java.util.Date(s.startedAt)) + "-" + ex + "-" + s.type.toLowerCase(java.util.Locale.US) + ".fit";
    }

    private FitWriter() {}
}

package app.liegestuetze

import app.liegestuetze.data.Exercise
import app.liegestuetze.data.Session
import java.util.Locale
import kotlin.math.roundToLong

/** Wert ohne Einheit: Wiederholungen oder Haltezeit. */
internal fun plainValue(ex: String, n: Int): String = if (Exercise.timed(ex)) Exercise.clock(n) else n.toString()

/** Dauer als m:ss oder h:mm:ss. */
internal fun duration(ms: Long): String {
    val s = (ms / 1000.0).roundToLong()
    return if (s >= 3600) String.format(Locale.GERMANY, "%d:%02d:%02d", s / 3600, s / 60 % 60, s % 60)
    else String.format(Locale.GERMANY, "%d:%02d", s / 60, s % 60)
}

/** Kurzer Text mit Dauer, aktiver Zeit und Schnitt pro Wiederholung. */
internal fun metricsText(s: Session): String = buildString {
    append(L.t("Dauer ", "Duration ")).append(duration(s.durationMs()))
    if (s.activeMs() > 0) append(L.t("  ·  aktiv ", "  ·  active ")).append(duration(s.activeMs()))
    val reps = s.repDurations()
    if (reps.isNotEmpty()) {
        append("  ·  Ø ").append(String.format(L.locale(), "%.1f", reps.sum() / 1000.0 / reps.size)).append(L.t(" s pro Wdh.", " s per rep"))
    }
}

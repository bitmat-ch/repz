package app.liegestuetze.data

import app.liegestuetze.L
import kotlin.math.max
import kotlin.math.roundToInt

/** Übungen und ihre Eigenschaften: Liegestütze, Klimmzüge, Sit-ups und Planks. */
object Exercise {
    const val PUSHUP = "PUSHUP"
    const val PULLUP = "PULLUP"
    const val SITUP = "SITUP"

    /** Unterarmstütz: gezählt werden gehaltene Sekunden, nicht Wiederholungen (siehe [timed]). */
    const val PLANK = "PLANK"

    /** Zählart: Nasentipp/Näherungssensor, Eingabe von Hand, Bewegung des Oberkörpers oder Zeit. */
    const val COUNT_FACE = 0
    const val COUNT_HAND = 1
    const val COUNT_MOTION = 2
    const val COUNT_TIME = 3

    /** Alle Übungen in der Reihenfolge der Auswahl. */
    @JvmStatic
    fun all(): Array<String> = arrayOf(PUSHUP, PULLUP, SITUP, PLANK)

    @JvmStatic
    fun counting(ex: String): Int = when (ex) {
        PULLUP -> COUNT_HAND
        SITUP -> COUNT_MOTION
        PLANK -> COUNT_TIME
        else -> COUNT_FACE
    }

    /** Sets, Ziele und Maximum sind Sekunden statt Wiederholungen. */
    @JvmStatic
    fun timed(ex: String): Boolean = ex == PLANK

    /** Schrittweite zum Einstellen von Zielwerten und Korrekturen. */
    @JvmStatic
    fun step(ex: String): Int = if (timed(ex)) 5 else 1

    /** Berechneten Zielwert runden: ganze Wiederholungen bzw. 5-Sekunden-Schritte, nie 0. */
    @JvmStatic
    fun round(ex: String, v: Double): Int {
        val st = step(ex)
        return max(st, (v / st).roundToInt() * st)
    }

    /** Wert mit Einheit bei Zeit, z. B. "45 s" oder "1:30 min"; sonst nur die Zahl. */
    @JvmStatic
    fun value(ex: String, n: Int): String = when {
        !timed(ex) -> n.toString()
        n < 60 -> "$n s"
        n < 3600 -> "${clock(n)} min"
        else -> "${n / 3600}:${two(n / 60 % 60)} h"
    }

    /** Laufende Zeit ohne Einheit: "45" oder "1:30". */
    @JvmStatic
    fun clock(secs: Int): String = if (secs < 60) secs.toString() else "${secs / 60}:${two(secs % 60)}"

    private fun two(n: Int) = n.toString().padStart(2, '0')

    /** Menge mit Übung, z. B. "45 Liegestütze" oder "1:30 min Planks". */
    @JvmStatic
    fun amount(ex: String, n: Int): String = "${value(ex, n)} ${name(ex)}"

    /** Einheit hinter einer Liste von Zielwerten ("20-20-15 s"). */
    @JvmStatic
    fun suffix(ex: String): String = if (timed(ex)) " s" else ""

    /** Kurzname für die Auswahl. */
    @JvmStatic
    fun shortName(ex: String): String = when (ex) {
        PULLUP -> "Pull"
        SITUP -> "Sit-ups"
        PLANK -> "Planks"
        else -> "Push"
    }

    @JvmStatic
    fun name(ex: String): String = when (ex) {
        SITUP -> "Sit-ups"
        PLANK -> "Planks"
        PULLUP -> L.t("Klimmzüge", "Pull-ups")
        else -> L.t("Liegestütze", "Push-ups")
    }

    @JvmStatic
    fun singular(ex: String): String = when (ex) {
        SITUP -> "Sit-up"
        PLANK -> "Plank"
        PULLUP -> L.t("Klimmzug", "Pull-up")
        else -> L.t("Liegestütz", "Push-up")
    }

    /** Die Wiederholung beginnt unten (erst hoch, dann runter). */
    @JvmStatic
    fun startsAtBottom(ex: String): Boolean = ex == PULLUP || ex == SITUP

    /** exercise_category aus dem FIT-Profil. */
    @JvmStatic
    fun fitCategory(ex: String): Int = when (ex) {
        PULLUP -> 21
        SITUP -> 27
        PLANK -> 19
        else -> 22
    }

    /** Name in Dateinamen (Export). */
    @JvmStatic
    fun fileKey(ex: String): String = when (ex) {
        PULLUP -> "pullups"
        SITUP -> "situps"
        PLANK -> "planks"
        else -> "pushups"
    }

    /**
     * ANNAHME: ca. 0,4 kcal pro Liegestütz, 1 kcal pro Klimmzug, 0,3 kcal pro Sit-up und 0,06 kcal pro Sekunde Plank
     * (grobe Schätzwerte, abhängig vom Körpergewicht).
     */
    @JvmStatic
    fun kcal(ex: String): Float = when (ex) {
        PULLUP -> 1.0f
        SITUP -> 0.3f
        PLANK -> 0.06f
        else -> 0.4f
    }

    @JvmStatic
    fun filter(all: List<Session>, ex: String): List<Session> = all.filter { it.exercise == ex }
}

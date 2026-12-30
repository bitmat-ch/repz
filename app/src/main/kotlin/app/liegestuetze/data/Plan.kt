package app.liegestuetze.data

import app.liegestuetze.L
import org.json.JSONObject
import kotlin.math.max

/**
 * Ein Pegel (Trainingsplan): beliebig viele Sätze mit Zielwerten, eine Pause zwischen den Sätzen.
 * Eingebaute Pegel haben Niveau/Stufe/Schwierigkeit; eigene Pegel nicht (level = 0).
 */
class Plan @JvmOverloads constructor(
    @JvmField val id: String,
    @JvmField val exercise: String,
    @JvmField val name: String,
    @JvmField val targets: IntArray,
    @JvmField val restSeconds: Int,
    /** letzter Satz "mindestens", nach oben offen */
    @JvmField val lastSetOpen: Boolean,
    // nur eingebaut, sonst 0
    @JvmField val level: Int,
    @JvmField val step: Int,
    @JvmField val difficulty: Int,
    /** Zielwerte geschätzt (nicht aus der alten App) */
    @JvmField val estimated: Boolean,
    /** eingebauter Pegel, vom Nutzer geändert */
    @JvmField val modified: Boolean,
    tempo: IntArray? = null,
) {
    /** Tempo für den geführten Modus in Sekunden: {runter, unten halten, hoch, oben halten}. */
    @JvmField
    val tempo: IntArray = tempo?.takeIf { it.size == 4 } ?: defaultTempo(exercise, level)

    fun builtin(): Boolean = level > 0

    fun custom(): Boolean = level == 0

    fun withValues(newName: String, t: IntArray, rest: Int, open: Boolean, mod: Boolean): Plan =
        Plan(id, exercise, newName, t, rest, open, level, step, difficulty, estimated && !mod, mod, tempo)

    fun withTempo(newTempo: IntArray, mod: Boolean): Plan =
        Plan(id, exercise, name, targets, restSeconds, lastSetOpen, level, step, difficulty, estimated && !mod, mod, newTempo)

    fun tempoText(): String = tempo.joinToString("-")

    fun targetsText(): String = targetsText(targets, lastSetOpen, exercise)

    fun total(): Int = targets.sum()

    internal fun toJson(): JSONObject = JSONObject()
        .put("id", id)
        .put("exercise", exercise)
        .put("name", name)
        .put("targets", targets.toJson())
        .put("rest", restSeconds)
        .put("open", lastSetOpen)
        .put("tempo", tempo.toJson())

    companion object {
        internal val DIFF_KEY = arrayOf("E", "N", "H")

        @JvmStatic
        fun diffName(d: Int): String = when (d) {
            0 -> L.t("Basis", "Base")
            1 -> "Plus"
            else -> "Max"
        }

        /**
         * Standard-Tempo für den geführten Modus {runter, unten, hoch, oben} in Sekunden.
         * Grundlage: Übersichtsarbeit zu Bewegungstempo im Krafttraining (Wilk et al. 2021, PMC8310485):
         * langsameres Absenken + zügiges Hochdrücken ist am günstigsten; Spannungsdauer je Satz
         * ca. 20-40 s (Kraft/Aufbau) bzw. 40-70 s (Muskelaufbau).
         * Liegestütze: Niveau 1-3 (Sätze ~5-15 Wdh.) 3-1-1-0 = 5 s/Wdh. für saubere Technik,
         * Niveau 4-6 (~10-25 Wdh.) 2-0-1-0 = 3 s/Wdh., Niveau 7-8 (~20-50 Wdh.) 1-0-1-0 = 2 s/Wdh. (Ausdauer).
         * Klimmzüge: 2 s ablassen, 0 s unten, 1 s hoch, 1 s oben halten (Kinn über der Stange).
         * Sit-ups: 1 s hoch, 2 s abrollen.
         * Eigene Pegel (level 0): 2-0-1-0.
         */
        @JvmStatic
        fun defaultTempo(exercise: String, level: Int): IntArray = when {
            exercise == Exercise.PULLUP -> intArrayOf(2, 0, 1, 1)
            exercise == Exercise.SITUP -> intArrayOf(2, 0, 1, 0)
            level in 1..3 -> intArrayOf(3, 1, 1, 0)
            level >= 7 -> intArrayOf(1, 0, 1, 0)
            else -> intArrayOf(2, 0, 1, 0)
        }

        @JvmStatic
        fun restText(secs: Int): String = when {
            secs < 60 -> "$secs s"
            secs % 60 == 0 -> "${secs / 60} min"
            else -> "${Exercise.clock(secs)} min"
        }

        /** Zielwerte als Text, z. B. "20-16-18-15-22+" ("+" = letztes Set offen). */
        internal fun targetsText(targets: IntArray, open: Boolean, exercise: String): String =
            targets.joinToString("-") + (if (open && targets.isNotEmpty()) "+" else "") + Exercise.suffix(exercise)

        internal fun tempoFrom(o: JSONObject): IntArray? =
            o.optJSONArray("tempo").toIntArray().takeIf { it.size == 4 }?.map { max(0, it) }?.toIntArray()

        internal fun targetsFrom(o: JSONObject): IntArray = o.optJSONArray("targets").toIntArray()
    }
}

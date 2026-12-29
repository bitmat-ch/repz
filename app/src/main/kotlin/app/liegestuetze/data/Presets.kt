package app.liegestuetze.data

import app.liegestuetze.L
import kotlin.math.ceil
import kotlin.math.max

/**
 * Vorlagen für eigene Pegel, berechnet aus dem Maximaltest (Wiederholungen am Stück).
 * Quellen der Faustregeln: hundredpushups.com (5 Sätze, 60 s, letzter Satz "mindestens"),
 * StrongFirst (Grease the Groove: Sätze à 50 % vom Maximum, >= 10 min Pause;
 * viele kleine Sätze à ca. 30 % im Minutentakt), Pull-up Training Guide des US Marine Corps
 * (Trainingssatz 1/4 bis 1/3 vom Maximum, Pyramiden mit kurzen Pausen, Gerade Sätze ca. 1 min Pause).
 */
object Presets {
    private val NAMES = arrayOf(
        "Stufenplan: 5 Sets, letztes Set offen",
        "Pyramide: hoch und wieder runter",
        "Volumen: 10 Sets im Minutentakt",
        "Kraft: 4 schwere Sets",
        "Grease the Groove: über den Tag",
    )

    private val NAMES_EN = arrayOf(
        "Step plan: 5 sets, last set open",
        "Pyramid: up and back down",
        "Volume: 10 sets every minute",
        "Strength: 4 heavy sets",
        "Grease the groove: through the day",
    )

    private val DESCRIPTIONS = arrayOf(
        "Wie das 100-Pushups-Programm: 5 Sets um 50 bis 75 % vom Maximum, das letzte so viele wie möglich. 60 s Pause, 3 Tage pro Woche.",
        "Hochzählen bis etwa ein Drittel vom Maximum und wieder runter. Kurze Pausen (20 bis 30 s), viel Volumen ohne Muskelversagen.",
        "10 kleine Sets à ca. 30 % vom Maximum, jede Minute eines. Gut für Technik und Ausdauer.",
        "4 Sets bei 55 bis 65 % vom Maximum, das letzte so viele wie möglich. 90 s Pause (Klimmzüge 2 min). Für Kraft und Muskelaufbau.",
        "5 Sets à 50 % vom Maximum mit 15 min Pause, z. B. verteilt über den Arbeitstag. Nie bis zum Versagen.",
    )

    private val DESCRIPTIONS_EN = arrayOf(
        "Like the hundred push-ups program: 5 sets at 50 to 75 % of your max, the last one as many as possible. 60 s rest, 3 days a week.",
        "Count up to about a third of your max and back down. Short rests (20 to 30 s), lots of volume without failure.",
        "10 small sets at about 30 % of your max, one per minute. Good for technique and endurance.",
        "4 sets at 55 to 65 % of your max, the last one as many as possible. 90 s rest (pull-ups 2 min). For strength and muscle.",
        "5 sets at 50 % of your max with 15 min rest, e.g. spread over the workday. Never to failure.",
    )

    /** Kurznamen der Vorlagen, für die Einheiten eines Trainingsplans. */
    private val SHORT_DE = arrayOf("Stufen", "Pyramide", "Volumen", "Kraft", "Grease the Groove")
    private val SHORT_EN = arrayOf("Steps", "Pyramid", "Volume", "Strength", "Grease the groove")

    /** Gültige Nummern der Vorlagen. */
    internal val indices: IntRange get() = SHORT_DE.indices

    @JvmStatic
    fun names(): Array<String> = if (L.en()) NAMES_EN else NAMES

    @JvmStatic
    fun shortName(i: Int): String = if (L.en()) SHORT_EN[i] else SHORT_DE[i]

    @JvmStatic
    fun descriptions(): Array<String> = if (L.en()) DESCRIPTIONS_EN else DESCRIPTIONS

    class Result internal constructor(
        @JvmField val targets: IntArray,
        @JvmField val rest: Int,
        @JvmField val open: Boolean,
    )

    @JvmStatic
    fun build(preset: Int, max: Int, exercise: String): Result {
        val pull = exercise == Exercise.PULLUP
        val base = max(1, max)
        fun pct(f: Double) = Exercise.round(exercise, base * f)
        return when (preset) {
            0 -> Result(intArrayOf(pct(0.7), pct(0.75), pct(0.5), pct(0.5), pct(0.6)), if (pull) 90 else 60, true)
            1 -> {
                val unit = Exercise.step(exercise)
                val peak = max(2 * unit, pct(0.34))
                val stepSize = max(1, ceil(peak / 5.0 / unit).toInt()) * unit
                val up = (stepSize until peak step stepSize).toList()
                Result((up + peak + up.reversed()).toIntArray(), if (pull) 20 else 30, false)
            }
            2 -> Result(IntArray(10) { pct(0.3) }, if (pull) 45 else 40, false)
            3 -> Result(intArrayOf(pct(0.65), pct(0.6), pct(0.55), pct(0.55)), if (pull) 120 else 90, true)
            else -> Result(IntArray(5) { pct(0.5) }, 15 * 60, false)
        }
    }
}

package app.liegestuetze.data

import app.liegestuetze.L
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Schlägt einen Trainingsplan aus aktuellem Maximum (am Stück), Ziel und Trainingstagen vor.
 *
 * Faustregeln aus der Recherche (Dez. 2026):
 * - Trainingssets bei ca. 30 bis 75 % vom Maximum, letztes Set "so viele wie möglich"
 *   (hundredpushups.com: 3 Tage/Woche, Tag 1 5 Sets 60 s, Tag 2/3 mehr Sets 45 s; Test alle 2 Wochen).
 * - Nicht ständig bis zum Versagen, Volumen langsam steigern, Maximum höchstens alle 2 bis 4 Wochen testen
 *   (USMC "Secret to pull-ups": Sets unter 50 % vom Maximum, Test max. 1× im Monat;
 *   StrongFirst: 2-Wochen-Blöcke, dann neu testen und neu berechnen).
 * - Wechsel der Reize über die Woche: Stufen-, Volumen-, Pyramiden- und Kraft-Tag (Armstrong-Programm, USMC).
 * - 2 bis 3 Tage pro Woche reichen für Kraft- und Muskelzuwachs (Kikuchi & Nakazato 2017, PMC5812864:
 *   Liegestütze 2×/Woche, 3 Sets bis Versagen, 8 Wochen ≈ Bankdrücken bei 40 % 1RM).
 * - Jede 4. Woche leichter (ca. 70 % Volumen) zur Erholung, danach Max-Check.
 *
 * ANNAHME (Schätzung, keine Studienwerte): Zuwachs des Maximums pro Woche bei 3 Trainingstagen
 * 10 % (Max unter 15), 8 % (unter 30), 6 % (unter 50), 4 % darüber; Klimmzüge × 0,75, Sit-ups wie Liegestütze;
 * Planks mit den Grenzen 45, 90 und 150 s, mindestens +5 s pro Woche, auf 5 s gerundet;
 * 1-2 Tage × 0,7, 4 Tage × 1,1, 5+ Tage × 1,2. Max-Checks im Plan passen den Rest an.
 */
object ProgramGenerator {
    /** Längster Plan; dauert das Ziel länger, endet der Plan bei einem Etappenziel. */
    const val MAX_WEEKS = 26

    /** Stil 0 = gemischt (empfohlen), 1..5 = nur eine Vorlage aus [Presets] (Index stil-1). */
    @JvmStatic
    fun styleNames(): Array<String> = arrayOf(
        L.t("Gemischt: Stufen, Volumen, Pyramide, Kraft (empfohlen)", "Mixed: steps, volume, pyramid, strength (recommended)"),
        *Presets.names(),
    )

    @JvmStatic
    fun styleDescription(style: Int): String =
        if (style == 0) {
            L.t("Wechselt über die Woche zwischen Stufen-, Volumen-, Pyramiden- und Kraft-Tag. Jede 4. Woche leichter, danach Max-Check. Die Werte wachsen von Woche zu Woche bis zum Ziel.",
                "Rotates through step, volume, pyramid and strength days. Every 4th week is lighter, followed by a max check. Values grow week by week toward your goal.")
        } else {
            Presets.descriptions()[style - 1]
        }

    /** Geschätzter Zuwachs des Maximums pro Woche. */
    private fun weeklyGain(max: Int, exercise: String, perWeek: Int): Double {
        val m = if (Exercise.timed(exercise)) max / 3.0 else max.toDouble() // 3 s Plank ≈ 1 Liegestütz
        var r = when {
            m < 15 -> 0.10
            m < 30 -> 0.08
            m < 50 -> 0.06
            else -> 0.04
        }
        if (exercise == Exercise.PULLUP) r *= 0.75
        when {
            perWeek <= 2 -> r *= 0.7
            perWeek == 4 -> r *= 1.1
            perWeek >= 5 -> r *= 1.2
        }
        return r
    }

    /** Mindestzuwachs des Maximums pro Woche. */
    private fun minGain(exercise: String): Double = if (exercise == Exercise.PULLUP) 0.34 else Exercise.step(exercise).toDouble()

    /** Geschätzte Wochen bis zum Ziel, ohne Obergrenze (inkl. leichter Wochen). */
    @JvmStatic
    fun weeksToGoal(max: Int, goal: Int, exercise: String, perWeek: Int): Int {
        val base = max(1, max)
        if (goal <= base) return 1
        val r = weeklyGain(base, exercise, perWeek)
        var build = 0
        var e = base.toDouble()
        while (e < goal && build < 400) {
            // mindestens eine Wiederholung (Planks: 5 s) pro Woche mehr, sonst dauern kleine Maxima ewig
            e = max(e * (1 + r), e + minGain(exercise))
            build++
        }
        return build + build / 3 // nach je 3 Aufbauwochen eine leichtere Woche
    }

    /** Rotation der Session-Arten je nach Trainingstagen pro Woche (Index in Presets). */
    private fun rotation(perWeek: Int): IntArray = when (perWeek) {
        1 -> intArrayOf(0)
        2 -> intArrayOf(0, 2)
        3 -> intArrayOf(0, 2, 1)
        4 -> intArrayOf(0, 2, 3, 1)
        5 -> intArrayOf(0, 1, 2, 3, 2)
        6 -> intArrayOf(0, 1, 2, 3, 2, 1)
        else -> intArrayOf(0, 1, 2, 3, 2, 1, 2)
    }

    @JvmStatic
    fun generate(id: String, exercise: String, max: Int, goal: Int, style: Int, schedule: Schedule, name: String): Program {
        val base = max(1, max)
        val target = if (goal <= base) base + max(1, (base * 0.2f).roundToInt()) else goal
        val perWeek = schedule.perWeek()
        val r = weeklyGain(base, exercise, perWeek)
        val weeks = weeksToGoal(base, target, exercise, perWeek).coerceIn(2, MAX_WEEKS)
        val rot = rotation(perWeek)
        // Bei 5+ Tagen pro Woche etwas weniger Volumen je Session.
        val vol = if (perWeek >= 5) 0.85 else 1.0

        val steps = mutableListOf<Program.Step>()
        var startE = base.toDouble() // erwartetes Maximum zu Beginn der Woche
        for (w in 1..weeks) {
            val last = w == weeks
            val light = !last && w % 4 == 0
            val endE = if (light) startE else max(startE * (1 + r), startE + minGain(exercise))
            for (i in 0 until perWeek) {
                // Kein Max-Check in der leichten Woche direkt vor der letzten Woche (die endet ohnehin mit einem).
                if (i == perWeek - 1 && (last || (light && w + 1 < weeks))) {
                    steps += Program.Step.maxCheck(w, min(target.toDouble(), startE).roundToInt())
                    continue
                }
                val cur = startE + (endE - startE) * i / perWeek
                val kind = if (style == 0) rot[i % rot.size] else style - 1
                val preset = Presets.build(kind, max(1, (cur * vol).roundToInt()), exercise)
                val targets = if (light) IntArray(preset.targets.size) { Exercise.round(exercise, preset.targets[it] * 0.7) } else preset.targets
                steps += Program.Step(w, targets, preset.rest, preset.open && !light, false, kind, cur.roundToInt())
            }
            startE = endE
        }
        // Ein Plan mit nur einer Einheit pro Woche endet trotzdem mit einem Max-Check.
        if (steps.lastOrNull()?.test != true) steps += Program.Step.maxCheck(weeks, target)
        return Program(id, exercise, name, schedule, steps, target, base, true)
    }
}

package app.liegestuetze.data

import app.liegestuetze.L
import org.json.JSONArray
import org.json.JSONObject
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * Ein Trainingsplan: eine Folge von Einheiten (Sessions oder Max-Checks) mit Trainingstagen.
 * Der Standardplan (id [STANDARD]) hat keine eigenen Einheiten, er führt durch die eingebauten Level.
 */
class Program(
    @JvmField val id: String,
    @JvmField val exercise: String,
    @JvmField val name: String,
    @JvmField val schedule: Schedule,
    @JvmField val steps: List<Step>,
    /** Ziel: Wiederholungen bzw. Sekunden am Stück (0 = keins). */
    @JvmField val goal: Int,
    /** Maximum, auf dem der Plan berechnet wurde (0 = unbekannt). */
    @JvmField val baseMax: Int,
    /** Einheit wiederholen, wenn nicht alle Ziele erreicht wurden. */
    @JvmField val repeatOnFail: Boolean,
) {
    /** Eine Einheit des Plans. [test] = Max-Check statt Session. */
    class Step @JvmOverloads constructor(
        week: Int,
        @JvmField val targets: IntArray,
        @JvmField val rest: Int,
        @JvmField val open: Boolean,
        @JvmField val test: Boolean,
        /** Art der Einheit (Index in [Presets]), -1 = frei/unbekannt. */
        @JvmField val kind: Int,
        expect: Int = 0,
    ) {
        @JvmField
        val week: Int = max(1, week)

        /** Geschätztes Maximum am Stück zu dieser Einheit (0 = unbekannt), für die Anpassung nach Max-Checks. */
        @JvmField
        val expect: Int = max(0, expect)

        fun total(): Int = targets.sum()

        fun targetsText(exercise: String): String =
            if (test) L.t("Max-Check", "Max check") else Plan.targetsText(targets, open, exercise)

        fun kindName(): String = when {
            test -> L.t("Max-Check", "Max check")
            kind in Presets.indices -> Presets.shortName(kind)
            else -> "Session"
        }

        fun scaled(f: Double, exercise: String): Step {
            if (f == 1.0) return this
            val e = if (expect > 0) max(1, (expect * f).roundToInt()) else 0
            val t = if (test) targets else IntArray(targets.size) { Exercise.round(exercise, targets[it] * f) }
            return Step(week, t, rest, open, test, kind, e)
        }

        internal fun toJson(): JSONObject = JSONObject()
            .put("week", week)
            .put("targets", targets.toJson())
            .put("rest", rest)
            .put("open", open)
            .put("test", test)
            .put("kind", kind)
            .put("expect", expect)

        companion object {
            @JvmStatic
            fun maxCheck(week: Int, expect: Int): Step = Step(week, IntArray(0), 0, false, true, -1, expect)

            internal fun fromJson(o: JSONObject) = Step(
                o.optInt("week", 1), Plan.targetsFrom(o), o.optInt("rest", 60), o.optBoolean("open", false),
                o.optBoolean("test", false), o.optInt("kind", -1), o.optInt("expect", 0),
            )
        }
    }

    fun standard(): Boolean = id == STANDARD

    fun weeks(): Int = steps.maxOfOrNull { it.week } ?: 0

    fun with(newName: String, s: Schedule, st: List<Step>, g: Int, max: Int, repeat: Boolean): Program =
        Program(id, exercise, newName, s, st, g, max, repeat)

    internal fun toJson(): JSONObject = JSONObject()
        .put("id", id)
        .put("name", name)
        .put("schedule", schedule.toJson())
        .put("steps", JSONArray().also { a -> steps.forEach { a.put(it.toJson()) } })
        .put("goal", goal)
        .put("baseMax", baseMax)
        .put("repeat", repeatOnFail)

    companion object {
        const val STANDARD = "STD"

        internal fun fromJson(exercise: String, o: JSONObject) = Program(
            o.optString("id"), exercise, o.optString("name", L.t("Mein Plan", "My plan")),
            Schedule.fromJson(o.optJSONObject("schedule"), Schedule.standard()),
            o.optJSONArray("steps").objects().map { Step.fromJson(it) },
            o.optInt("goal", 0), o.optInt("baseMax", 0), o.optBoolean("repeat", true),
        )
    }
}

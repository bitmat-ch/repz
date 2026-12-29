package app.liegestuetze.data

import android.content.Context
import android.content.SharedPreferences
import app.liegestuetze.L
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject
import kotlin.math.max

/**
 * Alle Pegel je Übung: eingebaute Niveaus (mit optionalen Änderungen des Nutzers) und eigene Pegel.
 * Liegestütze: 8 Niveaus x 3 Stufen x 3 Schwierigkeiten, Werte aus der alten App.
 * Pausen: Stufe x-1 = 60 s, x-2 = 90 s, x-3 = 120 s.
 */
class PlanStore private constructor(private val ctx: Context) {
    private val prefs: SharedPreferences = ctx.getSharedPreferences("plans", Context.MODE_PRIVATE)

    /** Eigene Pegel zuerst, dann die eingebauten Niveaus. */
    @Synchronized
    fun plans(ex: String): List<Plan> {
        val custom = readArray("custom_$ex").objects().map { o ->
            Plan(o.optString("id"), ex, o.optString("name", "Eigenes Level"), Plan.targetsFrom(o),
                o.optInt("rest", 60), o.optBoolean("open", true), 0, 0, 0, false, false, Plan.tempoFrom(o))
        }
        val overrides = readObject("overrides_$ex")
        return custom + builtins(ex).map { p -> overrides.optJSONObject(p.id)?.let { applyOverride(p, it) } ?: p }
    }

    private fun applyOverride(p: Plan, o: JSONObject): Plan {
        val changed = p.withValues(p.name, Plan.targetsFrom(o), o.optInt("rest", p.restSeconds), o.optBoolean("open", p.lastSetOpen), true)
        return Plan.tempoFrom(o)?.let { changed.withTempo(it, true) } ?: changed
    }

    fun find(ex: String, id: String?): Plan? = when {
        id == null -> null
        id.startsWith("PRG:") -> programStep(ex, id)
        else -> plans(ex).firstOrNull { it.id == id }
    }

    /** Einheit eines eigenen Trainingsplans ("PRG:<plan>:<index>"), z. B. für Logbuch und Export. */
    private fun programStep(ex: String, id: String): Plan? {
        val c = id.lastIndexOf(':')
        if (c <= 4) return null
        val prog = ProgramStore.get(ctx).find(ex, id.substring(4, c)) ?: return null
        val st = id.substring(c + 1).toIntOrNull()?.let { prog.steps.getOrNull(it) } ?: return null
        val name = "${prog.name} · ${L.t("Woche ", "Week ")}${st.week} · ${st.kindName()}"
        return Plan(id, ex, name, st.targets, st.rest, st.open, 0, 0, 0, false, false)
    }

    /** Speichert einen eigenen Pegel (neu oder geändert) oder die Änderung eines eingebauten Niveaus. */
    @Synchronized
    fun save(p: Plan) {
        if (p.custom()) write("custom_${p.exercise}", readArray("custom_${p.exercise}").withItem(p.id, p.toJson()))
        else write("overrides_${p.exercise}", readObject("overrides_${p.exercise}").put(p.id, p.toJson()))
    }

    /** Löscht einen eigenen Pegel bzw. setzt ein eingebautes Niveau auf die Originalwerte zurück. */
    @Synchronized
    fun delete(p: Plan) {
        if (p.custom()) write("custom_${p.exercise}", readArray("custom_${p.exercise}").withoutItem(p.id))
        else write("overrides_${p.exercise}", readObject("overrides_${p.exercise}").apply { remove(p.id) })
    }

    /** Eigene Pegel und alle Änderungen an eingebauten Niveaus löschen. */
    @Synchronized
    fun clear() = prefs.edit().clear().apply()

    /**
     * Nächster Pegel nach erfülltem Training: gleiche Schwierigkeit, nächste Stufe
     * (x-1 -> x-2 -> x-3 -> (x+1)-1). Eigene Pegel und das letzte Niveau bleiben.
     */
    fun next(p: Plan): Plan? {
        if (!p.builtin()) return null
        val level = if (p.step == 3) p.level + 1 else p.level
        val step = if (p.step == 3) 1 else p.step + 1
        return if (level > LEVELS) null else find(p.exercise, builtinId(p.exercise, level, step, p.difficulty))
    }

    private fun write(key: String, value: Any) = prefs.edit().putString(key, value.toString()).apply()

    private fun readArray(key: String): JSONArray =
        try { JSONArray(prefs.getString(key, "[]")) } catch (e: JSONException) { JSONArray() }

    private fun readObject(key: String): JSONObject =
        try { JSONObject(prefs.getString(key, "{}")!!) } catch (e: JSONException) { JSONObject() }

    companion object {
        const val LEVELS = 8

        /** ANNAHME: Klimmzug-Niveaus = Liegestütz-Niveaus x 0,35 (mind. 1). Geschätzt, frei änderbar. */
        private const val PULLUP_FACTOR = 0.35

        /** ANNAHME: Sit-up-Niveaus = Liegestütz-Niveaus x 1,0. Geschätzt, frei änderbar. */
        private const val SITUP_FACTOR = 1.0

        /** ANNAHME: Plank-Niveaus = Liegestütz-Niveaus x 3 Sekunden, auf 5 s gerundet, mind. 10 s. */
        private const val PLANK_FACTOR = 3.0
        private const val PLANK_MIN = 10

        private var instance: PlanStore? = null

        @JvmStatic
        @Synchronized
        fun get(c: Context): PlanStore = instance ?: PlanStore(c.applicationContext).also { instance = it }

        @JvmStatic
        fun restForStep(step: Int): Int = when (step) {
            1 -> 60
            2 -> 90
            else -> 120
        }

        private fun prefix(ex: String) = when (ex) {
            Exercise.PULLUP -> "Z:"
            Exercise.SITUP -> "S:"
            Exercise.PLANK -> "H:"
            else -> "P:"
        }

        @JvmStatic
        fun builtinId(ex: String, level: Int, step: Int, diff: Int): String = "${prefix(ex)}$level-$step-${Plan.DIFF_KEY[diff]}"

        @JvmStatic
        fun newCustomId(): String = "C:" + System.currentTimeMillis()

        private fun builtins(ex: String): List<Plan> {
            val factor = when (ex) {
                Exercise.PULLUP -> PULLUP_FACTOR
                Exercise.SITUP -> SITUP_FACTOR
                Exercise.PLANK -> PLANK_FACTOR
                else -> 1.0
            }
            val min = if (Exercise.timed(ex)) PLANK_MIN else 1
            return PUSHUP_LEVELS.mapIndexed { i, src ->
                val l = i / 9 + 1
                val s = i / 3 % 3 + 1
                val d = i % 3
                val targets = IntArray(src.size) { max(min, Exercise.round(ex, src[it] * factor)) }
                Plan(builtinId(ex, l, s, d), ex, "Level $l.$s · ${Plan.diffName(d)}", targets, restForStep(s), true,
                    l, s, d, ex != Exercise.PUSHUP, false)
            }
        }

        /** Liegestütze, Reihenfolge: Niveau 1-1 E, N, H, 1-2 E, N, H, ... 8-3 H (aus der alten App). */
        private val PUSHUP_LEVELS = arrayOf(
            intArrayOf(2, 2, 2, 2, 3), intArrayOf(6, 6, 5, 4, 5), intArrayOf(9, 9, 8, 6, 7),
            intArrayOf(4, 3, 2, 2, 4), intArrayOf(8, 8, 6, 5, 7), intArrayOf(11, 11, 9, 9, 10),
            intArrayOf(5, 4, 4, 3, 5), intArrayOf(9, 8, 8, 5, 9), intArrayOf(14, 12, 10, 10, 14),
            intArrayOf(4, 5, 4, 4, 5), intArrayOf(8, 7, 5, 4, 6), intArrayOf(11, 11, 8, 6, 9),
            intArrayOf(6, 5, 3, 4, 6), intArrayOf(10, 8, 6, 7, 9), intArrayOf(12, 12, 10, 10, 12),
            intArrayOf(5, 6, 4, 5, 6), intArrayOf(9, 9, 7, 7, 9), intArrayOf(14, 14, 11, 11, 10),
            intArrayOf(9, 8, 10, 8, 10), intArrayOf(14, 10, 9, 11, 8), intArrayOf(16, 14, 12, 11, 13),
            intArrayOf(13, 10, 11, 11, 10), intArrayOf(15, 15, 13, 13, 10), intArrayOf(18, 15, 14, 13, 17),
            intArrayOf(15, 11, 14, 10, 11), intArrayOf(20, 14, 14, 12, 18), intArrayOf(21, 15, 16, 14, 20),
            intArrayOf(14, 11, 11, 9, 13), intArrayOf(14, 12, 14, 12, 15), intArrayOf(20, 16, 18, 15, 22),
            intArrayOf(14, 12, 12, 10, 13), intArrayOf(20, 12, 14, 13, 16), intArrayOf(22, 18, 17, 16, 23),
            intArrayOf(18, 11, 13, 12, 13), intArrayOf(20, 17, 14, 15, 19), intArrayOf(25, 19, 18, 18, 24),
            intArrayOf(21, 18, 14, 13, 19), intArrayOf(22, 21, 16, 20, 22), intArrayOf(26, 22, 18, 21, 25),
            intArrayOf(18, 11, 13, 12, 13), intArrayOf(13, 12, 10, 8, 28), intArrayOf(15, 14, 12, 10, 32),
            intArrayOf(14, 11, 11, 9, 13), intArrayOf(10, 10, 8, 7, 28), intArrayOf(14, 12, 10, 8, 33),
            intArrayOf(25, 21, 20, 18, 25), intArrayOf(29, 25, 21, 20, 30), intArrayOf(34, 26, 24, 21, 32),
            intArrayOf(13, 12, 10, 8, 28), intArrayOf(15, 14, 12, 10, 33), intArrayOf(16, 14, 11, 10, 36),
            intArrayOf(10, 10, 8, 7, 28), intArrayOf(14, 12, 10, 8, 33), intArrayOf(14, 12, 10, 8, 36),
            intArrayOf(30, 21, 26, 18, 25), intArrayOf(34, 25, 21, 25, 35), intArrayOf(41, 26, 33, 25, 35),
            intArrayOf(25, 14, 10, 8, 23), intArrayOf(13, 14, 11, 10, 33), intArrayOf(20, 18, 11, 10, 28),
            intArrayOf(19, 12, 10, 8, 28), intArrayOf(14, 12, 10, 8, 30), intArrayOf(14, 12, 10, 18, 36),
            intArrayOf(36, 28, 25, 24, 33), intArrayOf(46, 36, 32, 34, 46), intArrayOf(52, 41, 38, 36, 52),
            intArrayOf(18, 16, 13, 11, 38), intArrayOf(21, 18, 18, 14, 46), intArrayOf(26, 21, 21, 18, 52),
            intArrayOf(20, 17, 15, 14, 42), intArrayOf(23, 20, 20, 16, 50), intArrayOf(27, 23, 23, 20, 56),
        )
    }
}

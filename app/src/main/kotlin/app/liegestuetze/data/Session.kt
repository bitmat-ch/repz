package app.liegestuetze.data

import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject

/** Ein abgeschlossener Trainings- oder Praxis-Lauf. */
class Session @JvmOverloads constructor(
    @JvmField val id: Long,
    /** epoch millis */
    @JvmField val startedAt: Long,
    /** TRAINING | PRAXIS | TEST */
    @JvmField val type: String,
    /** z.B. "4-1-H", null bei PRAXIS */
    @JvmField val planId: String?,
    /** tatsächlich geschaffte Wiederholungen (Planks: Sekunden) je Satz */
    @JvmField val sets: IntArray,
    /** Zielwerte je Satz (leer bei PRAXIS) */
    @JvmField val targets: IntArray,
    /** siehe [Exercise.all] */
    @JvmField val exercise: String = Exercise.PUSHUP,
    // Metriken (ab 0.4; bei älteren Daten 0 bzw. leer)
    /** epoch millis, 0 = unbekannt */
    @JvmField val endedAt: Long = 0,
    /** Beginn je Satz (epoch millis) */
    @JvmField val setStart: LongArray = LongArray(0),
    /** Ende je Satz */
    @JvmField val setEnd: LongArray = LongArray(0),
    /** Zeitstempel jeder gezählten Wiederholung je Satz (leer bei manueller Eingabe) */
    @JvmField val repTimes: Array<LongArray> = emptyArray(),
) {
    /** Name des Levels bzw. der Plan-Einheit zum Zeitpunkt der Session (seit 0.6.0, sonst null). */
    @JvmField
    var planName: String? = null

    fun total(): Int = sets.sum()

    /** Dauer der Session in ms (Beginn bis Ende, inkl. Pausen), 0 = unbekannt. */
    fun durationMs(): Long = if (endedAt > startedAt) endedAt - startedAt else 0

    /** Aktive Zeit in ms: Summe der Satzdauern, bei Planks die gehaltene (ggf. korrigierte) Zeit. */
    fun activeMs(): Long =
        if (Exercise.timed(exercise)) total() * 1000L
        else setStart.zip(setEnd).sumOf { (start, end) -> maxOf(0L, end - start) }

    /** Alle Wiederholungsdauern in ms (Abstand zur vorherigen Wdh, erste ab Satzbeginn). */
    fun repDurations(): List<Long> = buildList {
        repTimes.forEachIndexed { i, reps ->
            var prev = setStart.getOrElse(i) { 0 }
            for (t in reps) {
                if (prev > 0 && t > prev) add(t - prev)
                prev = t
            }
        }
    }

    /** true, wenn jeder Satz sein Ziel erreicht hat. */
    fun allTargetsMet(): Boolean =
        targets.isNotEmpty() && sets.size >= targets.size && targets.indices.all { sets[it] >= targets[it] }

    /** null-Werte (planId, planName) lässt put weg. */
    internal fun toJson(): JSONObject = JSONObject()
        .put("id", id)
        .put("startedAt", startedAt)
        .put("type", type)
        .put("planId", planId)
        .put("planName", planName)
        .put("sets", sets.toJson())
        .put("targets", targets.toJson())
        .put("exercise", exercise)
        .apply { if (endedAt > 0) put("endedAt", endedAt) }
        .put("setStart", setStart.toJson())
        .put("setEnd", setEnd.toJson())
        .put("repTimes", JSONArray().also { a -> repTimes.forEach { a.put(it.toJson()) } })

    companion object {
        const val TRAINING = "TRAINING"
        const val PRAXIS = "PRAXIS"
        const val TEST = "TEST"

        @Throws(JSONException::class)
        internal fun fromJson(o: JSONObject): Session {
            val reps = o.optJSONArray("repTimes")
            return Session(
                o.getLong("id"), o.getLong("startedAt"), o.getString("type"),
                if (o.has("planId")) o.getString("planId") else null,
                o.optJSONArray("sets").toIntArray(), o.optJSONArray("targets").toIntArray(),
                o.optString("exercise", Exercise.PUSHUP), o.optLong("endedAt", 0),
                o.optJSONArray("setStart").toLongArray(), o.optJSONArray("setEnd").toLongArray(),
                if (reps == null) emptyArray() else Array(reps.length()) { reps.optJSONArray(it).toLongArray() },
            ).apply { if (o.has("planName")) planName = o.optString("planName") }
        }
    }
}

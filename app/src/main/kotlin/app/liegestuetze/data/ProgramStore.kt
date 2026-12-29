package app.liegestuetze.data

import android.content.Context
import android.content.SharedPreferences
import app.liegestuetze.L
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject
import kotlin.math.abs
import kotlin.math.min

/**
 * Trainingspläne je Übung (SharedPreferences "programs"): der Standardplan (eingebaute Level) und eigene Pläne,
 * dazu der aktive Plan und der Fortschritt (aktuelle Einheit) je Plan.
 */
class ProgramStore private constructor(c: Context) {
    private val prefs: SharedPreferences = c.getSharedPreferences("programs", Context.MODE_PRIVATE)

    /** Standardplan: führt durch die eingebauten Level; nur die Trainingstage sind einstellbar. */
    fun standard(ex: String): Program {
        val saved = try { JSONObject(prefs.getString("std_schedule_$ex", "{}")!!).optJSONObject("s") } catch (e: JSONException) { null }
        return Program(Program.STANDARD, ex, L.t("Standard-Level", "Standard levels"),
            Schedule.fromJson(saved, Schedule.free()), emptyList(), 0, 0, true)
    }

    /** Standardplan zuerst, dann eigene Pläne. */
    @Synchronized
    fun all(ex: String): List<Program> = listOf(standard(ex)) + readArray(ex).objects().map { Program.fromJson(ex, it) }

    fun find(ex: String, id: String?): Program? = if (id == null) null else all(ex).firstOrNull { it.id == id }

    @Synchronized
    fun save(p: Program) {
        val (key, value) =
            if (p.standard()) "std_schedule_${p.exercise}" to JSONObject().put("s", p.schedule.toJson())
            else "list_${p.exercise}" to readArray(p.exercise).withItem(p.id, p.toJson())
        prefs.edit().putString(key, value.toString()).apply()
    }

    @Synchronized
    fun delete(p: Program) {
        if (p.standard()) return
        val ed = prefs.edit()
            .putString("list_${p.exercise}", readArray(p.exercise).withoutItem(p.id).toString())
            .remove("pos_${p.id}")
        if (p.id == activeId(p.exercise)) ed.remove("active_${p.exercise}")
        ed.apply()
    }

    fun activeId(ex: String): String = prefs.getString("active_$ex", null) ?: Program.STANDARD

    fun active(ex: String): Program = find(ex, activeId(ex)) ?: standard(ex)

    fun setActive(ex: String, id: String) = prefs.edit().putString("active_$ex", id).apply()

    /** Index der aktuellen Einheit (0-basiert); gleich steps.size = Plan abgeschlossen. */
    fun position(p: Program): Int = prefs.getInt("pos_${p.id}", 0).coerceIn(0, p.steps.size)

    fun setPosition(p: Program, pos: Int) = prefs.edit().putInt("pos_${p.id}", pos.coerceIn(0, p.steps.size)).apply()

    fun current(p: Program): Program.Step? = p.steps.getOrNull(position(p))

    fun finished(p: Program): Boolean = !p.standard() && position(p) >= p.steps.size

    /** Nach einer Session: weiter zur nächsten Einheit, außer sie soll bei verfehltem Ziel wiederholt werden. */
    fun afterSession(p: Program, met: Boolean): Boolean {
        if (p.standard() || (!met && p.repeatOnFail)) return false
        setPosition(p, position(p) + 1)
        return true
    }

    /**
     * Nach einem Max-Check: die restlichen Einheiten an das neue Maximum anpassen
     * (Faktor neues Maximum / erwartetes Maximum, begrenzt auf 0,8 bis 1,25) und,
     * wenn die aktuelle Einheit ein Max-Check ist, weitergehen. Gibt den Faktor zurück.
     */
    fun afterMaxCheck(p: Program, count: Int): Double {
        if (p.standard() || p.steps.isEmpty()) return 1.0
        val pos = position(p)
        val expect = p.steps.take(min(pos, p.steps.size - 1) + 1).lastOrNull { it.expect > 0 }?.expect ?: p.baseMax
        var f = (if (expect > 0) count / expect.toDouble() else 1.0).coerceIn(0.8, 1.25)
        if (abs(f - 1.0) < 0.03) f = 1.0
        val onTest = current(p)?.test == true
        val from = if (onTest) pos + 1 else pos
        val steps = p.steps.mapIndexed { i, st -> if (i >= from) st.scaled(f, p.exercise) else st }
        // Das gemessene Maximum ist die neue Basis, damit ein zweiter Max-Check mit gleichem Wert nichts mehr ändert.
        save(p.with(p.name, p.schedule, steps, p.goal, count, p.repeatOnFail))
        if (onTest) setPosition(p, pos + 1)
        return f
    }

    @Synchronized
    fun clear() = prefs.edit().clear().apply()

    private fun readArray(ex: String): JSONArray =
        try { JSONArray(prefs.getString("list_$ex", "[]")) } catch (e: JSONException) { JSONArray() }

    companion object {
        private var instance: ProgramStore? = null

        @JvmStatic
        @Synchronized
        fun get(c: Context): ProgramStore = instance ?: ProgramStore(c.applicationContext).also { instance = it }

        @JvmStatic
        fun newId(): String = "T" + System.currentTimeMillis()
    }
}

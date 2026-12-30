package app.liegestuetze.data

import android.content.Context
import android.content.SharedPreferences

/** Einstellungen, gewählte Übung und aktueller Pegel je Übung (SharedPreferences). */
class Settings(c: Context) {
    private val p: SharedPreferences = c.applicationContext.getSharedPreferences("settings", Context.MODE_PRIVATE)

    private fun edit(change: SharedPreferences.Editor.() -> Unit) = p.edit().apply(change).apply()

    private fun string(key: String, def: String): String = p.getString(key, def) ?: def

    fun countMode(): Int = p.getInt("countMode", MODE_BOTH)
    fun setCountMode(m: Int) = edit { putInt("countMode", m) }

    /** Sit-ups über die Bewegung zählen (sonst Eingabe von Hand). */
    fun situpMotion(): Boolean = p.getBoolean("situpMotion", true)
    fun setSitupMotion(b: Boolean) = edit { putBoolean("situpMotion", b) }

    /** Planks: Ton jede Sekunde, z. B. um die Beine abwechselnd zu heben. */
    fun plankBeat(): Boolean = p.getBoolean("plankBeat", false)
    fun setPlankBeat(b: Boolean) = edit { putBoolean("plankBeat", b) }

    fun sound(): Boolean = p.getBoolean("sound", true)
    fun setSound(b: Boolean) = edit { putBoolean("sound", b) }

    /** Welche Töne, wenn [sound] an ist: bei jeder gezählten Wiederholung und/oder Signale (Pause, Set-Ziel, Tempo, Planks). */
    fun repSound(): Boolean = p.getBoolean("repSound", true)
    fun setRepSound(b: Boolean) = edit { putBoolean("repSound", b) }
    fun signalSound(): Boolean = p.getBoolean("signalSound", true)
    fun setSignalSound(b: Boolean) = edit { putBoolean("signalSound", b) }

    fun vibrate(): Boolean = p.getBoolean("vibrate", true)
    fun setVibrate(b: Boolean) = edit { putBoolean("vibrate", b) }

    /** Nach Erreichen des Satzziels automatisch in die Pause wechseln (nicht beim letzten Satz). */
    fun autoAdvance(): Boolean = p.getBoolean("autoAdvance", true)
    fun setAutoAdvance(b: Boolean) = edit { putBoolean("autoAdvance", b) }

    fun exercise(): String = string("exercise", Exercise.PUSHUP)
    fun setExercise(ex: String) = edit { putString("exercise", ex) }

    /** Aktueller Pegel je Übung. Standard: Niveau 4-1 (Hart) bei Liegestützen, 1-1 (Normal) bei den anderen Übungen. */
    fun planId(ex: String): String {
        val def = when {
            ex != Exercise.PUSHUP -> PlanStore.builtinId(ex, 1, 1, 1)
            else -> planIdFrom01(ex) ?: PlanStore.builtinId(ex, 4, 1, 2)
        }
        return string("plan_$ex", def)
    }

    /** Übernahme aus Version 0.1 (Index in der Niveau-Liste) */
    private fun planIdFrom01(ex: String): String? {
        if (!p.contains("planIndex")) return null
        val i = p.getInt("planIndex", 29)
        return if (i in 0 until PlanStore.LEVELS * 9) PlanStore.builtinId(ex, i / 9 + 1, i % 9 / 3 + 1, i % 3) else null
    }

    fun setPlanId(ex: String, id: String) = edit { putString("plan_$ex", id) }

    /** Geführter Modus (Tempo-Vorgabe) an/aus. */
    fun guided(): Boolean = p.getBoolean("guided", false)
    fun setGuided(b: Boolean) = edit { putBoolean("guided", b) }

    /** Sprache: "" = Systemsprache, "de", "en". */
    fun language(): String = string("language", "")
    fun setLanguage(l: String) = edit { putString("language", l) }

    /** Erscheinungsbild: wie System, immer dunkel oder immer hell. */
    fun theme(): Int = p.getInt("theme", THEME_SYSTEM)
    fun setTheme(t: Int) = edit { putInt("theme", t) }

    /** Näherungssensor: Schwelle (Wert darunter = nah), 0 = Standard (Sensor-Maximum). */
    fun proxThreshold(): Float = p.getFloat("proxThreshold", 0f)
    fun setProxThreshold(v: Float) = edit { putFloat("proxThreshold", v) }

    /** Mindestabstand zwischen zwei gezählten Wiederholungen in ms. */
    fun lockoutMs(): Int = p.getInt("lockoutMs", 600)
    fun setLockoutMs(v: Int) = edit { putInt("lockoutMs", v) }

    /** Ziele je Übung (0 = kein Ziel). */
    fun monthGoal(ex: String): Int = p.getInt("goalMonth_$ex", 0)
    fun yearGoal(ex: String): Int = p.getInt("goalYear_$ex", 0)
    fun setGoals(ex: String, month: Int, year: Int) = edit {
        putInt("goalMonth_$ex", month)
        putInt("goalYear_$ex", year)
    }

    /** Automatischer Export: Ordner (SAF-Tree-URI) und was exportiert wird. */
    fun exportTree(): String? = p.getString("exportTree", null)
    fun setExportTree(uri: String?) = edit { putString("exportTree", uri) }
    fun autoCsv(): Boolean = p.getBoolean("autoCsv", true)
    fun setAutoCsv(b: Boolean) = edit { putBoolean("autoCsv", b) }
    fun autoDetail(): Boolean = p.getBoolean("autoDetail", false)
    fun setAutoDetail(b: Boolean) = edit { putBoolean("autoDetail", b) }
    fun autoFit(): Boolean = p.getBoolean("autoFit", false)
    fun setAutoFit(b: Boolean) = edit { putBoolean("autoFit", b) }

    fun exportTime(): Long = p.getLong("exportTime", 0)
    fun exportError(): String? = p.getString("exportError", null)
    fun setExportStatus(time: Long, error: String?) = edit {
        putLong("exportTime", time)
        putString("exportError", error)
    }

    /** Zeitpunkt der letzten Sicherung (epoch millis), 0 = noch keine. */
    fun backupTime(): Long = p.getLong("backupTime", 0)
    fun setBackupTime(time: Long) = edit { putLong("backupTime", time) }

    /** Alles außer Sprache und Erscheinungsbild zurücksetzen. */
    fun clearAll() {
        val lang = language()
        val theme = theme()
        edit {
            clear()
            putString("language", lang)
            putInt("theme", theme)
        }
    }

    /** Letzter Maximaltest je Übung (Wiederholungen bzw. Sekunden, 0 = noch keiner). */
    fun maxReps(ex: String): Int = p.getInt("max_$ex", 0)
    fun maxDate(ex: String): Long = p.getLong("maxDate_$ex", 0)
    fun setMax(ex: String, reps: Int) = edit {
        putInt("max_$ex", reps)
        putLong("maxDate_$ex", System.currentTimeMillis())
    }

    companion object {
        const val MODE_BOTH = 0
        const val MODE_TOUCH = 1
        const val MODE_SENSOR = 2
        const val THEME_SYSTEM = 0
        const val THEME_DARK = 1
        const val THEME_LIGHT = 2
    }
}

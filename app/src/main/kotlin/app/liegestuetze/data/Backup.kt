package app.liegestuetze.data

import android.content.Context
import android.content.SharedPreferences
import android.net.Uri
import app.liegestuetze.BuildInfo
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.IOException

/**
 * Sicherung in einer JSON-Datei: Trainings, Level, Pläne, Ziele, Maxima, Erinnerung und Einstellungen.
 * Was nur auf diesem Handy gilt ([DEVICE_ONLY]), kommt nicht hinein und bleibt beim Wiederherstellen stehen.
 */
class Backup(
    /** epoch millis */
    val created: Long,
    val sessions: List<Session>,
    /** Name der SharedPreferences -> gespeicherte Werte */
    internal val prefs: Map<String, Map<String, Any>>,
) {
    /** Die Datei ist keine Sicherung von repz oder unvollständig. */
    class InvalidException(cause: Throwable? = null) : IOException("not a repz backup", cause)

    /** Die Sicherung stammt aus einer neueren Version von repz. */
    class NewerException : IOException("backup format too new")

    internal fun toJson(): JSONObject = JSONObject()
        .put("app", APP)
        .put("format", FORMAT)
        .put("version", BuildInfo.VERSION)
        .put("created", created)
        .put("sessions", JSONArray().also { a -> sessions.forEach { a.put(it.toJson()) } })
        .put("prefs", JSONObject().also { o -> prefs.forEach { (name, values) -> o.put(name, typed(values)) } })

    companion object {
        private const val APP = "repz"
        private const val FORMAT = 1
        private const val MAX_BYTES = 64 * 1024 * 1024

        private val PREFS = listOf("settings", "plans", "programs", "reminder")

        /** Sensor-Schwelle, Export-Ordner samt Status und Zeitpunkt der letzten Sicherung in "settings". */
        private val DEVICE_ONLY = setOf("proxThreshold", "exportTree", "exportTime", "exportError", "backupTime")

        /** Aktueller Stand der App. */
        fun current(c: Context): Backup = Backup(System.currentTimeMillis(), SessionRepository.get(c).getSessions(),
            PREFS.associateWith { name -> portable(prefs(c, name).all) })

        /** Speichert den aktuellen Stand in die gewählte Datei. */
        fun save(c: Context, uri: Uri) {
            val backup = current(c)
            Exporter.write(c.contentResolver, uri, backup.toJson().toString().toByteArray())
            Settings(c).setBackupTime(backup.created)
        }

        /** Liest und prüft eine Sicherung, ohne etwas zu ändern. */
        fun read(c: Context, uri: Uri): Backup {
            val bytes = (c.contentResolver.openInputStream(uri) ?: throw IOException("no stream")).use { input ->
                val out = ByteArrayOutputStream()
                val buffer = ByteArray(64 * 1024)
                while (true) {
                    val n = input.read(buffer)
                    if (n < 0) break
                    out.write(buffer, 0, n)
                    if (out.size() > MAX_BYTES) throw InvalidException()
                }
                out.toByteArray()
            }
            return parse(String(bytes))
        }

        internal fun parse(text: String): Backup = try {
            val o = JSONObject(text)
            if (o.optString("app") != APP) throw InvalidException()
            if (o.getInt("format") > FORMAT) throw NewerException()
            val sessions = o.getJSONArray("sessions")
            val prefs = o.getJSONObject("prefs")
            Backup(o.getLong("created"), List(sessions.length()) { Session.fromJson(sessions.getJSONObject(it)) },
                PREFS.associateWith { portable(untyped(prefs.getJSONObject(it))) })
        } catch (e: JSONException) {
            throw InvalidException(e)
        }

        /** Ersetzt alle Daten der App. Geht etwas schief, kommt der bisherige Stand zurück. */
        fun restore(c: Context, backup: Backup) {
            val before = current(c)
            if (apply(c, backup)) return
            apply(c, before)
            throw IOException("restore failed")
        }

        private fun apply(c: Context, b: Backup): Boolean =
            SessionRepository.get(c).replace(b.sessions) && PREFS.all { write(prefs(c, it), b.prefs.getValue(it)) }

        private fun write(p: SharedPreferences, values: Map<String, Any>): Boolean {
            val device = p.all.filterKeys { it in DEVICE_ONLY }
            val edit = p.edit().clear()
            for ((key, v) in device + values) when (v) {
                is Boolean -> edit.putBoolean(key, v)
                is Int -> edit.putInt(key, v)
                is Long -> edit.putLong(key, v)
                is Float -> edit.putFloat(key, v)
                is String -> edit.putString(key, v)
            }
            return edit.commit()
        }

        private fun prefs(c: Context, name: String) = c.applicationContext.getSharedPreferences(name, Context.MODE_PRIVATE)

        private fun portable(all: Map<String, Any?>): Map<String, Any> = buildMap {
            for ((key, v) in all) if (v != null && key !in DEVICE_ONLY) put(key, v)
        }

        /** JSON kennt nur Zahlen, SharedPreferences unterscheiden int, long und float: deshalb nach Typ gruppiert. */
        private fun typed(values: Map<String, Any>): JSONObject {
            val out = JSONObject()
            for ((key, v) in values) {
                val type = when (v) {
                    is Boolean -> "bool"
                    is Int -> "int"
                    is Long -> "long"
                    is Float -> "float"
                    is String -> "string"
                    else -> continue
                }
                val group = out.optJSONObject(type) ?: JSONObject().also { out.put(type, it) }
                group.put(key, if (v is Float) v.toDouble() else v)
            }
            return out
        }

        private fun untyped(o: JSONObject): Map<String, Any> = buildMap {
            fun group(type: String, value: (JSONObject, String) -> Any) {
                val g = o.optJSONObject(type) ?: return
                for (key in g.keys()) put(key, value(g, key))
            }
            group("bool", JSONObject::getBoolean)
            group("int", JSONObject::getInt)
            group("long", JSONObject::getLong)
            group("float") { g, key -> g.getDouble(key).toFloat() }
            group("string", JSONObject::getString)
        }
    }
}

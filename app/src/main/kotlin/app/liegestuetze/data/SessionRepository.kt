package app.liegestuetze.data

import android.content.Context
import android.util.Log
import org.json.JSONArray
import org.json.JSONException
import java.io.File
import java.io.FileOutputStream
import java.io.IOException

/**
 * Lokale Speicherung aller Sessions als JSON-Datei im App-Speicher.
 * Singleton: SessionRepository.get(context).
 */
class SessionRepository private constructor(private val context: Context) {
    fun interface Listener {
        fun onChanged()
    }

    private val file = File(context.filesDir, "sessions.json")
    private val sessions = mutableListOf<Session>()
    private val listeners = mutableListOf<Listener>()

    init {
        load()
    }

    /** Kopie aller Sessions. */
    @Synchronized
    fun getSessions(): List<Session> = sessions.toMutableList()

    fun add(s: Session) {
        synchronized(this) {
            sessions.add(s)
            save()
        }
        notifyListeners()
        Exporter.autoExport(context, s)
    }

    /** Alle Trainings löschen. */
    fun clear() {
        synchronized(this) {
            sessions.clear()
            save()
        }
        notifyListeners()
    }

    /** Alle Trainings ersetzen (Sicherung). false = nicht gespeichert, die bisherigen bleiben. */
    fun replace(all: List<Session>): Boolean {
        synchronized(this) {
            val before = sessions.toList()
            sessions.clear()
            sessions.addAll(all)
            if (!save()) {
                sessions.clear()
                sessions.addAll(before)
                return false
            }
        }
        notifyListeners()
        return true
    }

    @Synchronized
    fun addListener(l: Listener) {
        listeners.add(l)
    }

    @Synchronized
    fun removeListener(l: Listener) {
        listeners.remove(l)
    }

    private fun notifyListeners() {
        val copy = synchronized(this) { listeners.toList() }
        copy.forEach { it.onChanged() }
    }

    private fun load() {
        if (!file.exists()) return
        try {
            val arr = JSONArray(file.readText())
            for (i in 0 until arr.length()) sessions.add(Session.fromJson(arr.getJSONObject(i)))
        } catch (e: IOException) {
            Log.e(TAG, "load failed", e)
        } catch (e: JSONException) {
            Log.e(TAG, "load failed", e)
        }
    }

    /** Erst in eine Hilfsdatei schreiben, dann umbenennen: So bleibt bei einem Abbruch die alte Datei ganz. */
    private fun save(): Boolean {
        try {
            val arr = JSONArray()
            sessions.forEach { arr.put(it.toJson()) }
            val tmp = File(file.path + ".tmp")
            FileOutputStream(tmp).use { out ->
                out.write(arr.toString().toByteArray())
                out.fd.sync()
            }
            if (tmp.renameTo(file)) return true
            Log.e(TAG, "rename failed")
        } catch (e: IOException) {
            Log.e(TAG, "save failed", e)
        } catch (e: JSONException) {
            Log.e(TAG, "save failed", e)
        }
        return false
    }

    companion object {
        private const val TAG = "SessionRepository"

        private var instance: SessionRepository? = null

        @Synchronized
        fun get(c: Context): SessionRepository = instance ?: SessionRepository(c.applicationContext).also { instance = it }
    }
}

package app.liegestuetze.data

import org.json.JSONArray
import org.json.JSONObject

/* Kleine Helfer zum Lesen und Schreiben der gespeicherten Daten. Fehlende Listen gelten als leer. */

internal fun IntArray.toJson() = JSONArray().also { a -> forEach { a.put(it) } }

internal fun LongArray.toJson() = JSONArray().also { a -> forEach { a.put(it) } }

internal fun JSONArray?.toIntArray(): IntArray = if (this == null) IntArray(0) else IntArray(length()) { optInt(it) }

internal fun JSONArray?.toLongArray(): LongArray = if (this == null) LongArray(0) else LongArray(length()) { optLong(it) }

/** Alle Objekte der Liste, andere Einträge werden übergangen. */
internal fun JSONArray?.objects(): List<JSONObject> = if (this == null) emptyList() else (0 until length()).mapNotNull { optJSONObject(it) }

/** Liste mit [item] statt des Eintrags mit derselben id, sonst am Ende angefügt. */
internal fun JSONArray.withItem(id: String, item: JSONObject): JSONArray {
    val out = JSONArray()
    var replaced = false
    for (o in objects()) {
        if (o.optString("id") == id) {
            out.put(item)
            replaced = true
        } else {
            out.put(o)
        }
    }
    if (!replaced) out.put(item)
    return out
}

internal fun JSONArray.withoutItem(id: String): JSONArray =
    JSONArray().also { out -> objects().filter { it.optString("id") != id }.forEach { out.put(it) } }

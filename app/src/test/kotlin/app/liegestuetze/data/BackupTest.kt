package app.liegestuetze.data

import org.json.JSONObject
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

/** Eine Sicherung muss unverändert zurückkommen; fremde oder beschädigte Dateien dürfen nichts ändern. */
class BackupTest {
    private val session = Session(5, 1765200000000, Session.TRAINING, "P:4-1-H", intArrayOf(20, 16), intArrayOf(20, 18), Exercise.SITUP)

    private fun prefs(settings: Map<String, Any>) =
        mapOf("settings" to settings, "plans" to emptyMap(), "programs" to mapOf<String, Any>("pos_T1" to 3), "reminder" to emptyMap())

    private fun json(settings: Map<String, Any> = emptyMap()) = Backup(1798000000000, listOf(session), prefs(settings)).toJson()

    @Test
    fun `Werte behalten Inhalt und Typ`() {
        val settings = mapOf("sound" to false, "lockoutMs" to 600, "maxDate_PUSHUP" to 5L, "ratio" to 0.1f, "plan_PUSHUP" to "P:4-1-H", "text" to "ä „“ \" \\ \n")
        val b = Backup.parse(json(settings).toString())
        assertEquals(1798000000000, b.created)
        assertEquals(prefs(settings), b.prefs)
        assertEquals(1, b.sessions.size)
        assertEquals(Exercise.SITUP, b.sessions[0].exercise)
        assertArrayEquals(intArrayOf(20, 16), b.sessions[0].sets)
    }

    @Test
    fun `Werte dieses Handys kommen nicht aus der Datei`() {
        val b = Backup.parse(json(mapOf("proxThreshold" to 2f, "exportTree" to "content://x", "exportTime" to 1L, "backupTime" to 1L, "theme" to 1)).toString())
        assertEquals(mapOf<String, Any>("theme" to 1), b.prefs["settings"])
    }

    @Test
    fun `fremde und beschädigte Dateien werden abgelehnt`() {
        val whole = json().toString()
        val broken = listOf("", "Datum;Übung", "{}", "[]", whole.dropLast(20),
            json().put("app", "x").toString(),
            json().apply { remove("sessions") }.toString(),
            json().apply { getJSONArray("sessions").put(JSONObject()) }.toString(),
            json().apply { getJSONObject("prefs").remove("plans") }.toString())
        for (text in broken) assertThrows(text, Backup.InvalidException::class.java) { Backup.parse(text) }
    }

    @Test
    fun `Sicherung aus einer neueren Version wird abgelehnt`() {
        assertThrows(Backup.NewerException::class.java) { Backup.parse(json().put("format", 2).toString()) }
    }
}

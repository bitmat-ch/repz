package app.liegestuetze.data

import android.content.Context
import app.liegestuetze.L
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * CSV-Export aller Trainings, eine Zeile pro Training.
 * Trennzeichen ";" und UTF-8 mit BOM, damit Excel (deutsch) die Datei direkt richtig öffnet.
 */
object CsvExport {
    private const val BOM = "\uFEFF"
    private const val EOL = "\r\n"

    @JvmStatic
    fun build(c: Context, sessions: List<Session>): String {
        val list = sessions.sortedBy { it.startedAt }
        val maxSets = maxOf(1, list.maxOfOrNull { it.sets.size } ?: 1)
        val store = PlanStore.get(c)
        val date = SimpleDateFormat("yyyy-MM-dd", Locale.GERMANY)
        val time = SimpleDateFormat("HH:mm", Locale.GERMANY)

        val header = listOf(
            L.t("Datum;Uhrzeit;Übung;Art;Pegel;Gesamt;Ziel gesamt;Ziel erreicht;Dauer (s);Aktiv (s)",
                "Date;Time;Exercise;Type;Level;Total;Target total;Target reached;Duration (s);Active (s)"),
        ) + (1..maxSets).map { L.t("Satz ", "Set ") + it } +
            (1..maxSets).map { L.t("Ziel Satz ", "Target set ") + it } +
            L.t("Einheit", "Unit")

        val rows = list.map { s ->
            val d = Date(s.startedAt)
            val training = s.type == Session.TRAINING
            listOf(
                date.format(d), time.format(d), Exercise.name(s.exercise), typeName(s), esc(planName(store, s)), s.total(),
                if (training) s.targets.sum() else "",
                if (!training) "" else if (s.allTargetsMet()) L.t("ja", "yes") else L.t("nein", "no"),
                secOrEmpty(s.durationMs()), secOrEmpty(s.activeMs()),
            ) + (0 until maxSets).map { s.sets.getOrNull(it) ?: "" } +
                (0 until maxSets).map { s.targets.getOrNull(it) ?: "" } +
                unit(s)
        }
        return csv(header, rows)
    }

    /**
     * Detail-Export: eine Zeile pro Wiederholung mit Zeitstempel und Dauer.
     * Sätze ohne Zeitstempel (manuelle Eingabe, ältere Daten) erscheinen als eine Zeile pro Satz.
     */
    @JvmStatic
    fun buildDetail(c: Context, sessions: List<Session>): String {
        val store = PlanStore.get(c)
        val date = SimpleDateFormat("yyyy-MM-dd", Locale.GERMANY)
        val time = SimpleDateFormat("HH:mm:ss.SSS", Locale.GERMANY)

        val header = listOf(
            L.t("Session-ID;Datum;Uhrzeit;Übung;Art;Pegel;Satz;Satzziel;Wdh. im Satz gesamt;Wdh. im Satz;Wdh. in Session;" +
                "Dauer Wdh. (s);Seit Satzbeginn (s);Satzdauer (s);Pause vor Satz (s);Sessiondauer (s);Einheit",
                "Session ID;Date;Time;Exercise;Type;Level;Set;Set target;Set reps;Rep in set;Rep in session;" +
                    "Rep duration (s);Since set start (s);Set duration (s);Rest before set (s);Session duration (s);Unit"),
        )
        val rows = mutableListOf<List<Any>>()
        for (s in sessions.sortedBy { it.startedAt }) {
            val plan = esc(planName(store, s))
            var repInSession = 0
            for (i in s.sets.indices) {
                val start = s.setStart.getOrElse(i) { 0 }
                val end = s.setEnd.getOrElse(i) { 0 }
                val setDur = between(start, end)
                val rest = between(s.setEnd.getOrElse(i - 1) { 0 }, start)
                val reps = s.repTimes.getOrElse(i) { LongArray(0) }

                fun row(t: Long, rep: Any, total: Any, repDur: String, sinceStart: String, restBefore: String) {
                    rows += listOf(
                        s.id, date.format(Date(t)), time.format(Date(t)), Exercise.name(s.exercise), typeName(s), plan,
                        i + 1, s.targets.getOrNull(i) ?: "", s.sets[i], rep, total, repDur, sinceStart, setDur, restBefore,
                        secOrEmpty(s.durationMs()), unit(s),
                    )
                }
                if (reps.isEmpty()) {
                    repInSession += s.sets[i]
                    row(if (start > 0) start else s.startedAt, "", "", "", "", rest)
                    continue
                }
                var prev = start
                reps.forEachIndexed { k, t ->
                    repInSession++
                    row(t, k + 1, repInSession, between(prev, t), between(start, t), if (k == 0) rest else "")
                    prev = t
                }
            }
        }
        return csv(header, rows)
    }

    private fun csv(header: List<String>, rows: List<List<Any>>): String =
        (listOf(header) + rows).joinToString("", prefix = BOM) { it.joinToString(";", postfix = EOL) }

    /** Einheit der Werte: Wiederholungen oder Sekunden. */
    private fun unit(s: Session) = if (Exercise.timed(s.exercise)) "s" else L.t("Wdh.", "reps")

    private fun typeName(s: Session) = when (s.type) {
        Session.TRAINING -> L.t("Training", "Workout")
        Session.TEST -> L.t("Maximaltest", "Max test")
        else -> L.t("Praxis", "Practice")
    }

    /** Sekunden mit Dezimalkomma (deutsch) bzw. -punkt (englisch). */
    private fun sec(ms: Long) = String.format(L.locale(), "%.2f", ms / 1000.0)

    private fun secOrEmpty(ms: Long) = if (ms > 0) sec(ms) else ""

    /** Dauer von [from] bis [to]; leer, wenn ein Zeitpunkt fehlt (0) oder die Reihenfolge nicht stimmt. */
    private fun between(from: Long, to: Long) = if (from > 0 && to > from) sec(to - from) else ""

    private fun planName(store: PlanStore, s: Session): String {
        s.planName?.let { return it }
        val id = s.planId ?: return ""
        val p = store.find(s.exercise, id)
            ?: if (':' !in id) store.find(s.exercise, "P:$id") else null // Daten aus 0.1
        return when {
            p != null -> p.name
            id.startsWith("PRG:") -> L.t("Trainingsplan (gelöscht)", "Training plan (deleted)")
            else -> id
        }
    }

    private fun esc(v: String) = if (v.none { it in ";\"\n" }) v else "\"" + v.replace("\"", "\"\"") + "\""
}

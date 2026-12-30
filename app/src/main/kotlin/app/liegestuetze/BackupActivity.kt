package app.liegestuetze

import android.app.Activity
import android.app.AlertDialog
import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.widget.TextView
import app.liegestuetze.data.Backup
import app.liegestuetze.data.SessionRepository
import app.liegestuetze.data.Settings
import app.liegestuetze.reminder.ReminderDialog
import app.liegestuetze.reminder.ReminderScheduler
import app.liegestuetze.reminder.ReminderSettings
import java.text.DateFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Sicherung: alles in eine Datei speichern und auf diesem oder einem neuen Handy wiederherstellen. */
class BackupActivity : Activity() {
    private lateinit var last: TextView

    override fun onCreate(b: Bundle?) {
        Ui.init(this)
        super.onCreate(b)
        settingsScreen(L.t("Sicherung", "Backup"), vertical().apply {
            addView(heading(L.t("Sichern", "Back up")))
            addView(body(L.t("Speichert Trainings, eigene Level, Pläne, Ziele, Maxima, Erinnerung und Einstellungen in einer Datei. Leg sie am besten in einen Cloud-Ordner oder auf ein anderes Gerät.",
                "Saves workouts, own levels, plans, goals, maxima, reminder and settings in one file. Best keep it in a cloud folder or on another device.")))
            last = label("", 14, Ui.MUTED)
            addView(last, fillWidth(0, 10))
            addView(primary(L.t("Sicherung speichern …", "Save backup …")).onClick { pickBackupTarget(REQ_SAVE) }, fillWidth(0, 14))

            addView(heading(L.t("Wiederherstellen", "Restore")))
            addView(body(L.t("Ersetzt alles, was jetzt in repz gespeichert ist. Die Kalibrierung des Sensors und der Export-Ordner gelten nur für dieses Handy und sind nicht in der Sicherung.",
                "Replaces everything currently stored in repz. The sensor calibration and the export folder only apply to this phone and are not part of the backup.")))
            addView(secondary(L.t("Sicherung auswählen …", "Choose backup …")).onClick(::pickBackup), fillWidth(0, 14))
        })
    }

    override fun onResume() {
        super.onResume()
        last.text = backupSummary()
    }

    /** Alle Dateitypen anbieten: Manche Dateimanager erkennen JSON nicht. */
    private fun pickBackup() = try {
        startActivityForResult(Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("*/*"), REQ_OPEN)
    } catch (e: ActivityNotFoundException) {
        toast(L.t("Kein Dateimanager gefunden", "No file manager found"))
    }

    override fun onActivityResult(req: Int, res: Int, data: Intent?) {
        super.onActivityResult(req, res, data)
        val uri = data?.data
        if (res != RESULT_OK || uri == null) return
        when (req) {
            REQ_SAVE -> saveBackup(uri)
            REQ_OPEN -> open(uri)
        }
    }

    private fun open(uri: Uri) {
        val backup = try {
            Backup.read(this, uri)
        } catch (e: Backup.InvalidException) {
            return problem(L.t("Diese Datei ist keine Sicherung von repz oder sie ist beschädigt.", "This file is not a repz backup or it is damaged."))
        } catch (e: Backup.NewerException) {
            return problem(L.t("Diese Sicherung stammt aus einer neueren Version. Bitte zuerst repz aktualisieren.",
                "This backup was made with a newer version. Please update repz first."))
        } catch (e: Exception) {
            return problem(L.t("Die Datei lässt sich nicht lesen: ", "The file cannot be read: ") + e.message)
        }
        confirm(backup)
    }

    private fun problem(text: String) {
        AlertDialog.Builder(this)
            .setTitle(L.t("Nicht wiederhergestellt", "Not restored"))
            .setMessage(text + L.t(" Deine Daten sind unverändert.", " Your data is unchanged."))
            .setPositiveButton("OK", null)
            .show()
    }

    private fun confirm(backup: Backup) {
        val now = SessionRepository.get(this).getSessions().size
        AlertDialog.Builder(this)
            .setTitle(L.t("Sicherung wiederherstellen?", "Restore backup?"))
            .setMessage(L.t("Sicherung vom ${dateTime(backup.created)} mit ${workouts(backup.sessions.size)}.\n\nSie ersetzt alle Daten in repz. Jetzt gespeichert: ${workouts(now)}.",
                "Backup from ${dateTime(backup.created)} with ${workouts(backup.sessions.size)}.\n\nIt replaces all data in repz. Stored now: ${workouts(now)}."))
            .setPositiveButton(L.t("Ersetzen", "Replace")) { _, _ -> restore(backup) }
            .setNegativeButton(L.t("Abbrechen", "Cancel"), null)
            .show()
    }

    private fun restore(backup: Backup) {
        try {
            Backup.restore(this, backup)
        } catch (e: Exception) {
            return problem(L.t("Beim Speichern ging etwas schief.", "Something went wrong while saving."))
        }
        val reminder = ReminderSettings.load(this)
        ReminderScheduler.apply(this, reminder)
        L.init(this)
        AlertDialog.Builder(this)
            .setTitle(L.t("Wiederhergestellt", "Restored"))
            .setMessage(workouts(backup.sessions.size) + L.t(" und alle Einstellungen sind zurück.", " and all settings are back."))
            .setCancelable(false)
            .setPositiveButton(L.t("Zur Startseite", "Go to home screen")) { _, _ -> openHome() }
            .show()
        if (reminder.enabled) ReminderDialog.requestNotificationPermission(this) // auf einem neuen Handy noch nicht erlaubt
    }

    private companion object {
        const val REQ_SAVE = 7101
        const val REQ_OPEN = 7102
    }
}

// Von der Sicherung und vor dem Löschen verwendet

/** Fragt nach dem Speicherort; die Antwort kommt in onActivityResult und geht an [saveBackup]. */
internal fun Activity.pickBackupTarget(req: Int) {
    val today = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
    try {
        startActivityForResult(Intent(Intent.ACTION_CREATE_DOCUMENT)
            .addCategory(Intent.CATEGORY_OPENABLE)
            .setType("application/json")
            .putExtra(Intent.EXTRA_TITLE, L.t("repz-sicherung", "repz-backup") + "-$today.json"), req)
    } catch (e: ActivityNotFoundException) {
        toast(L.t("Kein Dateimanager gefunden", "No file manager found"))
    }
}

/** Schreibt die Sicherung und meldet das Ergebnis. true = gespeichert. */
internal fun Activity.saveBackup(uri: Uri): Boolean = try {
    Backup.save(this, uri)
    toast(L.t("Sicherung gespeichert", "Backup saved"))
    true
} catch (e: Exception) {
    toast(L.t("Sicherung fehlgeschlagen: ", "Backup failed: ") + e.message)
    false
}

internal fun Activity.backupSummary(): String {
    val time = Settings(this).backupTime()
    return if (time == 0L) L.t("Noch keine Sicherung gespeichert", "No backup saved yet")
        else L.t("Letzte Sicherung: ", "Last backup: ") + dateTime(time)
}

/** Startseite neu öffnen, damit alle Bildschirme die Änderung zeigen. */
internal fun Activity.openHome() = startActivity(Intent(this, MainActivity::class.java)
    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK))

internal fun workouts(n: Int): String = if (n == 1) L.t("1 Training", "1 workout") else L.t("$n Trainings", "$n workouts")

private fun dateTime(millis: Long): String =
    DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT, L.locale()).format(Date(millis))

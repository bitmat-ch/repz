package app.liegestuetze

import android.app.Activity
import android.app.AlertDialog
import android.content.Context
import android.content.Intent
import android.os.Bundle
import app.liegestuetze.data.Exercise
import app.liegestuetze.data.PlanStore
import app.liegestuetze.data.ProgramStore
import app.liegestuetze.data.SessionRepository
import app.liegestuetze.data.Settings
import app.liegestuetze.reminder.ReminderDialog
import app.liegestuetze.reminder.ReminderScheduler
import app.liegestuetze.reminder.ReminderSettings

/** Übersicht der Einstellungen: jede Zeile zeigt den aktuellen Wert und öffnet eine Unterseite oder Auswahl. */
class SettingsActivity : Activity() {
    private lateinit var s: Settings
    private lateinit var session: SettingsRow
    private lateinit var exercises: Map<String, SettingsRow>
    private lateinit var reminder: SettingsRow
    private lateinit var export: SettingsRow
    private lateinit var backup: SettingsRow
    private lateinit var reset: SettingsRow
    private lateinit var language: SettingsRow
    private lateinit var theme: SettingsRow

    /** Nach dem Sichern geht es mit dieser Auswahl beim Löschen weiter (true = alles). */
    private var resetAll = false

    override fun onCreate(b: Bundle?) {
        Ui.init(this)
        super.onCreate(b)
        s = Settings(this)
        resetAll = b?.getBoolean(STATE_RESET_ALL) ?: false
        session = SettingsRow(this, "Session") { startActivity(Intent(this, SessionSettingsActivity::class.java)) }
        exercises = Exercise.all().associateWith { ex ->
            SettingsRow(this, Exercise.name(ex)) { startActivity(ExerciseSettingsActivity.intent(this, ex)) }
        }
        reminder = SettingsRow(this, L.t("Erinnerung", "Reminder")) { ReminderDialog.show(this, ::refresh) }
        export = SettingsRow(this, "Export") { startActivity(Intent(this, ExportActivity::class.java)) }
        backup = SettingsRow(this, L.t("Sicherung", "Backup")) { startActivity(Intent(this, BackupActivity::class.java)) }
        reset = SettingsRow(this, L.t("Daten löschen", "Delete data"), ::confirmReset).apply { danger() }
        language = SettingsRow(this, L.t("Sprache", "Language"), ::chooseLanguage)
        theme = SettingsRow(this, L.t("Erscheinungsbild", "Appearance"), ::chooseTheme)

        settingsScreen(L.t("Einstellungen", "Settings"), vertical().apply {
            addView(heading("Training"))
            addView(rowGroup(listOf(session) + exercises.values + reminder))
            addView(heading(L.t("Daten", "Data")))
            addView(rowGroup(listOf(backup, export, reset)))
            addView(heading("App"))
            addView(rowGroup(listOf(language, theme)))
            addView(heading(L.t("Hilfe", "Help")))
            addView(rowGroup(listOf(
                SettingsRow(context, L.t("Anleitung", "How to use repz")) { startActivity(Intent(context, HelpActivity::class.java)) }
                    .apply { value(L.t("Bedienung Schritt für Schritt", "Step by step")) },
                SettingsRow(context, L.t("Über repz", "About repz")) { startActivity(Intent(context, AboutActivity::class.java)) }
                    .apply { value("Version ${BuildInfo.VERSION}") },
            )))
        })
    }

    override fun onSaveInstanceState(out: Bundle) {
        super.onSaveInstanceState(out)
        out.putBoolean(STATE_RESET_ALL, resetAll)
    }

    override fun onResume() {
        super.onResume()
        refresh()
    }

    private fun refresh() {
        session.value(listOfNotNull(
            if (s.guided()) "Tempo" else null,
            when {
                !s.sound() -> null
                !s.signalSound() -> L.t("Zählton", "Rep sound")
                !s.repSound() -> L.t("Signale", "Signals")
                else -> L.t("Ton", "Sound")
            },
            if (s.vibrate()) "Vibration" else null,
            if (s.autoAdvance()) L.t("Auto-Pause", "Auto rest") else null,
        ).joinToString(", ").ifEmpty { L.t("Ohne Ton, Vibration und Auto-Pause", "No sound, vibration or auto rest") })
        for ((ex, row) in exercises) {
            row.value(listOf(countingText(ex), GoalDialog.summary(s, ex)).filter { it.isNotEmpty() }.joinToString("  ·  "))
        }
        reminder.value(ReminderDialog.summary(this))
        val failed = s.exportTree() != null && s.exportError() != null
        export.value(when {
            failed -> L.t("Automatischer Export fehlgeschlagen", "Automatic export failed")
            s.exportTree() != null -> L.t("Automatisch nach jedem Training", "Automatic after every workout")
            else -> L.t("CSV und FIT", "CSV and FIT")
        }, warn = failed)
        backup.value(backupSummary())
        reset.value("")
        language.value(LANGUAGES.firstOrNull { it == s.language() }.let(::languageName))
        theme.value(themeName(s.theme()))
    }

    private fun countingText(ex: String): String = when (Exercise.counting(ex)) {
        Exercise.COUNT_FACE -> when {
            !hasProximity() || s.countMode() == Settings.MODE_TOUCH -> L.t("Nasentipp", "Nose tap")
            s.countMode() == Settings.MODE_SENSOR -> L.t("Näherungssensor", "Proximity sensor")
            else -> L.t("Nasentipp und Sensor", "Nose tap and sensor")
        }
        Exercise.COUNT_MOTION -> if (s.situpMotion() && hasMotion()) L.t("Bewegung", "Motion") else L.t("Von Hand", "By hand")
        Exercise.COUNT_TIME -> if (s.plankBeat()) L.t("Zeit, Ton jede Sekunde", "Time, beep every second") else L.t("Zeit", "Time")
        else -> L.t("Von Hand", "By hand")
    }

    // Sprache und Erscheinungsbild

    private fun languageName(code: String?): String = when (code) {
        "de" -> "Deutsch"
        "en" -> "English"
        else -> L.t("Systemsprache", "System language")
    }

    private fun themeName(theme: Int): String = when (theme) {
        Settings.THEME_DARK -> L.t("Dunkel", "Dark")
        Settings.THEME_LIGHT -> L.t("Hell", "Light")
        else -> L.t("Wie System", "Same as system")
    }

    private fun chooseLanguage() = choose(L.t("Sprache", "Language"), LANGUAGES.map(::languageName), LANGUAGES.indexOf(s.language())) {
        s.setLanguage(LANGUAGES[it])
        L.init(this)
    }

    private fun chooseTheme() = choose(L.t("Erscheinungsbild", "Appearance"), THEMES.map(::themeName), THEMES.indexOf(s.theme())) {
        s.setTheme(THEMES[it])
    }

    private fun choose(title: String, names: List<String>, selected: Int, onChange: (Int) -> Unit) {
        AlertDialog.Builder(this)
            .setTitle(title)
            .setSingleChoiceItems(names.toTypedArray(), selected) { dialog, which ->
                dialog.dismiss()
                if (which != selected) {
                    onChange(which)
                    restart()
                }
            }
            .setNegativeButton(L.t("Abbrechen", "Cancel"), null)
            .show()
    }

    private fun restart() {
        openHome()
        startActivity(Intent(this, SettingsActivity::class.java))
    }

    // Daten löschen

    private fun confirmReset() {
        val options = arrayOf(L.t("Nur Trainings löschen", "Delete workouts only"),
            L.t("Alles löschen (Trainings, eigene Levels, Ziele, Maxima, Einstellungen)", "Delete everything (workouts, own levels, goals, maxima, settings)"))
        var choice = 0
        AlertDialog.Builder(this)
            .setTitle(L.t("Daten löschen", "Delete data"))
            .setSingleChoiceItems(options, 0) { _, which -> choice = which }
            .setPositiveButton(L.t("Weiter", "Next")) { _, _ -> reallyReset(choice == 1) }
            .setNegativeButton(L.t("Abbrechen", "Cancel"), null)
            .show()
    }

    private fun reallyReset(all: Boolean) {
        val n = SessionRepository.get(this).getSessions().size
        // Beim Löschen von allem geht auch der Export-Ordner vergessen, dann überschreibt nichts mehr die Dateien.
        val overwrites = !all && s.exportTree() != null && (s.autoCsv() || s.autoDetail())
        val warning = if (!overwrites) "" else L.t("\n\nAchtung: Der nächste automatische Export überschreibt die CSV-Dateien im Export-Ordner. Dann fehlen diese Trainings auch dort.",
            "\n\nCaution: The next automatic export overwrites the CSV files in the export folder. These workouts will then be missing there too.")
        AlertDialog.Builder(this)
            .setTitle(L.t("Wirklich löschen?", "Really delete?"))
            .setMessage(L.t("Das löscht endgültig: ", "This deletes for good: ") + workouts(n) +
                (if (all) L.t(" und alle Einstellungen, Level, Pläne und Ziele", " and all settings, levels, plans and goals") else "") +
                ".$warning\n\n" + backupSummary() + ".")
            .setPositiveButton(L.t("Endgültig löschen", "Delete for good")) { _, _ ->
                SessionRepository.get(this).clear()
                if (all) clearSettings(this)
                toast(L.t("Daten gelöscht", "Data deleted"))
                openHome()
            }
            .setNeutralButton(L.t("Zuerst sichern", "Back up first")) { _, _ ->
                resetAll = all
                pickBackupTarget(REQ_BACKUP)
            }
            .setNegativeButton(L.t("Abbrechen", "Cancel"), null)
            .show()
    }

    override fun onActivityResult(req: Int, res: Int, data: Intent?) {
        super.onActivityResult(req, res, data)
        val uri = data?.data
        if (req == REQ_BACKUP && res == RESULT_OK && uri != null && saveBackup(uri)) reallyReset(resetAll)
    }

    private fun clearSettings(c: Context) {
        PlanStore.get(c).clear()
        ProgramStore.get(c).clear()
        s.clearAll()
        ReminderSettings.clear(c)
        ReminderScheduler.cancel(c)
    }

    private companion object {
        const val REQ_BACKUP = 7201
        const val STATE_RESET_ALL = "resetAll"
        val LANGUAGES = listOf("", "de", "en")
        val THEMES = listOf(Settings.THEME_SYSTEM, Settings.THEME_DARK, Settings.THEME_LIGHT)
    }
}

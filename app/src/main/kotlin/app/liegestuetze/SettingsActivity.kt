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
    private lateinit var reset: SettingsRow
    private lateinit var language: SettingsRow
    private lateinit var theme: SettingsRow

    override fun onCreate(b: Bundle?) {
        Ui.init(this)
        super.onCreate(b)
        s = Settings(this)
        session = SettingsRow(this, "Session") { startActivity(Intent(this, SessionSettingsActivity::class.java)) }
        exercises = Exercise.all().associateWith { ex ->
            SettingsRow(this, Exercise.name(ex)) { startActivity(ExerciseSettingsActivity.intent(this, ex)) }
        }
        reminder = SettingsRow(this, L.t("Erinnerung", "Reminder")) { ReminderDialog.show(this, ::refresh) }
        export = SettingsRow(this, "Export") { startActivity(Intent(this, ExportActivity::class.java)) }
        reset = SettingsRow(this, L.t("Daten löschen", "Delete data"), ::confirmReset).apply { danger() }
        language = SettingsRow(this, L.t("Sprache", "Language"), ::chooseLanguage)
        theme = SettingsRow(this, L.t("Erscheinungsbild", "Appearance"), ::chooseTheme)

        settingsScreen(L.t("Einstellungen", "Settings"), vertical().apply {
            addView(heading("Training"))
            addView(rowGroup(listOf(session) + exercises.values + reminder))
            addView(heading(L.t("Daten", "Data")))
            addView(rowGroup(listOf(export, reset)))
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

    override fun onResume() {
        super.onResume()
        refresh()
    }

    private fun refresh() {
        session.value(listOfNotNull(
            if (s.guided()) "Tempo" else null,
            if (s.sound()) L.t("Ton", "Sound") else null,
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

    /** Startseite neu öffnen, damit alle Bildschirme die Änderung zeigen. */
    private fun openHome() = startActivity(Intent(this, MainActivity::class.java)
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK))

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
        AlertDialog.Builder(this)
            .setTitle(L.t("Wirklich löschen?", "Really delete?"))
            .setMessage(L.t("$n gespeicherte Trainings werden endgültig gelöscht. Tipp: vorher als CSV exportieren.",
                "$n saved workouts will be deleted for good. Tip: export as CSV first."))
            .setPositiveButton(L.t("Endgültig löschen", "Delete for good")) { _, _ ->
                SessionRepository.get(this).clear()
                if (all) clearSettings(this)
                toast(L.t("Daten gelöscht", "Data deleted"))
                openHome()
            }
            .setNegativeButton(L.t("Abbrechen", "Cancel"), null)
            .show()
    }

    private fun clearSettings(c: Context) {
        PlanStore.get(c).clear()
        ProgramStore.get(c).clear()
        s.clearAll()
        ReminderSettings.clear(c)
        ReminderScheduler.cancel(c)
    }

    private companion object {
        val LANGUAGES = listOf("", "de", "en")
        val THEMES = listOf(Settings.THEME_SYSTEM, Settings.THEME_DARK, Settings.THEME_LIGHT)
    }
}

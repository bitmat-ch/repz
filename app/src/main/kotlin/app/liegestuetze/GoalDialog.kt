package app.liegestuetze

import android.app.Activity
import android.app.AlertDialog
import android.text.InputType
import android.widget.EditText
import app.liegestuetze.data.Exercise
import app.liegestuetze.data.Settings

/** Monats- und Jahresziel einer Übung bearbeiten (Startseite und Einstellungen). */
internal object GoalDialog {
    fun show(a: Activity, ex: String, onSaved: () -> Unit) {
        val settings = Settings(a)
        val unit = if (Exercise.timed(ex)) 60 else 1 // Planks: Eingabe in Minuten
        val none = if (unit > 1) L.t(" in Minuten (0 = keins)", " in minutes (0 = none)") else L.t(" (0 = keins)", " (0 = none)")
        val month = a.goalInput(settings.monthGoal(ex) / unit)
        val year = a.goalInput(settings.yearGoal(ex) / unit)
        AlertDialog.Builder(a)
            .setTitle(L.t("Ziele: ", "Goals: ") + Exercise.name(ex))
            .setView(a.vertical().apply {
                pad(20, 10, 20, 0)
                addView(context.label(L.t("Monatsziel", "Monthly goal") + none, 14, Ui.MUTED))
                addView(month)
                addView(context.label(L.t("Jahresziel", "Yearly goal") + none, 14, Ui.MUTED))
                addView(year)
            })
            .setPositiveButton(L.t("Speichern", "Save")) { _, _ ->
                settings.setGoals(ex, month.number().coerceIn(0, 1000000) * unit, year.number().coerceIn(0, 1000000) * unit)
                onSaved()
            }
            .setNegativeButton(L.t("Abbrechen", "Cancel"), null)
            .show()
    }

    /** Kurzfassung, z. B. "Monat 500 · Jahr 6000"; leer ohne Ziel. */
    fun summary(settings: Settings, ex: String): String = listOfNotNull(
        settings.monthGoal(ex).takeIf { it > 0 }?.let { L.t("Monat ", "Month ") + Exercise.value(ex, it) },
        settings.yearGoal(ex).takeIf { it > 0 }?.let { L.t("Jahr ", "Year ") + Exercise.value(ex, it) },
    ).joinToString("  ·  ")

    private fun Activity.goalInput(v: Int) = EditText(this).apply {
        inputType = InputType.TYPE_CLASS_NUMBER
        setText(if (v > 0) v.toString() else "")
        setTextColor(Ui.TEXT)
    }
}

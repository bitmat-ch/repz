package app.liegestuetze.reminder

import android.Manifest
import android.app.Activity
import android.app.AlertDialog
import android.app.TimePickerDialog
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.widget.Button
import android.widget.CheckBox
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.Switch
import app.liegestuetze.L
import app.liegestuetze.data.Schedule
import app.liegestuetze.note
import app.liegestuetze.onClick
import app.liegestuetze.pad
import app.liegestuetze.showIf
import app.liegestuetze.vertical
import java.util.Locale
import kotlin.math.roundToInt

/** Dialog hinter der Glocke und in den Einstellungen: an/aus, Uhrzeit, Wochentage, „nicht erinnern, wenn schon trainiert“. */
object ReminderDialog {
    private const val PERMISSION_REQUEST = 4712

    fun show(a: Activity, onSaved: () -> Unit) {
        val s = ReminderSettings.load(a)
        val pad = (20 * a.resources.displayMetrics.density).roundToInt()

        val time = Button(a).apply {
            isAllCaps = false
            text = timeText(s)
        }
        time.onClick {
            TimePickerDialog(a, { _, h, m ->
                s.hour = h
                s.minute = m
                time.text = timeText(s)
            }, s.hour, s.minute, true).show()
        }

        val plan = ReminderSettings.planDays(a)
        // Eigene Wochentage in zwei Zeilen, nur wenn der Plan keine Trainingstage vorgibt
        val rows = List(2) { LinearLayout(a) }
        Schedule.dayNames().forEachIndexed { i, name ->
            rows[if (i < 4) 0 else 1].addView(CheckBox(a).apply {
                text = name
                isChecked = s.isDayOn(i)
                setOnCheckedChangeListener { _, on -> s.setDay(i, on) }
            })
        }

        val skip = Switch(a).apply {
            text = L.t("Nicht erinnern, wenn heute schon trainiert", "Skip if I already trained today")
            isChecked = s.skipIfTrainedToday
        }
        val details = a.vertical().apply {
            addView(time)
            if (plan.mode == Schedule.FREE) rows.forEach(::addView)
            else addView(a.note(L.t("An den Trainingstagen deines Plans: ", "On the training days of your plan: ") + plan.describe()).apply { pad(0, 8, 0, 8) })
            addView(skip)
            showIf(s.enabled)
        }
        val enabled = Switch(a).apply {
            text = L.t("Erinnerung aktiv", "Reminder on")
            isChecked = s.enabled
            setOnCheckedChangeListener { _, on ->
                details.showIf(on)
                if (on) requestNotificationPermission(a)
            }
        }
        val col = a.vertical().apply {
            setPadding(pad, pad / 2, pad, 0)
            addView(enabled)
            addView(details)
        }

        AlertDialog.Builder(a)
            .setTitle(L.t("Tägliche Erinnerung", "Daily reminder"))
            .setView(ScrollView(a).apply { addView(col) })
            .setNegativeButton(L.t("Abbrechen", "Cancel"), null)
            .setPositiveButton(L.t("Speichern", "Save")) { _, _ ->
                s.enabled = enabled.isChecked
                s.skipIfTrainedToday = skip.isChecked
                ReminderScheduler.apply(a, s)
                onSaved()
            }
            .show()
    }

    /** Kurzfassung für die Einstellungen, z. B. "18:00  ·  Mo, Mi, Fr". */
    fun summary(ctx: Context): String {
        val s = ReminderSettings.load(ctx)
        if (!s.enabled) return L.t("Aus", "Off")
        val plan = ReminderSettings.planDays(ctx)
        val own = Schedule.dayNames().filterIndexed { i, _ -> s.isDayOn(i) }
        val days = when {
            plan.mode != Schedule.FREE -> L.t("laut Plan: ", "from plan: ") + plan.describe()
            own.size == 7 -> L.t("täglich", "daily")
            own.isEmpty() -> L.t("kein Tag gewählt", "no days chosen")
            else -> own.joinToString(", ")
        }
        return String.format(Locale.GERMANY, "%02d:%02d", s.hour, s.minute) + "  ·  " + days
    }

    internal fun requestNotificationPermission(a: Activity) {
        if (Build.VERSION.SDK_INT >= 33 && a.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            a.requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), PERMISSION_REQUEST)
        }
    }

    private fun timeText(s: ReminderSettings) =
        String.format(Locale.GERMANY, L.t("Uhrzeit: %02d:%02d", "Time: %02d:%02d"), s.hour, s.minute)
}

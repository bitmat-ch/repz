package app.liegestuetze

import android.app.Activity
import android.content.Context
import android.content.res.ColorStateList
import android.graphics.drawable.RippleDrawable
import android.hardware.Sensor
import android.hardware.SensorManager
import android.os.Build
import android.view.Gravity
import android.widget.LinearLayout
import android.widget.RadioButton
import android.widget.RadioGroup
import android.widget.ScrollView
import android.widget.Switch
import android.widget.TextView
import android.widget.Toast

// Bausteine der Einstellungen: Zeilen mit aktuellem Wert, Schalter, Auswahl und Hinweise

/** Zeile „Name, darunter aktueller Wert, ›“, die eine Unterseite oder einen Dialog öffnet. */
internal class SettingsRow(c: Context, name: String, action: () -> Unit) {
    private val nameView = c.label(name, 17, Ui.TEXT)
    private val valueView = c.label("", 14, Ui.MUTED)

    val view: LinearLayout = c.horizontal().apply {
        minimumHeight = c.dp(60)
        pad(18, 10, 16, 10)
        background = RippleDrawable(ColorStateList.valueOf(if (Ui.dark) 0x33FFFFFF else 0x22000000), null, c.rounded(Ui.SURFACE, 22))
        addView(c.vertical().apply {
            addView(nameView)
            addView(valueView)
        }, c.weight())
        addView(c.label("›", 22, Ui.MUTED).apply {
            pad(12, 0, 0, 0)
            importantForAccessibility = TextView.IMPORTANT_FOR_ACCESSIBILITY_NO
        })
    }.onClick(action)

    /** Wert anzeigen; warn = etwas braucht Aufmerksamkeit. */
    fun value(text: String, warn: Boolean = false) {
        valueView.text = text
        valueView.setTextColor(if (warn) Ui.WARN else Ui.MUTED)
        valueView.showIf(text.isNotEmpty())
    }

    /** Ausgegraut und nicht antippbar; den Grund nennt der Wert. */
    fun disable() {
        view.isEnabled = false
        view.isClickable = false
        nameView.setTextColor(Ui.MUTED)
    }

    fun danger() = nameView.setTextColor(Ui.RED)
}

/** Gruppe von Zeilen auf einer Karte. */
internal fun Context.rowGroup(rows: List<SettingsRow>): LinearLayout = vertical().apply {
    background = rounded(Ui.SURFACE, 22)
    rows.forEachIndexed { i, row ->
        if (i > 0) addView(divider(), LinearLayout.LayoutParams(MATCH, 1).apply { marginStart = dp(18) })
        addView(row.view)
    }
}

/** Überschrift, zu der man mit TalkBack springen kann. */
internal fun Context.heading(s: String): TextView = section(s, 22).apply {
    if (Build.VERSION.SDK_INT >= 28) isAccessibilityHeading = true
}

internal fun Context.note(s: String): TextView = label(s, 14, Ui.MUTED)

/** Fließtext auf Info-Seiten. */
internal fun Context.body(s: String): TextView = label(s, 15, Ui.TEXT).apply { setLineSpacing(0f, 1.15f) }

internal fun Context.toggle(name: String, value: Boolean, onChange: (Boolean) -> Unit): Switch = Switch(this).apply {
    text = name
    setTextColor(Ui.TEXT)
    textSize = 17f
    isChecked = value
    minHeight = dp(48)
    gravity = Gravity.CENTER_VERTICAL
    pad(0, 10, 0, 10)
    setOnCheckedChangeListener { _, on -> onChange(on) }
}

/** Auswahl einer Option. enabled = welche Optionen dieses Handy kann. */
internal fun Context.choice(names: List<String>, selected: Int, enabled: (Int) -> Boolean = { true }, onChange: (Int) -> Unit) = RadioGroup(this).apply {
    names.forEachIndexed { i, name ->
        addView(RadioButton(context).apply {
            text = name
            textSize = 17f
            id = i + 1
            minHeight = dp(48)
            isEnabled = enabled(i)
            setTextColor(if (isEnabled) Ui.TEXT else Ui.MUTED)
        })
    }
    check(selected + 1)
    setOnCheckedChangeListener { _, id -> onChange(id - 1) }
}

/** Bildschirm mit Kopfzeile und scrollbarem Inhalt. */
internal fun Activity.settingsScreen(title: String, content: LinearLayout) {
    content.pad(20, 0, 20, 24)
    setContentView(vertical().apply {
        setBackgroundColor(Ui.BG)
        addView(topBar(title))
        addView(ScrollView(context).apply { addView(content) }, params(MATCH, 0, 1f))
    })
}

internal fun Context.toast(m: String) = Toast.makeText(this, m, Toast.LENGTH_LONG).show()

internal fun Context.hasSensor(type: Int): Boolean =
    (getSystemService(Context.SENSOR_SERVICE) as SensorManager?)?.getDefaultSensor(type) != null

internal fun Context.hasProximity(): Boolean = hasSensor(Sensor.TYPE_PROXIMITY)

internal fun Context.hasMotion(): Boolean = hasSensor(Sensor.TYPE_ACCELEROMETER)

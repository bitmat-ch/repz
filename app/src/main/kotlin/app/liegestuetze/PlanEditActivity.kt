package app.liegestuetze

import android.R
import android.app.Activity
import android.app.AlertDialog
import android.os.Bundle
import android.text.InputType
import android.view.Gravity
import android.widget.ArrayAdapter
import android.widget.CheckBox
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.Spinner
import android.widget.TextView
import android.widget.Toast
import app.liegestuetze.data.Exercise
import app.liegestuetze.data.Plan
import app.liegestuetze.data.PlanStore
import app.liegestuetze.data.Presets
import app.liegestuetze.data.Settings
import kotlin.math.max

/** Pegel anlegen oder bearbeiten: Name, Sätze mit Zielwerten, Pause, letzter Satz offen, Vorlagen. */
class PlanEditActivity : Activity() {
    private lateinit var settings: Settings
    private lateinit var ex: String
    private var timed = false
    private var original: Plan? = null // null = neu
    private val targets = mutableListOf<Int>()
    private lateinit var tempo: IntArray

    private lateinit var nameEdit: EditText
    private lateinit var presetSpinner: Spinner
    private lateinit var maxEdit: EditText
    private lateinit var setsBox: LinearLayout
    private lateinit var sumView: TextView
    private lateinit var openBox: CheckBox
    private lateinit var restEdit: EditText
    private lateinit var tempoBox: LinearLayout

    override fun onCreate(b: Bundle?) {
        Ui.init(this)
        super.onCreate(b)
        settings = Settings(this)
        ex = settings.exercise()
        timed = Exercise.timed(ex)
        original = PlanStore.get(this).find(ex, intent.getStringExtra(EXTRA_ID))

        val content = vertical().apply { pad(20, 10, 20, 20) }
        nameEdit = input(InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_CAP_SENTENCES)
        content.addView(section("Name"))
        content.addView(nameEdit, fillWidth(0, 0))
        addPreset(content)
        addSets(content)
        addRest(content)
        addTempo(content)
        addActions(content)
        setContentView(vertical().apply {
            setBackgroundColor(Ui.BG)
            addView(topBar(if (original == null) L.t("Neues Level", "New level") else L.t("Level bearbeiten", "Edit level")))
            addView(ScrollView(context).apply { addView(content) }, params(MATCH, 0, 1f))
        })
        fill()
    }

    private fun addPreset(c: LinearLayout) = with(c) {
        val desc = label("", 14, Ui.MUTED)
        presetSpinner = Spinner(context, Spinner.MODE_DIALOG).apply {
            adapter = ArrayAdapter(context, R.layout.simple_spinner_dropdown_item, Presets.names())
            background = rounded(Ui.SURFACE, 12)
            onSelected { desc.text = Presets.descriptions()[it] }
        }
        maxEdit = input(InputType.TYPE_CLASS_NUMBER)
        maxEdit.hint = if (timed) L.t("z. B. 90", "e.g. 90") else L.t("z. B. 30", "e.g. 30")
        addView(section(L.t("Vorlage aus deinem Maximum", "Template from your max")))
        addView(presetSpinner, fillWidth(52, 0))
        addView(desc, fillWidth(0, 6))
        addView(horizontal().apply {
            addView(label(if (timed) L.t("Maximum (s):", "Max (s):") else L.t("Maximum am Stück:", "Max in a row:"), 16, Ui.TEXT))
            addView(maxEdit, params(90, WRAP, left = 10))
            addView(secondary(L.t("Übernehmen", "Apply")).onClick(::applyPreset), params(0, 48, 1f, left = 10))
        }, fillWidth(0, 8))
    }

    private fun addSets(c: LinearLayout) = with(c) {
        setsBox = vertical()
        sumView = label("", 14, Ui.MUTED)
        openBox = CheckBox(context).apply {
            text = L.t("Letztes Set offen („mindestens“, so viele wie möglich)", "Last set open (“at least”, as many as possible)")
            setTextColor(Ui.TEXT)
            textSize = 16f
            setOnCheckedChangeListener { _, _ -> renderSets() }
        }
        addView(section(if (timed) L.t("Sets und Haltezeit (Sekunden)", "Sets and hold time (seconds)") else L.t("Sets und Wiederholungen", "Sets and reps")))
        addView(setsBox)
        addView(sumView, fillWidth(0, 4))
        addView(secondary("+ Set").onClick {
            targets += targets.lastOrNull() ?: (10 * Exercise.step(ex))
            renderSets()
        }, fillWidth(48, 8))
        addView(openBox, fillWidth(0, 8))
    }

    private fun addRest(c: LinearLayout) = with(c) {
        restEdit = input(InputType.TYPE_CLASS_NUMBER)
        addView(section(L.t("Pause zwischen den Sets (Sekunden)", "Rest between sets (seconds)")))
        addView(horizontal().apply {
            addView(restEdit, params(90, WRAP))
            for (secs in intArrayOf(30, 60, 90, 120)) {
                addView(label("$secs", 16, Ui.ACCENT_TEXT, true).apply {
                    gravity = Gravity.CENTER
                    background = rounded(Ui.SURFACE, 8)
                }.onClick { restEdit.setText("$secs") }, params(0, 44, 1f, left = 8))
            }
        })
    }

    /** Experten: Tempo für den geführten Modus (nicht bei Planks). */
    private fun addTempo(c: LinearLayout) = with(c) {
        tempoBox = vertical()
        if (timed) return
        addView(section(L.t("Experten: Tempo im geführten Modus (Sekunden)", "Expert: tempo in guided mode (seconds)")))
        addView(label(L.t("Gilt, wenn der geführte Modus an ist (Einstellungen oder „Tempo“-Knopf in der Session). 0 = Phase überspringen.",
            "Used when guided mode is on (settings or the “Tempo” button during training). 0 = skip phase."), 14, Ui.MUTED))
        addView(tempoBox)
        addView(label(L.t("Empfohlenes Tempo einsetzen", "Use recommended tempo"), 15, Ui.ACCENT_TEXT, true).apply { pad(0, 8, 0, 4) }.onClick {
            tempo = Plan.defaultTempo(ex, original?.level ?: 0)
            renderTempo()
        })
    }

    private fun addActions(c: LinearLayout) = with(c) {
        addView(primary(L.t("Speichern", "Save")).onClick { save(false) }, fillWidth(56, 28))
        val o = original ?: return
        addView(primary(L.t("Speichern und wählen", "Save and select")).onClick { save(true) }, fillWidth(56, 12))
        if (o.custom() || o.modified) {
            val name = if (o.custom()) L.t("Level löschen", "Delete level") else L.t("Auf Originalwerte zurücksetzen", "Reset to original values")
            addView(secondary(name).onClick { confirmDelete(o) }, fillWidth(52, 12))
        }
    }

    /** Werte des Levels bzw. Startwerte für ein neues einsetzen. */
    private fun fill() {
        val o = original
        nameEdit.setText(o?.name ?: L.t("Mein Level", "My level"))
        nameEdit.isEnabled = o == null || o.custom()
        val pull = ex == Exercise.PULLUP
        targets += (o?.targets ?: Presets.build(0, if (pull) 8 else if (timed) 60 else 30, ex).targets).asList()
        restEdit.setText((o?.restSeconds ?: if (pull) 90 else 60).toString())
        openBox.isChecked = o?.lastSetOpen ?: true
        tempo = o?.tempo?.clone() ?: Plan.defaultTempo(ex, 0)
        renderTempo()
        renderSets()
        var max = intent.getIntExtra(EXTRA_MAX, 0)
        if (max <= 0 && o == null) max = settings.maxReps(ex)
        if (max > 0) {
            maxEdit.setText(max.toString())
            if (o == null) applyPreset()
        }
    }

    private fun applyPreset() {
        val max = maxEdit.number()
        if (max <= 0) {
            Toast.makeText(this, L.t("Bitte zuerst dein Maximum eintragen", "Please enter your max first"), Toast.LENGTH_SHORT).show()
            return
        }
        val idx = presetSpinner.selectedItemPosition
        val preset = Presets.build(idx, max, ex)
        targets.clear()
        targets += preset.targets.asList()
        restEdit.setText(preset.rest.toString())
        openBox.isChecked = preset.open
        if (original?.custom() != false) nameEdit.setText(Presets.names()[idx].substringBefore(':') + " (Max ${Exercise.value(ex, max)})")
        renderSets()
    }

    private fun renderSets() {
        setsBox.removeAllViews()
        val step = Exercise.step(ex)
        targets.forEachIndexed { i, v ->
            val atLeast = if (i == targets.lastIndex && openBox.isChecked) L.t(" (mind.)", " (min.)") else ""
            setsBox.addView(stepRow("Set ${i + 1}$atLeast", v.toString(), 20) { d ->
                targets[i] = if (d < 0) max(step, targets[i] - step) else targets[i] + step
                renderSets()
            }.apply {
                addView(label("✕", 18, Ui.MUTED).apply { pad(16, 8, 4, 8) }.onClick {
                    if (targets.size > 1) {
                        targets.removeAt(i)
                        renderSets()
                    }
                })
            })
        }
        val n = targets.size
        val sum = targets.sum()
        sumView.text = if (timed) L.t("$n Sets, zusammen ", "$n sets, in total ") + Exercise.value(ex, sum)
            else L.t("$n Sets, zusammen $sum Wiederholungen", "$n sets, $sum reps in total")
    }

    private fun renderTempo() {
        tempoBox.removeAllViews()
        val up = when (ex) {
            Exercise.PULLUP -> L.t("Hoch (ziehen)", "Up (pull)")
            Exercise.SITUP -> L.t("Hoch (aufrichten)", "Up (sit up)")
            else -> L.t("Hoch (drücken)", "Up (push)")
        }
        val names = listOf(L.t("Runter (absenken)", "Down (lower)"), L.t("Unten halten", "Hold at bottom"), up, L.t("Oben halten", "Hold at top"))
        names.forEachIndexed { i, name ->
            tempoBox.addView(stepRow(name, "${tempo[i]} s", 18) { d ->
                tempo[i] = (tempo[i] + d).coerceIn(0, 10)
                renderTempo()
            })
        }
    }

    /** Zeile mit − Wert +; [change] bekommt -1 oder 1. */
    private fun stepRow(name: String, value: String, sp: Int, change: (Int) -> Unit): LinearLayout = horizontal().apply {
        pad(0, 4, 0, 4)
        addView(label(name, 16, Ui.TEXT), weight())
        addView(stepButton("−") { change(-1) })
        addView(label(value, sp, Ui.ACCENT_TEXT, true).apply { gravity = Gravity.CENTER }, params(56, WRAP))
        addView(stepButton("+") { change(1) })
    }

    private fun save(select: Boolean) {
        val o = original
        val rest = (restEdit.text.toString().trim().toIntOrNull() ?: 60).coerceIn(5, 3600)
        val t = targets.toIntArray()
        val name = nameEdit.text.toString().trim().ifEmpty { L.t("Mein Level", "My level") }
        val open = openBox.isChecked
        val p = when {
            o == null -> Plan(PlanStore.newCustomId(), ex, name, t, rest, open, 0, 0, 0, false, false)
            o.custom() -> o.withValues(name, t, rest, open, false)
            else -> o.withValues(o.name, t, rest, open, true)
        }.let { it.withTempo(tempo.clone(), it.builtin()) }
        PlanStore.get(this).save(p)
        val selected = select || o == null
        if (selected) settings.setPlanId(ex, p.id)
        Toast.makeText(this, if (selected) L.t("Gespeichert und gewählt", "Saved and selected") else L.t("Gespeichert", "Saved"), Toast.LENGTH_SHORT).show()
        finish()
    }

    /** Eigenes Level löschen, eingebautes auf die Originalwerte zurücksetzen. */
    private fun confirmDelete(o: Plan) {
        val custom = o.custom()
        AlertDialog.Builder(this)
            .setTitle(if (custom) L.t("Level löschen?", "Delete level?") else L.t("Zurücksetzen?", "Reset?"))
            .setMessage(if (custom) L.t("${o.name} wird gelöscht. Bisherige Trainings bleiben erhalten.", "${o.name} will be deleted. Past workouts are kept.")
                else L.t("Die Originalwerte von ${o.name} werden wiederhergestellt.", "The original values of ${o.name} will be restored."))
            .setPositiveButton(if (custom) L.t("Löschen", "Delete") else L.t("Zurücksetzen", "Reset")) { _, _ ->
                PlanStore.get(this).delete(o)
                if (custom && o.id == settings.planId(ex)) settings.setPlanId(ex, PlanStore.builtinId(ex, 1, 1, 1))
                finish()
            }
            .setNegativeButton(L.t("Abbrechen", "Cancel"), null)
            .show()
    }

    companion object {
        const val EXTRA_ID = "planId"
        const val EXTRA_MAX = "max"
    }
}

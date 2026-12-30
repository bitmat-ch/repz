package app.liegestuetze

import android.R
import android.app.Activity
import android.app.AlertDialog
import android.os.Bundle
import android.text.Editable
import android.text.InputType
import android.text.TextWatcher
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
import app.liegestuetze.data.Program
import app.liegestuetze.data.ProgramGenerator
import app.liegestuetze.data.ProgramStore
import app.liegestuetze.data.Schedule
import app.liegestuetze.data.Settings
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Trainingsplan anlegen oder bearbeiten: Name, Trainingstage, Vorschlag aus Ziel, Einheiten.
 * Beim Standardplan sind nur die Trainingstage änderbar.
 */
class ProgramEditActivity : Activity() {
    private lateinit var settings: Settings
    private lateinit var ex: String
    private var timed = false
    private var original: Program? = null // null = neu
    private var std = false

    private var mode = Schedule.FIXED
    private var mask = 0
    private var count = 0
    private val steps = mutableListOf<Program.Step>()
    private var goal = 0
    private var baseMax = 0

    /** Aktuelle Einheit des Plans (wird beim Löschen davor und beim Neuberechnen nachgeführt). */
    private var pos = 0

    /** Eingaben (Maximum, Ziel, Art, Trainingstage), aus denen die Einheiten zuletzt berechnet wurden; null = nie. */
    private var genKey: String? = null

    /** Einheiten nach dem Berechnen von Hand geändert. */
    private var manualEdits = false

    private lateinit var modePills: List<TextView>
    private lateinit var modeBox: LinearLayout

    // Nur bei eigenen Plänen
    private lateinit var nameEdit: EditText
    private lateinit var maxEdit: EditText
    private lateinit var goalEdit: EditText
    private lateinit var styleSpinner: Spinner
    private lateinit var estimate: TextView
    private lateinit var stepsBox: LinearLayout
    private lateinit var stepsSum: TextView
    private lateinit var repeatBox: CheckBox

    override fun onCreate(b: Bundle?) {
        Ui.init(this)
        super.onCreate(b)
        settings = Settings(this)
        ex = settings.exercise()
        timed = Exercise.timed(ex)
        original = ProgramStore.get(this).find(ex, intent.getStringExtra(EXTRA_ID))
        std = original?.standard() == true

        val content = vertical().apply { pad(20, 10, 20, 20) }
        if (std) {
            content.addView(label(L.t("Der Standardplan führt durch die 72 eingebauten Level (8 Level × 3 Stufen × Basis/Plus/Max). Nach jeder geschafften Session geht es eine Stufe hoch. Die Level selbst änderst du unter „Level wählen“.",
                "The standard plan leads through the 72 built-in levels (8 levels × 3 steps × Base/Plus/Max). After each completed session you move up one step. Edit the levels themselves under “Choose level”."), 14, Ui.MUTED))
            addSchedule(content)
        } else {
            nameEdit = input(InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_CAP_SENTENCES)
            content.addView(section("Name"))
            content.addView(nameEdit)
            addSchedule(content)
            addSuggestion(content)
            addUnits(content)
        }
        addActions(content)
        setContentView(vertical().apply {
            setBackgroundColor(Ui.BG)
            addView(topBar(if (original == null) L.t("Neuer Trainingsplan", "New training plan")
                else if (std) L.t("Standard-Level", "Standard levels") else L.t("Plan bearbeiten", "Edit plan")))
            addView(ScrollView(context).apply { addView(content) }, params(MATCH, 0, 1f))
        })

        val s = original?.schedule ?: Schedule.standard()
        mode = s.mode
        mask = if (s.mask == 0) Schedule.standard().mask else s.mask
        count = s.count
        if (!std) fill()
        renderSchedule()
    }

    // Aufbau

    private fun addSchedule(c: LinearLayout) = with(c) {
        modePills = MODES.map { m ->
            pill(modeName(m)).apply {
                textSize = 13f
                pad(6, 0, 6, 0)
            }.onClick {
                mode = m
                renderSchedule()
            }
        }
        modeBox = vertical()
        addView(section(L.t("Trainingstage", "Training days")))
        addView(pillGroup().apply { modePills.forEach { addView(it, params(0, 40, 1f)) } }, fillWidth(0, 0))
        addView(modeBox, fillWidth(0, 10))
    }

    private fun modeName(mode: Int) = when (mode) {
        Schedule.FIXED -> L.t("Feste Tage", "Fixed days")
        Schedule.PER_WEEK -> L.t("Pro Woche", "Per week")
        Schedule.PER_MONTH -> L.t("Pro Monat", "Per month")
        else -> L.t("Frei", "Free")
    }

    /** Vorschlag aus Maximum und Ziel. */
    private fun addSuggestion(c: LinearLayout) = with(c) {
        val unit = if (timed) L.t(", Sekunden)", ", seconds)") else ")"
        val watcher = object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}
            override fun afterTextChanged(e: Editable?) = updateEstimate()
        }
        maxEdit = input(InputType.TYPE_CLASS_NUMBER).apply { addTextChangedListener(watcher) }
        goalEdit = input(InputType.TYPE_CLASS_NUMBER).apply { addTextChangedListener(watcher) }
        val desc = label("", 13, Ui.MUTED)
        styleSpinner = Spinner(context, Spinner.MODE_DIALOG).apply {
            adapter = ArrayAdapter(context, R.layout.simple_spinner_dropdown_item, ProgramGenerator.styleNames())
            background = rounded(Ui.SURFACE, 12)
            onSelected { desc.text = ProgramGenerator.styleDescription(it) }
        }
        estimate = label("", 14, Ui.ACCENT_TEXT, true)

        addView(section(L.t("Vorschlag aus deinem Ziel", "Suggestion from your goal")))
        addView(horizontal().apply {
            addView(label(L.t("Maximum jetzt (am Stück", "Max now (in a row") + unit, 16, Ui.TEXT), weight())
            addView(maxEdit, params(90, WRAP))
        })
        addView(horizontal().apply {
            addView(label(L.t("Ziel (am Stück", "Goal (in a row") + unit, 16, Ui.TEXT), weight())
            addView(goalEdit, params(90, WRAP))
        }, fillWidth(0, 4))
        addView(label(L.t("Art der Sessions", "Kind of sessions"), 14, Ui.MUTED), fillWidth(0, 10))
        addView(styleSpinner, fillWidth(52, 4))
        addView(desc, fillWidth(0, 6))
        addView(estimate, fillWidth(0, 8))
        addView(secondary(L.t("Plan vorschlagen", "Suggest plan")).onClick(::confirmGenerate), fillWidth(50, 8))
    }

    private fun addUnits(c: LinearLayout) = with(c) {
        stepsBox = vertical()
        stepsSum = label("", 13, Ui.MUTED)
        repeatBox = CheckBox(context).apply {
            text = L.t("Einheit wiederholen, wenn nicht alle Ziele erreicht wurden", "Repeat a unit if not all targets were reached")
            setTextColor(Ui.TEXT)
            textSize = 15f
        }
        addView(section(L.t("Einheiten", "Units")))
        addView(label(L.t("Antippen = ändern, ✕ = löschen. Werte mit + am Ende: letztes Set so viele wie möglich.",
            "Tap = edit, ✕ = delete. Values ending in +: last set as many as possible."), 13, Ui.MUTED))
        addView(stepsBox, fillWidth(0, 6))
        addView(stepsSum, fillWidth(0, 4))
        addView(horizontal().apply {
            addView(secondary("+ Session", 15).onClick { editStep(null) }, params(0, 48, 1f))
            addView(secondary(L.t("+ Max-Check", "+ Max check"), 15).onClick {
                changeSteps { steps += Program.Step.maxCheck(steps.lastOrNull()?.week ?: 1, 0) }
            }, params(0, 48, 1f, left = 10))
        }, fillWidth(0, 8))
        addView(repeatBox, fillWidth(0, 8))
    }

    private fun addActions(c: LinearLayout) = with(c) {
        addView(primary(if (std) L.t("Speichern", "Save") else L.t("Speichern und aktivieren", "Save and activate")).onClick { save(true) }, fillWidth(56, 24))
        val o = original
        if (o == null || std) return
        addView(secondary(L.t("Nur speichern", "Save only")).onClick { save(false) }, fillWidth(52, 10))
        addView(secondary(L.t("Fortschritt zurücksetzen", "Restart plan")).onClick { confirmRestart(o) }, fillWidth(52, 10))
        addView(secondary(L.t("Plan löschen", "Delete plan")).onClick { confirmDelete(o) }, fillWidth(52, 10))
    }

    /** Werte des Plans bzw. Startwerte für einen neuen einsetzen. */
    private fun fill() {
        val o = original
        var max = intent.getIntExtra(EXTRA_MAX, 0)
        if (o != null) {
            steps += o.steps
            goal = o.goal
            baseMax = o.baseMax
            pos = ProgramStore.get(this).position(o)
        }
        nameEdit.setText(o?.name ?: L.t("Mein Plan", "My plan"))
        repeatBox.isChecked = o?.repeatOnFail ?: true
        if (max <= 0) max = o?.baseMax ?: settings.maxReps(ex)
        if (max <= 0) max = if (ex == Exercise.PULLUP) 5 else if (timed) 60 else 20
        maxEdit.setText(max.toString())
        if (goal <= 0) goal = suggestedGoal(max)
        goalEdit.setText(goal.toString())
        renderSteps()
        if (o == null) {
            generate()
        } else if (o.goal > 0 && o.baseMax > 0) {
            // Berechneter Plan: Änderungen an den Eingaben beim Speichern bemerken, aber nichts ungefragt ersetzen.
            genKey = key()
            manualEdits = true
        }
    }

    /** Ein sinnvolles erstes Ziel: gut 50 % mehr als jetzt, gerundet. */
    private fun suggestedGoal(max: Int): Int {
        val g = (max * 1.5).roundToInt().let { if (it >= 20) (ceil(it / 5.0) * 5).toInt() else it }
        return max(max + 2 * Exercise.step(ex), g)
    }

    // Trainingstage

    private fun schedule() = Schedule(mode, mask, count)

    private fun renderSchedule() {
        MODES.forEachIndexed { i, m -> modePills[i].stylePill(m == mode) }
        modeBox.removeAllViews()
        when (mode) {
            Schedule.FIXED -> {
                modeBox.addView(weekdays())
                modeBox.addView(label(L.t("Tipp: mit einem Ruhetag dazwischen, z. B. Mo, Mi, Fr.", "Tip: leave a rest day in between, e.g. Mon, Wed, Fri."), 13, Ui.MUTED), fillWidth(0, 6))
            }
            Schedule.PER_WEEK, Schedule.PER_MONTH -> {
                modeBox.addView(dayCount(if (mode == Schedule.PER_WEEK) 7 else 31))
                modeBox.addView(label(L.t("Die App verteilt die Tage gleichmäßig und empfiehlt nach einem Trainingstag einen Ruhetag, solange es zeitlich reicht.",
                    "The app spreads the days evenly and suggests a rest day after training as long as there is time."), 13, Ui.MUTED), fillWidth(0, 6))
            }
            else -> modeBox.addView(label(L.t("Keine festen Tage. Trainiere, wann es passt; für die Planberechnung gelten 3 Tage pro Woche.",
                "No fixed days. Train whenever it suits you; the plan assumes 3 days per week."), 13, Ui.MUTED))
        }
        if (!std) updateEstimate()
    }

    private fun weekdays(): LinearLayout = horizontal().apply {
        Schedule.dayNames().forEachIndexed { i, name ->
            val on = mask and (1 shl i) != 0
            addView(label(name, 15, if (on) Ui.ON_ACCENT else Ui.MUTED, true).apply {
                gravity = Gravity.CENTER
                background = rounded(if (on) Ui.ACCENT else Ui.SURFACE, 12)
            }.onClick {
                mask = mask xor (1 shl i)
                renderSchedule()
            }, params(0, 44, 1f, left = 2, right = 2))
        }
    }

    private fun dayCount(most: Int): LinearLayout = horizontal().apply {
        count = count.coerceIn(1, most)
        fun change(d: Int) {
            count = (count + d).coerceIn(1, most)
            renderSchedule()
        }
        addView(label(if (mode == Schedule.PER_WEEK) L.t("Tage pro Woche", "Days per week") else L.t("Tage pro Monat", "Days per month"), 16, Ui.TEXT), weight())
        addView(stepButton("−") { change(-1) })
        addView(label(count.toString(), 20, Ui.ACCENT_TEXT, true).apply { gravity = Gravity.CENTER }, params(56, WRAP))
        addView(stepButton("+") { change(1) })
    }

    private fun noTrainingDay(): Boolean {
        if (mode != Schedule.FIXED || mask != 0) return false
        toast(L.t("Bitte mindestens einen Trainingstag wählen", "Please choose at least one training day"))
        return true
    }

    // Plan berechnen

    private fun key() = listOf(maxEdit.number(), goalEdit.number(), styleSpinner.selectedItemPosition, mode, mask, count).joinToString("/")

    private fun updateEstimate() {
        val max = maxEdit.number()
        val g = goalEdit.number()
        estimate.text = when {
            max <= 0 || g <= 0 -> ""
            g <= max -> L.t("Das Ziel sollte über deinem Maximum liegen.", "The goal should be above your max.")
            else -> {
                val perWeek = schedule().perWeek()
                val weeks = ProgramGenerator.weeksToGoal(max, g, ex, perWeek)
                val most = ProgramGenerator.MAX_WEEKS
                L.t("Geschätzt ≈ $weeks Wochen bei $perWeek Trainingstagen pro Woche", "Estimated ≈ $weeks weeks at $perWeek training days per week") +
                    if (weeks <= most) "" else L.t(". Der Plan deckt die ersten $most Wochen ab, danach einen neuen Plan berechnen.",
                        ". The plan covers the first $most weeks; then create a new one.")
            }
        }
    }

    /** Hinweis und false, wenn Maximum, Ziel oder Trainingstage fehlen. */
    private fun inputsValid(): Boolean {
        val max = maxEdit.number()
        if (max <= 0 || goalEdit.number() <= max) {
            toast(L.t("Bitte Maximum und ein höheres Ziel eintragen", "Please enter your max and a higher goal"))
            return false
        }
        return !noTrainingDay()
    }

    private fun confirmGenerate() {
        if (!inputsValid()) return
        if (steps.isEmpty()) return generate()
        AlertDialog.Builder(this)
            .setMessage(L.t("Die bisherigen Einheiten werden ersetzt.", "The current units will be replaced."))
            .setPositiveButton(L.t("Ersetzen", "Replace")) { _, _ -> generate() }
            .setNegativeButton(L.t("Abbrechen", "Cancel"), null)
            .show()
    }

    /** Einheiten aus den Eingaben berechnen; bei ungültigen Eingaben bleibt alles, wie es ist. */
    private fun generate() {
        if (!inputsValid()) return
        goal = goalEdit.number()
        baseMax = maxEdit.number()
        steps.clear()
        steps += ProgramGenerator.generate("tmp", ex, baseMax, goal, styleSpinner.selectedItemPosition, schedule(), "").steps
        val name = nameEdit.text.toString().trim()
        if (name.isEmpty() || name == L.t("Mein Plan", "My plan") || name.startsWith(L.t("Ziel ", "Goal "))) {
            nameEdit.setText(L.t("Ziel ${Exercise.value(ex, goal)} am Stück", "Goal ${Exercise.value(ex, goal)} in a row"))
        }
        genKey = key()
        manualEdits = false
        pos = 0 // neu berechneter Plan beginnt bei Einheit 1
        renderSteps()
    }

    // Einheiten

    private fun changeSteps(change: () -> Unit) {
        change()
        manualEdits = true
        renderSteps()
    }

    private fun renderSteps() {
        stepsBox.removeAllViews()
        steps.forEachIndexed { i, st ->
            if (i == 0 || st.week != steps[i - 1].week) {
                stepsBox.addView(label(L.t("Woche ", "Week ") + st.week, 13, Ui.MUTED, true).apply { pad(0, 10, 0, 2) })
            }
            stepsBox.addView(stepRow(i, st), fillWidth(0, 4))
        }
        val weeks = steps.maxOfOrNull { it.week } ?: 0
        val sessions = steps.count { !it.test }
        val total = steps.sumOf { it.total() }
        stepsSum.text = if (steps.isEmpty()) L.t("Noch keine Einheiten. Lass dir oben einen Plan vorschlagen oder füge Sessions hinzu.",
            "No units yet. Get a suggestion above or add sessions.")
            else L.t("$weeks Wochen · $sessions Sessions · ${if (timed) Exercise.value(ex, total) else "$total Wiederholungen"} geplant",
                "$weeks weeks · $sessions sessions · ${if (timed) Exercise.value(ex, total) else "$total reps"} planned")
    }

    private fun stepRow(i: Int, st: Program.Step): LinearLayout {
        val info = when {
            !st.test -> st.targetsText(ex) + "  ·  " + Plan.restText(st.rest)
            timed -> L.t("so lange wie möglich", "as long as possible")
            else -> L.t("so viele wie möglich am Stück", "as many as possible in a row")
        }
        val row = horizontal().apply {
            background = rounded(if (st.test) Ui.ACCENT_SOFT else Ui.SURFACE, 12)
            pad(12, 8, 4, 8)
            addView(vertical().apply {
                addView(label("${i + 1}. ${st.kindName()}", 15, Ui.TEXT, true))
                addView(label(info, 13, Ui.MUTED))
            }, weight())
            addView(label("✕", 18, Ui.MUTED).apply { pad(14, 6, 10, 6) }.onClick {
                changeSteps {
                    steps.removeAt(i)
                    if (i < pos) pos--
                }
            })
        }
        return if (st.test) row else row.onClick { editStep(i) }
    }

    /** Einheit ändern oder neu anlegen (idx = null); eine neue übernimmt die Werte der letzten Session. */
    private fun editStep(idx: Int?) {
        val cur = idx?.let { steps[it] }
        val last = steps.lastOrNull()
        val template = cur ?: last?.takeIf { !it.test }
        val targets = input(InputType.TYPE_CLASS_TEXT)
        targets.setText(template?.targets?.joinToString("-") ?: if (timed) "30-30-25-25-30" else "10-10-8-8-10")
        val rest = input(InputType.TYPE_CLASS_NUMBER)
        rest.setText((template?.rest ?: 60).toString())
        val week = input(InputType.TYPE_CLASS_NUMBER)
        week.setText(((cur ?: last)?.week ?: 1).toString())
        val open = CheckBox(this).apply {
            text = L.t("Letztes Set offen (so viele wie möglich)", "Last set open (as many as possible)")
            setTextColor(Ui.TEXT)
            isChecked = cur?.open ?: true
        }
        AlertDialog.Builder(this)
            .setTitle(if (idx != null) L.t("Einheit ${idx + 1}", "Unit ${idx + 1}") else L.t("Neue Session", "New session"))
            .setView(vertical().apply {
                pad(20, 10, 20, 0)
                addView(label(if (timed) L.t("Sekunden je Set, mit - getrennt", "Seconds per set, separated by -")
                    else L.t("Wiederholungen je Set, mit - getrennt", "Reps per set, separated by -"), 14, Ui.MUTED))
                addView(targets)
                addView(label(L.t("Pause (Sekunden)", "Rest (seconds)"), 14, Ui.MUTED), fillWidth(0, 10))
                addView(rest)
                addView(label(L.t("Woche", "Week"), 14, Ui.MUTED), fillWidth(0, 10))
                addView(week)
                addView(open, fillWidth(0, 8))
            })
            .setPositiveButton("OK") { _, _ ->
                val t = parseTargets(targets.text.toString())
                if (t.isEmpty()) {
                    toast(L.t("Keine gültigen Werte", "No valid values"))
                } else {
                    val secs = rest.number().let { if (it <= 0) 60 else it.coerceIn(5, 3600) }
                    val step = Program.Step(week.number(), t, secs, open.isChecked, false, cur?.kind ?: -1, cur?.expect ?: 0)
                    changeSteps { if (idx != null) steps[idx] = step else steps += step }
                }
            }
            .setNegativeButton(L.t("Abbrechen", "Cancel"), null)
            .show()
    }

    /** Zahlen aus „10-10-8“, höchstens 30 Sets bis 999. */
    private fun parseTargets(s: String): IntArray =
        s.split(NOT_DIGITS).mapNotNull { it.toIntOrNull() }.filter { it > 0 }.take(30).map { min(999, it) }.toIntArray()

    // Speichern und löschen

    private fun save(activate: Boolean) {
        if (noTrainingDay()) return
        if (std || genKey == null || genKey == key()) return store(activate)
        // Eingaben nach dem Berechnen geändert: neu berechnen, bei Handänderungen erst fragen.
        if (!manualEdits) return recalculate(activate)
        AlertDialog.Builder(this)
            .setMessage(L.t("Maximum, Ziel, Art oder Trainingstage wurden geändert, die Einheiten aber nicht neu berechnet.",
                "Max, goal, kind or training days changed, but the units were not recalculated."))
            .setPositiveButton(L.t("Neu berechnen", "Recalculate")) { _, _ -> recalculate(activate) }
            .setNeutralButton(L.t("So speichern", "Save as is")) { _, _ -> store(activate) }
            .setNegativeButton(L.t("Abbrechen", "Cancel"), null)
            .show()
    }

    private fun recalculate(activate: Boolean) {
        generate()
        if (genKey == key()) store(activate) // sonst Eingaben ungültig, Hinweis kam schon
    }

    private fun store(activate: Boolean) {
        val ps = ProgramStore.get(this)
        val o = original
        if (o != null && std) {
            ps.save(o.with(o.name, schedule(), o.steps, 0, 0, true))
        } else {
            if (steps.all { it.test }) return toast(L.t("Der Plan braucht mindestens eine Session", "The plan needs at least one session"))
            val name = nameEdit.text.toString().trim().ifEmpty { L.t("Mein Plan", "My plan") }
            val prog = Program(o?.id ?: ProgramStore.newId(), ex, name, schedule(), steps.toList(), goal, baseMax, repeatBox.isChecked)
            ps.save(prog)
            if (o != null) ps.setPosition(prog, pos)
            if (activate) ps.setActive(ex, prog.id)
        }
        toast(if (activate && !std) L.t("Gespeichert und aktiviert", "Saved and activated") else L.t("Gespeichert", "Saved"))
        finish()
    }

    private fun confirmRestart(o: Program) {
        AlertDialog.Builder(this)
            .setTitle(L.t("Fortschritt zurücksetzen?", "Restart plan?"))
            .setMessage(L.t("Der Plan beginnt wieder bei Einheit 1. Deine Sessions im Logbuch bleiben erhalten.",
                "The plan starts again at unit 1. Your sessions in the logbook are kept."))
            .setPositiveButton(L.t("Zurücksetzen", "Restart")) { _, _ ->
                pos = 0
                ProgramStore.get(this).setPosition(o, 0)
                toast(L.t("Plan beginnt wieder bei Einheit 1", "Plan restarts at unit 1"))
            }
            .setNegativeButton(L.t("Abbrechen", "Cancel"), null)
            .show()
    }

    private fun confirmDelete(o: Program) {
        AlertDialog.Builder(this)
            .setTitle(L.t("Plan löschen?", "Delete plan?"))
            .setMessage(L.t("${o.name} wird gelöscht. Bisherige Sessions bleiben im Logbuch.", "${o.name} will be deleted. Past sessions stay in the logbook."))
            .setPositiveButton(L.t("Löschen", "Delete")) { _, _ ->
                ProgramStore.get(this).delete(o)
                finish()
            }
            .setNegativeButton(L.t("Abbrechen", "Cancel"), null)
            .show()
    }

    private fun toast(s: String) = Toast.makeText(this, s, Toast.LENGTH_SHORT).show()

    companion object {
        const val EXTRA_ID = "programId"
        const val EXTRA_MAX = "max"
        private val MODES = intArrayOf(Schedule.FIXED, Schedule.PER_WEEK, Schedule.PER_MONTH, Schedule.FREE)
        private val NOT_DIGITS = Regex("[^0-9]+")
    }
}

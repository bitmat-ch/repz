package app.liegestuetze

import android.annotation.SuppressLint
import android.app.Activity
import android.app.AlertDialog
import android.media.ToneGenerator
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.text.TextUtils
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.Button
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import app.liegestuetze.data.Exercise
import app.liegestuetze.data.Plan
import app.liegestuetze.data.PlanStore
import app.liegestuetze.data.Session
import app.liegestuetze.data.SessionRepository
import app.liegestuetze.data.SetRecorder
import app.liegestuetze.data.Settings
import kotlin.math.ceil
import kotlin.math.max

/**
 * Das eigentliche Training: Sätze mit Pausentimer dazwischen.
 * Liegestütze: Zählen per Nasentipp und/oder Näherungssensor. Klimmzüge: Eingabe pro Satz.
 * Sit-ups: Zählen über die Bewegung oder Eingabe pro Satz. Planks: gehaltene Zeit ([HoldTimer]).
 * Optional geführter Modus mit Tempo-Vorgabe. Zeichnet Zeitstempel jeder Wiederholung auf.
 */
class WorkoutActivity : Activity(), RepCounter.Callback, TempoGuide.Listener, HoldTimer.Listener {
    private enum class Phase { COUNTING, REST, DONE }

    private val handler = Handler(Looper.getMainLooper())
    private val rec = SetRecorder()
    private lateinit var settings: Settings
    private lateinit var counter: RepCounter
    private lateinit var guide: TempoGuide
    private lateinit var hold: HoldTimer
    private lateinit var plan: Plan
    private lateinit var ex: String
    private var manual = false
    private var timed = false // Planks: Werte sind Sekunden
    private var held = false // Planks, Sit-ups per Bewegung: letztes Set zu Ende, wartet auf Korrektur oder Abschluss

    private lateinit var reps: IntArray
    private var setIndex = 0
    private var phase = Phase.COUNTING
    private var restEnd = 0L
    private var saved: Session? = null

    private lateinit var title: TextView
    private lateinit var guideBtn: TextView
    private lateinit var setRow: LinearLayout
    private lateinit var circle: CounterPadView
    private lateinit var guideLabel: TextView
    private lateinit var hint: TextView
    private lateinit var minus: Button
    private lateinit var plus15: Button
    private lateinit var plusOne: Button
    private lateinit var primary: Button

    private val lastSet get() = setIndex == reps.size - 1

    /** Letztes Set mit „so viele wie möglich“. */
    private val openSet get() = lastSet && plan.lastSetOpen
    private val target get() = plan.targets[setIndex]
    private val setText get() = "Set ${setIndex + 1}" + L.t(" von ", " of ") + reps.size

    private val restTick = object : Runnable {
        override fun run() {
            if (phase != Phase.REST) return
            val left = restEnd - SystemClock.elapsedRealtime()
            if (left <= 0) {
                counter.beep(ToneGenerator.TONE_CDMA_ALERT_CALL_GUARD, 600)
                counter.vibrate(500)
                startSet(setIndex + 1)
                return
            }
            val secs = ceil(left / 1000.0).toInt()
            if (secs <= 3 && left % 1000 > 750) counter.beep(ToneGenerator.TONE_PROP_BEEP2, 120)
            circle.main = secs.toString()
            circle.progress = 1f - left / (plan.restSeconds * 1000f)
            handler.postDelayed(this, 250)
        }
    }

    override fun onCreate(b: Bundle?) {
        Ui.init(this)
        super.onCreate(b)
        onBack(::leave)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        settings = Settings(this)
        ex = settings.exercise()
        plan = Programs.currentPlan(this, settings)
        reps = IntArray(plan.targets.size)
        counter = RepCounter(this, settings, ex, this)
        manual = counter.manual()
        timed = Exercise.timed(ex)
        guide = TempoGuide(handler, counter, this)
        hold = HoldTimer(handler, counter, settings, this)

        hint = label("", 14, Ui.MUTED).apply {
            gravity = Gravity.CENTER
            pad(20, 10, 20, 0)
        }
        setContentView(vertical().apply {
            setBackgroundColor(if (Ui.dark && !manual) 0xFF000000.toInt() else Ui.BG)
            addView(header())
            addView(countingZone(), params(MATCH, 0, 1f))
            addView(hint)
            addView(buttons())
        })
        startSet(0)
    }

    /** Beenden, Level, Tempo, Ton. */
    private fun header(): LinearLayout {
        title = label("", 15, Ui.MUTED, true).apply {
            pad(12, 0, 8, 0)
            isSingleLine = true
            ellipsize = TextUtils.TruncateAt.END
        }
        guideBtn = label("", 13, Ui.TEXT, true).apply {
            gravity = Gravity.CENTER
            pad(12, 0, 12, 0)
            showIf(!timed)
        }.onClick {
            settings.setGuided(!settings.guided())
            updateGuide()
        }
        return horizontal().apply {
            pad(16, 16, 16, 0)
            addView(roundButton("✕", L.t("Session beenden", "End session")).onClick(::leave))
            addView(title, weight())
            addView(guideBtn, params(WRAP, 44))
            addView(soundButton(counter), params(WRAP, 44, left = 6))
        }
    }

    /**
     * Set-Leiste und große Tippfläche. Die ganze Zone (auch über der Zahl) zählt Berührungen,
     * damit der Kopf nicht genau auf die Mitte treffen muss.
     */
    @SuppressLint("ClickableViewAccessibility")
    private fun countingZone(): LinearLayout {
        setRow = horizontal().apply { gravity = Gravity.CENTER }
        circle = CounterPadView(this)
        guideLabel = title("", 26, Ui.ACCENT_TEXT).apply { gravity = Gravity.CENTER }
        val touchArea = FrameLayout(this).apply {
            addView(circle, FrameLayout.LayoutParams(MATCH, MATCH))
            addView(guideLabel, FrameLayout.LayoutParams(MATCH, WRAP, Gravity.TOP).apply { topMargin = dp(18) })
        }
        val zone = vertical().apply {
            pad(16, 14, 16, 0)
            addView(setRow)
            addView(touchArea, params(MATCH, 0, 1f, top = 12))
        }
        counter.attachTouch(zone)
        if (timed) zone.setOnTouchListener { _, e ->
            if (e.actionMasked == MotionEvent.ACTION_DOWN && phase == Phase.COUNTING && hold.canTap()) endHold(hold.seconds())
            true
        }
        return zone
    }

    private fun buttons(): LinearLayout {
        minus = secondary(if (timed) "−5 s" else "−1").onClick { if (timed) correct(-5) else minusOne() }
        plusOne = secondary(if (timed) "+5 s" else "+1").onClick { if (timed) correct(5) else plusOne() }
        plus15 = secondary("+15 s").onClick { if (phase == Phase.REST) restEnd += 15000 }
        primary = primary("").onClick(::onPrimary)
        val narrow = timed || counter.motion() // vier Knöpfe in der Pause
        if (narrow) for (b in listOf(minus, plusOne, plus15)) b.pad(0, 0, 0, 0)
        return horizontal().apply {
            pad(16, 10, 16, 20)
            addView(minus, params(if (narrow) 60 else 72, 56, right = 8))
            addView(plus15, params(if (narrow) 64 else 84, 56, right = 8))
            addView(plusOne, params(if (narrow) 60 else 72, 56, right = 8))
            addView(primary, params(0, 56, 1f))
        }
    }

    // Ablauf

    private fun startSet(i: Int) {
        setIndex = i
        phase = Phase.COUNTING
        held = false
        if (!timed) rec.startSet() // Planks: erst nach dem Countdown (onHoldStart)
        counter.setEnabled(!manual)
        // Manuelle Eingabe: mit dem Zielwert vorbelegen, dann mit -1/+1 korrigieren
        if (manual && reps[i] == 0) reps[i] = target
        circle.progress = -1f
        circle.counting = true
        circle.footer = if (manual || timed) "" else counter.hint()
        if (timed) hold.start(target)
        render()
        updateGuide()
    }

    private fun startRest() {
        rec.endSet()
        phase = Phase.REST
        updateGuide()
        counter.setEnabled(false)
        restEnd = SystemClock.elapsedRealtime() + plan.restSeconds * 1000L
        circle.counting = false
        circle.footer = ""
        circle.sub = L.t("Pause", "Rest")
        render()
        handler.removeCallbacks(restTick)
        handler.post(restTick)
    }

    private fun onPrimary() = when (phase) {
        Phase.COUNTING -> {
            when {
                timed && hold.running() -> endHold(hold.seconds())
                !lastSet -> startRest()
                counter.motion() && !held -> review()
                else -> finishWorkout()
            }
        }
        Phase.REST -> {
            handler.removeCallbacks(restTick)
            startSet(setIndex + 1)
        }
        Phase.DONE -> finish()
    }

    // Wiederholungen

    override fun onRep() {
        if (phase != Phase.COUNTING) return
        reps[setIndex]++
        rec.rep()
        circle.flash()
        if (reps[setIndex] == target) {
            counter.vibrate(150)
            if (!lastSet && settings.autoAdvance()) {
                counter.beep(ToneGenerator.TONE_PROP_ACK, 300)
                startRest()
                return
            }
        }
        render()
    }

    private fun minusOne() {
        if (!correcting || reps[setIndex] == 0) return
        reps[setIndex]--
        rec.undoRep()
        render()
    }

    private fun plusOne() {
        if (!correcting) return
        reps[setIndex]++
        if (!manual) rec.rep()
        if (phase == Phase.COUNTING) circle.flash()
        render()
    }

    /** Sit-ups: Das Weglegen des Handys kann als Wiederholung zählen, deshalb vor dem Speichern korrigieren lassen. */
    private fun review() {
        held = true
        rec.endSet()
        counter.setEnabled(false)
        circle.counting = false
        circle.footer = ""
        updateGuide()
        render()
    }

    // Planks

    override fun onHoldStart() {
        rec.startSet()
        render()
    }

    override fun onHoldTick() = renderHold()

    override fun onHoldTarget() {
        if (settings.autoAdvance() && !openSet) endHold(target)
    }

    /** Plank beenden: weiter in die Pause, nach dem letzten Set auf Korrektur oder Abschluss warten. */
    private fun endHold(secs: Int) {
        hold.stop()
        reps[setIndex] = secs
        if (rec.setCount() <= setIndex) rec.startSet() // schon im Countdown beendet
        rec.endSet()
        if (lastSet) {
            held = true
            circle.progress = -1f
            render()
        } else {
            startRest()
        }
    }

    /** Gehaltene Zeit des letzten Sets korrigieren (in der Pause oder am Ende). */
    private fun correct(d: Int) {
        if (phase != Phase.REST && !(phase == Phase.COUNTING && held)) return
        reps[setIndex] = max(0, reps[setIndex] + d)
        render()
    }

    // Geführter Modus

    /** Je nach Einstellung und Phase starten oder stoppen. */
    private fun updateGuide() {
        val on = !timed && settings.guided() && TempoGuide.usable(plan.tempo)
        guideBtn.text = "Tempo ${plan.tempoText()}"
        guideBtn.setTextColor(if (on) Ui.ON_ACCENT else Ui.MUTED)
        guideBtn.background = rounded(if (on) Ui.ACCENT else Ui.SURFACE, 22)
        counter.setTempo(if (on) plan.tempo else null)
        if (on && phase == Phase.COUNTING && !held) {
            if (!guide.running()) guide.start(plan.tempo, Exercise.startsAtBottom(ex))
        } else {
            stopGuide()
        }
    }

    private fun stopGuide() {
        guide.stop()
        guideLabel.text = ""
        circle.level = -1f
    }

    override fun onGuide(label: String, level: Float) {
        if (guideLabel.text.toString() != label) guideLabel.text = label
        circle.level = level
    }

    // Anzeige

    /** −/+ sichtbar: bei Planks nur nach dem Halten, bei Sit-ups per Bewegung auch in der Pause, sonst nur beim Zählen. */
    private val correcting get() = when (phase) {
        Phase.COUNTING -> !timed || held
        Phase.REST -> timed || counter.motion()
        Phase.DONE -> false
    }

    private fun render() {
        title.text = plan.name
        renderSetRow()
        when {
            phase == Phase.DONE -> return
            phase == Phase.REST -> renderRest()
            timed -> renderPlank()
            manual -> renderManual()
            held -> renderReview()
            else -> renderCounting()
        }
        minus.showIf(correcting)
        plusOne.showIf(correcting && (timed || manual || counter.motion()))
        plus15.showIf(phase == Phase.REST)
    }

    /** Leiste mit einem Feld pro Set: erledigt, aktuell, offen. */
    private fun renderSetRow() {
        setRow.removeAllViews()
        for (i in reps.indices) {
            val done = i < setIndex || phase == Phase.DONE || (i == setIndex && phase == Phase.REST)
            val (bg, fg) = when {
                !done && i == setIndex -> Ui.ACCENT to Ui.ON_ACCENT
                !done -> Ui.SURFACE to Ui.MUTED
                reps[i] >= plan.targets[i] -> Ui.ACCENT_SOFT to Ui.ACCENT_TEXT
                else -> Ui.WARN_SOFT to Ui.WARN
            }
            setRow.addView(title((if (done) reps[i] else plan.targets[i]).toString(), 17, fg).apply {
                gravity = Gravity.CENTER
                background = rounded(bg, 12)
            }, params(0, 42, 1f, left = 3, right = 3))
        }
    }

    private fun renderCounting() {
        val left = target - reps[setIndex]
        circle.main = reps[setIndex].toString()
        circle.sub = "$setText  ·  " + when {
            left > 0 -> L.t("noch $left", "$left to go")
            openSet -> L.t("weiter so!", "keep going!")
            else -> L.t("Ziel erreicht", "goal reached")
        }
        hint.text = if (openSet) L.t("Letztes Set: mindestens $target, gern mehr", "Last set: at least $target, more is welcome")
            else L.t("Ziel: ", "Goal: ") + target
        primary.text = if (lastSet) L.t("Session beenden", "Finish session") else L.t("Set beenden", "End set")
    }

    private fun renderReview() {
        circle.main = reps[setIndex].toString()
        circle.sub = setText
        hint.text = L.t("Stimmt die Zahl? Mit −1 / +1 korrigieren.", "Is the number right? Correct it with −1 / +1.")
        primary.text = L.t("Speichern", "Save")
    }

    private fun renderManual() {
        circle.main = reps[setIndex].toString()
        circle.sub = L.t("geschafft?", "done?")
        hint.text = (if (openSet) L.t("Ziel: mindestens ", "Goal: at least ") else L.t("Ziel: ", "Goal: ")) + target +
            L.t(". Nach dem Set mit −1 / +1 eintragen, was du geschafft hast.", ". After the set, use −1 / +1 to enter what you did.")
        primary.text = if (lastSet) L.t("Session beenden", "Finish session") else L.t("Set fertig", "Set done")
    }

    private fun renderPlank() {
        renderHold()
        hint.text = if (held) L.t("Zu spät getippt? Mit −5 s / +5 s korrigieren.", "Tapped too late? Correct with −5 s / +5 s.")
            else (if (openSet) L.t("Letztes Set: mindestens ", "Last set: at least ") else L.t("Ziel: ", "Goal: ")) + Exercise.value(ex, target) +
                L.t(". Tippen beendet das Set.", ". Tap to end the set.")
        primary.text = if (held) L.t("Session beenden", "Finish session") else L.t("Set beenden", "End set")
    }

    private fun renderHold() {
        circle.main = Exercise.clock(if (held) reps[setIndex] else hold.shown(!openSet))
        circle.progress = if (held) -1f else hold.progress()
        circle.sub = when {
            held -> L.t("gehalten", "held")
            hold.holding() -> setText + L.t("  ·  halten", "  ·  hold")
            else -> L.t("in Position gehen", "get into position")
        }
    }

    private fun renderRest() {
        hint.text = L.t("Nächstes Set: ", "Next set: ") + Exercise.value(ex, plan.targets[setIndex + 1])
        primary.text = if (timed || counter.motion()) L.t("Weiter", "Next") else L.t("Pause überspringen", "Skip rest")
    }

    // Abschluss

    private fun finishWorkout() {
        phase = Phase.DONE
        stopGuide()
        counter.setEnabled(false)
        handler.removeCallbacks(restTick)
        val s = save()
        val result = Programs.afterSession(this, plan, s.allTargetsMet()) ?: levelResult(s.allTargetsMet())
        circle.counting = false
        circle.footer = ""
        circle.progress = -1f
        circle.main = plainValue(ex, s.total())
        circle.sub = if (timed) L.t("gesamt gehalten", "held in total") else L.t("gesamt", "total")
        hint.text = listOf(result, Programs.dayStatus(this, settings), metricsText(s)).filter { it.isNotEmpty() }.joinToString("\n")
        primary.text = L.t("Fertig", "Done")
        for (v in listOf(minus, plus15, plusOne)) v.showIf(false)
        render()
        title.text = plan.name + "  ·  " + L.t("fertig", "done")
        counter.beep(ToneGenerator.TONE_PROP_ACK, 400)
    }

    /** Standard-Level: bei geschafften Zielen auf das nächste Level wechseln. */
    private fun levelResult(met: Boolean): String {
        if (!met) return L.t("Nicht alle Ziele erreicht. Das Level bleibt gleich.", "Not all goals reached. The level stays the same.")
        val next = PlanStore.get(this).next(plan)
        return when {
            next != null -> {
                settings.setPlanId(ex, next.id)
                L.t("Alle Ziele geschafft! Nächstes Mal: ", "All goals reached! Next time: ") + next.name
            }
            plan.custom() -> L.t("Alle Ziele geschafft! Erhöhe die Werte deines Levels, wenn es zu leicht war.",
                "All goals reached! Raise your level's values if it was too easy.")
            else -> L.t("Alle Ziele geschafft! Du bist auf dem höchsten Level.", "All goals reached! You are at the top level.")
        }
    }

    private fun save(): Session = saved ?: rec.build(Session.TRAINING, plan.id, reps.copyOf(setIndex + 1), plan.targets.clone(), ex).also {
        it.planName = plan.name
        SessionRepository.get(this).add(it)
        saved = it
    }

    @SuppressLint("GestureBackNavigation") // siehe onBack
    @Deprecated("Nur bis Android 12, danach onBack")
    override fun onBackPressed() = leave()

    /** Zurück: laufendes Training nicht ohne Rückfrage verlassen. */
    private fun leave() {
        if (phase == Phase.DONE || saved != null) return finish()
        if (hold.holding()) endHold(hold.seconds()) // gehaltene Zeit nicht verlieren
        if (reps.sum() == 0) return finish()
        val done = Exercise.amount(ex, reps.sum())
        AlertDialog.Builder(this)
            .setTitle(L.t("Session abbrechen?", "Stop session?"))
            .setMessage(L.t("Du hast schon $done gemacht. Sollen sie gespeichert werden? Das Level steigt dabei nicht.",
                "You already did $done. Save them? The level will not go up."))
            .setPositiveButton(L.t("Speichern", "Save")) { _, _ ->
                save()
                Toast.makeText(this, L.t("Gespeichert", "Saved"), Toast.LENGTH_SHORT).show()
                finish()
            }
            .setNegativeButton(L.t("Verwerfen", "Discard")) { _, _ -> finish() }
            .setNeutralButton(L.t("Weiter", "Continue"), null)
            .show()
    }

    override fun onResume() {
        super.onResume()
        counter.start()
        if (phase == Phase.REST) {
            handler.removeCallbacks(restTick)
            handler.post(restTick)
        }
        if (phase == Phase.COUNTING) {
            updateGuide()
            if (timed && !held && !hold.running()) hold.start(target)
        }
    }

    override fun onPause() {
        super.onPause()
        // Plank unterbrochen (z. B. Anruf): bis hierher zählt. Im Countdown beginnt er beim Zurückkehren neu.
        if (timed && phase == Phase.COUNTING && !held && saved == null && hold.holding()) endHold(hold.seconds())
        hold.stop()
        counter.stop()
        guide.stop()
        // Der Pausentimer läuft über die Endzeit weiter und wird beim Zurückkehren nachgeholt.
        handler.removeCallbacks(restTick)
    }
}

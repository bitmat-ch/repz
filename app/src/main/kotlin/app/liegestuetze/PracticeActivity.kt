package app.liegestuetze

import android.annotation.SuppressLint
import android.app.Activity
import android.app.AlertDialog
import android.media.ToneGenerator
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.text.TextUtils
import android.view.MotionEvent
import android.view.WindowManager
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import app.liegestuetze.data.Exercise
import app.liegestuetze.data.Session
import app.liegestuetze.data.SessionRepository
import app.liegestuetze.data.SetRecorder
import app.liegestuetze.data.Settings
import kotlin.math.max

/** Freies Training: einfach zählen, mit Lücke zum Rekord. */
class PracticeActivity : Activity(), RepCounter.Callback, HoldTimer.Listener {
    private val rec = SetRecorder()
    private lateinit var ex: String
    private lateinit var counter: RepCounter
    private lateinit var hold: HoldTimer
    private var manual = false
    private var timed = false // Planks: Werte sind Sekunden

    private val sets = mutableListOf<Int>()
    private var count = 0
    private var record = 0
    private var initialRecord = 0
    private var recordAnnounced = false
    private var review = false // Sit-ups per Bewegung: fertig gezählt, wartet auf Korrektur oder Speichern

    private lateinit var circle: CounterPadView
    private lateinit var recordView: TextView
    private lateinit var gap: TextView
    private lateinit var setsView: TextView
    private lateinit var minus: Button
    private lateinit var plus: Button
    private lateinit var newSet: Button
    private lateinit var finish: Button

    override fun onCreate(b: Bundle?) {
        Ui.init(this)
        super.onCreate(b)
        onBack(::leave)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        val settings = Settings(this)
        ex = settings.exercise()
        counter = RepCounter(this, settings, ex, this)
        manual = counter.manual()
        timed = Exercise.timed(ex)
        hold = HoldTimer(Handler(Looper.getMainLooper()), counter, settings, this)
        // Rekord = meiste Wiederholungen in einem Satz am Stück
        record = Exercise.filter(SessionRepository.get(this).getSessions(), ex)
            .filter { it.type == Session.PRAXIS }.maxOfOrNull { it.sets.maxOrNull() ?: 0 } ?: 0
        initialRecord = record
        if (!timed) rec.startSet() // Planks: erst nach dem Countdown (onHoldStart)

        setContentView(vertical().apply {
            setBackgroundColor(if (Ui.dark && !manual) 0xFF000000.toInt() else Ui.BG)
            addView(header())
            addView(countingZone(), params(MATCH, 0, 1f))
            addView(buttons())
        })
        counter.setEnabled(!manual)
        render()
    }

    private fun header(): LinearLayout = horizontal().apply {
        pad(16, 16, 16, 0)
        addView(roundButton("✕", L.t("Beenden", "Close")).onClick(::leave))
        addView(label(L.t("Freies Set · ", "Open set · ") + Exercise.name(ex), 15, Ui.MUTED, true).apply {
            pad(12, 0, 8, 0)
            isSingleLine = true
            ellipsize = TextUtils.TruncateAt.END
        }, weight())
        addView(soundButton(counter), params(WRAP, 44))
    }

    /** Kennzahlen oben und große Tippfläche; die ganze Zone zählt Berührungen. */
    @SuppressLint("ClickableViewAccessibility")
    private fun countingZone(): LinearLayout {
        recordView = title("", 17, Ui.ACCENT_TEXT)
        gap = label("", 14, Ui.MUTED, true)
        setsView = label("", 14, Ui.MUTED)
        circle = CounterPadView(this)
        circle.footer = if (manual) L.t("Fläche oder +1 tippen", "Tap the pad or +1") else counter.hint()
        val zone = vertical().apply {
            pad(16, 14, 16, 0)
            addView(horizontal().apply {
                addView(recordView, weight())
                addView(gap)
            })
            addView(setsView, fillWidth(0, 4))
            addView(circle, params(MATCH, 0, 1f, top = 12))
        }
        if (timed) zone.setOnTouchListener { _, e ->
            if (e.actionMasked == MotionEvent.ACTION_DOWN) onPadTap()
            true
        } else if (manual) circle.onClick(::onRep) else counter.attachTouch(zone)
        return zone
    }

    private fun buttons(): LinearLayout = horizontal().apply {
        pad(16, 14, 16, 20)
        minus = secondary(if (timed) "−5 s" else "−1").onClick { if (timed) correct(-5) else minusOne() }
        plus = secondary(if (timed) "+5 s" else "+1").onClick { if (timed) correct(5) else plusOne() }
        if (timed) for (b in listOf(minus, plus)) b.pad(0, 0, 0, 0)
        addView(minus, params(64, 56, right = 10))
        if (manual || counter.motion() || timed) addView(plus, params(64, 56, right = 10))
        newSet = secondary(L.t("Neues Set", "New set")).onClick(::nextSet)
        finish = primary(L.t("Abschließen", "Finish")).onClick { if (counter.motion() && !review && count > 0) startReview() else finishPractice() }
        addView(newSet, params(0, 56, 1f, right = 10))
        addView(finish, params(0, 56, 1f))
    }

    override fun onRep() {
        count++
        rec.rep()
        circle.flash()
        if (record > 0 && count == record + 1 && !recordAnnounced) {
            recordAnnounced = true
            counter.beep(ToneGenerator.TONE_PROP_ACK, 400)
            counter.vibrate(300)
            Toast.makeText(this, L.t("Neuer Peak!", "New peak!"), Toast.LENGTH_SHORT).show()
        }
        render()
    }

    private fun plusOne() = onRep()

    private fun minusOne() {
        if (count == 0) return
        count--
        rec.undoRep()
        render()
    }

    /** Aktuellen Satz abschließen und einen neuen bei 0 beginnen. */
    private fun nextSet() {
        endSet()
        if (count == 0) {
            Toast.makeText(this, L.t("Das aktuelle Set ist noch leer", "The current set is still empty"), Toast.LENGTH_SHORT).show()
            return
        }
        sets += count
        record = max(record, count)
        count = 0
        rec.endSet()
        if (timed) hold.start(0) else rec.startSet()
        counter.setEnabled(!manual) // neue Startlage, sonst zählt das Hinlegen
        recordAnnounced = false
        counter.beep(ToneGenerator.TONE_PROP_ACK, 250)
        render()
    }

    private fun endSet() {
        if (hold.running()) endHold()
    }

    /** Sit-ups: Das Weglegen des Handys kann als Wiederholung zählen, deshalb vor dem Speichern korrigieren lassen. */
    private fun startReview() {
        review = true
        rec.endSet()
        counter.setEnabled(false)
        circle.counting = false
        circle.footer = L.t("Korrigieren mit −1 / +1", "Correct with −1 / +1")
        newSet.showIf(false)
        finish.text = L.t("Speichern", "Save")
        render()
    }

    private fun render() {
        val now = if (hold.holding()) hold.seconds() else count
        if (timed) renderHold() else circle.main = count.toString()
        circle.sub = when {
            review -> L.t("Stimmt die Zahl?", "Is the number right?")
            hold.running() && !hold.holding() -> L.t("in Position gehen", "get into position")
            else -> "Set ${sets.size + 1}"
        }
        setsView.text = if (sets.isEmpty()) "Set 1" else L.t("Bisher: ", "So far: ") + sets.joinToString(" · ") { Exercise.value(ex, it) } +
            L.t("   (gesamt ", "   (total ") + Exercise.value(ex, sets.sum() + now) + ")"
        gap.text = L.t("bis zum Peak: ", "to peak: ") + Exercise.value(ex, max(0, record - now))
        recordView.text = "Peak ${Exercise.value(ex, max(record, now))}"
    }

    // Planks

    private fun onPadTap() {
        if (hold.canTap()) {
            endHold()
        } else if (!hold.running() && count == 0) {
            hold.start(0)
            render()
        }
    }

    override fun onHoldStart() {
        rec.startSet()
        render()
    }

    override fun onHoldTick() = render()

    /** Zeit stoppen und übernehmen; im Countdown nur abbrechen. */
    private fun endHold() {
        if (hold.holding()) {
            count = hold.seconds()
            rec.endSet()
        }
        hold.stop()
        render()
    }

    private fun renderHold() {
        circle.renderHold(hold, count)
        minus.showIf(count > 0 && !hold.running())
        plus.showIf(count > 0 && !hold.running())
    }

    /** Gehaltene Zeit nachträglich korrigieren. */
    private fun correct(d: Int) {
        if (count == 0) return
        count = max(1, count + d)
        render()
    }

    // Abschluss

    private fun finishPractice() {
        endSet()
        if (count > 0) sets += count
        count = 0
        if (sets.isNotEmpty()) {
            SessionRepository.get(this).add(rec.build(Session.PRAXIS, null, sets.toIntArray(), IntArray(0), ex))
            val total = Exercise.amount(ex, sets.sum())
            val n = "${sets.size}"
            val best = sets.max()
            val msg = if (sets.size == 1) L.t("$total in $n Set gespeichert", "$total in $n set saved") else L.t("$total in $n Sets gespeichert", "$total in $n sets saved")
            val peak = Exercise.value(ex, best)
            Toast.makeText(this, (if (best > initialRecord) L.t("Neuer Peak: $peak am Stück! ", "New peak: $peak in a row! ") else "") + msg, Toast.LENGTH_LONG).show()
        }
        finish()
    }

    @SuppressLint("GestureBackNavigation") // siehe onBack
    @Deprecated("Nur bis Android 12, danach onBack")
    override fun onBackPressed() = leave()

    /** Zurück: laufendes Training nicht ohne Rückfrage verlassen. */
    private fun leave() {
        endSet()
        if (count == 0 && sets.isEmpty()) return finish()
        AlertDialog.Builder(this)
            .setTitle(L.t("Freies Set beenden?", "End open set?"))
            .setMessage(L.t("Speichern: ", "Save: ") + Exercise.amount(ex, sets.sum() + count) + "?")
            .setPositiveButton(L.t("Speichern", "Save")) { _, _ -> finishPractice() }
            .setNegativeButton(L.t("Verwerfen", "Discard")) { _, _ -> finish() }
            .setNeutralButton(L.t("Weiter", "Continue"), null)
            .show()
    }

    override fun onResume() {
        super.onResume()
        if (!manual) counter.start()
    }

    override fun onPause() {
        super.onPause()
        if (hold.running()) endHold() // z. B. Anruf: bis hierher zählt
        counter.stop()
    }
}

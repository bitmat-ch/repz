package app.liegestuetze

import android.annotation.SuppressLint
import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.media.ToneGenerator
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.MotionEvent
import android.view.WindowManager
import android.widget.Button
import android.widget.LinearLayout
import app.liegestuetze.data.Exercise
import app.liegestuetze.data.Plan
import app.liegestuetze.data.PlanStore
import app.liegestuetze.data.Program
import app.liegestuetze.data.ProgramStore
import app.liegestuetze.data.Recommender
import app.liegestuetze.data.Session
import app.liegestuetze.data.SessionRepository
import app.liegestuetze.data.SetRecorder
import app.liegestuetze.data.Settings
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.roundToInt

/** Maximaltest: ein Satz, so viele saubere Wiederholungen wie möglich; danach Pegel-Empfehlung. */
class MaxTestActivity : Activity(), RepCounter.Callback, HoldTimer.Listener {
    private val rec = SetRecorder()
    private lateinit var settings: Settings
    private lateinit var ex: String
    private lateinit var counter: RepCounter
    private lateinit var hold: HoldTimer
    private var manual = false
    private var timed = false // Planks: Werte sind Sekunden
    private var count = 0
    private var previous = 0
    private var done = false
    private var review = false // Sit-ups per Bewegung: fertig gezählt, wartet auf Korrektur oder Speichern

    private lateinit var circle: CounterPadView
    private lateinit var minus: Button
    private lateinit var plus: Button
    private lateinit var end: Button

    override fun onCreate(b: Bundle?) {
        Ui.init(this)
        super.onCreate(b)
        onBack(::leave)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        settings = Settings(this)
        ex = settings.exercise()
        previous = settings.maxReps(ex)
        counter = RepCounter(this, settings, ex, this)
        manual = counter.manual()
        timed = Exercise.timed(ex)
        hold = HoldTimer(Handler(Looper.getMainLooper()), counter, settings, this)
        if (!timed) rec.startSet() // Planks: erst nach dem Countdown (onHoldStart)

        circle = pad()
        val last = if (previous > 0) L.t("\nLetzter Test: ", "\nLast test: ") + Exercise.value(ex, previous) else ""
        setContentView(vertical().apply {
            setBackgroundColor(Ui.BG)
            addView(topBar(L.t("Max-Check · ", "Max check · ") + Exercise.name(ex)))
            addView(label(instructions() + last, 15, Ui.MUTED).apply { pad(20, 12, 20, 0) })
            addView(circle, params(MATCH, 0, 1f, left = 16, top = 14, right = 16))
            addView(buttons())
        })
        counter.setEnabled(!manual)
        render()
    }

    private fun instructions(): String = when {
        timed -> L.t("Halte einen Unterarmstütz so lange wie möglich, Körper gerade. Sinkt die Hüfte ab, ist der Test vorbei: repz misst nur die Zeit, nicht die Haltung. Nach dem Tippen hast du 5 s, um in Position zu gehen.",
            "Hold a forearm plank as long as you can, body straight. The test ends when your hips drop: repz only measures time, not your form. After tapping you have 5 s to get into position.")
        ex == Exercise.SITUP -> L.t("Mach so viele saubere Sit-ups am Stück wie möglich (ganz ablegen, ganz aufrichten). ",
            "Do as many clean sit-ups in a row as you can (all the way down, all the way up). ") +
            if (manual) L.t("Danach mit −1 / +1 eintragen.", "Then enter them with −1 / +1.")
            else L.t("Leg dich hin und halte das Handy flach an die Brust, Bildschirm nach außen. Nach dem Ton geht es los.",
                "Lie down and hold the phone flat on your chest, screen facing out. Start after the beep.")
        manual -> L.t("Mach so viele saubere Klimmzüge am Stück wie möglich (ganz unten aus dem Hang, Kinn über die Stange). Danach mit −1 / +1 eintragen.",
            "Do as many clean pull-ups in a row as you can (from a dead hang, chin over the bar). Then enter them with −1 / +1.")
        else -> L.t("Mach so viele saubere Liegestütze am Stück wie möglich. Gezählt wird wie in der Session per Nasentipp oder Sensor. Hörst du auf oder bricht die Technik ein, ist der Test vorbei.",
            "Do as many clean push-ups in a row as you can. Counting works as in a session (nose tap or sensor). The test ends when you stop or your form breaks down.")
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun pad(): CounterPadView {
        val v = CounterPadView(this)
        v.footer = if (manual) L.t("Fläche oder +1 tippen", "Tap the pad or +1") else counter.hint()
        if (timed) v.setOnTouchListener { _, e ->
            if (e.actionMasked == MotionEvent.ACTION_DOWN) onPadTap()
            true
        } else if (manual) v.onClick { add(1) } else counter.attachTouch(v)
        return v
    }

    private fun buttons(): LinearLayout = horizontal().apply {
        pad(16, 14, 16, 20)
        minus = secondary(if (timed) "−5 s" else "−1").onClick { add(-1) }
        plus = secondary(if (timed) "+5 s" else "+1").onClick { add(1) }
        if (timed) for (b in listOf(minus, plus)) b.pad(0, 0, 0, 0)
        addView(minus, params(72, 56, right = 10))
        if (manual || counter.motion() || timed) addView(plus, params(72, 56, right = 10))
        end = primary(L.t("Test beenden", "End test")).onClick {
            when { // Planks und Sit-ups per Bewegung: danach korrigieren oder abschließen
                hold.running() -> endHold()
                counter.motion() && !review && count > 0 -> startReview()
                else -> finishTest()
            }
        }
        addView(end, params(0, 56, 1f))
    }

    /** Sit-ups: Das Weglegen des Handys kann als Wiederholung zählen, deshalb vor dem Speichern korrigieren lassen. */
    private fun startReview() {
        review = true
        rec.endSet()
        counter.setEnabled(false)
        circle.counting = false
        circle.footer = L.t("Korrigieren mit −1 / +1", "Correct with −1 / +1")
        end.text = L.t("Speichern", "Save")
        render()
    }

    /** Wiederholungen dazu oder weg, bei Planks in Schritten von 5 s. */
    private fun add(d: Int) {
        if (done) return
        if (timed) {
            count = max(1, count + 5 * d)
        } else {
            count = max(0, count + d)
            if (d > 0) circle.flash()
            if (!manual) if (d > 0) rec.rep() else rec.undoRep()
        }
        render()
    }

    override fun onRep() = add(1)

    // Planks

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

    private fun onPadTap() {
        if (hold.canTap()) {
            endHold()
        } else if (!hold.running() && count == 0 && !done) {
            hold.start(0)
            render()
        }
    }

    private fun render() {
        val now = if (hold.holding()) hold.seconds() else count
        if (timed) {
            circle.renderHold(hold, count)
            minus.showIf(count > 0 && !hold.running())
            plus.showIf(count > 0 && !hold.running())
        } else {
            circle.main = count.toString()
        }
        circle.sub = when {
            review -> L.t("Stimmt die Zahl?", "Is the number right?")
            hold.running() && !hold.holding() -> L.t("in Position gehen", "get into position")
            previous <= 0 -> L.t("am Stück", "in a row")
            now > previous -> L.t("neuer Peak!", "new peak!")
            else -> L.t("Peak ", "peak ") + Exercise.value(ex, previous)
        }
    }

    // Ergebnis

    private fun finishTest() {
        if (count <= 0) return finish()
        done = true
        counter.setEnabled(false)
        counter.beep(ToneGenerator.TONE_PROP_ACK, 400)
        settings.setMax(ex, count)
        SessionRepository.get(this).add(rec.build(Session.TEST, null, intArrayOf(count), IntArray(0), ex))
        val prog = Programs.active(this, settings)
        if (prog.standard()) levelResult() else planResult(prog)
    }

    private fun maximumText() = L.t("Dein Maximum: ", "Your max: ") + Exercise.amount(ex, count)

    private fun difference(): String = (count - previous).let { (if (it >= 0) "+" else "−") + Exercise.value(ex, abs(it)) }

    /** Standard-Level: passendes Level empfehlen. */
    private fun levelResult() {
        val plans = PlanStore.get(this).plans(ex)
        val rec = Recommender.recommend(plans, count) ?: plans[0]
        val cur = Programs.currentPlan(this, settings)
        val change = if (previous > 0) " (" + difference() + L.t(" gegenüber dem letzten Test)", " vs. last test)") else ""
        val msg = maximumText() + change + L.t(".\n\nEmpfohlenes Level:\n", ".\n\nRecommended level:\n") +
            rec.name + "\n" + rec.targetsText() + L.t(", Pause ", ", rest ") + Plan.restText(rec.restSeconds) +
            L.t("\n\nDas größte Set liegt damit bei höchstens 70 % deines Maximums.", "\n\nThe biggest set is at most 70 % of your max.") +
            if (rec.id == cur.id) L.t("\n\nDas ist bereits dein aktuelles Level.", "\n\nThis is already your current level.")
            else L.t("\n\nAktuell: ", "\n\nCurrent: ") + "${cur.name} (${cur.targetsText()})"

        result(msg)
            .setPositiveButton(L.t("Level übernehmen", "Use level")) { _, _ ->
                settings.setPlanId(ex, rec.id)
                leaveTo(Intent(this, TrainingActivity::class.java))
            }
            .setNeutralButton(L.t("Eigenes Level erstellen", "Create own level")) { _, _ ->
                leaveTo(Intent(this, PlanEditActivity::class.java).putExtra(PlanEditActivity.EXTRA_MAX, count))
            }
            .setNegativeButton(L.t("Nicht ändern", "Keep current")) { _, _ -> finish() }
            .show()
    }

    /** Eigener Trainingsplan: Rest des Plans an das neue Maximum anpassen. */
    private fun planResult(prog: Program) {
        val ps = ProgramStore.get(this)
        val factor = ps.afterMaxCheck(prog, count)
        val now = ps.find(ex, prog.id)
        val change = if (previous > 0) " (" + difference() + ")" else ""
        val goal = if (prog.goal > 0) L.t(" · Ziel ", " · goal ") + Exercise.value(ex, prog.goal) else ""
        val outcome = when {
            prog.goal in 1..count -> L.t("Ziel erreicht! Lege einen neuen Plan mit einem höheren Ziel an.", "Goal reached! Create a new plan with a higher goal.")
            now == null || ps.finished(now) -> L.t("Plan abgeschlossen. Berechne einen neuen Plan ab deinem neuen Maximum.",
                "Plan completed. Create a new plan from your new max.")
            factor != 1.0 -> {
                val pct = ((factor - 1) * 100).roundToInt().let { if (it > 0) "+$it" else "$it" }
                L.t("Die restlichen Einheiten wurden an dein Maximum angepasst ($pct %).", "The remaining units were adjusted to your max ($pct %).")
            }
            else -> L.t("Du liegst im Plan. Die Einheiten bleiben gleich.", "You are on track. The units stay the same.")
        }
        result(maximumText() + change + ".\n\n" + prog.name + goal + "\n" + outcome)
            .setPositiveButton(L.t("Weiter", "Continue")) { _, _ -> leaveTo(Intent(this, TrainingActivity::class.java)) }
            .setNeutralButton(L.t("Neuen Plan berechnen", "Create new plan")) { _, _ ->
                leaveTo(Intent(this, ProgramEditActivity::class.java).putExtra(ProgramEditActivity.EXTRA_MAX, count))
            }
            .show()
    }

    private fun result(msg: String) = AlertDialog.Builder(this).setTitle(L.t("Ergebnis", "Result")).setMessage(msg).setCancelable(false)

    private fun leaveTo(i: Intent) {
        startActivity(i)
        finish()
    }

    @SuppressLint("GestureBackNavigation") // siehe onBack
    @Deprecated("Nur bis Android 12, danach onBack")
    override fun onBackPressed() = leave()

    /** Zurück: laufendes Training nicht ohne Rückfrage verlassen. */
    private fun leave() {
        if (done || (count == 0 && !hold.holding())) return finish()
        AlertDialog.Builder(this)
            .setTitle(L.t("Test abbrechen?", "Cancel test?"))
            .setMessage(L.t("Das Ergebnis wird nicht gespeichert.", "The result will not be saved."))
            .setPositiveButton(L.t("Abbrechen", "Cancel test")) { _, _ -> finish() }
            .setNegativeButton(L.t("Weiter testen", "Keep going"), null)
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

package app.liegestuetze

import android.media.ToneGenerator
import android.os.Handler
import android.os.SystemClock
import app.liegestuetze.data.Exercise
import app.liegestuetze.data.Settings
import kotlin.math.max

/** Führt einen Plank mit Tönen durch Countdown, Halten und Ziel ([HoldClock]). */
internal class HoldTimer(
    private val handler: Handler,
    private val sound: RepCounter,
    private val settings: Settings,
    private val listener: Listener,
) {
    interface Listener {
        /** Countdown vorbei, die Zeit läuft. */
        fun onHoldStart()

        /** Anzeige aktualisieren. */
        fun onHoldTick()

        /** Ziel erreicht; die Zeit läuft weiter, bis [stop] aufgerufen wird. */
        fun onHoldTarget() {}
    }

    private var clock: HoldClock? = null // null = läuft nicht

    private val tick = object : Runnable {
        override fun run() {
            when (clock?.poll(now()) ?: return) {
                HoldClock.TICK -> sound.beep(ToneGenerator.TONE_PROP_BEEP2, 100)
                HoldClock.BEAT -> sound.beep(ToneGenerator.TONE_DTMF_1, 80)
                HoldClock.GO -> {
                    sound.beep(ToneGenerator.TONE_PROP_ACK, 300)
                    sound.vibrate(100)
                    listener.onHoldStart()
                }
                HoldClock.HALF -> sound.beep(ToneGenerator.TONE_PROP_BEEP, 200)
                HoldClock.TARGET -> {
                    sound.beep(ToneGenerator.TONE_CDMA_ALERT_CALL_GUARD, 500)
                    sound.vibrate(300)
                    listener.onHoldTarget()
                }
            }
            if (clock == null) return // im Callback beendet
            listener.onHoldTick()
            handler.postDelayed(this, 50)
        }
    }

    private fun now() = SystemClock.elapsedRealtime()

    /** Beginnt mit dem Countdown. target in Sekunden, 0 = so lange wie möglich. */
    fun start(target: Int) {
        stop()
        clock = HoldClock(now(), target, settings.plankBeat())
        handler.post(tick)
    }

    fun stop() {
        handler.removeCallbacks(tick)
        clock = null
    }

    fun running(): Boolean = clock != null

    /** Countdown vorbei, der Plank wird gehalten. */
    fun holding(): Boolean = clock?.holding(now()) ?: false

    /** Ein Tippen darf den Plank beenden. */
    fun canTap(): Boolean = clock?.canTap(now()) ?: false

    /** Bisher gehaltene Sekunden, mindestens 1, sobald gehalten wird. */
    fun seconds(): Int = clock?.takeIf { it.holding(now()) }?.let { max(1, it.seconds(now())) } ?: 0

    fun shown(down: Boolean): Int = clock?.shown(now(), down) ?: 0

    fun progress(): Float = clock?.progress(now()) ?: -1f
}

/** Zeit und Hinweis auf der Tippfläche, wenn ein Plank per Tippen gestartet und beendet wird. */
internal fun CounterPadView.renderHold(hold: HoldTimer, count: Int) {
    main = Exercise.clock(if (hold.running()) hold.shown(false) else count)
    footer = when {
        hold.holding() -> L.t("Tippen zum Beenden", "Tap to stop")
        !hold.running() && count == 0 -> L.t("Tippen zum Starten", "Tap to start")
        else -> ""
    }
}

package app.liegestuetze

import kotlin.math.acos
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.sqrt

/**
 * Erkennt Sit-ups aus dem Beschleunigungssensor. Das Handy liegt flach auf der Brust, Bildschirm nach außen.
 * Ohne Android-Klassen, damit die Erkennung mit Testwerten prüfbar ist.
 *
 * Ablauf: Startlage merken (ruhig auf dem Rücken), Oberkörper über UP_DEG aufrichten, wieder unter DOWN_DEG
 * ablegen = eine Wiederholung. Gezählt wird erst beim Ablegen: So löst weder das Hinlegen vor dem Set
 * noch das Aufstehen danach eine Wiederholung aus. Handy weglegen oder vom Boden aufheben sieht in der Lage
 * gleich aus wie ein Sit-up, deshalb entscheidet dort die Zeit (setSlowest, takeBack).
 */
internal class SitupDetector {
    /** Richtung der Schwerkraft in Handy-Koordinaten. */
    private class Vec(val x: Double, val y: Double, val z: Double) {
        /** Ein Stück (0..1) in Richtung (tx, ty, tz). */
        fun towards(tx: Double, ty: Double, tz: Double, k: Double) = Vec(x + (tx - x) * k, y + (ty - y) * k, z + (tz - z) * k)

        /** Winkel zu [o] in Grad. */
        fun angle(o: Vec): Double {
            val la = sqrt(x * x + y * y + z * z)
            val lb = sqrt(o.x * o.x + o.y * o.y + o.z * o.z)
            if (la < 1e-6 || lb < 1e-6) return 180.0
            return Math.toDegrees(acos(((x * o.x + y * o.y + z * o.z) / (la * lb)).coerceIn(-1.0, 1.0)))
        }
    }

    private var g = SCREEN_UP      // geglättete Schwerkraft
    private var steady = SCREEN_UP // Lage, seit der es ruhig ist
    private var base = SCREEN_UP   // Startlage
    private var low = SCREEN_UP    // tiefster Punkt seit dem Aufrichten
    private var lowDeg = 0.0
    private var last = 0L
    private var steadySince = 0L
    private var upSince = 0L
    private var repAt = 0L
    private var longUp = LONG_UP_MS
    private var hasSample = false
    private var ready = false
    private var up = false
    private var fresh = false

    /** Neues Set: Startlage verwerfen. */
    fun reset() {
        hasSample = false
        ready = false
        up = false
        fresh = false
    }

    /** Dauer des langsamsten Sit-ups ohne die Zeit unten (geführtes Tempo), 0 = kein Tempo vorgegeben. */
    fun setSlowest(ms: Long) {
        longUp = max(LONG_UP_MS, ms + 2000)
    }

    /** Anzahl von Hand korrigiert: die letzte Wiederholung gilt. */
    fun keep() {
        fresh = false
    }

    /**
     * Beim Beenden des Sets: true, wenn die letzte Wiederholung das Weglegen des Handys war und abgezogen
     * werden muss. Wer noch liegt, muss das Handy zum Lesen anheben, dann ist up gesetzt.
     */
    fun takeBack(): Boolean {
        val r = fresh && !up && last - repAt < PUT_DOWN_MS
        fresh = false
        return r
    }

    /** Wieder abgelegt: Wiederholung, oder nach langem Aufrechtsein nur wieder bereit. */
    private fun down(ms: Long): Int {
        up = false
        if (ms - upSince > longUp) return READY
        repAt = ms
        fresh = true
        return REP
    }

    fun ready(): Boolean = ready

    /** Messwert in m/s² (Achsen wie bei Android: z zeigt aus dem Bildschirm), Zeit in ms. */
    fun add(x: Double, y: Double, z: Double, ms: Long): Int {
        if (hasSample && ms - last > GAP_MS) reset()
        if (!hasSample) {
            g = Vec(x, y, z)
            steady = g
            steadySince = ms
            last = ms
            hasSample = true
            return NONE
        }
        g = g.towards(x, y, z, 1 - exp(-(ms - last) / FILTER_MS))
        last = ms
        if (g.angle(steady) > STEADY_DEG) {
            steady = g
            steadySince = ms
        }
        val calm = ms - steadySince
        val lying = g.angle(SCREEN_UP) < LYING_DEG

        if (!ready) {
            if (!lying || calm < READY_MS) return NONE
            base = g
            ready = true
            up = false
            return READY
        }
        val a = g.angle(base)
        if (!up) {
            if (a > UP_DEG) {
                up = true
                upSince = ms
                lowDeg = 180.0
            } else if (lying && calm >= SETTLE_MS) {
                base = g // Handy leicht verrutscht
            }
            return NONE
        }
        if (a < DOWN_DEG || (lying && calm >= SETTLE_MS)) return down(ms)
        // Handy stark verrutscht und unten keine Pause: am Umkehrpunkt zählen und neue Startlage übernehmen
        if (lying && a < lowDeg) {
            lowDeg = a
            low = g
        } else if (a > lowDeg + TURN_DEG) {
            base = low
            return down(ms)
        }
        return NONE
    }

    companion object {
        const val NONE = 0
        const val READY = 1
        const val REP = 2

        // ANNAHME: Startwerte, noch nicht mit vielen Personen und Handys abgeglichen.
        private const val UP_DEG = 55.0
        private const val DOWN_DEG = 25.0

        /** Rückenlage: Der Bildschirm zeigt höchstens so weit von oben weg. */
        private const val LYING_DEG = 35.0

        /** Ruhig = Lage ändert sich in dieser Zeit um weniger als STEADY_DEG. */
        private const val STEADY_DEG = 6.0
        private const val READY_MS = 1200L
        private const val SETTLE_MS = 600L

        /** Unten umgekehrt: So weit geht es vom tiefsten Punkt wieder hoch. */
        private const val TURN_DEG = 10.0

        /** ANNAHME: So lange darf es vom Aufrichten bis zum Ablegen dauern, sonst war es kein Sit-up. */
        private const val LONG_UP_MS = 5000L

        /** ANNAHME: Wird das Set so kurz nach dem Ablegen beendet, wurde das Handy weggelegt. */
        private const val PUT_DOWN_MS = 5000L
        private const val FILTER_MS = 150.0
        private const val GAP_MS = 1000L

        private val SCREEN_UP = Vec(0.0, 0.0, 1.0)
    }
}

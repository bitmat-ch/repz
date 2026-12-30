package app.liegestuetze

/**
 * Zählt Liegestütze aus Berührung (Nase) und Näherungssensor. Ohne Android-Klassen, damit prüfbar.
 * Bei langsamen Wiederholungen meldet sich der Sensor deutlich vor der Berührung. Beides gehört zum selben
 * Absenken und zählt nur einmal, egal wie viel Zeit dazwischen liegt.
 */
internal class FaceDetector {
    /** Zählen erlaubt. Der Sensor wird auch sonst verfolgt, damit das erste Absenken danach stimmt. */
    var enabled = true

    /** Mindestabstand zweier Wiederholungen in ms. */
    var minGap = 0L
    private var last = -1_000_000L
    private var touching = false
    private var near = false
    private var farSince = -1_000_000L
    private var bySensor = false // der Sensor hat dieses Absenken schon gezählt, die Berührung fehlt noch

    /** Berührung beginnt: true = Wiederholung. */
    fun touch(now: Long): Boolean {
        touching = true
        val counted = bySensor && close(now)
        bySensor = false
        return !counted && accept(now)
    }

    fun release() {
        touching = false
    }

    /** Neuer Sensorwert: true = Wiederholung. */
    fun sensor(isNear: Boolean, now: Long): Boolean {
        if (isNear == near) return false
        val before = close(now)
        near = isNear
        if (!isNear) farSince = now
        if (!isNear || before || touching) return false
        bySensor = accept(now)
        return bySensor
    }

    /** Neues Set oder Pause: alte Zustände vergessen, der Mindestabstand bleibt. */
    fun reset() {
        touching = false
        bySensor = false
    }

    /** Nah, oder nur kurz weg (Sensor flackert an der Schwelle). */
    private fun close(now: Long) = near || now - farSince < FLICKER_MS

    private fun accept(now: Long): Boolean {
        if (!enabled || now - last < minGap) return false
        last = now
        return true
    }

    private companion object {
        const val FLICKER_MS = 250
    }
}

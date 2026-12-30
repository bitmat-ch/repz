package app.liegestuetze

import android.content.Context
import android.graphics.Canvas
import android.graphics.DashPathEffect
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.view.View
import kotlin.math.max
import kotlin.math.min

/**
 * Große Tippfläche zum Zählen: abgerundete Fläche mit gestricheltem Mint-Rand, großer Zahl,
 * Untertitel und Hinweis unten. Die ganze Fläche (auch über der Zahl) ist Tippfläche.
 * In der Pause und am Ende mit durchgezogenem Rand, dazu optional ein Fortschrittsbalken.
 */
internal class CounterPadView(c: Context) : View(c) {
    private val d = c.resources.displayMetrics.density
    private val bg = Paint(Paint.ANTI_ALIAS_FLAG)
    private val border = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 2 * d
    }
    private val big = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        typeface = Ui.display(c, true)
        textAlign = Paint.Align.CENTER
    }
    private val small = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
        textSize = 16 * d * c.resources.configuration.fontScale
    }
    private val foot = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        typeface = Ui.display(c, false)
        textAlign = Paint.Align.CENTER
        textSize = 18 * d
    }
    private val ring = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 1.8f * d
    }
    private val bar = Paint(Paint.ANTI_ALIAS_FLAG)
    private val rect = RectF()
    private val shape = Path()
    private var lit = false

    /** Große Zahl. */
    var main = "0"
        set(v) {
            field = v
            update()
        }

    /** Untertitel. */
    var sub = ""
        set(v) {
            field = v
            update()
        }

    /** Hinweis unten mit Ring-Symbol. */
    var footer = ""
        set(v) {
            field = v
            invalidate()
        }

    /** Fortschrittsbalken 0..1, negativ = keiner. */
    var progress = -1f
        set(v) {
            field = v
            invalidate()
        }

    /** Geführter Modus: Höhe des Oberkörpers 0..1 als steigende und sinkende Füllung, negativ = keine. */
    var level = -1f
        set(v) {
            if (field == v) return
            field = v
            invalidate()
        }

    /** Zählen (sonst Pause oder fertig). */
    var counting = true
        set(v) {
            field = v
            invalidate()
        }

    init {
        importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_YES
    }

    private fun update() {
        contentDescription = "$main $sub"
        invalidate()
    }

    /** Kurzes Aufleuchten beim Zählen. */
    fun flash() {
        lit = true
        invalidate()
        postDelayed({
            lit = false
            invalidate()
        }, 140)
    }

    override fun onDraw(c: Canvas) {
        val w = width.toFloat()
        val h = height.toFloat()
        val sw = border.strokeWidth
        rect.set(sw, sw, w - sw, h - sw)
        val r = 32 * d

        bg.color = if (lit) Ui.ACCENT_SOFT else if (counting) Ui.PAD else Ui.SURFACE
        c.drawRoundRect(rect, r, r, bg)
        if (level >= 0) drawLevel(c, r)
        border.color = if (counting) Ui.ACCENT else Ui.LINE
        border.pathEffect = if (counting) DashPathEffect(floatArrayOf(10 * d, 7 * d), 0f) else null
        c.drawRoundRect(rect, r, r, border)

        var free = h // Unterkante des freien Bereichs für die Zahl
        if (footer.isNotEmpty()) free = drawFooter(c, w, h)
        if (progress >= 0) free = min(free, drawBar(c, w, h))

        big.textSize = min(free * 0.5f, min(170 * d, w * 1.25f / max(1, main.length)))
        big.color = if (counting) Ui.ACCENT_TEXT else Ui.TEXT
        small.color = Ui.MUTED
        val numH = -(big.ascent() + big.descent())
        val subH = if (sub.isNotEmpty()) 34 * d else 0f
        val top = (free - numH - subH) / 2f
        c.drawText(main, w / 2f, top + numH, big)
        if (sub.isNotEmpty()) c.drawText(sub, w / 2f, top + numH + 30 * d, small)
    }

    /** Füllung bis zur Höhe [level], mit kräftiger Linie an der Oberkante. */
    private fun drawLevel(c: Canvas, r: Float) {
        val line = 6 * d
        val y = rect.top + line / 2 + (rect.height() - line) * (1 - level)
        shape.rewind()
        shape.addRoundRect(rect, r, r, Path.Direction.CW)
        c.save()
        c.clipPath(shape)
        bar.color = if (lit) Ui.ACCENT else Ui.ACCENT_SOFT
        c.drawRect(rect.left, y, rect.right, rect.bottom, bar)
        bar.color = Ui.ACCENT
        c.drawRect(rect.left, y - line / 2, rect.right, y + line / 2, bar)
        c.restore()
    }

    private fun drawFooter(c: Canvas, w: Float, h: Float): Float {
        foot.color = Ui.TEXT
        val fy = h - 28 * d
        val size = foot.textSize
        val tw = foot.measureText(footer)
        val room = w - 24 * d
        if (tw > room) foot.textSize = size * room / tw // lange Hinweise bzw. große Schrift
        c.drawText(footer, w / 2f, fy, foot)
        foot.textSize = size
        val cy = fy - 40 * d
        ring.color = Ui.ACCENT_TEXT
        for (radius in intArrayOf(4, 10, 16)) c.drawCircle(w / 2f, cy, radius * d, ring)
        return cy - 22 * d
    }

    private fun drawBar(c: Canvas, w: Float, h: Float): Float {
        val x = 28 * d
        val y = h - 34 * d
        val bw = w - 56 * d
        val bh = 8 * d
        bar.color = Ui.LINE
        c.drawRoundRect(x, y, x + bw, y + bh, bh / 2, bh / 2, bar)
        bar.color = Ui.ACCENT
        c.drawRoundRect(x, y, x + bw * min(1f, progress), y + bh, bh / 2, bh / 2, bar)
        return y - 12 * d
    }
}

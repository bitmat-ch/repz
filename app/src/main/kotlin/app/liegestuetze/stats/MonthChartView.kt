package app.liegestuetze.stats

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.view.MotionEvent
import android.view.View
import app.liegestuetze.L
import app.liegestuetze.Ui
import kotlin.math.ceil
import kotlin.math.max

/**
 * Gestapelte Balken: pro Tag (Monatsansicht) oder pro Monat (Jahresansicht), jedes Segment in der Farbe seines Satzes.
 * Tippen auf einen Balken mit Werten meldet ihn an [onBarTapped].
 */
internal class MonthChartView(c: Context) : View(c) {
    var onBarTapped: (index: Int) -> Unit = {}

    private val dp = c.resources.displayMetrics.density
    private val sp = c.resources.displayMetrics.scaledDensity
    private val grid = Paint().apply { color = Ui.LINE }
    private val axis = Paint().apply { color = Ui.MUTED }
    private val label = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Ui.MUTED
        textSize = 12 * sp
    }
    private val sum = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Ui.TEXT
        textSize = 10 * sp
    }
    private val segment = Paint(Paint.ANTI_ALIAS_FLAG)
    private val highlight = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = if (Ui.dark) 0x33FFFFFF else 0x1A000000 }

    private var values = Array(30) { FloatArray(Stats.SEGMENTS) }
    private var labels: Array<String>? = null
    private var labelEvery = 2
    private var selected = -1
    private var plotLeft = 0f
    private var slot = 0f

    /** labels: Beschriftung je Balken (null = 1..n), every: nur jede n-te Beschriftung zeigen. */
    fun setValues(v: Array<FloatArray>, labels: Array<String>?, every: Int) {
        values = v
        this.labels = labels
        labelEvery = max(1, every)
        selected = -1
        invalidate()
    }

    override fun onDraw(c: Canvas) {
        val n = values.size
        if (n == 0) return
        val yMax = niceMax(values.maxOf { it.sum() })

        plotLeft = 44 * dp
        val top = 14 * dp
        val bottom = height - 24 * dp
        val right = width.toFloat()
        val plotH = bottom - top
        slot = (right - plotLeft) / n

        val fm = label.fontMetrics
        for (i in 0..5) {
            val y = bottom - plotH * i / 5
            c.drawLine(plotLeft, y, right, y, grid)
            val s = Stats.fmt(yMax * i / 5)
            c.drawText(s, plotLeft - 6 * dp - label.measureText(s), y - (fm.ascent + fm.descent) / 2, label)
        }
        c.drawLine(plotLeft, top, plotLeft, bottom, axis)
        c.drawLine(plotLeft, bottom, right, bottom, axis)
        for (i in 0 until n) {
            if ((i + 1) % labelEvery != 0) continue
            val s = labels?.get(i) ?: (i + 1).toString()
            c.drawText(s, center(i) - label.measureText(s) / 2, bottom + 4 * dp - fm.ascent, label)
        }

        val barW = slot * 0.7f
        for ((i, bar) in values.withIndex()) {
            val x = center(i)
            if (i == selected) c.drawRect(x - slot / 2, top, x + slot / 2, bottom, highlight)
            var y = bottom
            for ((k, v) in bar.withIndex()) {
                if (v <= 0) continue
                val h = plotH * v / yMax
                segment.color = segColor(k)
                c.drawRect(x - barW / 2, y - h, x + barW / 2, y, segment)
                y -= h
            }
            val t = bar.sum()
            if (t > 0 && n <= 12) {
                val s = Stats.fmt(t)
                c.drawText(s, x - sum.measureText(s) / 2, y - 3 * dp, sum)
            }
        }
    }

    private fun center(i: Int) = plotLeft + slot * (i + 0.5f)

    override fun onTouchEvent(e: MotionEvent): Boolean {
        if (e.action == MotionEvent.ACTION_DOWN) return true
        if (e.action != MotionEvent.ACTION_UP || slot <= 0) return super.onTouchEvent(e)
        val i = ((e.x - plotLeft) / slot).toInt()
        if (i in values.indices) {
            selected = if (values[i].sum() > 0) i else -1
            invalidate()
            if (selected >= 0) onBarTapped(i)
            performClick()
        }
        return true
    }

    companion object {
        /** Farben für Satz 1..5, Satz 6+, Praxis. */
        private val SEG_COLORS = longArrayOf(0xFF3DDC97, 0xFF2BB3C0, 0xFF5B8DEF, 0xFF9B7BEA, 0xFFE879B9, 0xFFF2A65A, 0xFF8A94A6)

        fun segColor(k: Int): Int = SEG_COLORS[k % SEG_COLORS.size].toInt()

        fun segName(k: Int): String =
            if (k == Stats.SEG_PRAXIS) L.t("Freies Set/Max-Check", "Open set/max check") else "Set ${k + 1}" + if (k == 5) "+" else ""

        /** Oberes Ende der Achse: fünf runde Schritte, etwas Luft über dem höchsten Balken. */
        private fun niceMax(max: Float): Float {
            if (max <= 0) return 50f
            val step = when {
                max <= 4.5f -> 1
                max <= 9 -> 2
                max <= 22 -> 5
                max <= 50 -> 10
                max <= 200 -> 20
                max <= 500 -> 50
                max <= 2000 -> 200
                max <= 5000 -> 500
                else -> 1000
            }
            return max(step * 5f, ceil(max * 1.1f / step) * step)
        }
    }
}

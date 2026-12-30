package app.liegestuetze.stats

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.view.MotionEvent
import android.view.View
import app.liegestuetze.L
import app.liegestuetze.Ui
import java.util.Calendar
import kotlin.math.max

/**
 * Monatskalender als Heatmap: eine Zelle pro Tag (Wochen ab Montag), Farbe nach Menge.
 * Tippen auf einen Tag meldet ihn an [onDayTapped] (Tagesdetails).
 */
internal class HeatmapView(c: Context) : View(c) {
    var onDayTapped: (day: Int) -> Unit = {}

    private val dp = c.resources.displayMetrics.density
    private val sp = c.resources.displayMetrics.scaledDensity
    private val cell = Paint(Paint.ANTI_ALIAS_FLAG)
    private val num = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
        textSize = 12 * sp
    }
    private val head = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
        textSize = 11 * sp
    }
    private val outline = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 2 * dp
    }
    private val r = RectF()
    private var values = FloatArray(0)
    private var offset = 0
    private var today = -1 // Tag im gezeigten Monat, -1 = anderer Monat
    private var future = Int.MAX_VALUE // ab diesem Tag gedimmt
    private var cellSize = 0f
    private var gap = 0f
    private var headH = 0f

    /** values: je Tag (Index 0 = Tag 1). */
    fun setMonth(year: Int, month1: Int, values: FloatArray) {
        this.values = values
        val first = Calendar.getInstance().apply {
            clear()
            set(year, month1 - 1, 1)
        }
        offset = (first.get(Calendar.DAY_OF_WEEK) + 5) % 7 // Montag = 0
        val now = Calendar.getInstance()
        val ahead = (year - now.get(Calendar.YEAR)) * 12 + month1 - (now.get(Calendar.MONTH) + 1) // Monate in der Zukunft
        today = if (ahead == 0) now.get(Calendar.DAY_OF_MONTH) else -1
        future = if (ahead == 0) today + 1 else if (ahead > 0) 1 else Int.MAX_VALUE
        requestLayout()
        invalidate()
    }

    override fun onMeasure(wSpec: Int, hSpec: Int) {
        val w = MeasureSpec.getSize(wSpec)
        gap = 6 * dp
        cellSize = (w - gap * 6) / 7f
        headH = 22 * dp
        val rows = max(5, (offset + values.size + 6) / 7)
        setMeasuredDimension(w, (headH + rows * cellSize + (rows - 1) * gap).toInt())
    }

    override fun onDraw(c: Canvas) {
        head.color = Ui.MUTED
        val names = if (L.en()) DAYS_EN else DAYS_DE
        for (i in 0 until 7) c.drawText(names[i], i * (cellSize + gap) + cellSize / 2, 14 * dp, head)

        val max = values.fold(0f, ::max)
        val rad = 9 * dp
        for (d in 1..values.size) {
            val idx = offset + d - 1
            val x = idx % 7 * (cellSize + gap)
            val y = headH + idx / 7 * (cellSize + gap)
            r.set(x, y, x + cellSize, y + cellSize)
            val v = values[d - 1]
            when {
                d >= future -> colors(if (Ui.dark) 0xFF12161E else 0xFFEDF0F4, if (Ui.dark) 0xFF5A6272 else 0xFFA0A8B5)
                v <= 0 -> colors((if (Ui.dark) 0xFF1E2430 else 0xFFE3E7ED).toInt(), Ui.MUTED)
                v >= max * 0.6f -> colors(Ui.ACCENT, Ui.ON_ACCENT)
                else -> colors(Ui.ACCENT_MID, (if (Ui.dark) 0xFFE8ECF2 else 0xFF06291A).toInt())
            }
            c.drawRoundRect(r, rad, rad, cell)
            if (d == today) {
                outline.color = Ui.TEXT
                r.inset(dp, dp)
                c.drawRoundRect(r, rad, rad, outline)
            }
            c.drawText(d.toString(), x + cellSize / 2, y + cellSize / 2 - (num.descent() + num.ascent()) / 2, num)
        }
    }

    private fun colors(bg: Int, fg: Int) {
        cell.color = bg
        num.color = fg
    }

    private fun colors(bg: Long, fg: Long) = colors(bg.toInt(), fg.toInt())

    override fun onTouchEvent(e: MotionEvent): Boolean {
        if (e.action == MotionEvent.ACTION_DOWN) return true
        if (e.action != MotionEvent.ACTION_UP || cellSize <= 0) return super.onTouchEvent(e)
        val col = (e.x / (cellSize + gap)).toInt()
        val row = ((e.y - headH) / (cellSize + gap)).toInt()
        if (e.y >= headH && col in 0..6) {
            val d = row * 7 + col - offset + 1
            if (d in 1..values.size) onDayTapped(d)
        }
        performClick()
        return true
    }

    private companion object {
        val DAYS_DE = arrayOf("Mo", "Di", "Mi", "Do", "Fr", "Sa", "So")
        val DAYS_EN = arrayOf("Mo", "Tu", "We", "Th", "Fr", "Sa", "Su")
    }
}

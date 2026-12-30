package app.liegestuetze

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.view.View
import kotlin.math.max
import kotlin.math.min

/** Fortschrittsring mit Zahl in der Mitte (Startseite: heute geschafft). */
internal class RingView(c: Context) : View(c) {
    private val track = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    private val arc = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
    }
    private val num = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        typeface = Ui.display(c, true)
        textAlign = Paint.Align.CENTER
    }
    private val oval = RectF()
    private var progress = 0f
    private var text = "0"

    fun set(progress: Float, text: String) {
        this.progress = progress.coerceIn(0f, 1f)
        this.text = text
        contentDescription = text
        invalidate()
    }

    override fun onDraw(c: Canvas) {
        val w = width.toFloat()
        val h = height.toFloat()
        val s = min(w, h)
        val sw = s * 0.09f
        oval.set((w - s) / 2 + sw / 2, (h - s) / 2 + sw / 2, (w + s) / 2 - sw / 2, (h + s) / 2 - sw / 2)
        track.strokeWidth = sw
        track.color = Ui.LINE
        arc.strokeWidth = sw
        arc.color = Ui.ACCENT
        c.drawArc(oval, 0f, 360f, false, track)
        if (progress > 0) c.drawArc(oval, -90f, 360f * progress, false, arc)
        num.color = Ui.TEXT
        num.textSize = min(s * 0.3f, s * 0.75f / max(1, text.length) * 1.6f)
        c.drawText(text, w / 2f, h / 2f - (num.descent() + num.ascent()) / 2f, num)
    }
}

package app.liegestuetze.stats;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.view.MotionEvent;
import android.view.View;

/**
 * Gestapelte Balken: pro Tag (Monatsansicht) oder pro Monat (Jahresansicht),
 * jedes Segment in der Farbe seines Satzes.
 */
public class MonthChartView extends View {

    public interface OnBarTapListener { void onBarTapped(int index, float[] segments); }

    /** Farben für Satz 1..5, Satz 6+, Praxis. */
    public static final int[] SEG_COLORS = {0xFF3DDC97, 0xFF2BB3C0, 0xFF5B8DEF, 0xFF9B7BEA, 0xFFE879B9, 0xFFF2A65A, 0xFF8A94A6};
    public static String segName(int k) {
        if (k == Stats.SEG_PRAXIS) return app.liegestuetze.L.t("Freies Set/Max-Check", "Open set/max check");
        return app.liegestuetze.L.t("Set ", "Set ") + (k + 1) + (k == 5 ? "+" : "");
    }

    private float[][] values = new float[30][Stats.SEGMENTS];
    private String[] xLabels;
    private int labelEvery = 2;
    private int selected = -1;
    private OnBarTapListener listener;

    private final Paint grid = new Paint(), axis = new Paint(), label = new Paint(Paint.ANTI_ALIAS_FLAG),
            seg = new Paint(Paint.ANTI_ALIAS_FLAG), sel = new Paint(Paint.ANTI_ALIAS_FLAG),
            top = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final float dp;
    private float left, slot;

    public MonthChartView(Context ctx) {
        super(ctx);
        dp = ctx.getResources().getDisplayMetrics().density;
        grid.setColor(app.liegestuetze.Ui.LINE);
        axis.setColor(app.liegestuetze.Ui.MUTED);
        label.setColor(app.liegestuetze.Ui.MUTED);
        label.setTextSize(12 * ctx.getResources().getDisplayMetrics().scaledDensity);
        top.setColor(app.liegestuetze.Ui.TEXT);
        top.setTextSize(10 * ctx.getResources().getDisplayMetrics().scaledDensity);
        sel.setColor(app.liegestuetze.Ui.dark ? 0x33FFFFFF : 0x1A000000);
    }

    /** labels: Beschriftung je Balken (null = 1..n), every: nur jede n-te Beschriftung zeigen. */
    public void setValues(float[][] v, String[] labels, int every) {
        values = v;
        xLabels = labels;
        labelEvery = Math.max(1, every);
        selected = -1;
        invalidate();
    }

    public void setOnBarTapListener(OnBarTapListener l) { listener = l; }

    static float total(float[] s) {
        float t = 0;
        for (float x : s) t += x;
        return t;
    }

    static float niceMax(float max) {
        if (max <= 0) return 50;
        float step = max <= 4.5f ? 1 : max <= 9 ? 2 : max <= 22 ? 5 : max <= 50 ? 10 : max <= 200 ? 20 : max <= 500 ? 50 : max <= 2000 ? 200 : max <= 5000 ? 500 : 1000;
        return Math.max(step * 5, (float) Math.ceil(max * 1.1f / step) * step);
    }

    @Override
    protected void onDraw(Canvas c) {
        int n = values.length;
        if (n == 0) return;
        float max = 0;
        for (float[] v : values) max = Math.max(max, total(v));
        float yMax = niceMax(max);

        left = 44 * dp;
        float topY = 14 * dp, bottom = getHeight() - 24 * dp, right = getWidth();
        float plotH = bottom - topY;
        slot = (right - left) / n;

        Paint.FontMetrics fm = label.getFontMetrics();
        for (int i = 0; i <= 5; i++) {
            float v = yMax * i / 5, y = bottom - plotH * i / 5;
            c.drawLine(left, y, right, y, grid);
            String s = Stats.fmt(v);
            c.drawText(s, left - 6 * dp - label.measureText(s), y - (fm.ascent + fm.descent) / 2, label);
        }
        c.drawLine(left, topY, left, bottom, axis);
        c.drawLine(left, bottom, right, bottom, axis);
        for (int i = 0; i < n; i++) {
            if ((i + 1) % labelEvery != 0 && labelEvery > 1) continue;
            String s = xLabels != null ? xLabels[i] : String.valueOf(i + 1);
            c.drawText(s, left + slot * (i + 0.5f) - label.measureText(s) / 2, bottom + 4 * dp - fm.ascent, label);
        }

        float barW = slot * 0.7f;
        RectF r = new RectF();
        for (int i = 0; i < n; i++) {
            float x = left + slot * (i + 0.5f);
            if (i == selected) c.drawRect(x - slot / 2, topY, x + slot / 2, bottom, sel);
            float y = bottom;
            for (int k = 0; k < values[i].length; k++) {
                float v = values[i][k];
                if (v <= 0) continue;
                float h = plotH * v / yMax;
                r.set(x - barW / 2, y - h, x + barW / 2, y);
                seg.setColor(SEG_COLORS[k % SEG_COLORS.length]);
                c.drawRect(r, seg);
                y -= h;
            }
            float t = total(values[i]);
            if (t > 0 && n <= 12) {
                String s = Stats.fmt(t);
                c.drawText(s, x - top.measureText(s) / 2, y - 3 * dp, top);
            }
        }
    }

    @Override
    public boolean onTouchEvent(MotionEvent e) {
        if (e.getAction() == MotionEvent.ACTION_DOWN) return true;
        if (e.getAction() == MotionEvent.ACTION_UP && slot > 0) {
            int i = (int) ((e.getX() - left) / slot);
            if (i >= 0 && i < values.length) {
                selected = total(values[i]) > 0 ? i : -1;
                invalidate();
                if (listener != null) listener.onBarTapped(i, values[i]);
                performClick();
            }
            return true;
        }
        return super.onTouchEvent(e);
    }

    @Override
    public boolean performClick() { return super.performClick(); }
}

package app.liegestuetze;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.DashPathEffect;
import android.graphics.Paint;
import android.graphics.RectF;
import android.view.View;

/**
 * Große Tippfläche zum Zählen: abgerundete Fläche mit gestricheltem Mint-Rand, großer Zahl,
 * Untertitel und Hinweis unten. Die ganze Fläche (auch über der Zahl) ist Tippfläche.
 * Im Pausenmodus mit durchgezogenem Rand und Fortschrittsbalken.
 */
public class CounterPadView extends View {
    public static final int COUNT = 0, REST = 1, DONE = 2;

    private final Paint bg = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint border = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint big = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint small = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint foot = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint ring = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint bar = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF rect = new RectF();
    private final float d;
    private String main = "0";
    private String sub = "";
    private String footer = "";
    private float progress = -1f; // <0 = kein Balken
    private int mode = COUNT;
    private boolean pressed;

    public CounterPadView(Context c) {
        super(c);
        d = c.getResources().getDisplayMetrics().density;
        border.setStyle(Paint.Style.STROKE);
        border.setStrokeWidth(2 * d);
        big.setTypeface(Ui.display(c, true));
        big.setTextAlign(Paint.Align.CENTER);
        small.setTextAlign(Paint.Align.CENTER);
        small.setTextSize(16 * d * c.getResources().getConfiguration().fontScale);
        foot.setTypeface(Ui.display(c, false));
        foot.setTextAlign(Paint.Align.CENTER);
        foot.setTextSize(18 * d);
        ring.setStyle(Paint.Style.STROKE);
        ring.setStrokeWidth(1.8f * d);
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_YES);
    }

    public void setMain(String s) { main = s; updateDescription(); invalidate(); }
    public void setSub(String s) { sub = s == null ? "" : s; updateDescription(); invalidate(); }
    public void setFooter(String s) { footer = s == null ? "" : s; invalidate(); }
    public void setProgress(float p) { progress = p; invalidate(); }
    public void setMode(int m) { mode = m; invalidate(); }

    private void updateDescription() { setContentDescription(main + " " + sub); }

    /** Kurzes Aufleuchten beim Zählen. */
    public void flash() {
        pressed = true;
        invalidate();
        postDelayed(new Runnable() {
            @Override public void run() { pressed = false; invalidate(); }
        }, 140);
    }

    @Override protected void onDraw(Canvas c) {
        float w = getWidth(), h = getHeight();
        float sw = border.getStrokeWidth();
        rect.set(sw, sw, w - sw, h - sw);
        float r = 32 * d;
        boolean counting = mode == COUNT;

        bg.setColor(pressed ? Ui.ACCENT_SOFT : (counting ? Ui.PAD : Ui.SURFACE));
        c.drawRoundRect(rect, r, r, bg);
        if (counting) {
            border.setColor(Ui.ACCENT);
            border.setPathEffect(new DashPathEffect(new float[]{10 * d, 7 * d}, 0));
        } else {
            border.setColor(Ui.LINE);
            border.setPathEffect(null);
        }
        c.drawRoundRect(rect, r, r, border);

        // Hinweis unten mit Ring-Symbol
        float footerTop = h;
        if (footer.length() > 0) {
            foot.setColor(Ui.TEXT);
            float fy = h - 28 * d;
            float size = foot.getTextSize(), tw = foot.measureText(footer), room = w - 24 * d;
            if (tw > room) foot.setTextSize(size * room / tw); // lange Hinweise bzw. große Schrift
            c.drawText(footer, w / 2f, fy, foot);
            foot.setTextSize(size);
            float cy = fy - 40 * d, cx = w / 2f;
            ring.setColor(Ui.ACCENT_TEXT);
            c.drawCircle(cx, cy, 4 * d, ring);
            c.drawCircle(cx, cy, 10 * d, ring);
            c.drawCircle(cx, cy, 16 * d, ring);
            footerTop = cy - 22 * d;
        }

        // Fortschrittsbalken (Pause)
        if (progress >= 0) {
            float bx = 28 * d, by = h - 34 * d, bw = w - 56 * d, bh = 8 * d;
            bar.setColor(Ui.LINE);
            c.drawRoundRect(new RectF(bx, by, bx + bw, by + bh), bh / 2, bh / 2, bar);
            bar.setColor(Ui.ACCENT);
            c.drawRoundRect(new RectF(bx, by, bx + bw * Math.min(1f, progress), by + bh), bh / 2, bh / 2, bar);
            footerTop = Math.min(footerTop, by - 12 * d);
        }

        // Zahl und Untertitel mittig im freien Bereich
        float area = footerTop;
        float len = Math.max(1, main.length());
        big.setTextSize(Math.min(area * 0.5f, Math.min(170 * d, w * 1.25f / len)));
        big.setColor(counting ? Ui.ACCENT_TEXT : Ui.TEXT);
        small.setColor(Ui.MUTED);
        float numH = -(big.ascent() + big.descent());
        float subH = sub.length() > 0 ? 34 * d : 0;
        float top = (area - numH - subH) / 2f;
        c.drawText(main, w / 2f, top + numH, big);
        if (sub.length() > 0) c.drawText(sub, w / 2f, top + numH + 30 * d, small);
    }
}

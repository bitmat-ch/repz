package app.liegestuetze.stats;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.util.Calendar;
import java.util.List;

import app.liegestuetze.L;
import app.liegestuetze.Ui;
import app.liegestuetze.data.Exercise;
import app.liegestuetze.data.Session;
import app.liegestuetze.data.SessionRepository;
import app.liegestuetze.data.Settings;

/**
 * Logbuch: Monat als Kalender-Heatmap (Tag antippen = Details) und Balken nach Sets,
 * oder Jahr mit Balken pro Monat. Wiederholungen oder Kalorien, je Übung.
 */
public class StatsActivity extends Activity implements SessionRepository.Listener {

    private static final String[] MONTHS_DE = {"Januar", "Februar", "März", "April", "Mai", "Juni", "Juli",
            "August", "September", "Oktober", "November", "Dezember"};
    private static final String[] MONTHS_EN = {"January", "February", "March", "April", "May", "June", "July",
            "August", "September", "October", "November", "December"};
    private static final String[] MONTHS_SHORT = {"J", "F", "M", "A", "M", "J", "J", "A", "S", "O", "N", "D"};

    private int year, month1;
    private boolean calories, yearView;
    private String exercise;
    private TextView periodLabel, tabMonth, tabYear, tabReps, tabCalories;
    private TextView[] exTabs;
    private TextView sumValue, sumLabel, daysValue, daysLabel, timeValue, info, chartTitle, bestLabel, bestValue;
    private LinearLayout legend, heatCard, bestCard;
    private HeatmapView heatmap;
    private MonthChartView chart;
    private float[][] lastValues = new float[0][0];

    private static String[] months() { return L.en() ? MONTHS_EN : MONTHS_DE; }

    @Override
    protected void onCreate(Bundle b) {
        Ui.init(this);
        super.onCreate(b);
        Calendar now = Calendar.getInstance();
        year = now.get(Calendar.YEAR);
        month1 = now.get(Calendar.MONTH) + 1;
        exercise = new Settings(this).exercise();

        LinearLayout page = Ui.vertical(this);
        page.addView(Ui.topBar(this, L.t("Logbuch", "Logbook")));
        ScrollView scroll = new ScrollView(this);
        LinearLayout root = Ui.vertical(this);
        int pad = Ui.dp(this, 20);
        root.setPadding(pad, Ui.dp(this, 8), pad, Ui.dp(this, 24));
        scroll.addView(root);
        page.addView(scroll, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1));

        // Übung und Ansicht
        LinearLayout exG = Ui.pillGroup(this);
        String[] all = Exercise.all();
        exTabs = new TextView[all.length];
        for (int i = 0; i < all.length; i++) {
            final String ex = all[i];
            exTabs[i] = Ui.pill(this, Exercise.shortName(ex));
            exTabs[i].setContentDescription(Exercise.name(ex));
            exTabs[i].setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) { exercise = ex; refresh(); }
            });
            exG.addView(exTabs[i], new LinearLayout.LayoutParams(0, Ui.dp(this, 38), 1));
        }
        root.addView(exG);
        LinearLayout r1 = Ui.horizontal(this);
        r1.addView(new View(this), Ui.weight(1));
        LinearLayout viewG = Ui.pillGroup(this);
        tabMonth = pill(viewG, L.t("Monat", "Month"), new View.OnClickListener() {
            @Override public void onClick(View v) { yearView = false; refresh(); }
        });
        tabYear = pill(viewG, L.t("Jahr", "Year"), new View.OnClickListener() {
            @Override public void onClick(View v) { yearView = true; refresh(); }
        });
        r1.addView(viewG);
        root.addView(r1, Ui.fillWidth(this, 0, 10));

        // Zeitraum
        LinearLayout bar = Ui.horizontal(this);
        bar.addView(arrow("‹", -1, L.t("Zurück", "Previous")));
        periodLabel = Ui.title(this, "", 18, Ui.TEXT);
        periodLabel.setTypeface(Ui.display(this, false));
        periodLabel.setGravity(Gravity.CENTER);
        bar.addView(periodLabel, Ui.weight(1));
        bar.addView(arrow("›", +1, L.t("Weiter", "Next")));
        root.addView(bar, Ui.fillWidth(this, 0, 14));

        // Kennzahlen
        LinearLayout tiles = Ui.horizontal(this);
        TextView[] t1 = tile(tiles, true);
        sumValue = t1[0]; sumLabel = t1[1];
        TextView[] t2 = tile(tiles, true);
        daysValue = t2[0]; daysLabel = t2[1];
        TextView[] t3 = tile(tiles, false);
        timeValue = t3[0];
        t3[1].setText(L.t("Trainingszeit", "Training time"));
        root.addView(tiles, Ui.fillWidth(this, 0, 14));

        // Heatmap (nur Monat)
        heatCard = Ui.card(this);
        heatmap = new HeatmapView(this);
        heatmap.setOnDayTapListener(new HeatmapView.OnDayTapListener() {
            @Override public void onDayTapped(int day) { openDay(day); }
        });
        heatCard.addView(heatmap);
        TextView heatHint = Ui.text(this, L.t("Tag antippen für Details", "Tap a day for details"), 12, Ui.MUTED, false);
        heatHint.setGravity(Gravity.CENTER);
        heatCard.addView(heatHint, Ui.fillWidth(this, 0, 10));
        root.addView(heatCard, Ui.fillWidth(this, 0, 12));

        // Bester Tag
        bestCard = Ui.horizontal(this);
        bestCard.setBackground(Ui.rounded(this, Ui.SURFACE, 20));
        bestCard.setPadding(Ui.dp(this, 16), Ui.dp(this, 12), Ui.dp(this, 16), Ui.dp(this, 12));
        LinearLayout bl = Ui.vertical(this);
        bl.addView(Ui.text(this, L.t("Bester Tag", "Best day"), 12, Ui.MUTED, false));
        bestLabel = Ui.text(this, "", 15, Ui.TEXT, true);
        bl.addView(bestLabel);
        bestCard.addView(bl, Ui.weight(1));
        bestValue = Ui.title(this, "", 24, Ui.ACCENT_TEXT);
        bestCard.addView(bestValue);
        root.addView(bestCard, Ui.fillWidth(this, 0, 10));

        // Balken nach Sets
        LinearLayout chartCard = Ui.card(this);
        LinearLayout chartHead = Ui.horizontal(this);
        chartTitle = Ui.text(this, "", 13, Ui.MUTED, false);
        chartHead.addView(chartTitle, Ui.weight(1));
        LinearLayout unitG = Ui.pillGroup(this);
        unitG.setBackground(Ui.rounded(this, Ui.BG, 20));
        tabReps = pill(unitG, L.t("Wdh.", "Reps"), new View.OnClickListener() {
            @Override public void onClick(View v) { calories = false; refresh(); }
        });
        tabCalories = pill(unitG, "kcal", new View.OnClickListener() {
            @Override public void onClick(View v) { calories = true; refresh(); }
        });
        chartHead.addView(unitG);
        chartCard.addView(chartHead);
        chart = new MonthChartView(this);
        chart.setOnBarTapListener(new MonthChartView.OnBarTapListener() {
            @Override public void onBarTapped(int i, float[] seg) {
                if (MonthChartView.total(seg) <= 0) return;
                if (yearView) { month1 = i + 1; yearView = false; refresh(); }
                else openDay(i + 1);
            }
        });
        chartCard.addView(chart, Ui.fillWidth(this, 220, 10));
        HorizontalScrollView ls = new HorizontalScrollView(this);
        ls.setHorizontalScrollBarEnabled(false);
        legend = Ui.horizontal(this);
        legend.setPadding(0, Ui.dp(this, 10), 0, 0);
        ls.addView(legend);
        chartCard.addView(ls);
        root.addView(chartCard, Ui.fillWidth(this, 0, 12));

        info = Ui.text(this, "", 13, Ui.MUTED, false);
        info.setPadding(Ui.dp(this, 4), Ui.dp(this, 12), Ui.dp(this, 4), 0);
        root.addView(info);

        setContentView(page);
        refresh();
    }

    @Override protected void onStart() { super.onStart(); SessionRepository.get(this).addListener(this); refresh(); }
    @Override protected void onStop() { SessionRepository.get(this).removeListener(this); super.onStop(); }
    @Override public void onChanged() {
        runOnUiThread(new Runnable() { @Override public void run() { refresh(); } });
    }

    private void openDay(int day) {
        Intent i = new Intent(this, DayActivity.class);
        i.putExtra(DayActivity.EXTRA_DAY, year * 10000 + month1 * 100 + day);
        i.putExtra(DayActivity.EXTRA_EXERCISE, exercise);
        startActivity(i);
    }

    private float factor() { return calories ? Exercise.kcal(exercise) : Exercise.timed(exercise) ? 1 / 60f : 1f; } // Planks in Minuten

    private void refresh() {
        List<Session> sessions = Exercise.filter(SessionRepository.get(this).getSessions(), exercise);
        String[] all = Exercise.all();
        for (int i = 0; i < all.length; i++) Ui.stylePill(this, exTabs[i], all[i].equals(exercise));
        Ui.stylePill(this, tabMonth, !yearView);
        Ui.stylePill(this, tabYear, yearView);
        boolean timed = Exercise.timed(exercise);
        tabReps.setText(timed ? "min" : L.t("Wdh.", "Reps"));
        Ui.stylePill(this, tabReps, !calories);
        Ui.stylePill(this, tabCalories, calories);

        if (yearView) {
            periodLabel.setText(String.valueOf(year));
            lastValues = Stats.yearStacked(sessions, year, factor());
            chart.setValues(lastValues, MONTHS_SHORT, 1);
            chartTitle.setText(L.t("Pro Monat, nach Sets", "Per month, by set"));
        } else {
            periodLabel.setText(months()[month1 - 1] + " " + year);
            lastValues = Stats.monthStacked(sessions, year, month1, factor());
            chart.setValues(lastValues, null, 5);
            chartTitle.setText(L.t("Pro Tag, nach Sets", "Per day, by set"));
            heatmap.setMonth(year, month1, Stats.monthValues(sessions, year, month1, factor()));
        }
        heatCard.setVisibility(yearView ? View.GONE : View.VISIBLE);

        float sum = Stats.sum(lastValues);
        sumValue.setText(Stats.fmt(Math.round(sum * 10) / 10f));
        sumLabel.setText(calories ? "kcal" : timed ? L.t("Minuten", "Minutes") : L.t("Wiederholungen", "Reps"));
        int active = 0, best = -1;
        float bestV = 0;
        for (int i = 0; i < lastValues.length; i++) {
            float t = MonthChartView.total(lastValues[i]);
            if (t > 0) active++;
            if (t > bestV) { bestV = t; best = i; }
        }
        daysValue.setText(String.valueOf(active));
        daysLabel.setText(yearView ? L.t("Monate aktiv", "Active months") : L.t("Tage aktiv", "Active days"));
        timeValue.setText(hm(periodTime(sessions)));

        if (best >= 0) {
            bestCard.setVisibility(View.VISIBLE);
            bestLabel.setText(yearView ? months()[best] + " " + year : dayLabel(year, month1, best + 1));
            bestValue.setText(Stats.fmt(Math.round(bestV * 10) / 10f));
        } else {
            bestCard.setVisibility(View.GONE);
        }
        info.setText(timeLine(sessions));
        buildLegend();
    }

    static String dayLabel(int y, int m, int d) {
        Calendar c = Calendar.getInstance();
        c.clear();
        c.set(y, m - 1, d);
        String[] wd = L.en() ? new String[]{"Sun", "Mon", "Tue", "Wed", "Thu", "Fri", "Sat"}
                : new String[]{"So", "Mo", "Di", "Mi", "Do", "Fr", "Sa"};
        String w = wd[c.get(Calendar.DAY_OF_WEEK) - 1];
        return L.en() ? w + " " + m + "/" + d : w + " " + d + "." + m + ".";
    }

    /** Trainingszeit (inkl. Pausen) im gewählten Monat bzw. Jahr. */
    private long periodTime(List<Session> sessions) {
        long t = 0;
        for (Session s : sessions) {
            int k = Stats.dayKey(s.startedAt);
            if (k / 10000 != year) continue;
            if (yearView || (k / 100) % 100 == month1) t += s.durationMs();
        }
        return t;
    }

    /** Trainingszeit gesamt und Schnitt pro Wiederholung. */
    private String timeLine(List<Session> sessions) {
        long all = 0, repSum = 0;
        int repN = 0;
        for (Session s : sessions) {
            all += s.durationMs();
            for (long r : s.repDurations()) { repSum += r; repN++; }
        }
        String line = L.t("Trainingszeit gesamt: ", "Total training time: ") + hm(all);
        if (repN > 0) line += String.format(L.locale(), L.t("  ·  Ø %.1f s pro Wiederholung", "  ·  Ø %.1f s per rep"), repSum / 1000.0 / repN);
        return line;
    }

    private static String hm(long ms) {
        long m = Math.round(ms / 60000.0);
        return m >= 60 ? (m / 60) + " h " + (m % 60) + " min" : m + " min";
    }

    private void buildLegend() {
        legend.removeAllViews();
        boolean[] used = new boolean[Stats.SEGMENTS];
        for (float[] row : lastValues) for (int k = 0; k < row.length; k++) if (row[k] > 0) used[k] = true;
        for (int k = 0; k < Stats.SEGMENTS; k++) {
            if (!used[k]) continue;
            View sw = new View(this);
            sw.setBackground(Ui.rounded(this, MonthChartView.SEG_COLORS[k], 3));
            LinearLayout.LayoutParams sl = new LinearLayout.LayoutParams(Ui.dp(this, 10), Ui.dp(this, 10));
            sl.rightMargin = Ui.dp(this, 5);
            legend.addView(sw, sl);
            TextView t = Ui.text(this, MonthChartView.segName(k), 12, Ui.MUTED, false);
            t.setPadding(0, 0, Ui.dp(this, 12), 0);
            legend.addView(t);
        }
    }

    private TextView[] tile(LinearLayout row, boolean gapRight) {
        LinearLayout t = Ui.vertical(this);
        t.setBackground(Ui.rounded(this, Ui.SURFACE, 18));
        t.setPadding(Ui.dp(this, 14), Ui.dp(this, 12), Ui.dp(this, 10), Ui.dp(this, 12));
        TextView v = Ui.title(this, "", 20, Ui.TEXT);
        v.setSingleLine(true);
        TextView l = Ui.text(this, "", 12, Ui.MUTED, false);
        t.addView(v);
        t.addView(l);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1);
        if (gapRight) lp.rightMargin = Ui.dp(this, 8);
        row.addView(t, lp);
        return new TextView[]{v, l};
    }

    private TextView arrow(String s, final int delta, String desc) {
        TextView t = Ui.roundButton(this, s, desc);
        t.setTextSize(24);
        t.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                if (yearView) {
                    year += delta;
                } else {
                    month1 += delta;
                    if (month1 < 1) { month1 = 12; year--; }
                    if (month1 > 12) { month1 = 1; year++; }
                }
                refresh();
            }
        });
        return t;
    }

    private TextView pill(LinearLayout group, String s, View.OnClickListener l) {
        TextView t = Ui.pill(this, s);
        t.setOnClickListener(l);
        group.addView(t, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, Ui.dp(this, 38)));
        return t;
    }
}

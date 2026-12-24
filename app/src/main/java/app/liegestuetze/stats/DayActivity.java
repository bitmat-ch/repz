package app.liegestuetze.stats;

import android.app.Activity;
import android.os.Bundle;
import android.view.Gravity;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.Date;
import java.util.List;

import app.liegestuetze.L;
import app.liegestuetze.Ui;
import app.liegestuetze.WorkoutActivity;
import app.liegestuetze.data.Exercise;
import app.liegestuetze.data.Plan;
import app.liegestuetze.data.PlanStore;
import app.liegestuetze.data.Session;
import app.liegestuetze.data.SessionRepository;

/** Tagesdetails aus dem Logbuch: alle Sessions, freien Sets und Max-Checks eines Tages. */
public class DayActivity extends Activity {
    public static final String EXTRA_DAY = "day";          // yyyymmdd
    public static final String EXTRA_EXERCISE = "exercise";

    @Override protected void onCreate(Bundle b) {
        Ui.init(this);
        super.onCreate(b);
        int key = getIntent().getIntExtra(EXTRA_DAY, Stats.dayKey(System.currentTimeMillis()));
        String ex = getIntent().getStringExtra(EXTRA_EXERCISE);
        if (ex == null) ex = Exercise.PUSHUP;
        int y = key / 10000, m = (key / 100) % 100, d = key % 100;

        List<Session> day = new ArrayList<Session>();
        for (Session s : Exercise.filter(SessionRepository.get(this).getSessions(), ex)) {
            if (Stats.dayKey(s.startedAt) == key && s.total() > 0) day.add(s);
        }
        Collections.sort(day, new Comparator<Session>() {
            @Override public int compare(Session a, Session c) { return Long.compare(a.startedAt, c.startedAt); }
        });

        LinearLayout page = Ui.vertical(this);
        page.addView(Ui.topBar(this, StatsActivity.dayLabel(y, m, d) + (L.en() ? " " + y : y)));
        ScrollView scroll = new ScrollView(this);
        LinearLayout root = Ui.vertical(this);
        int pad = Ui.dp(this, 20);
        root.setPadding(pad, Ui.dp(this, 8), pad, Ui.dp(this, 24));
        scroll.addView(root);
        page.addView(scroll, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1));

        int total = 0;
        long time = 0;
        for (Session s : day) { total += s.total(); time += s.durationMs(); }

        // Tagessumme
        LinearLayout sum = Ui.horizontal(this);
        TextView big = Ui.title(this, Exercise.value(ex, total), Exercise.timed(ex) ? 32 : 44, Ui.ACCENT_TEXT);
        sum.addView(big);
        LinearLayout st = Ui.vertical(this);
        st.setPadding(Ui.dp(this, 14), 0, 0, 0);
        st.addView(Ui.text(this, Exercise.name(ex), 15, Ui.TEXT, true));
        String kcal = Stats.fmt(Math.round(total * Exercise.kcal(ex) * 10) / 10f) + " kcal";
        st.addView(Ui.text(this, day.size() + (day.size() == 1 ? L.t(" Eintrag", " entry") : L.t(" Einträge", " entries"))
                + "  ·  " + kcal + (time > 0 ? "  ·  " + WorkoutActivity.duration(time) : ""), 13, Ui.MUTED, false));
        sum.addView(st, Ui.weight(1));
        root.addView(sum);

        if (day.isEmpty()) {
            TextView none = Ui.text(this, L.t("An diesem Tag gibt es keine Einträge.", "No entries on this day."), 15, Ui.MUTED, false);
            none.setPadding(0, Ui.dp(this, 24), 0, 0);
            root.addView(none);
        }

        SimpleDateFormat hm = new SimpleDateFormat(L.en() ? "h:mm a" : "HH:mm", L.locale());
        PlanStore store = PlanStore.get(this);
        for (Session s : day) root.addView(card(s, ex, hm, store), Ui.fillWidth(this, 0, 14));

        setContentView(page);
    }

    private LinearLayout card(Session s, String ex, SimpleDateFormat hm, PlanStore store) {
        LinearLayout c = Ui.card(this);
        boolean training = Session.TRAINING.equals(s.type);

        // Kopf: Uhrzeit, Art, Summe
        LinearLayout head = Ui.horizontal(this);
        LinearLayout ht = Ui.vertical(this);
        ht.addView(Ui.text(this, hm.format(new Date(s.startedAt)), 12, Ui.MUTED, false));
        ht.addView(Ui.title(this, typeName(s, ex, store), 17, Ui.TEXT));
        head.addView(ht, Ui.weight(1));
        head.addView(Ui.title(this, Exercise.value(ex, s.total()), Exercise.timed(ex) ? 20 : 26, Ui.ACCENT_TEXT));
        c.addView(head);

        // Sets als Chips (mit Ziel darunter)
        LinearLayout chips = Ui.horizontal(this);
        int n = s.sets.length;
        for (int i = 0; i < n; i++) {
            boolean hasTarget = training && i < s.targets.length && s.targets[i] > 0;
            boolean met = !hasTarget || s.sets[i] >= s.targets[i];
            LinearLayout chip = Ui.vertical(this);
            chip.setGravity(Gravity.CENTER);
            chip.setBackground(Ui.rounded(this, met ? Ui.ACCENT_SOFT : Ui.WARN_SOFT, 12));
            chip.setPadding(0, Ui.dp(this, 6), 0, Ui.dp(this, 6));
            TextView v = Ui.title(this, Exercise.timed(ex) ? Exercise.clock(s.sets[i]) : String.valueOf(s.sets[i]), 16, met ? Ui.ACCENT_TEXT : Ui.WARN);
            v.setGravity(Gravity.CENTER);
            chip.addView(v);
            if (hasTarget) {
                TextView t = Ui.text(this, L.t("Ziel ", "goal ") + (Exercise.timed(ex) ? Exercise.clock(s.targets[i]) : String.valueOf(s.targets[i])), 10, Ui.MUTED, false);
                t.setGravity(Gravity.CENTER);
                chip.addView(t);
            }
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1);
            lp.leftMargin = lp.rightMargin = Ui.dp(this, 3);
            chips.addView(chip, lp);
        }
        if (n > 0 && n <= 8) c.addView(chips, Ui.fillWidth(this, 0, 12));
        else if (n > 8) {
            StringBuilder sb = new StringBuilder();
            for (int v : s.sets) sb.append(Exercise.timed(ex) ? Exercise.clock(v) : String.valueOf(v)).append("  ");
            c.addView(Ui.text(this, sb.toString().trim(), 15, Ui.TEXT, false), Ui.fillWidth(this, 0, 12));
        }

        // Zeiten pro Set
        StringBuilder times = new StringBuilder();
        int k = Exercise.timed(ex) ? 0 : Math.min(n, Math.min(s.setStart.length, s.setEnd.length));
        for (int i = 0; i < k; i++) {
            if (s.setEnd[i] <= s.setStart[i]) continue;
            if (times.length() > 0) times.append("\n");
            times.append(L.t("Set ", "Set ")).append(i + 1).append(": ").append(s.sets[i])
                    .append(L.t(" in ", " in ")).append(WorkoutActivity.duration(s.setEnd[i] - s.setStart[i]));
            if (i < s.repTimes.length && s.repTimes[i].length > 1) {
                long span = s.repTimes[i][s.repTimes[i].length - 1] - s.setStart[i];
                times.append(String.format(L.locale(), L.t("  ·  Ø %.1f s/Wdh.", "  ·  Ø %.1f s/rep"), span / 1000.0 / s.repTimes[i].length));
            }
        }
        if (times.length() > 0) c.addView(Ui.text(this, times.toString(), 13, Ui.TEXT, false), Ui.fillWidth(this, 0, 12));
        if (s.durationMs() > 0) c.addView(Ui.text(this, WorkoutActivity.metricsText(s), 12, Ui.MUTED, false), Ui.fillWidth(this, 0, 8));
        if (training) {
            boolean all = s.allTargetsMet();
            c.addView(Ui.text(this, all ? L.t("Alle Ziele erreicht", "All goals reached") : L.t("Nicht alle Ziele erreicht", "Not all goals reached"),
                    12, all ? Ui.ACCENT_TEXT : Ui.WARN, true), Ui.fillWidth(this, 0, 6));
        }
        return c;
    }

    private String typeName(Session s, String ex, PlanStore store) {
        if (Session.PRAXIS.equals(s.type)) return L.t("Freies Set", "Open set");
        if (Session.TEST.equals(s.type)) return L.t("Max-Check", "Max check");
        if (s.planName != null) return L.t("Session", "Session") + " · " + s.planName;
        Plan p = s.planId == null ? null : store.find(ex, s.planId);
        return L.t("Session", "Session") + (p != null ? " · " + p.name : "");
    }
}

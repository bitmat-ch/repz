package app.liegestuetze;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.util.Calendar;
import java.util.List;
import java.util.Map;

import app.liegestuetze.data.Exercise;
import app.liegestuetze.data.Goals;
import app.liegestuetze.data.Plan;
import app.liegestuetze.data.Session;
import app.liegestuetze.data.SessionRepository;
import app.liegestuetze.data.Settings;
import app.liegestuetze.reminder.ReminderDialog;
import app.liegestuetze.reminder.ReminderSettings;
import app.liegestuetze.stats.Stats;
import app.liegestuetze.stats.StatsActivity;

/** Startseite: heute (Ring), Peak/Ø/Gesamt, Ziele, Woche, Session starten und Kacheln. */
public class MainActivity extends Activity {
    private Settings settings;
    private TextView[] tabs;
    private TextView bell, todayLine, statsLine, totalLine, goalView, startSub;
    private TextView tileLogSub, tileLevelSub, tileMaxSub;
    private RingView ring;
    private LinearLayout week;

    @Override protected void onCreate(Bundle b) {
        Ui.init(this);
        super.onCreate(b);
        settings = new Settings(this);

        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        LinearLayout root = Ui.vertical(this);
        int pad = Ui.dp(this, 20);
        root.setPadding(pad, Ui.dp(this, 18), pad, Ui.dp(this, 24));
        scroll.addView(root);

        // Kopf: Name, Erinnerung, Einstellungen
        LinearLayout top = Ui.horizontal(this);
        top.addView(Ui.title(this, "repz", 24, Ui.TEXT), Ui.weight(1));
        bell = Ui.roundButton(this, "◔", L.t("Erinnerung", "Reminder"));
        bell.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                ReminderDialog.show(MainActivity.this, new Runnable() {
                    @Override public void run() { refresh(); }
                });
            }
        });
        LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(Ui.dp(this, 44), Ui.dp(this, 44));
        blp.leftMargin = Ui.dp(this, 8);
        top.addView(bell, blp);
        TextView gear = Ui.roundButton(this, "⚙", L.t("Einstellungen", "Settings"));
        gear.setOnClickListener(open(SettingsActivity.class));
        LinearLayout.LayoutParams glp = new LinearLayout.LayoutParams(Ui.dp(this, 44), Ui.dp(this, 44));
        glp.leftMargin = Ui.dp(this, 6);
        top.addView(gear, glp);
        root.addView(top);

        // Übung
        LinearLayout pills = Ui.pillGroup(this);
        String[] all = Exercise.all();
        tabs = new TextView[all.length];
        for (int i = 0; i < all.length; i++) {
            tabs[i] = exerciseTab(all[i]);
            pills.addView(tabs[i], new LinearLayout.LayoutParams(0, Ui.dp(this, 40), 1));
        }
        root.addView(pills, Ui.fillWidth(this, 0, 14));

        // Heute: Ring und Kennzahlen
        LinearLayout hero = Ui.card(this);
        hero.setOrientation(LinearLayout.HORIZONTAL);
        hero.setGravity(Gravity.CENTER_VERTICAL);
        ring = new RingView(this);
        hero.addView(ring, new LinearLayout.LayoutParams(Ui.dp(this, 108), Ui.dp(this, 108)));
        LinearLayout heroText = Ui.vertical(this);
        heroText.setPadding(Ui.dp(this, 18), 0, 0, 0);
        heroText.addView(Ui.text(this, L.t("Heute", "Today"), 13, Ui.MUTED, false));
        todayLine = Ui.title(this, "", 20, Ui.TEXT);
        heroText.addView(todayLine);
        statsLine = Ui.text(this, "", 13, Ui.MUTED, false);
        heroText.addView(statsLine, Ui.fillWidth(this, 0, 4));
        totalLine = Ui.text(this, "", 13, Ui.MUTED, false);
        heroText.addView(totalLine);
        hero.addView(heroText, Ui.weight(1));
        root.addView(hero, Ui.fillWidth(this, 0, 18));

        // Ziele (antippen = bearbeiten)
        goalView = Ui.text(this, "", 14, Ui.TEXT, false);
        goalView.setBackground(Ui.rounded(this, Ui.SURFACE, 18));
        goalView.setPadding(Ui.dp(this, 16), Ui.dp(this, 12), Ui.dp(this, 16), Ui.dp(this, 12));
        goalView.setMinHeight(Ui.dp(this, 48));
        goalView.setGravity(Gravity.CENTER_VERTICAL);
        goalView.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { editGoals(); }
        });
        root.addView(goalView, Ui.fillWidth(this, 0, 10));

        // Diese Woche
        LinearLayout weekCard = Ui.card(this);
        weekCard.addView(Ui.text(this, L.t("Diese Woche", "This week"), 13, Ui.MUTED, false));
        week = Ui.horizontal(this);
        week.setGravity(Gravity.BOTTOM);
        weekCard.addView(week, Ui.fillWidth(this, 92, 10));
        weekCard.setOnClickListener(open(StatsActivity.class));
        root.addView(weekCard, Ui.fillWidth(this, 0, 10));

        // Session starten
        LinearLayout start = Ui.horizontal(this);
        start.setBackground(Ui.rounded(this, Ui.ACCENT, 24));
        start.setPadding(Ui.dp(this, 22), Ui.dp(this, 18), Ui.dp(this, 18), Ui.dp(this, 18));
        start.setMinimumHeight(Ui.dp(this, 92));
        LinearLayout startText = Ui.vertical(this);
        startText.addView(Ui.title(this, L.t("Session starten", "Start session"), 22, Ui.ON_ACCENT));
        startSub = Ui.text(this, "", 13, Ui.ON_ACCENT, false);
        startText.addView(startSub);
        start.addView(startText, Ui.weight(1));
        start.addView(Ui.title(this, "→", 28, Ui.ON_ACCENT));
        start.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { Programs.startNext(MainActivity.this, settings); }
        });
        start.setContentDescription(L.t("Session starten", "Start session"));
        root.addView(start, Ui.fillWidth(this, 0, 14));

        // Kacheln
        LinearLayout row1 = Ui.horizontal(this);
        TextView[] t1 = tile(row1, L.t("Freies Set", "Open set"), PracticeActivity.class, true);
        t1[1].setText(L.t("ohne Vorgabe", "no targets"));
        tileLogSub = tile(row1, L.t("Logbuch", "Logbook"), StatsActivity.class, false)[1];
        root.addView(row1, Ui.fillWidth(this, 0, 10));
        LinearLayout row2 = Ui.horizontal(this);
        tileLevelSub = tile(row2, L.t("Plan", "Plan"), TrainingActivity.class, true)[1];
        tileMaxSub = tile(row2, L.t("Max-Check", "Max check"), MaxTestActivity.class, false)[1];
        root.addView(row2, Ui.fillWidth(this, 0, 10));

        setContentView(scroll);
    }

    private TextView[] tile(LinearLayout row, String label, Class<?> cls, boolean first) {
        LinearLayout t = Ui.vertical(this);
        t.setGravity(Gravity.CENTER_VERTICAL);
        android.graphics.drawable.GradientDrawable bg = Ui.rounded(this, Ui.SURFACE, 20);
        bg.setStroke(Ui.dp(this, 1), Ui.LINE);
        t.setBackground(bg);
        t.setPadding(Ui.dp(this, 16), Ui.dp(this, 12), Ui.dp(this, 12), Ui.dp(this, 12));
        t.setMinimumHeight(Ui.dp(this, 84));
        TextView a = Ui.title(this, label, 16, Ui.TEXT);
        a.setTypeface(Ui.display(this, false));
        TextView s = Ui.text(this, "", 12, Ui.MUTED, false);
        t.addView(a);
        t.addView(s);
        t.setOnClickListener(open(cls));
        t.setContentDescription(label);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1);
        if (first) lp.rightMargin = Ui.dp(this, 5); else lp.leftMargin = Ui.dp(this, 5);
        row.addView(t, lp);
        return new TextView[]{a, s};
    }

    private View.OnClickListener open(final Class<?> cls) {
        return new View.OnClickListener() {
            @Override public void onClick(View v) { startActivity(new Intent(MainActivity.this, cls)); }
        };
    }

    private TextView exerciseTab(final String ex) {
        TextView t = Ui.pill(this, Exercise.shortName(ex));
        t.setContentDescription(Exercise.name(ex));
        t.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { settings.setExercise(ex); refresh(); }
        });
        return t;
    }

    private void refresh() {
        String ex = settings.exercise();
        String[] all = Exercise.all();
        for (int i = 0; i < all.length; i++) Ui.stylePill(this, tabs[i], all[i].equals(ex));
        bell.setAlpha(ReminderSettings.load(this).enabled ? 1f : 0.45f);

        List<Session> sessions = Exercise.filter(SessionRepository.get(this).getSessions(), ex);
        long now = System.currentTimeMillis();
        Stats st = Stats.compute(sessions, now);
        int today = Stats.pushupsToday(sessions, now);
        Plan plan = TrainingActivity.currentPlan(this, settings);
        int target = dailyTarget(ex, sessions, plan);
        ring.set(target > 0 ? today / (float) target : 0f, Exercise.timed(ex) ? Exercise.clock(today) : String.valueOf(today));
        todayLine.setText(Exercise.value(ex, today) + L.t(" von ", " of ") + Exercise.value(ex, target));
        statsLine.setText(L.t("Peak ", "Peak ") + Exercise.value(ex, st.recordPerDay) + "  ·  Ø " + Exercise.value(ex, st.averagePerDay) + L.t(" pro Tag", " per day"));
        totalLine.setText(L.t("Gesamt ", "Total ") + (Exercise.timed(ex) ? Exercise.amount(ex, st.total) : String.format(L.locale(), "%,d", st.total) + " " + Exercise.name(ex)));

        String day = Programs.dayStatus(this, settings);
        startSub.setText((Programs.testDue(this, settings) ? L.t("Max-Check laut Plan", "Max check due")
                : levelShort(plan) + "  ·  " + plan.targetsText()) + (day.length() > 0 ? "\n" + day : ""));
        app.liegestuetze.data.Program prog = Programs.active(this, settings);
        tileLevelSub.setText(prog.standard() ? L.t("Level ", "Level ") + plan.name.replace("Level ", "") : prog.name);
        int max = settings.maxReps(ex);
        tileMaxSub.setText(max > 0 ? L.t("zuletzt ", "last ") + Exercise.value(ex, max) : L.t("noch keiner", "none yet"));
        Calendar c = Calendar.getInstance();
        float month = Stats.sum(Stats.monthStacked(sessions, c.get(Calendar.YEAR), c.get(Calendar.MONTH) + 1, 1f));
        tileLogSub.setText(Exercise.value(ex, Math.round(month)) + L.t(" diesen Monat", " this month"));

        renderWeek(sessions);
        renderGoals(ex, sessions);
    }

    /** Tagesziel für den Ring: Bedarf pro Tag aus dem Monatsziel, sonst die Summe des aktuellen Levels. */
    private int dailyTarget(String ex, List<Session> sessions, Plan plan) {
        int mg = settings.monthGoal(ex);
        if (mg > 0) {
            Goals.Progress p = Goals.month(sessions, mg, java.time.LocalDate.now());
            if (p.perDay > 0) return p.perDay + Stats.pushupsToday(sessions, System.currentTimeMillis());
        }
        return plan.total();
    }

    static String levelShort(Plan p) {
        return p.name;
    }

    private void renderWeek(List<Session> sessions) {
        week.removeAllViews();
        Map<Integer, Integer> daily = Stats.dailyTotals(sessions);
        Calendar c = Calendar.getInstance();
        int todayKey = Stats.dayKey(c.getTimeInMillis());
        int dow = (c.get(Calendar.DAY_OF_WEEK) + 5) % 7; // Mo = 0
        c.add(Calendar.DAY_OF_MONTH, -dow);
        int[] vals = new int[7];
        int[] keys = new int[7];
        int max = 1;
        for (int i = 0; i < 7; i++) {
            keys[i] = Stats.dayKey(c.getTimeInMillis());
            Integer v = daily.get(keys[i]);
            vals[i] = v == null ? 0 : v;
            max = Math.max(max, vals[i]);
            c.add(Calendar.DAY_OF_MONTH, 1);
        }
        String[] names = L.en() ? new String[]{"Mo", "Tu", "We", "Th", "Fr", "Sa", "Su"}
                : new String[]{"Mo", "Di", "Mi", "Do", "Fr", "Sa", "So"};
        int barMax = Ui.dp(this, 44);
        // Geplante Trainingstage (ab heute) laut aktivem Plan markieren.
        boolean[] planned = new boolean[7];
        app.liegestuetze.data.Schedule sch = Programs.active(this, settings).schedule;
        if (sch.mode != app.liegestuetze.data.Schedule.FREE) {
            java.util.Set<java.time.LocalDate> sim = app.liegestuetze.data.Schedule.trainedDays(sessions);
            java.time.LocalDate monday = java.time.LocalDate.now().minusDays(dow);
            for (int i = dow; i < 7; i++) {
                java.time.LocalDate d = monday.plusDays(i);
                if (sim.contains(d)) continue;
                if (sch.status(d, sim) == app.liegestuetze.data.Schedule.TRAIN) { planned[i] = true; sim.add(d); }
            }
        }
        for (int i = 0; i < 7; i++) {
            LinearLayout col = Ui.vertical(this);
            col.setGravity(Gravity.CENTER_HORIZONTAL | Gravity.BOTTOM);
            View bar = new View(this);
            boolean isToday = keys[i] == todayKey;
            int color = vals[i] == 0 ? Ui.LINE : (isToday ? Ui.ACCENT : Ui.ACCENT_MID);
            bar.setBackground(Ui.rounded(this, color, 6));
            int h = vals[i] == 0 ? Ui.dp(this, 4) : Math.max(Ui.dp(this, 6), barMax * vals[i] / max);
            col.addView(bar, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, h));
            TextView l = Ui.text(this, names[i] + (planned[i] ? "\n•" : "\n "), 11,
                    planned[i] ? Ui.ACCENT_TEXT : (isToday ? Ui.TEXT : Ui.MUTED), isToday || planned[i]);
            l.setGravity(Gravity.CENTER);
            col.addView(l, Ui.fillWidth(this, 0, 4));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1);
            lp.leftMargin = lp.rightMargin = Ui.dp(this, 4);
            week.addView(col, lp);
        }
    }

    private void renderGoals(String ex, List<Session> s) {
        int mg = settings.monthGoal(ex), yg = settings.yearGoal(ex);
        if (mg <= 0 && yg <= 0) {
            goalView.setText(L.t("+ Ziel setzen (Monat / Jahr)", "+ Set a goal (month / year)"));
            goalView.setTextColor(Ui.ACCENT_TEXT);
            return;
        }
        goalView.setTextColor(Ui.TEXT);
        java.time.LocalDate today = java.time.LocalDate.now();
        StringBuilder b = new StringBuilder();
        if (mg > 0) b.append(goalLine(ex, L.t("Monatsziel", "Month goal"), Goals.month(s, mg, today)));
        if (yg > 0) {
            if (b.length() > 0) b.append("\n");
            b.append(goalLine(ex, L.t("Jahresziel", "Year goal"), Goals.year(s, yg, today)));
        }
        goalView.setText(b.toString());
    }

    private String goalLine(String ex, String label, Goals.Progress p) {
        String line = label + ": " + Exercise.value(ex, p.done) + " / " + Exercise.value(ex, p.goal) + " (" + p.percent() + " %)";
        if (p.done >= p.goal) return line + L.t("  ✓ erreicht", "  ✓ reached");
        int d = p.delta();
        return line + "\n" + L.t("noch ", "") + Exercise.value(ex, p.perDay) + L.t(" pro Tag", " per day to go") + "  ·  "
                + (d >= 0 ? "+" + Exercise.value(ex, d) + L.t(" vor Plan", " ahead") : "−" + Exercise.value(ex, -d) + L.t(" hinter Plan", " behind"));
    }

    private void editGoals() {
        final String ex = settings.exercise();
        final int per = Exercise.timed(ex) ? 60 : 1; // Planks: Eingabe in Minuten
        final String none = per > 1 ? L.t(" in Minuten (0 = keins)", " in minutes (0 = none)") : L.t(" (0 = keins)", " (0 = none)");
        LinearLayout box = Ui.vertical(this);
        int p = Ui.dp(this, 20);
        box.setPadding(p, p / 2, p, 0);
        final android.widget.EditText month = number(settings.monthGoal(ex) / per);
        final android.widget.EditText year = number(settings.yearGoal(ex) / per);
        box.addView(Ui.text(this, L.t("Monatsziel", "Monthly goal") + none, 14, Ui.MUTED, false));
        box.addView(month);
        box.addView(Ui.text(this, L.t("Jahresziel", "Yearly goal") + none, 14, Ui.MUTED, false));
        box.addView(year);
        new android.app.AlertDialog.Builder(this)
                .setTitle(L.t("Ziele: ", "Goals: ") + Exercise.name(ex))
                .setView(box)
                .setPositiveButton(L.t("Speichern", "Save"), new android.content.DialogInterface.OnClickListener() {
                    @Override public void onClick(android.content.DialogInterface d, int w) {
                        settings.setGoals(ex, Math.min(1000000, parse(month)) * per, Math.min(1000000, parse(year)) * per);
                        refresh();
                    }
                })
                .setNegativeButton(L.t("Abbrechen", "Cancel"), null)
                .show();
    }

    private android.widget.EditText number(int v) {
        android.widget.EditText e = new android.widget.EditText(this);
        e.setInputType(android.text.InputType.TYPE_CLASS_NUMBER);
        e.setText(v > 0 ? String.valueOf(v) : "");
        e.setTextColor(Ui.TEXT);
        return e;
    }

    private static int parse(android.widget.EditText e) {
        try { return Math.max(0, Integer.parseInt(e.getText().toString().trim())); } catch (NumberFormatException x) { return 0; }
    }

    @Override protected void onResume() {
        super.onResume();
        refresh();
    }
}

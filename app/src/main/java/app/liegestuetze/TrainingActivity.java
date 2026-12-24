package app.liegestuetze;

import android.app.Activity;
import android.content.Intent;
import android.content.res.ColorStateList;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;

import java.time.LocalDate;
import java.util.List;

import app.liegestuetze.data.Exercise;
import app.liegestuetze.data.Plan;
import app.liegestuetze.data.PlanStore;
import app.liegestuetze.data.Session;
import app.liegestuetze.data.SessionRepository;
import app.liegestuetze.data.Settings;

/** Trainingsübersicht: aktueller Pegel, Niveau-Punkte, Fortschritt, heutige Sätze. */
public class TrainingActivity extends Activity {
    private Settings settings;
    private TextView planName, planTargets, today, todayTotal, note, progressLabel, progName, progInfo, lvLabel;
    private Button start, pick;
    private LinearLayout dots;
    private ProgressBar progress;

    @Override protected void onCreate(Bundle b) {
        Ui.init(this);
        super.onCreate(b);
        settings = new Settings(this);
        LinearLayout root = Ui.vertical(this);
        root.setBackgroundColor(Ui.BG);
        root.addView(Ui.topBar(this, L.t("Dein Plan · ", "Your plan · ") + Exercise.name(settings.exercise())));

        LinearLayout card = Ui.card(this);
        LinearLayout progRow = Ui.horizontal(this);
        LinearLayout progText = Ui.vertical(this);
        progName = Ui.text(this, "", 15, Ui.ACCENT_TEXT, true);
        progText.addView(progName);
        progInfo = Ui.text(this, "", 13, Ui.MUTED, false);
        progText.addView(progInfo);
        progRow.addView(progText, Ui.weight(1));
        TextView change = Ui.text(this, L.t("Pläne ›", "Plans ›"), 15, Ui.ACCENT_TEXT, true);
        change.setPadding(Ui.dp(this, 12), Ui.dp(this, 6), 0, Ui.dp(this, 6));
        change.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { startActivity(new Intent(TrainingActivity.this, ProgramActivity.class)); }
        });
        progRow.addView(change);
        progRow.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { startActivity(new Intent(TrainingActivity.this, ProgramActivity.class)); }
        });
        card.addView(progRow);
        View sep = new View(this);
        sep.setBackgroundColor(Ui.LINE);
        card.addView(sep, Ui.fillWidth(this, 1, 12));
        planName = Ui.title(this, "", 26, Ui.TEXT);
        card.addView(planName, Ui.fillWidth(this, 0, 12));
        planTargets = Ui.text(this, "", 14, Ui.MUTED, false);
        card.addView(planTargets, Ui.fillWidth(this, 0, 4));

        lvLabel = Ui.text(this, L.t("Level 1 bis 8", "Levels 1 to 8"), 12, Ui.MUTED, false);
        card.addView(lvLabel, Ui.fillWidth(this, 0, 18));
        dots = Ui.horizontal(this);
        card.addView(dots, Ui.fillWidth(this, 0, 8));
        progressLabel = Ui.text(this, "", 13, Ui.MUTED, false);
        card.addView(progressLabel, Ui.fillWidth(this, 0, 16));
        progress = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
        progress.setMax(3);
        progress.setProgressTintList(ColorStateList.valueOf(Ui.ACCENT));
        progress.setProgressBackgroundTintList(ColorStateList.valueOf(Ui.LINE));
        card.addView(progress, Ui.fillWidth(this, 10, 8));

        View line = new View(this);
        line.setBackgroundColor(Ui.LINE);
        card.addView(line, Ui.fillWidth(this, 1, 18));
        LinearLayout row = Ui.horizontal(this);
        row.addView(Ui.text(this, L.t("Letzte Session heute", "Last session today"), 13, Ui.MUTED, false), Ui.weight(1));
        row.addView(Ui.text(this, L.t("Heute gesamt", "Today total"), 13, Ui.MUTED, false));
        card.addView(row, Ui.fillWidth(this, 0, 14));
        LinearLayout row2 = Ui.horizontal(this);
        today = Ui.title(this, "", 18, Ui.TEXT);
        today.setTypeface(Ui.display(this, false));
        row2.addView(today, Ui.weight(1));
        todayTotal = Ui.title(this, "", 22, Ui.ACCENT_TEXT);
        row2.addView(todayTotal);
        card.addView(row2, Ui.fillWidth(this, 0, 4));
        note = Ui.text(this, "", 13, Ui.MUTED, false);
        card.addView(note, Ui.fillWidth(this, 0, 10));

        LinearLayout.LayoutParams cardLp = Ui.fillWidth(this, 0, 12);
        cardLp.leftMargin = cardLp.rightMargin = Ui.dp(this, 20);
        root.addView(card, cardLp);

        root.addView(new View(this), new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1));

        LinearLayout buttons = Ui.vertical(this);
        int pad = Ui.dp(this, 20);
        buttons.setPadding(pad, 0, pad, Ui.dp(this, 28));
        start = Ui.primary(this, L.t("Session starten", "Start session"));
        start.setTextSize(19);
        start.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { Programs.startNext(TrainingActivity.this, settings); }
        });
        buttons.addView(start, Ui.fillWidth(this, 60, 0));
        pick = Ui.secondary(this, L.t("Level wählen", "Choose level"));
        pick.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { startActivity(new Intent(TrainingActivity.this, LevelActivity.class)); }
        });
        buttons.addView(pick, Ui.fillWidth(this, 56, 10));
        root.addView(buttons);
        setContentView(root);
    }

    static Plan currentPlan(Activity a, Settings s) { return Programs.currentPlan(a, s); }

    @Override protected void onResume() {
        super.onResume();
        String ex = settings.exercise();
        Plan plan = currentPlan(this, settings);
        app.liegestuetze.data.Program prog = Programs.active(this, settings);
        boolean std = prog.standard();
        String day = Programs.dayStatus(this, settings);
        progName.setText(prog.name + (prog.goal > 0 ? L.t(" · Ziel ", " · goal ") + Exercise.value(ex, prog.goal) : ""));
        progInfo.setText((std ? L.t("Steigt nach jeder geschafften Session eine Stufe", "Moves up a step after each completed session")
                : Programs.progressText(this, prog)) + "\n" + L.t("Trainingstage: ", "Training days: ") + prog.schedule.describe()
                + (day.length() > 0 ? "\n" + day : ""));
        boolean test = Programs.testDue(this, settings);
        start.setText(test ? L.t("Max-Check starten", "Start max check") : L.t("Session starten", "Start session"));
        pick.setVisibility(std ? View.VISIBLE : View.GONE);
        planName.setText(test ? L.t("Heute: Max-Check", "Today: max check") : plan.name);
        planTargets.setText(test && Exercise.timed(ex) ? L.t("Ein Plank, so lange wie möglich. Danach passt sich der Rest des Plans an.",
                "One plank, as long as you can. The rest of the plan adapts afterwards.") : test ? L.t("Ein Set, so viele saubere Wiederholungen wie möglich. Danach passt sich der Rest des Plans an.",
                "One set, as many clean reps as possible. The rest of the plan adapts afterwards.") : L.t("Ziel: ", "Goal: ") + plan.targetsText() + "  (" + Exercise.value(ex, plan.total()) + ")  ·  " + L.t("Pause ", "Rest ") + Plan.restText(plan.restSeconds)
                + (settings.guided() && !Exercise.timed(ex) ? "  ·  Tempo " + plan.tempoText() : ""));

        dots.removeAllViews();
        boolean b = plan.builtin();
        dots.setVisibility(b ? View.VISIBLE : View.GONE);
        lvLabel.setVisibility(b ? View.VISIBLE : View.GONE);
        progress.setVisibility(b ? View.VISIBLE : View.GONE);
        progressLabel.setVisibility(b ? View.VISIBLE : View.GONE);
        if (b) {
            for (int l = 1; l <= PlanStore.LEVELS; l++) {
                boolean cur = l == plan.level;
                TextView d = Ui.title(this, String.valueOf(l), 13, cur ? Ui.ON_ACCENT : (l < plan.level ? Ui.ACCENT_TEXT : Ui.MUTED));
                d.setGravity(Gravity.CENTER);
                d.setBackground(Ui.rounded(this, cur ? Ui.ACCENT : (l < plan.level ? Ui.ACCENT_SOFT : Ui.BG), 10));
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, Ui.dp(this, 34), 1);
                lp.leftMargin = lp.rightMargin = Ui.dp(this, 2);
                dots.addView(d, lp);
            }
            progress.setMax(3);
            progress.setProgress(plan.step);
            progressLabel.setText(L.t("Stufe " + plan.step + " von 3 in Level " + plan.level, "Step " + plan.step + " of 3 in level " + plan.level));
        }

        if (!std && !prog.steps.isEmpty()) {
            int pos = app.liegestuetze.data.ProgramStore.get(this).position(prog);
            progress.setVisibility(View.VISIBLE);
            progress.setMax(prog.steps.size());
            progress.setProgress(pos);
        }
        List<Session> sessions = Exercise.filter(SessionRepository.get(this).getSessions(), ex);
        Session last = null;
        int sum = 0;
        LocalDate now = LocalDate.now();
        for (Session s : sessions) {
            if (!dayOf(s).equals(now)) continue;
            sum += s.total();
            if (Session.TRAINING.equals(s.type) && (last == null || s.startedAt > last.startedAt)) last = s;
        }
        if (last == null) {
            today.setText("–");
        } else {
            StringBuilder sb = new StringBuilder();
            for (int v : last.sets) sb.append(v).append(' ');
            today.setText(sb.toString().trim() + Exercise.suffix(ex));
        }
        todayTotal.setText(Exercise.value(ex, sum));
        String n = "";
        if (plan.estimated) n = L.t("Die Zielwerte dieses Levels sind geschätzt. Du kannst sie unter „Level wählen“ anpassen.", "This level's targets are estimated. You can adjust them under “Choose level”.");
        else if (plan.modified) n = L.t("Von dir angepasstes Level.", "Level modified by you.");
        note.setText(n);
        note.setVisibility(n.length() > 0 ? View.VISIBLE : View.GONE);
    }

    static LocalDate dayOf(Session s) {
        return java.time.Instant.ofEpochMilli(s.startedAt).atZone(java.time.ZoneId.systemDefault()).toLocalDate();
    }
}

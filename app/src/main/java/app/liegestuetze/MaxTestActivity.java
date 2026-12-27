package app.liegestuetze;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.DialogInterface;
import android.content.Intent;
import android.media.ToneGenerator;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;

import app.liegestuetze.data.Exercise;
import app.liegestuetze.data.Plan;
import app.liegestuetze.data.PlanStore;
import app.liegestuetze.data.Recommender;
import app.liegestuetze.data.Session;
import app.liegestuetze.data.SessionRepository;
import app.liegestuetze.data.SetRecorder;
import app.liegestuetze.data.Settings;

/** Maximaltest: ein Satz, so viele saubere Wiederholungen wie möglich; danach Pegel-Empfehlung. */
public class MaxTestActivity extends Activity implements RepCounter.Callback {
    private Settings settings;
    private RepCounter counter;
    private String ex;
    private boolean manual;
    private CounterPadView circle;
    private int count;
    private int previous;
    private SetRecorder rec;
    private boolean done;

    @Override protected void onCreate(Bundle b) {
        Ui.init(this);
        super.onCreate(b);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        settings = new Settings(this);
        ex = settings.exercise();
        previous = settings.maxReps(ex);
        counter = new RepCounter(this, settings, ex, this);
        manual = counter.manual();
        rec = new SetRecorder();
        rec.startSet();

        LinearLayout root = Ui.vertical(this);
        root.setBackgroundColor(Ui.BG);
        root.addView(Ui.topBar(this, L.t("Max-Check · ", "Max check · ") + Exercise.name(ex)));
        TextView intro = Ui.text(this, (Exercise.SITUP.equals(ex)
                ? L.t("Mach so viele saubere Sit-ups am Stück wie möglich (ganz ablegen, ganz aufrichten). ",
                      "Do as many clean sit-ups in a row as you can (all the way down, all the way up). ")
                + (manual ? L.t("Danach mit −1 / +1 eintragen.", "Then enter them with −1 / +1.")
                : L.t("Leg dich hin und halte das Handy flach an die Brust, Bildschirm nach außen. Nach dem Ton geht es los.",
                      "Lie down and hold the phone flat on your chest, screen facing out. Start after the beep."))
                : manual
                ? L.t("Mach so viele saubere Klimmzüge am Stück wie möglich (ganz unten aus dem Hang, Kinn über die Stange). Danach mit −1 / +1 eintragen.",
                      "Do as many clean pull-ups in a row as you can (from a dead hang, chin over the bar). Then enter them with −1 / +1.")
                : L.t("Mach so viele saubere Liegestütze am Stück wie möglich. Gezählt wird wie in der Session per Nasentipp oder Sensor. Hörst du auf oder bricht die Technik ein, ist der Test vorbei.",
                      "Do as many clean push-ups in a row as you can. Counting works as in a session (nose tap or sensor). The test ends when you stop or your form breaks down."))
                + (previous > 0 ? L.t("\nLetzter Test: ", "\nLast test: ") + previous : ""), 15, Ui.MUTED, false);
        intro.setPadding(Ui.dp(this, 20), Ui.dp(this, 12), Ui.dp(this, 20), 0);
        root.addView(intro);

        circle = new CounterPadView(this);
        circle.setFooter(manual ? L.t("Fläche oder +1 tippen", "Tap the pad or +1") : counter.motion() ? RepCounter.motionHint() : L.t("Nase hier antippen", "Tap with your nose"));
        LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1);
        clp.setMargins(Ui.dp(this, 16), Ui.dp(this, 14), Ui.dp(this, 16), 0);
        if (manual) {
            circle.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) { add(1); }
            });
        } else {
            counter.attachTouch(circle);
        }
        root.addView(circle, clp);

        LinearLayout bottom = Ui.horizontal(this);
        bottom.setPadding(Ui.dp(this, 16), Ui.dp(this, 14), Ui.dp(this, 16), Ui.dp(this, 20));
        Button minus = Ui.secondary(this, "−1");
        minus.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { counter.corrected(); add(-1); }
        });
        LinearLayout.LayoutParams mlp = new LinearLayout.LayoutParams(Ui.dp(this, 72), Ui.dp(this, 56));
        mlp.rightMargin = Ui.dp(this, 10);
        bottom.addView(minus, mlp);
        if (manual || counter.motion()) {
            Button plus = Ui.secondary(this, "+1");
            plus.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) { counter.corrected(); add(1); }
            });
            LinearLayout.LayoutParams plp = new LinearLayout.LayoutParams(Ui.dp(this, 72), Ui.dp(this, 56));
            plp.rightMargin = Ui.dp(this, 10);
            bottom.addView(plus, plp);
        }
        Button finish = Ui.primary(this, L.t("Test beenden", "End test"));
        finish.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { finishTest(); }
        });
        bottom.addView(finish, new LinearLayout.LayoutParams(0, Ui.dp(this, 56), 1));
        root.addView(bottom);
        setContentView(root);
        counter.setEnabled(!manual);
        render();
    }

    private void add(int d) {
        if (done) return;
        count = Math.max(0, count + d);
        if (d > 0) { circle.flash(); if (!manual) rec.rep(); } else if (!manual) rec.undoRep();
        render();
    }

    @Override public void onRep() { add(1); }

    private void render() {
        circle.setMain(String.valueOf(count));
        circle.setSub(previous > 0 ? (count > previous ? L.t("neuer Peak!", "new peak!") : L.t("Peak ", "peak ") + previous) : L.t("am Stück", "in a row"));
    }

    private void finishTest() {
        if (count > 0 && counter.takeBack()) add(-1); // Sit-ups: Handy weggelegt
        if (count <= 0) { finish(); return; }
        done = true;
        counter.setEnabled(false);
        counter.beep(ToneGenerator.TONE_PROP_ACK, 400);
        settings.setMax(ex, count);
        SessionRepository.get(this).add(rec.build(Session.TEST, null, new int[]{count}, new int[0], ex));

        final app.liegestuetze.data.Program prog = Programs.active(this, settings);
        if (!prog.standard()) {
            planResult(prog);
            return;
        }

        final Plan recPlan = Recommender.recommend(PlanStore.get(this).plans(ex), count);
        Plan cur = TrainingActivity.currentPlan(this, settings);
        StringBuilder msg = new StringBuilder();
        msg.append(L.t("Dein Maximum: ", "Your max: ")).append(count).append(' ').append(Exercise.name(ex));
        if (previous > 0) {
            int diff = count - previous;
            msg.append(" (").append(diff >= 0 ? "+" : "").append(diff).append(L.t(" gegenüber dem letzten Test)", " vs. last test)"));
        }
        msg.append(L.t(".\n\nEmpfohlenes Level:\n", ".\n\nRecommended level:\n")).append(recPlan.name).append("\n").append(recPlan.targetsText())
                .append(L.t(", Pause ", ", rest ")).append(Plan.restText(recPlan.restSeconds))
                .append(L.t("\n\nDas größte Set liegt damit bei höchstens 70 % deines Maximums.", "\n\nThe biggest set is at most 70 % of your max."));
        if (recPlan.id.equals(cur.id)) msg.append(L.t("\n\nDas ist bereits dein aktuelles Level.", "\n\nThis is already your current level."));
        else msg.append(L.t("\n\nAktuell: ", "\n\nCurrent: ")).append(cur.name).append(" (").append(cur.targetsText()).append(")");

        new AlertDialog.Builder(this)
                .setTitle(L.t("Ergebnis", "Result"))
                .setMessage(msg.toString())
                .setCancelable(false)
                .setPositiveButton(L.t("Level übernehmen", "Use level"), new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface d, int w) {
                        settings.setPlanId(ex, recPlan.id);
                        startActivity(new Intent(MaxTestActivity.this, TrainingActivity.class));
                        finish();
                    }
                })
                .setNeutralButton(L.t("Eigenes Level erstellen", "Create own level"), new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface d, int w) {
                        Intent i = new Intent(MaxTestActivity.this, PlanEditActivity.class);
                        i.putExtra(PlanEditActivity.EXTRA_MAX, count);
                        startActivity(i);
                        finish();
                    }
                })
                .setNegativeButton(L.t("Nicht ändern", "Keep current"), new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface d, int w) { finish(); }
                })
                .show();
    }

    /** Max-Check mit eigenem Trainingsplan: Rest des Plans an das neue Maximum anpassen. */
    private void planResult(app.liegestuetze.data.Program prog) {
        app.liegestuetze.data.ProgramStore ps = app.liegestuetze.data.ProgramStore.get(this);
        double f = ps.afterMaxCheck(prog, count);
        app.liegestuetze.data.Program now = ps.find(ex, prog.id);
        boolean finished = now == null || ps.finished(now);
        StringBuilder msg = new StringBuilder();
        msg.append(L.t("Dein Maximum: ", "Your max: ")).append(count).append(' ').append(Exercise.name(ex));
        if (previous > 0) {
            int diff = count - previous;
            msg.append(" (").append(diff >= 0 ? "+" : "").append(diff).append(")");
        }
        msg.append(".\n\n").append(prog.name);
        if (prog.goal > 0) msg.append(L.t(" · Ziel ", " · goal ")).append(prog.goal);
        msg.append("\n");
        if (prog.goal > 0 && count >= prog.goal) {
            msg.append(L.t("Ziel erreicht! Lege einen neuen Plan mit einem höheren Ziel an.", "Goal reached! Create a new plan with a higher goal."));
        } else if (finished) {
            msg.append(L.t("Plan abgeschlossen. Berechne einen neuen Plan ab deinem neuen Maximum.",
                    "Plan completed. Create a new plan from your new max."));
        } else if (f != 1.0) {
            int pct = (int) Math.round((f - 1) * 100);
            msg.append(L.t("Die restlichen Einheiten wurden an dein Maximum angepasst (" + (pct > 0 ? "+" : "") + pct + " %).",
                    "The remaining units were adjusted to your max (" + (pct > 0 ? "+" : "") + pct + " %)."));
        } else {
            msg.append(L.t("Du liegst im Plan. Die Einheiten bleiben gleich.", "You are on track. The units stay the same."));
        }
        new AlertDialog.Builder(this)
                .setTitle(L.t("Ergebnis", "Result"))
                .setMessage(msg.toString())
                .setCancelable(false)
                .setPositiveButton(L.t("Weiter", "Continue"), new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface d, int w) {
                        startActivity(new Intent(MaxTestActivity.this, TrainingActivity.class));
                        finish();
                    }
                })
                .setNeutralButton(L.t("Neuen Plan berechnen", "Create new plan"), new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface d, int w) {
                        Intent i = new Intent(MaxTestActivity.this, ProgramEditActivity.class);
                        i.putExtra(ProgramEditActivity.EXTRA_MAX, count);
                        startActivity(i);
                        finish();
                    }
                })
                .show();
    }

    @Override public void onBackPressed() {
        if (count > 0 && !done) {
            new AlertDialog.Builder(this)
                    .setTitle(L.t("Test abbrechen?", "Cancel test?"))
                    .setMessage(L.t("Das Ergebnis wird nicht gespeichert.", "The result will not be saved."))
                    .setPositiveButton(L.t("Abbrechen", "Cancel test"), new DialogInterface.OnClickListener() {
                        @Override public void onClick(DialogInterface d, int w) { finish(); }
                    })
                    .setNegativeButton(L.t("Weiter testen", "Keep going"), null)
                    .show();
            return;
        }
        super.onBackPressed();
    }

    @Override protected void onResume() { super.onResume(); if (!manual) counter.start(); }

    @Override protected void onPause() { super.onPause(); counter.stop(); }
}

package app.liegestuetze;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.DialogInterface;
import android.media.ToneGenerator;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import app.liegestuetze.data.Exercise;
import app.liegestuetze.data.Plan;
import app.liegestuetze.data.PlanStore;
import app.liegestuetze.data.Session;
import app.liegestuetze.data.SessionRepository;
import app.liegestuetze.data.SetRecorder;
import app.liegestuetze.data.Settings;

/**
 * Das eigentliche Training: Sätze mit Pausentimer dazwischen.
 * Liegestütze: Zählen per Nasentipp und/oder Näherungssensor. Klimmzüge: Eingabe pro Satz.
 * Sit-ups: Zählen über die Bewegung oder Eingabe pro Satz. Planks: gehaltene Zeit ({@link HoldTimer}).
 * Optional geführter Modus mit Tempo-Vorgabe. Zeichnet Zeitstempel jeder Wiederholung auf.
 */
public class WorkoutActivity extends Activity implements RepCounter.Callback, TempoGuide.Listener, HoldTimer.Listener {
    private static final int COUNTING = 0, REST = 1, DONE = 2;

    private Settings settings;
    private RepCounter counter;
    private TempoGuide guide;
    private SetRecorder rec;
    private Plan plan;
    private String ex;
    private boolean manual;
    private boolean timed;     // Planks: Werte sind Sekunden
    private boolean held;      // Planks: letztes Set gehalten, wartet auf Korrektur oder Abschluss
    private HoldTimer hold;
    private int[] reps;
    private int setIndex;
    private int phase = COUNTING;
    private long restEnd;
    private boolean saved;
    private Session savedSession;

    private final Handler handler = new Handler(Looper.getMainLooper());
    private TextView title, hint, soundBtn, guideBtn, guideLabel;
    private LinearLayout setRow;
    private CounterPadView circle;
    private Button primary, minus, plus15, plusOne;

    private final Runnable tick = new Runnable() {
        @Override public void run() {
            if (phase != REST) return;
            long left = restEnd - SystemClock.elapsedRealtime();
            if (left <= 0) {
                counter.beep(ToneGenerator.TONE_CDMA_ALERT_CALL_GUARD, 600);
                counter.vibrate(500);
                startSet(setIndex + 1);
                return;
            }
            int secs = (int) Math.ceil(left / 1000.0);
            if (secs <= 3 && left % 1000 > 750) counter.beep(ToneGenerator.TONE_PROP_BEEP2, 120);
            circle.setMain(String.valueOf(secs));
            circle.setProgress(1f - left / (plan.restSeconds * 1000f));
            handler.postDelayed(this, 250);
        }
    };

    @Override protected void onCreate(Bundle b) {
        Ui.init(this);
        super.onCreate(b);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        settings = new Settings(this);
        ex = settings.exercise();
        plan = TrainingActivity.currentPlan(this, settings);
        reps = new int[plan.targets.length];
        rec = new SetRecorder();
        counter = new RepCounter(this, settings, ex, this);
        manual = counter.manual();
        guide = new TempoGuide(handler, counter, this);
        timed = Exercise.timed(ex);
        hold = new HoldTimer(handler, counter, settings, this);

        LinearLayout root = Ui.vertical(this);
        root.setBackgroundColor(manual ? Ui.BG : (Ui.dark ? 0xFF000000 : Ui.BG));

        // Kopfzeile: beenden, Level, Tempo, Ton
        LinearLayout bar = Ui.horizontal(this);
        bar.setPadding(Ui.dp(this, 16), Ui.dp(this, 16), Ui.dp(this, 16), 0);
        TextView close = Ui.roundButton(this, "✕", L.t("Session beenden", "End session"));
        close.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { onBackPressed(); }
        });
        bar.addView(close, new LinearLayout.LayoutParams(Ui.dp(this, 44), Ui.dp(this, 44)));
        title = Ui.text(this, "", 15, Ui.MUTED, true);
        title.setPadding(Ui.dp(this, 12), 0, Ui.dp(this, 8), 0);
        title.setSingleLine(true);
        title.setEllipsize(android.text.TextUtils.TruncateAt.END);
        bar.addView(title, Ui.weight(1));
        guideBtn = Ui.text(this, "", 13, Ui.TEXT, true);
        guideBtn.setGravity(Gravity.CENTER);
        guideBtn.setPadding(Ui.dp(this, 12), 0, Ui.dp(this, 12), 0);
        guideBtn.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                settings.setGuided(!settings.guided());
                updateGuide();
            }
        });
        if (timed) guideBtn.setVisibility(View.GONE);
        bar.addView(guideBtn, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, Ui.dp(this, 44)));
        soundBtn = Ui.text(this, "", 13, Ui.TEXT, true);
        soundBtn.setGravity(Gravity.CENTER);
        soundBtn.setPadding(Ui.dp(this, 12), 0, Ui.dp(this, 12), 0);
        soundBtn.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { counter.setSoundOn(!counter.isSoundOn()); updateSoundIcon(); }
        });
        LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, Ui.dp(this, 44));
        slp.leftMargin = Ui.dp(this, 6);
        bar.addView(soundBtn, slp);
        root.addView(bar);

        // Zählzone: Set-Leiste und große Tippfläche. Die ganze Zone (auch über der Zahl) zählt Berührungen,
        // damit der Kopf nicht genau auf die Mitte treffen muss.
        LinearLayout zone = Ui.vertical(this);
        zone.setPadding(Ui.dp(this, 16), Ui.dp(this, 14), Ui.dp(this, 16), 0);
        setRow = Ui.horizontal(this);
        setRow.setGravity(Gravity.CENTER);
        zone.addView(setRow);
        FrameLayout touchArea = new FrameLayout(this);
        circle = new CounterPadView(this);
        touchArea.addView(circle, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        guideLabel = Ui.title(this, "", 26, Ui.ACCENT_TEXT);
        guideLabel.setGravity(Gravity.CENTER);
        FrameLayout.LayoutParams glp = new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.TOP);
        glp.topMargin = Ui.dp(this, 18);
        touchArea.addView(guideLabel, glp);
        LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1);
        tlp.topMargin = Ui.dp(this, 12);
        zone.addView(touchArea, tlp);
        if (!manual) counter.attachTouch(zone);
        if (timed) {
            zone.setOnTouchListener(new View.OnTouchListener() {
                @Override public boolean onTouch(View v, android.view.MotionEvent e) {
                    if (e.getActionMasked() == android.view.MotionEvent.ACTION_DOWN && phase == COUNTING && hold.canTap()) endHold(hold.seconds());
                    return true;
                }
            });
        }
        root.addView(zone, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1));

        hint = Ui.text(this, "", 14, Ui.MUTED, false);
        hint.setGravity(Gravity.CENTER);
        hint.setPadding(Ui.dp(this, 20), Ui.dp(this, 10), Ui.dp(this, 20), 0);
        root.addView(hint);

        LinearLayout bottom = Ui.horizontal(this);
        bottom.setPadding(Ui.dp(this, 16), Ui.dp(this, 10), Ui.dp(this, 16), Ui.dp(this, 20));
        minus = Ui.secondary(this, timed ? "−5 s" : "−1");
        minus.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                if (timed) { correct(-5); return; }
                if (phase == COUNTING && reps[setIndex] > 0) { counter.corrected(); reps[setIndex]--; rec.undoRep(); render(); }
            }
        });
        plusOne = Ui.secondary(this, timed ? "+5 s" : "+1");
        plusOne.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                if (timed) { correct(5); return; }
                if (phase == COUNTING) { counter.corrected(); reps[setIndex]++; if (!manual) rec.rep(); circle.flash(); render(); }
            }
        });
        plus15 = Ui.secondary(this, "+15 s");
        plus15.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { if (phase == REST) restEnd += 15000; }
        });
        primary = Ui.primary(this, "");
        primary.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { onPrimary(); }
        });
        if (timed) for (Button b1 : new Button[]{minus, plusOne, plus15}) b1.setPadding(0, 0, 0, 0); // vier Knöpfe in der Pause
        LinearLayout.LayoutParams small = new LinearLayout.LayoutParams(Ui.dp(this, timed ? 60 : 72), Ui.dp(this, 56));
        small.rightMargin = Ui.dp(this, 8);
        bottom.addView(minus, small);
        LinearLayout.LayoutParams small2 = new LinearLayout.LayoutParams(Ui.dp(this, timed ? 64 : 84), Ui.dp(this, 56));
        small2.rightMargin = Ui.dp(this, 8);
        bottom.addView(plus15, small2);
        LinearLayout.LayoutParams small3 = new LinearLayout.LayoutParams(Ui.dp(this, timed ? 60 : 72), Ui.dp(this, 56));
        small3.rightMargin = Ui.dp(this, 8);
        bottom.addView(plusOne, small3);
        bottom.addView(primary, new LinearLayout.LayoutParams(0, Ui.dp(this, 56), 1));
        root.addView(bottom);

        setContentView(root);
        updateSoundIcon();
        startSet(0);
    }

    private void updateSoundIcon() {
        boolean on = counter.isSoundOn();
        soundBtn.setText(on ? L.t("Ton an", "Sound on") : L.t("Ton aus", "Sound off"));
        soundBtn.setTextColor(on ? Ui.TEXT : Ui.MUTED);
        soundBtn.setBackground(Ui.rounded(this, Ui.SURFACE, 22));
    }

    /** Geführten Modus je nach Einstellung und Phase starten/stoppen. */
    private void updateGuide() {
        boolean on = !timed && settings.guided() && TempoGuide.usable(plan.tempo);
        guideBtn.setText(L.t("Tempo ", "Tempo ") + plan.tempoText());
        guideBtn.setTextColor(on ? Ui.ON_ACCENT : Ui.MUTED);
        guideBtn.setBackground(Ui.rounded(this, on ? Ui.ACCENT : Ui.SURFACE, 22));
        counter.setSlowest(on ? (plan.tempo[0] + plan.tempo[2] + plan.tempo[3]) * 1000L : 0);
        if (on && phase == COUNTING) {
            if (!guide.running()) guide.start(plan.tempo, Exercise.startsAtBottom(ex));
        } else {
            guide.stop();
            guideLabel.setText("");
        }
    }

    @Override public void onGuide(String label, float progress, int cycle) {
        guideLabel.setText(label + "  ·  " + cycle);
    }

    private boolean isLastSet() { return setIndex == reps.length - 1; }

    private void startSet(int i) {
        setIndex = i;
        phase = COUNTING;
        held = false;
        if (!timed) rec.startSet(); // Planks: erst nach dem Countdown (onHoldStart)
        counter.setEnabled(!manual);
        // Manuelle Eingabe: mit dem Zielwert vorbelegen, dann mit -1/+1 korrigieren
        if (manual && reps[setIndex] == 0) reps[setIndex] = plan.targets[setIndex];
        circle.setProgress(-1);
        circle.setMode(CounterPadView.COUNT);
        circle.setFooter(manual || timed ? "" : counter.motion() ? RepCounter.motionHint() : L.t("Nase hier antippen", "Tap with your nose"));
        if (timed) hold.start(plan.targets[setIndex]);
        render();
        updateGuide();
    }

    @Override public void onHoldStart() { rec.startSet(); render(); }

    @Override public void onHoldTick() { renderHold(); }

    @Override public void onHoldTarget() {
        if (settings.autoAdvance() && !(isLastSet() && plan.lastSetOpen)) endHold(plan.targets[setIndex]);
    }

    /** Plank beenden: weiter in die Pause, nach dem letzten Set auf Korrektur oder Abschluss warten. */
    private void endHold(int secs) {
        hold.stop();
        reps[setIndex] = secs;
        if (rec.setCount() <= setIndex) rec.startSet(); // schon im Countdown beendet
        rec.endSet();
        if (isLastSet()) {
            held = true;
            circle.setProgress(-1);
            render();
        } else {
            startRest();
        }
    }

    /** Gehaltene Zeit des letzten Sets korrigieren (in der Pause oder am Ende). */
    private void correct(int d) {
        if (phase != REST && !(phase == COUNTING && held)) return;
        reps[setIndex] = Math.max(0, reps[setIndex] + d);
        render();
    }

    private void renderHold() {
        boolean open = isLastSet() && plan.lastSetOpen;
        circle.setMain(held ? Exercise.clock(reps[setIndex]) : Exercise.clock(hold.shown(!open)));
        circle.setProgress(held ? -1f : hold.progress());
        circle.setSub(held ? L.t("gehalten", "held") : hold.holding()
                ? L.t("Set ", "Set ") + (setIndex + 1) + L.t(" von ", " of ") + reps.length + L.t("  ·  halten", "  ·  hold")
                : L.t("in Position gehen", "get into position"));
    }

    private void startRest() {
        rec.endSet();
        phase = REST;
        updateGuide();
        counter.setEnabled(false);
        restEnd = SystemClock.elapsedRealtime() + plan.restSeconds * 1000L;
        circle.setMode(CounterPadView.REST);
        circle.setFooter("");
        circle.setSub(L.t("Pause", "Rest"));
        render();
        handler.removeCallbacks(tick);
        handler.post(tick);
    }

    @Override public void onRep() {
        if (phase != COUNTING) return;
        reps[setIndex]++;
        rec.rep();
        circle.flash();
        int target = plan.targets[setIndex];
        if (reps[setIndex] == target) {
            counter.vibrate(150);
            if (!isLastSet() && settings.autoAdvance()) {
                counter.beep(ToneGenerator.TONE_PROP_ACK, 300);
                startRest();
                return;
            }
        }
        render();
    }

    /** Sit-ups: Weglegen des Handys nach dem Set nicht mitzählen. */
    private void dropPutDown() {
        if (phase == COUNTING && reps[setIndex] > 0 && counter.takeBack()) { reps[setIndex]--; rec.undoRep(); render(); }
    }

    private void onPrimary() {
        if (phase == COUNTING) {
            dropPutDown();
            if (timed && hold.running()) endHold(hold.seconds());
            else if (isLastSet()) finishWorkout();
            else startRest();
        } else if (phase == REST) {
            handler.removeCallbacks(tick);
            startSet(setIndex + 1);
        } else {
            finish();
        }
    }

    private void render() {
        title.setText(plan.name);
        setRow.removeAllViews();
        for (int i = 0; i < reps.length; i++) {
            boolean done = i < setIndex || phase == DONE || (i == setIndex && phase == REST);
            boolean cur = i == setIndex && phase == COUNTING;
            String label = done ? String.valueOf(reps[i]) : String.valueOf(plan.targets[i]);
            boolean met = done && reps[i] >= plan.targets[i];
            int fg = cur ? Ui.ON_ACCENT : (done ? (met ? Ui.ACCENT_TEXT : Ui.WARN) : Ui.MUTED);
            TextView t = Ui.title(this, label, 17, fg);
            t.setGravity(Gravity.CENTER);
            int bg = cur ? Ui.ACCENT : (done ? (met ? Ui.ACCENT_SOFT : Ui.WARN_SOFT) : Ui.SURFACE);
            t.setBackground(Ui.rounded(this, bg, 12));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, Ui.dp(this, 42), 1);
            lp.leftMargin = lp.rightMargin = Ui.dp(this, 3);
            setRow.addView(t, lp);
        }
        if (phase == DONE) return;

        int target = plan.targets[setIndex];
        if (phase == COUNTING && timed) {
            renderHold();
            boolean open = isLastSet() && plan.lastSetOpen;
            hint.setText(held ? L.t("Zu spät getippt? Mit −5 s / +5 s korrigieren.", "Tapped too late? Correct with −5 s / +5 s.")
                    : (open ? L.t("Letztes Set: mindestens ", "Last set: at least ") : L.t("Ziel: ", "Goal: ")) + Exercise.value(ex, target)
                    + L.t(". Tippen beendet das Set.", ". Tap to end the set."));
            primary.setText(held ? L.t("Session beenden", "Finish session") : L.t("Set beenden", "End set"));
            minus.setVisibility(held ? View.VISIBLE : View.GONE);
            plusOne.setVisibility(held ? View.VISIBLE : View.GONE);
            plus15.setVisibility(View.GONE);
        } else if (phase == COUNTING) {
            circle.setMain(String.valueOf(reps[setIndex]));
            int left = target - reps[setIndex];
            boolean open = isLastSet() && plan.lastSetOpen;
            if (manual) {
                circle.setSub(L.t("geschafft?", "done?"));
                hint.setText((open ? L.t("Ziel: mindestens ", "Goal: at least ") + target : L.t("Ziel: ", "Goal: ") + target)
                        + L.t(". Nach dem Set mit −1 / +1 eintragen, was du geschafft hast.",
                        ". After the set, use −1 / +1 to enter what you did."));
            } else {
                circle.setSub(L.t("Set ", "Set ") + (setIndex + 1) + L.t(" von ", " of ") + reps.length + "  ·  "
                        + (left > 0 ? L.t("noch ", "") + left + L.t("", " to go")
                        : (open ? L.t("weiter so!", "keep going!") : L.t("Ziel erreicht", "goal reached"))));
                hint.setText(open ? L.t("Letztes Set: mindestens " + target + ", gern mehr", "Last set: at least " + target + ", more is welcome")
                        : L.t("Ziel: ", "Goal: ") + target);
            }
            primary.setText(isLastSet() ? L.t("Session beenden", "Finish session")
                    : (manual ? L.t("Set fertig", "Set done") : L.t("Set beenden", "End set")));
            minus.setVisibility(View.VISIBLE);
            plusOne.setVisibility(manual || counter.motion() ? View.VISIBLE : View.GONE);
            plus15.setVisibility(View.GONE);
        } else if (phase == REST) {
            hint.setText(L.t("Nächstes Set: ", "Next set: ") + Exercise.value(ex, plan.targets[setIndex + 1]));
            primary.setText(timed ? L.t("Weiter", "Next") : L.t("Pause überspringen", "Skip rest"));
            minus.setVisibility(timed ? View.VISIBLE : View.GONE);
            plusOne.setVisibility(timed ? View.VISIBLE : View.GONE);
            plus15.setVisibility(View.VISIBLE);
        }
    }

    public static String duration(long ms) {
        long s = Math.round(ms / 1000.0);
        if (s >= 3600) return String.format(java.util.Locale.GERMANY, "%d:%02d:%02d", s / 3600, (s / 60) % 60, s % 60);
        return String.format(java.util.Locale.GERMANY, "%d:%02d", s / 60, s % 60);
    }

    /** Kurzer Text mit Dauer, aktiver Zeit und Schnitt pro Wiederholung. */
    public static String metricsText(Session s) {
        StringBuilder b = new StringBuilder();
        b.append(L.t("Dauer ", "Duration ")).append(duration(s.durationMs()));
        if (s.activeMs() > 0) b.append(L.t("  ·  aktiv ", "  ·  active ")).append(duration(s.activeMs()));
        java.util.List<Long> d = s.repDurations();
        if (!d.isEmpty()) {
            long sum = 0;
            for (long v : d) sum += v;
            b.append("  ·  Ø ").append(String.format(L.locale(), "%.1f", sum / 1000.0 / d.size()))
                    .append(L.t(" s pro Wdh.", " s per rep"));
        }
        return b.toString();
    }

    private void finishWorkout() {
        phase = DONE;
        guide.stop();
        guideLabel.setText("");
        counter.setEnabled(false);
        handler.removeCallbacks(tick);
        Session s = save();
        int total = s.total();
        boolean met = s.allTargetsMet();
        String msg = Programs.afterSession(this, plan, met);
        if (msg != null) {
            // eigener Trainingsplan: Text kommt aus Programs
        } else if (met) {
            Plan next = PlanStore.get(this).next(plan);
            if (next != null) {
                settings.setPlanId(ex, next.id);
                msg = L.t("Alle Ziele geschafft! Nächstes Mal: ", "All goals reached! Next time: ") + next.name;
            } else if (plan.custom()) {
                msg = L.t("Alle Ziele geschafft! Erhöhe die Werte deines Levels, wenn es zu leicht war.",
                        "All goals reached! Raise your level's values if it was too easy.");
            } else {
                msg = L.t("Alle Ziele geschafft! Du bist auf dem höchsten Level.", "All goals reached! You are at the top level.");
            }
        } else {
            msg = L.t("Nicht alle Ziele erreicht. Das Level bleibt gleich.", "Not all goals reached. The level stays the same.");
        }
        circle.setMode(CounterPadView.DONE);
        circle.setFooter("");
        circle.setProgress(-1);
        circle.setMain(timed ? Exercise.clock(total) : String.valueOf(total));
        circle.setSub(timed ? L.t("gesamt gehalten", "held in total") : L.t("gesamt", "total"));
        String day = Programs.dayStatus(this, settings);
        hint.setText(msg + (day.length() > 0 ? "\n" + day : "") + "\n" + metricsText(s));
        primary.setText(L.t("Fertig", "Done"));
        minus.setVisibility(View.GONE);
        plus15.setVisibility(View.GONE);
        plusOne.setVisibility(View.GONE);
        render();
        title.setText(plan.name + "  ·  " + L.t("fertig", "done"));
        counter.beep(ToneGenerator.TONE_PROP_ACK, 400);
    }

    private Session save() {
        if (saved) return savedSession;
        int n = setIndex + 1;
        int[] sets = new int[n];
        System.arraycopy(reps, 0, sets, 0, n);
        savedSession = rec.build(Session.TRAINING, plan.id, sets, plan.targets.clone(), ex);
        savedSession.planName = plan.name;
        SessionRepository.get(this).add(savedSession);
        saved = true;
        return savedSession;
    }

    @Override public void onBackPressed() {
        if (phase == DONE || saved) { finish(); return; }
        if (hold.holding()) endHold(hold.seconds()); // gehaltene Zeit nicht verlieren
        dropPutDown();
        int done = 0;
        for (int r : reps) done += r;
        if (done == 0) { finish(); return; }
        new AlertDialog.Builder(this)
                .setTitle(L.t("Session abbrechen?", "Stop session?"))
                .setMessage(L.t("Du hast schon " + Exercise.amount(ex, done) + " gemacht. Sollen sie gespeichert werden? Das Level steigt dabei nicht.",
                        "You already did " + Exercise.amount(ex, done) + ". Save them? The level will not go up."))
                .setPositiveButton(L.t("Speichern", "Save"), new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface d, int w) {
                        save();
                        Toast.makeText(WorkoutActivity.this, L.t("Gespeichert", "Saved"), Toast.LENGTH_SHORT).show();
                        finish();
                    }
                })
                .setNegativeButton(L.t("Verwerfen", "Discard"), new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface d, int w) { finish(); }
                })
                .setNeutralButton(L.t("Weiter", "Continue"), null)
                .show();
    }

    @Override protected void onResume() {
        super.onResume();
        counter.start();
        if (phase == REST) { handler.removeCallbacks(tick); handler.post(tick); }
        if (phase == COUNTING) updateGuide();
        if (timed && phase == COUNTING && !held && !hold.running()) hold.start(plan.targets[setIndex]);
    }

    @Override protected void onPause() {
        super.onPause();
        // Plank unterbrochen (z. B. Anruf): bis hierher zählt. Im Countdown beginnt er beim Zurückkehren neu.
        if (timed && phase == COUNTING && !held && !saved && hold.holding()) endHold(hold.seconds());
        hold.stop();
        counter.stop();
        guide.stop();
        // Der Pausentimer läuft über die Endzeit weiter und wird beim Zurückkehren nachgeholt.
        handler.removeCallbacks(tick);
    }
}

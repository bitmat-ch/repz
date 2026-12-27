package app.liegestuetze;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.DialogInterface;
import android.media.ToneGenerator;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import app.liegestuetze.data.Exercise;
import app.liegestuetze.data.Session;
import app.liegestuetze.data.SessionRepository;
import app.liegestuetze.data.SetRecorder;
import app.liegestuetze.data.Settings;

/** Freies Training: einfach zählen, mit Lücke zum Rekord. */
public class PracticeActivity extends Activity implements RepCounter.Callback, HoldTimer.Listener {
    private Settings settings;
    private String ex;
    private boolean manual;
    private boolean timed; // Planks: Werte sind Sekunden
    private HoldTimer hold;
    private Button minus, plus;
    private RepCounter counter;
    private CounterPadView circle;
    private TextView gap, recordView, soundBtn, setsView;
    private final java.util.List<Integer> sets = new java.util.ArrayList<Integer>();
    private int count;
    private int record;
    private int initialRecord;
    private SetRecorder rec;
    private boolean recordAnnounced;

    @Override protected void onCreate(Bundle b) {
        Ui.init(this);
        super.onCreate(b);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        settings = new Settings(this);
        ex = settings.exercise();
        counter = new RepCounter(this, settings, ex, this);
        manual = counter.manual();
        timed = Exercise.timed(ex);
        hold = new HoldTimer(new android.os.Handler(android.os.Looper.getMainLooper()), counter, settings, this);
        for (Session s : Exercise.filter(SessionRepository.get(this).getSessions(), ex)) {
            // Rekord = meiste Wiederholungen in einem Satz am Stück
            if (Session.PRAXIS.equals(s.type)) for (int v : s.sets) record = Math.max(record, v);
        }
        initialRecord = record;
        rec = new SetRecorder();
        if (!timed) rec.startSet(); // Planks: erst nach dem Countdown (onHoldStart)

        LinearLayout root = Ui.vertical(this);
        root.setBackgroundColor(manual ? Ui.BG : (Ui.dark ? 0xFF000000 : Ui.BG));
        LinearLayout bar = Ui.horizontal(this);
        bar.setPadding(Ui.dp(this, 16), Ui.dp(this, 16), Ui.dp(this, 16), 0);
        TextView close = Ui.roundButton(this, "✕", L.t("Beenden", "Close"));
        close.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { onBackPressed(); }
        });
        bar.addView(close, new LinearLayout.LayoutParams(Ui.dp(this, 44), Ui.dp(this, 44)));
        TextView ttl = Ui.text(this, L.t("Freies Set · ", "Open set · ") + Exercise.name(ex), 15, Ui.MUTED, true);
        ttl.setPadding(Ui.dp(this, 12), 0, Ui.dp(this, 8), 0);
        ttl.setSingleLine(true);
        ttl.setEllipsize(android.text.TextUtils.TruncateAt.END);
        bar.addView(ttl, Ui.weight(1));
        soundBtn = Ui.text(this, "", 13, Ui.TEXT, true);
        soundBtn.setGravity(Gravity.CENTER);
        soundBtn.setPadding(Ui.dp(this, 12), 0, Ui.dp(this, 12), 0);
        soundBtn.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { counter.setSoundOn(!counter.isSoundOn()); updateSound(); }
        });
        bar.addView(soundBtn, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, Ui.dp(this, 44)));
        root.addView(bar);

        // Zählzone: Kennzahlen oben und große Tippfläche; die ganze Zone zählt Berührungen.
        LinearLayout zone = Ui.vertical(this);
        zone.setPadding(Ui.dp(this, 16), Ui.dp(this, 14), Ui.dp(this, 16), 0);
        LinearLayout info = Ui.horizontal(this);
        recordView = Ui.title(this, "", 17, Ui.ACCENT_TEXT);
        info.addView(recordView, Ui.weight(1));
        gap = Ui.text(this, "", 14, Ui.MUTED, true);
        info.addView(gap);
        zone.addView(info);
        setsView = Ui.text(this, "", 14, Ui.MUTED, false);
        zone.addView(setsView, Ui.fillWidth(this, 0, 4));
        circle = new CounterPadView(this);
        circle.setFooter(manual ? L.t("Fläche oder +1 tippen", "Tap the pad or +1") : counter.motion() ? RepCounter.motionHint() : L.t("Nase hier antippen", "Tap with your nose"));
        LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1);
        clp.topMargin = Ui.dp(this, 12);
        zone.addView(circle, clp);
        if (timed) {
            zone.setOnTouchListener(new View.OnTouchListener() {
                @Override public boolean onTouch(View v, android.view.MotionEvent e) {
                    if (e.getActionMasked() == android.view.MotionEvent.ACTION_DOWN) onPadTap();
                    return true;
                }
            });
        } else if (!manual) {
            counter.attachTouch(zone);
        } else {
            circle.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) { onRep(); }
            });
        }
        root.addView(zone, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1));

        LinearLayout bottom = Ui.horizontal(this);
        bottom.setPadding(Ui.dp(this, 16), Ui.dp(this, 14), Ui.dp(this, 16), Ui.dp(this, 20));
        minus = Ui.secondary(this, timed ? "−5 s" : "−1");
        if (timed) minus.setPadding(0, 0, 0, 0);
        minus.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { if (timed) correct(-5); else if (count > 0) { counter.corrected(); count--; rec.undoRep(); render(); } }
        });
        LinearLayout.LayoutParams mlp = new LinearLayout.LayoutParams(Ui.dp(this, 64), Ui.dp(this, 56));
        mlp.rightMargin = Ui.dp(this, 10);
        bottom.addView(minus, mlp);
        if (manual || counter.motion() || timed) {
            plus = Ui.secondary(this, timed ? "+5 s" : "+1");
            if (timed) plus.setPadding(0, 0, 0, 0);
            plus.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) { if (timed) correct(5); else { counter.corrected(); onRep(); } }
            });
            LinearLayout.LayoutParams plp = new LinearLayout.LayoutParams(Ui.dp(this, 64), Ui.dp(this, 56));
            plp.rightMargin = Ui.dp(this, 10);
            bottom.addView(plus, plp);
        }
        Button next = Ui.secondary(this, L.t("Neues Set", "New set"));
        next.setTextSize(16);
        next.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { nextSet(); }
        });
        LinearLayout.LayoutParams nlp = new LinearLayout.LayoutParams(0, Ui.dp(this, 56), 1);
        nlp.rightMargin = Ui.dp(this, 10);
        bottom.addView(next, nlp);
        Button done = Ui.primary(this, L.t("Abschließen", "Finish"));
        done.setTextSize(16);
        done.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { finishPractice(); }
        });
        bottom.addView(done, new LinearLayout.LayoutParams(0, Ui.dp(this, 56), 1));
        root.addView(bottom);
        setContentView(root);
        counter.setEnabled(!manual);
        updateSound();
        render();
    }

    private void updateSound() {
        boolean on = counter.isSoundOn();
        soundBtn.setText(on ? L.t("Ton an", "Sound on") : L.t("Ton aus", "Sound off"));
        soundBtn.setTextColor(on ? Ui.TEXT : Ui.MUTED);
        soundBtn.setBackground(Ui.rounded(this, Ui.SURFACE, 22));
    }

    private int setsTotal() {
        int t = 0;
        for (int v : sets) t += v;
        return t;
    }

    /** Aktuellen Satz abschließen und einen neuen bei 0 beginnen. */
    private void nextSet() {
        if (hold.running()) endHold();
        dropPutDown();
        if (count == 0) {
            Toast.makeText(this, L.t("Das aktuelle Set ist noch leer", "The current set is still empty"), Toast.LENGTH_SHORT).show();
            return;
        }
        sets.add(count);
        count = 0;
        rec.endSet();
        if (timed) hold.start(0); else rec.startSet();
        counter.setEnabled(!manual); // neue Startlage, sonst zählt das Hinlegen
        recordAnnounced = false;
        record = Math.max(record, sets.get(sets.size() - 1));
        counter.beep(ToneGenerator.TONE_PROP_ACK, 250);
        render();
    }

    private void render() {
        int now = hold.holding() ? hold.seconds() : count;
        if (timed) renderHold(); else circle.setMain(String.valueOf(count));
        circle.setSub(hold.running() && !hold.holding() ? L.t("in Position gehen", "get into position") : L.t("Set ", "Set ") + (sets.size() + 1));
        if (sets.isEmpty()) {
            setsView.setText(L.t("Set 1", "Set 1"));
        } else {
            StringBuilder sb = new StringBuilder(L.t("Bisher: ", "So far: "));
            for (int i = 0; i < sets.size(); i++) sb.append(i > 0 ? " \u00b7 " : "").append(Exercise.value(ex, sets.get(i)));
            sb.append(L.t("   (gesamt ", "   (total ")).append(Exercise.value(ex, setsTotal() + now)).append(")");
            setsView.setText(sb.toString());
        }
        gap.setText(L.t("bis zum Peak: ", "to peak: ") + Exercise.value(ex, Math.max(0, record - now)));
        recordView.setText(L.t("Peak ", "Peak ") + Exercise.value(ex, Math.max(record, now)));
    }

    @Override public void onHoldStart() { rec.startSet(); render(); }

    @Override public void onHoldTick() { render(); }

    @Override public void onHoldTarget() { }

    /** Planks: Zeit stoppen und übernehmen; im Countdown nur abbrechen. */
    private void endHold() {
        if (hold.holding()) {
            count = hold.seconds();
            rec.endSet();
        }
        hold.stop();
        render();
    }

    private void onPadTap() {
        if (hold.canTap()) endHold();
        else if (!hold.running() && count == 0) { hold.start(0); render(); }
    }

    private void renderHold() {
        circle.setMain(Exercise.clock(hold.running() ? hold.shown(false) : count));
        circle.setFooter(hold.running() ? (hold.holding() ? L.t("Tippen zum Beenden", "Tap to stop") : "")
                : count == 0 ? L.t("Tippen zum Starten", "Tap to start") : "");
        minus.setVisibility(count > 0 && !hold.running() ? View.VISIBLE : View.GONE);
        plus.setVisibility(count > 0 && !hold.running() ? View.VISIBLE : View.GONE);
    }

    /** Gehaltene Zeit nachträglich korrigieren. */
    private void correct(int d) {
        if (count > 0) { count = Math.max(1, count + d); render(); }
    }

    @Override public void onRep() {
        count++;
        rec.rep();
        circle.flash();
        if (record > 0 && count == record + 1 && !recordAnnounced) {
            recordAnnounced = true;
            counter.beep(ToneGenerator.TONE_PROP_ACK, 400);
            counter.vibrate(300);
            Toast.makeText(this, L.t("Neuer Peak!", "New peak!"), Toast.LENGTH_SHORT).show();
        }
        render();
    }

    /** Sit-ups: Weglegen des Handys nach dem Set nicht mitzählen. */
    private void dropPutDown() {
        if (count > 0 && counter.takeBack()) { count--; rec.undoRep(); render(); }
    }

    private void finishPractice() {
        if (hold.running()) endHold();
        dropPutDown();
        if (count > 0) { sets.add(count); count = 0; }
        if (!sets.isEmpty()) {
            int[] arr = new int[sets.size()];
            int best = 0;
            for (int i = 0; i < arr.length; i++) { arr[i] = sets.get(i); best = Math.max(best, arr[i]); }
            SessionRepository.get(this).add(rec.build(Session.PRAXIS, null, arr, new int[0], ex));
            String msg = L.t(Exercise.amount(ex, setsTotal()) + " in " + arr.length + (arr.length == 1 ? " Set" : " Sets") + " gespeichert",
                    Exercise.amount(ex, setsTotal()) + " in " + arr.length + (arr.length == 1 ? " set" : " sets") + " saved");
            if (best > initialRecord) msg = L.t("Neuer Peak: " + Exercise.value(ex, best) + " am Stück! ", "New peak: " + Exercise.value(ex, best) + " in a row! ") + msg;
            Toast.makeText(this, msg, Toast.LENGTH_LONG).show();
        }
        finish();
    }

    @Override public void onBackPressed() {
        if (hold.running()) endHold();
        dropPutDown();
        if (count == 0 && sets.isEmpty()) { finish(); return; }
        new AlertDialog.Builder(this)
                .setTitle(L.t("Freies Set beenden?", "End open set?"))
                .setMessage(L.t("Speichern: ", "Save: ") + Exercise.amount(ex, setsTotal() + count) + "?")
                .setPositiveButton(L.t("Speichern", "Save"), new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface d, int w) { finishPractice(); }
                })
                .setNegativeButton(L.t("Verwerfen", "Discard"), new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface d, int w) { finish(); }
                })
                .setNeutralButton(L.t("Weiter", "Continue"), null)
                .show();
    }

    @Override protected void onResume() { super.onResume(); if (!manual) counter.start(); }

    @Override protected void onPause() {
        super.onPause();
        if (hold.running()) endHold(); // z. B. Anruf: bis hierher zählt
        counter.stop();
    }
}

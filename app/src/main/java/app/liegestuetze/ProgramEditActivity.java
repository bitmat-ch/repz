package app.liegestuetze;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.DialogInterface;
import android.content.res.ColorStateList;
import android.os.Bundle;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.List;

import app.liegestuetze.data.Exercise;
import app.liegestuetze.data.Plan;
import app.liegestuetze.data.Presets;
import app.liegestuetze.data.Program;
import app.liegestuetze.data.ProgramGenerator;
import app.liegestuetze.data.ProgramStore;
import app.liegestuetze.data.Schedule;
import app.liegestuetze.data.Settings;

/**
 * Trainingsplan anlegen oder bearbeiten: Name, Trainingstage, Vorschlag aus Ziel, Einheiten.
 * Beim Standardplan sind nur die Trainingstage änderbar.
 */
public class ProgramEditActivity extends Activity {
    static final String EXTRA_ID = "programId";
    static final String EXTRA_MAX = "max";

    private Settings settings;
    private String ex;
    private Program original; // null = neu
    private boolean std;

    private int mode = Schedule.FIXED, mask = Schedule.standard().mask, count = 3;
    private final List<Program.Step> steps = new ArrayList<Program.Step>();
    private int goal, baseMax;
    /** Aktuelle Einheit des Plans (wird beim Löschen davor und beim Neuberechnen nachgeführt). */
    private int pos;
    /** Eingaben (Maximum, Ziel, Art, Trainingstage), aus denen die Einheiten zuletzt berechnet wurden; null = nie. */
    private String genKey;
    /** Einheiten nach dem Berechnen von Hand geändert. */
    private boolean manualEdits;

    private EditText nameEdit, maxEdit, goalEdit;
    private LinearLayout modeBox, daysBox, stepsBox;
    private TextView[] modePills;
    private TextView estimate, styleDesc, stepsSum;
    private Spinner styleSpinner;
    private CheckBox repeatBox;

    @Override protected void onCreate(Bundle b) {
        Ui.init(this);
        super.onCreate(b);
        settings = new Settings(this);
        ex = settings.exercise();
        String id = getIntent().getStringExtra(EXTRA_ID);
        original = id == null ? null : ProgramStore.get(this).find(ex, id);
        std = original != null && original.standard();

        LinearLayout root = Ui.vertical(this);
        root.setBackgroundColor(Ui.BG);
        root.addView(Ui.topBar(this, original == null ? L.t("Neuer Trainingsplan", "New training plan")
                : std ? L.t("Standard-Level", "Standard levels") : L.t("Plan bearbeiten", "Edit plan")));
        ScrollView scroll = new ScrollView(this);
        LinearLayout c = Ui.vertical(this);
        int p = Ui.dp(this, 20);
        c.setPadding(p, p / 2, p, p);

        if (std) {
            c.addView(Ui.text(this, L.t("Der Standardplan führt durch die 72 eingebauten Level (8 Level × 3 Stufen × Basis/Plus/Max). Nach jeder geschafften Session geht es eine Stufe hoch. Die Level selbst änderst du unter „Level wählen“.",
                    "The standard plan leads through the 72 built-in levels (8 levels × 3 steps × Base/Plus/Max). After each completed session you move up one step. Edit the levels themselves under “Choose level”."), 14, Ui.MUTED, false));
        } else {
            c.addView(section(L.t("Name", "Name")));
            nameEdit = edit(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
            c.addView(nameEdit);
        }

        // Trainingstage
        c.addView(section(L.t("Trainingstage", "Training days")));
        LinearLayout pills = Ui.pillGroup(this);
        String[] labels = {L.t("Feste Tage", "Fixed days"), L.t("Pro Woche", "Per week"), L.t("Pro Monat", "Per month"), L.t("Frei", "Free")};
        final int[] modes = {Schedule.FIXED, Schedule.PER_WEEK, Schedule.PER_MONTH, Schedule.FREE};
        modePills = new TextView[4];
        for (int i = 0; i < 4; i++) {
            final int m = modes[i];
            modePills[i] = Ui.pill(this, labels[i]);
            modePills[i].setTextSize(13);
            modePills[i].setPadding(Ui.dp(this, 6), 0, Ui.dp(this, 6), 0);
            modePills[i].setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) { mode = m; renderSchedule(); updateEstimate(); }
            });
            pills.addView(modePills[i], new LinearLayout.LayoutParams(0, Ui.dp(this, 40), 1));
        }
        c.addView(pills, Ui.fillWidth(this, 0, 0));
        modeBox = Ui.vertical(this);
        c.addView(modeBox, Ui.fillWidth(this, 0, 10));
        daysBox = Ui.horizontal(this);

        if (!std) {
            // Vorschlag aus Ziel
            c.addView(section(L.t("Vorschlag aus deinem Ziel", "Suggestion from your goal")));
            String unit = Exercise.timed(ex) ? L.t(", Sekunden)", ", seconds)") : ")";
            LinearLayout r1 = Ui.horizontal(this);
            r1.addView(Ui.text(this, L.t("Maximum jetzt (am Stück", "Max now (in a row") + unit, 16, Ui.TEXT, false), Ui.weight(1));
            maxEdit = edit(InputType.TYPE_CLASS_NUMBER);
            r1.addView(maxEdit, new LinearLayout.LayoutParams(Ui.dp(this, 90), ViewGroup.LayoutParams.WRAP_CONTENT));
            c.addView(r1);
            LinearLayout r2 = Ui.horizontal(this);
            r2.addView(Ui.text(this, L.t("Ziel (am Stück", "Goal (in a row") + unit, 16, Ui.TEXT, false), Ui.weight(1));
            goalEdit = edit(InputType.TYPE_CLASS_NUMBER);
            r2.addView(goalEdit, new LinearLayout.LayoutParams(Ui.dp(this, 90), ViewGroup.LayoutParams.WRAP_CONTENT));
            c.addView(r2, Ui.fillWidth(this, 0, 4));
            android.text.TextWatcher w = new android.text.TextWatcher() {
                @Override public void beforeTextChanged(CharSequence s, int a, int b2, int c2) {}
                @Override public void onTextChanged(CharSequence s, int a, int b2, int c2) {}
                @Override public void afterTextChanged(android.text.Editable e) { updateEstimate(); }
            };
            maxEdit.addTextChangedListener(w);
            goalEdit.addTextChangedListener(w);

            c.addView(Ui.text(this, L.t("Art der Sessions", "Kind of sessions"), 14, Ui.MUTED, false), Ui.fillWidth(this, 0, 10));
            styleSpinner = new Spinner(this, Spinner.MODE_DIALOG);
            styleSpinner.setAdapter(new ArrayAdapter<String>(this, android.R.layout.simple_spinner_dropdown_item, ProgramGenerator.styleNames()));
            styleSpinner.setBackground(Ui.rounded(this, Ui.SURFACE, 12));
            styleSpinner.setOnItemSelectedListener(new android.widget.AdapterView.OnItemSelectedListener() {
                @Override public void onItemSelected(android.widget.AdapterView<?> parent, View view, int pos, long id) {
                    styleDesc.setText(ProgramGenerator.styleDescription(pos));
                }
                @Override public void onNothingSelected(android.widget.AdapterView<?> parent) {}
            });
            c.addView(styleSpinner, Ui.fillWidth(this, 52, 4));
            styleDesc = Ui.text(this, "", 13, Ui.MUTED, false);
            c.addView(styleDesc, Ui.fillWidth(this, 0, 6));
            estimate = Ui.text(this, "", 14, Ui.ACCENT_TEXT, true);
            c.addView(estimate, Ui.fillWidth(this, 0, 8));
            Button gen = Ui.secondary(this, L.t("Plan vorschlagen", "Suggest plan"));
            gen.setTextSize(16);
            gen.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) { generate(true); }
            });
            c.addView(gen, Ui.fillWidth(this, 50, 8));

            // Einheiten
            c.addView(section(L.t("Einheiten", "Units")));
            c.addView(Ui.text(this, L.t("Antippen = ändern, ✕ = löschen. Werte mit + am Ende: letztes Set so viele wie möglich.",
                    "Tap = edit, ✕ = delete. Values ending in +: last set as many as possible."), 13, Ui.MUTED, false));
            stepsBox = Ui.vertical(this);
            c.addView(stepsBox, Ui.fillWidth(this, 0, 6));
            stepsSum = Ui.text(this, "", 13, Ui.MUTED, false);
            c.addView(stepsSum, Ui.fillWidth(this, 0, 4));
            LinearLayout addRow = Ui.horizontal(this);
            Button addS = Ui.secondary(this, L.t("+ Session", "+ Session"));
            addS.setTextSize(15);
            addS.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) { editStep(-1, false); }
            });
            addRow.addView(addS, new LinearLayout.LayoutParams(0, Ui.dp(this, 48), 1));
            Button addT = Ui.secondary(this, L.t("+ Max-Check", "+ Max check"));
            addT.setTextSize(15);
            addT.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    int wk = steps.isEmpty() ? 1 : steps.get(steps.size() - 1).week;
                    steps.add(Program.Step.maxCheck(wk, 0));
                    manualEdits = true;
                    renderSteps();
                }
            });
            LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(0, Ui.dp(this, 48), 1);
            tlp.leftMargin = Ui.dp(this, 10);
            addRow.addView(addT, tlp);
            c.addView(addRow, Ui.fillWidth(this, 0, 8));
            repeatBox = new CheckBox(this);
            repeatBox.setText(L.t("Einheit wiederholen, wenn nicht alle Ziele erreicht wurden", "Repeat a unit if not all targets were reached"));
            repeatBox.setTextColor(Ui.TEXT);
            repeatBox.setTextSize(15);
            c.addView(repeatBox, Ui.fillWidth(this, 0, 8));
        }

        // Aktionen
        Button save = Ui.primary(this, std ? L.t("Speichern", "Save") : L.t("Speichern und aktivieren", "Save and activate"));
        save.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { save(true); }
        });
        c.addView(save, Ui.fillWidth(this, 56, 24));
        if (original != null && !std) {
            Button keep = Ui.secondary(this, L.t("Nur speichern", "Save only"));
            keep.setTextSize(16);
            keep.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) { save(false); }
            });
            c.addView(keep, Ui.fillWidth(this, 52, 10));
            Button restart = Ui.secondary(this, L.t("Fortschritt zurücksetzen", "Restart plan"));
            restart.setTextSize(16);
            restart.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    new AlertDialog.Builder(ProgramEditActivity.this)
                            .setTitle(L.t("Fortschritt zurücksetzen?", "Restart plan?"))
                            .setMessage(L.t("Der Plan beginnt wieder bei Einheit 1. Deine Sessions im Logbuch bleiben erhalten.",
                                    "The plan starts again at unit 1. Your sessions in the logbook are kept."))
                            .setPositiveButton(L.t("Zurücksetzen", "Restart"), new DialogInterface.OnClickListener() {
                                @Override public void onClick(DialogInterface d, int w) {
                                    pos = 0;
                                    ProgramStore.get(ProgramEditActivity.this).setPosition(original, 0);
                                    Toast.makeText(ProgramEditActivity.this, L.t("Plan beginnt wieder bei Einheit 1", "Plan restarts at unit 1"), Toast.LENGTH_SHORT).show();
                                }
                            })
                            .setNegativeButton(L.t("Abbrechen", "Cancel"), null)
                            .show();
                }
            });
            c.addView(restart, Ui.fillWidth(this, 52, 10));
            Button del = Ui.secondary(this, L.t("Plan löschen", "Delete plan"));
            del.setTextSize(16);
            del.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) { confirmDelete(); }
            });
            c.addView(del, Ui.fillWidth(this, 52, 10));
        }

        scroll.addView(c);
        root.addView(scroll, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1));
        setContentView(root);

        // Werte einsetzen
        Schedule s = original != null ? original.schedule : Schedule.standard();
        mode = s.mode;
        mask = s.mask == 0 ? Schedule.standard().mask : s.mask;
        count = s.count;
        if (!std) {
            int max = getIntent().getIntExtra(EXTRA_MAX, 0);
            if (original != null) {
                nameEdit.setText(original.name);
                steps.addAll(original.steps);
                goal = original.goal;
                baseMax = original.baseMax;
                repeatBox.setChecked(original.repeatOnFail);
                pos = ProgramStore.get(this).position(original);
                if (max <= 0) max = original.baseMax;
            } else {
                nameEdit.setText(L.t("Mein Plan", "My plan"));
                repeatBox.setChecked(true);
                if (max <= 0) max = settings.maxReps(ex);
            }
            if (max <= 0) max = Exercise.PULLUP.equals(ex) ? 5 : Exercise.timed(ex) ? 60 : 20;
            maxEdit.setText(String.valueOf(max));
            if (goal <= 0) goal = suggestedGoal(max);
            goalEdit.setText(String.valueOf(goal));
            renderSteps();
            if (original == null) {
                generate(false);
            } else if (original.goal > 0 && original.baseMax > 0) {
                // Berechneter Plan: Änderungen an den Eingaben beim Speichern bemerken, aber nichts ungefragt ersetzen.
                genKey = key();
                manualEdits = true;
            }
        }
        renderSchedule();
        updateEstimate();
    }

    /** Ein sinnvolles erstes Ziel: gut 50 % mehr als jetzt, gerundet. */
    private int suggestedGoal(int max) {
        int g = (int) Math.round(max * 1.5);
        if (g >= 20) g = (int) (Math.ceil(g / 5.0) * 5);
        return Math.max(max + 2 * Exercise.step(ex), g);
    }

    private Schedule schedule() { return new Schedule(mode, mask, count); }

    private String key() {
        return num(maxEdit) + "/" + num(goalEdit) + "/" + styleSpinner.getSelectedItemPosition() + "/" + mode + "/" + mask + "/" + count;
    }

    private void renderSchedule() {
        int[] modes = {Schedule.FIXED, Schedule.PER_WEEK, Schedule.PER_MONTH, Schedule.FREE};
        for (int i = 0; i < 4; i++) Ui.stylePill(this, modePills[i], modes[i] == mode);
        modeBox.removeAllViews();
        if (mode == Schedule.FIXED) {
            daysBox.removeAllViews();
            String[] n = Schedule.dayNames();
            for (int i = 0; i < 7; i++) {
                final int d = i;
                boolean on = (mask & (1 << i)) != 0;
                TextView t = Ui.text(this, n[i], 15, on ? Ui.ON_ACCENT : Ui.MUTED, true);
                t.setGravity(Gravity.CENTER);
                t.setBackground(Ui.rounded(this, on ? Ui.ACCENT : Ui.SURFACE, 12));
                t.setOnClickListener(new View.OnClickListener() {
                    @Override public void onClick(View v) { mask ^= (1 << d); renderSchedule(); updateEstimate(); }
                });
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, Ui.dp(this, 44), 1);
                lp.leftMargin = lp.rightMargin = Ui.dp(this, 2);
                daysBox.addView(t, lp);
            }
            if (daysBox.getParent() != null) ((ViewGroup) daysBox.getParent()).removeView(daysBox);
            modeBox.addView(daysBox);
            modeBox.addView(Ui.text(this, L.t("Tipp: mit einem Ruhetag dazwischen, z. B. Mo, Mi, Fr.", "Tip: leave a rest day in between, e.g. Mon, Wed, Fri."), 13, Ui.MUTED, false), Ui.fillWidth(this, 0, 6));
        } else if (mode == Schedule.PER_WEEK || mode == Schedule.PER_MONTH) {
            final int maxCount = mode == Schedule.PER_WEEK ? 7 : 31;
            count = Math.max(1, Math.min(maxCount, count));
            LinearLayout row = Ui.horizontal(this);
            row.addView(Ui.text(this, mode == Schedule.PER_WEEK ? L.t("Tage pro Woche", "Days per week") : L.t("Tage pro Monat", "Days per month"), 16, Ui.TEXT, false), Ui.weight(1));
            row.addView(stepBtn("−", new View.OnClickListener() {
                @Override public void onClick(View v) { count = Math.max(1, count - 1); renderSchedule(); updateEstimate(); }
            }));
            TextView val = Ui.text(this, String.valueOf(count), 20, Ui.ACCENT_TEXT, true);
            val.setGravity(Gravity.CENTER);
            row.addView(val, new LinearLayout.LayoutParams(Ui.dp(this, 56), ViewGroup.LayoutParams.WRAP_CONTENT));
            row.addView(stepBtn("+", new View.OnClickListener() {
                @Override public void onClick(View v) { count = Math.min(maxCount, count + 1); renderSchedule(); updateEstimate(); }
            }));
            modeBox.addView(row);
            modeBox.addView(Ui.text(this, L.t("Die App verteilt die Tage gleichmäßig und empfiehlt nach einem Trainingstag einen Ruhetag, solange es zeitlich reicht.",
                    "The app spreads the days evenly and suggests a rest day after training as long as there is time."), 13, Ui.MUTED, false), Ui.fillWidth(this, 0, 6));
        } else {
            modeBox.addView(Ui.text(this, L.t("Keine festen Tage. Trainiere, wann es passt; für die Planberechnung gelten 3 Tage pro Woche.",
                    "No fixed days. Train whenever it suits you; the plan assumes 3 days per week."), 13, Ui.MUTED, false));
        }
    }

    private int num(EditText e) {
        try { return Integer.parseInt(e.getText().toString().trim()); } catch (NumberFormatException x) { return 0; }
    }

    private void updateEstimate() {
        if (std || estimate == null) return;
        int max = num(maxEdit), g = num(goalEdit);
        if (max <= 0 || g <= 0) { estimate.setText(""); return; }
        if (g <= max) {
            estimate.setText(L.t("Das Ziel sollte über deinem Maximum liegen.", "The goal should be above your max."));
            return;
        }
        int pw = schedule().perWeek();
        int weeks = ProgramGenerator.weeksToGoal(max, g, ex, pw);
        String t = L.t("Geschätzt ≈ " + weeks + " Wochen bei " + pw + " Trainingstagen pro Woche",
                "Estimated ≈ " + weeks + " weeks at " + pw + " training days per week");
        if (weeks > ProgramGenerator.MAX_WEEKS) {
            t += L.t(". Der Plan deckt die ersten " + ProgramGenerator.MAX_WEEKS + " Wochen ab, danach einen neuen Plan berechnen.",
                    ". The plan covers the first " + ProgramGenerator.MAX_WEEKS + " weeks; then create a new one.");
        }
        estimate.setText(t);
    }

    private void generate(boolean confirm) {
        final int max = num(maxEdit), g = num(goalEdit);
        if (max <= 0 || g <= max) {
            Toast.makeText(this, L.t("Bitte Maximum und ein höheres Ziel eintragen", "Please enter your max and a higher goal"), Toast.LENGTH_SHORT).show();
            return;
        }
        if (mode == Schedule.FIXED && mask == 0) {
            Toast.makeText(this, L.t("Bitte mindestens einen Trainingstag wählen", "Please choose at least one training day"), Toast.LENGTH_SHORT).show();
            return;
        }
        if (confirm && !steps.isEmpty()) {
            new AlertDialog.Builder(this)
                    .setMessage(L.t("Die bisherigen Einheiten werden ersetzt.", "The current units will be replaced."))
                    .setPositiveButton(L.t("Ersetzen", "Replace"), new DialogInterface.OnClickListener() {
                        @Override public void onClick(DialogInterface d, int w) { generate(false); }
                    })
                    .setNegativeButton(L.t("Abbrechen", "Cancel"), null)
                    .show();
            return;
        }
        int style = styleSpinner.getSelectedItemPosition();
        Program prog = ProgramGenerator.generate("tmp", ex, max, g, style, schedule(), "");
        steps.clear();
        steps.addAll(prog.steps);
        goal = g;
        baseMax = max;
        String n = nameEdit.getText().toString().trim();
        if (n.length() == 0 || n.equals(L.t("Mein Plan", "My plan")) || n.startsWith(L.t("Ziel ", "Goal "))) {
            nameEdit.setText(L.t("Ziel " + Exercise.value(ex, g) + " am Stück", "Goal " + Exercise.value(ex, g) + " in a row"));
        }
        genKey = key();
        manualEdits = false;
        pos = 0; // neu berechneter Plan beginnt bei Einheit 1
        renderSteps();
    }

    private void renderSteps() {
        stepsBox.removeAllViews();
        int lastWeek = -1, total = 0, sessions = 0;
        for (int i = 0; i < steps.size(); i++) {
            final int idx = i;
            Program.Step st = steps.get(i);
            if (st.week != lastWeek) {
                TextView wk = Ui.text(this, L.t("Woche ", "Week ") + st.week, 13, Ui.MUTED, true);
                wk.setPadding(0, Ui.dp(this, 10), 0, Ui.dp(this, 2));
                stepsBox.addView(wk);
                lastWeek = st.week;
            }
            total += st.total();
            if (!st.test) sessions++;
            LinearLayout row = Ui.horizontal(this);
            row.setBackground(Ui.rounded(this, st.test ? Ui.ACCENT_SOFT : Ui.SURFACE, 12));
            row.setPadding(Ui.dp(this, 12), Ui.dp(this, 8), Ui.dp(this, 4), Ui.dp(this, 8));
            LinearLayout left = Ui.vertical(this);
            left.addView(Ui.text(this, (i + 1) + ". " + st.kindName(), 15, Ui.TEXT, true));
            left.addView(Ui.text(this, st.test ? (Exercise.timed(ex) ? L.t("so lange wie möglich", "as long as possible") : L.t("so viele wie möglich am Stück", "as many as possible in a row"))
                    : st.targetsText(ex) + "  ·  " + Plan.restText(st.rest), 13, Ui.MUTED, false));
            row.addView(left, Ui.weight(1));
            TextView del = Ui.text(this, "✕", 18, Ui.MUTED, false);
            del.setPadding(Ui.dp(this, 14), Ui.dp(this, 6), Ui.dp(this, 10), Ui.dp(this, 6));
            del.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    steps.remove(idx);
                    if (idx < pos) pos--;
                    manualEdits = true;
                    renderSteps();
                }
            });
            row.addView(del);
            if (!st.test) {
                row.setOnClickListener(new View.OnClickListener() {
                    @Override public void onClick(View v) { editStep(idx, false); }
                });
            }
            LinearLayout.LayoutParams lp = Ui.fillWidth(this, 0, 4);
            stepsBox.addView(row, lp);
        }
        int weeks = 0;
        for (Program.Step st : steps) weeks = Math.max(weeks, st.week);
        stepsSum.setText(steps.isEmpty() ? L.t("Noch keine Einheiten. Lass dir oben einen Plan vorschlagen oder füge Sessions hinzu.",
                "No units yet. Get a suggestion above or add sessions.")
                : L.t(weeks + " Wochen · " + sessions + " Sessions · " + (Exercise.timed(ex) ? Exercise.value(ex, total) : total + " Wiederholungen") + " geplant",
                weeks + " weeks · " + sessions + " sessions · " + (Exercise.timed(ex) ? Exercise.value(ex, total) : total + " reps") + " planned"));
    }

    /** Einheit ändern (idx >= 0) oder neu anlegen (idx = -1). */
    private void editStep(final int idx, boolean unused) {
        Program.Step cur = idx >= 0 ? steps.get(idx) : null;
        Program.Step prev = steps.isEmpty() ? null : steps.get(steps.size() - 1);
        LinearLayout box = Ui.vertical(this);
        int p = Ui.dp(this, 20);
        box.setPadding(p, p / 2, p, 0);
        box.addView(Ui.text(this, Exercise.timed(ex) ? L.t("Sekunden je Set, mit - getrennt", "Seconds per set, separated by -") : L.t("Wiederholungen je Set, mit - getrennt", "Reps per set, separated by -"), 14, Ui.MUTED, false));
        final EditText tEdit = edit(InputType.TYPE_CLASS_TEXT);
        String def = cur != null ? join(cur.targets) : prev != null && !prev.test ? join(prev.targets) : Exercise.timed(ex) ? "30-30-25-25-30" : "10-10-8-8-10";
        tEdit.setText(def);
        box.addView(tEdit);
        box.addView(Ui.text(this, L.t("Pause (Sekunden)", "Rest (seconds)"), 14, Ui.MUTED, false), Ui.fillWidth(this, 0, 10));
        final EditText rEdit = edit(InputType.TYPE_CLASS_NUMBER);
        rEdit.setText(String.valueOf(cur != null ? cur.rest : prev != null && !prev.test ? prev.rest : 60));
        box.addView(rEdit);
        box.addView(Ui.text(this, L.t("Woche", "Week"), 14, Ui.MUTED, false), Ui.fillWidth(this, 0, 10));
        final EditText wEdit = edit(InputType.TYPE_CLASS_NUMBER);
        wEdit.setText(String.valueOf(cur != null ? cur.week : prev != null ? prev.week : 1));
        box.addView(wEdit);
        final CheckBox open = new CheckBox(this);
        open.setText(L.t("Letztes Set offen (so viele wie möglich)", "Last set open (as many as possible)"));
        open.setTextColor(Ui.TEXT);
        open.setChecked(cur != null ? cur.open : true);
        box.addView(open, Ui.fillWidth(this, 0, 8));
        final int kind = cur != null ? cur.kind : -1;
        final int expect = cur != null ? cur.expect : 0;
        new AlertDialog.Builder(this)
                .setTitle(idx >= 0 ? L.t("Einheit " + (idx + 1), "Unit " + (idx + 1)) : L.t("Neue Session", "New session"))
                .setView(box)
                .setPositiveButton(L.t("OK", "OK"), new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface d, int w) {
                        int[] t = parse(tEdit.getText().toString());
                        if (t.length == 0) {
                            Toast.makeText(ProgramEditActivity.this, L.t("Keine gültigen Werte", "No valid values"), Toast.LENGTH_SHORT).show();
                            return;
                        }
                        int r = Math.max(5, Math.min(3600, num(rEdit) <= 0 ? 60 : num(rEdit)));
                        int wk = Math.max(1, num(wEdit));
                        Program.Step s = new Program.Step(wk, t, r, open.isChecked(), false, kind, expect);
                        if (idx >= 0) steps.set(idx, s); else steps.add(s);
                        manualEdits = true;
                        renderSteps();
                    }
                })
                .setNegativeButton(L.t("Abbrechen", "Cancel"), null)
                .show();
    }

    static String join(int[] t) {
        StringBuilder b = new StringBuilder();
        for (int i = 0; i < t.length; i++) {
            if (i > 0) b.append('-');
            b.append(t[i]);
        }
        return b.toString();
    }

    static int[] parse(String s) {
        List<Integer> l = new ArrayList<Integer>();
        for (String part : s.split("[^0-9]+")) {
            if (part.length() == 0) continue;
            try {
                int v = Integer.parseInt(part);
                if (v > 0) l.add(Math.min(999, v));
            } catch (NumberFormatException ignored) { /* zu lang */ }
        }
        int[] out = new int[Math.min(30, l.size())];
        for (int i = 0; i < out.length; i++) out[i] = l.get(i);
        return out;
    }

    private void save(final boolean activate) {
        if (mode == Schedule.FIXED && mask == 0) {
            Toast.makeText(this, L.t("Bitte mindestens einen Trainingstag wählen", "Please choose at least one training day"), Toast.LENGTH_SHORT).show();
            return;
        }
        if (!std && genKey != null && !genKey.equals(key())) {
            // Eingaben nach dem Berechnen geändert: neu berechnen, bei Handänderungen erst fragen.
            if (!manualEdits) {
                generate(false);
                if (!genKey.equals(key())) return; // Eingaben ungültig, Hinweis kam schon
            } else {
                new AlertDialog.Builder(this)
                        .setMessage(L.t("Maximum, Ziel, Art oder Trainingstage wurden geändert, die Einheiten aber nicht neu berechnet.",
                                "Max, goal, kind or training days changed, but the units were not recalculated."))
                        .setPositiveButton(L.t("Neu berechnen", "Recalculate"), new DialogInterface.OnClickListener() {
                            @Override public void onClick(DialogInterface d, int w) {
                                generate(false);
                                if (genKey.equals(key())) store(activate);
                            }
                        })
                        .setNeutralButton(L.t("So speichern", "Save as is"), new DialogInterface.OnClickListener() {
                            @Override public void onClick(DialogInterface d, int w) { store(activate); }
                        })
                        .setNegativeButton(L.t("Abbrechen", "Cancel"), null)
                        .show();
                return;
            }
        }
        store(activate);
    }

    private void store(boolean activate) {
        ProgramStore ps = ProgramStore.get(this);
        Program prog;
        if (std) {
            prog = original.with(original.name, schedule(), original.steps, 0, 0, true);
        } else {
            boolean hasSession = false;
            for (Program.Step s : steps) if (!s.test) hasSession = true;
            if (!hasSession) {
                Toast.makeText(this, L.t("Der Plan braucht mindestens eine Session", "The plan needs at least one session"), Toast.LENGTH_SHORT).show();
                return;
            }
            String name = nameEdit.getText().toString().trim();
            if (name.length() == 0) name = L.t("Mein Plan", "My plan");
            String id = original != null ? original.id : ProgramStore.newId();
            prog = new Program(id, ex, name, schedule(), new ArrayList<Program.Step>(steps), goal, baseMax, repeatBox.isChecked());
        }
        ps.save(prog);
        if (original != null && !std) ps.setPosition(prog, pos);
        if (activate && !std) ps.setActive(ex, prog.id);
        Toast.makeText(this, activate && !std ? L.t("Gespeichert und aktiviert", "Saved and activated") : L.t("Gespeichert", "Saved"), Toast.LENGTH_SHORT).show();
        finish();
    }

    private void confirmDelete() {
        new AlertDialog.Builder(this)
                .setTitle(L.t("Plan löschen?", "Delete plan?"))
                .setMessage(L.t(original.name + " wird gelöscht. Bisherige Sessions bleiben im Logbuch.", original.name + " will be deleted. Past sessions stay in the logbook."))
                .setPositiveButton(L.t("Löschen", "Delete"), new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface d, int w) {
                        ProgramStore.get(ProgramEditActivity.this).delete(original);
                        finish();
                    }
                })
                .setNegativeButton(L.t("Abbrechen", "Cancel"), null)
                .show();
    }

    private TextView stepBtn(String s, View.OnClickListener l) {
        TextView t = Ui.text(this, s, 22, Ui.ON_ACCENT, true);
        t.setGravity(Gravity.CENTER);
        t.setBackground(Ui.rounded(this, Ui.ACCENT, 12));
        t.setOnClickListener(l);
        t.setLayoutParams(new LinearLayout.LayoutParams(Ui.dp(this, 44), Ui.dp(this, 40)));
        return t;
    }

    private TextView section(String t) {
        TextView v = Ui.text(this, t, 15, Ui.MUTED, true);
        v.setPadding(0, Ui.dp(this, 18), 0, Ui.dp(this, 6));
        return v;
    }

    private EditText edit(int type) {
        EditText e = new EditText(this);
        e.setInputType(type);
        e.setTextColor(Ui.TEXT);
        e.setHintTextColor(Ui.MUTED);
        e.setTextSize(18);
        e.setBackgroundTintList(ColorStateList.valueOf(Ui.ACCENT_TEXT));
        e.setSingleLine(true);
        return e;
    }
}

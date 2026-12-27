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
import app.liegestuetze.data.PlanStore;
import app.liegestuetze.data.Presets;
import app.liegestuetze.data.Settings;

/** Pegel anlegen oder bearbeiten: Name, Sätze mit Zielwerten, Pause, letzter Satz offen, Vorlagen. */
public class PlanEditActivity extends Activity {
    static final String EXTRA_ID = "planId";
    static final String EXTRA_MAX = "max";

    private Settings settings;
    private String ex;
    private Plan original; // null = neu
    private final List<Integer> targets = new ArrayList<Integer>();
    private int rest = 60;
    private EditText nameEdit, maxEdit, restEdit;
    private LinearLayout setsBox;
    private CheckBox openBox;
    private int[] tempo;
    private LinearLayout tempoBox;
    private Spinner presetSpinner;
    private TextView presetDesc, sumView;

    @Override protected void onCreate(Bundle b) {
        Ui.init(this);
        super.onCreate(b);
        settings = new Settings(this);
        ex = settings.exercise();
        String id = getIntent().getStringExtra(EXTRA_ID);
        original = id == null ? null : PlanStore.get(this).find(ex, id);

        LinearLayout root = Ui.vertical(this);
        root.setBackgroundColor(Ui.BG);
        root.addView(Ui.topBar(this, original == null ? L.t("Neues Level", "New level") : L.t("Level bearbeiten", "Edit level")));
        ScrollView scroll = new ScrollView(this);
        LinearLayout c = Ui.vertical(this);
        int p = Ui.dp(this, 20);
        c.setPadding(p, p / 2, p, p);

        c.addView(section(L.t("Name", "Name")));
        nameEdit = edit(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
        c.addView(nameEdit, Ui.fillWidth(this, 0, 0));

        // Vorlagen
        c.addView(section(L.t("Vorlage aus deinem Maximum", "Template from your max")));
        presetSpinner = new Spinner(this, Spinner.MODE_DIALOG);
        ArrayAdapter<String> ad = new ArrayAdapter<String>(this, android.R.layout.simple_spinner_dropdown_item, Presets.names());
        presetSpinner.setAdapter(ad);
        presetSpinner.setBackground(Ui.rounded(this, Ui.SURFACE, 12));
        presetSpinner.setOnItemSelectedListener(new android.widget.AdapterView.OnItemSelectedListener() {
            @Override public void onItemSelected(android.widget.AdapterView<?> parent, View view, int pos, long id) {
                presetDesc.setText(Presets.descriptions()[pos]);
            }
            @Override public void onNothingSelected(android.widget.AdapterView<?> parent) {}
        });
        c.addView(presetSpinner, Ui.fillWidth(this, 52, 0));
        presetDesc = Ui.text(this, "", 14, Ui.MUTED, false);
        c.addView(presetDesc, Ui.fillWidth(this, 0, 6));
        LinearLayout maxRow = Ui.horizontal(this);
        maxRow.addView(Ui.text(this, Exercise.timed(ex) ? L.t("Maximum (s):", "Max (s):") : L.t("Maximum am Stück:", "Max in a row:"), 16, Ui.TEXT, false));
        maxEdit = edit(InputType.TYPE_CLASS_NUMBER);
        maxEdit.setHint(Exercise.timed(ex) ? L.t("z. B. 90", "e.g. 90") : L.t("z. B. 30", "e.g. 30"));
        LinearLayout.LayoutParams mlp = new LinearLayout.LayoutParams(Ui.dp(this, 90), ViewGroup.LayoutParams.WRAP_CONTENT);
        mlp.leftMargin = Ui.dp(this, 10);
        maxRow.addView(maxEdit, mlp);
        Button apply = Ui.secondary(this, L.t("Übernehmen", "Apply"));
        apply.setTextSize(16);
        apply.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { applyPreset(); }
        });
        LinearLayout.LayoutParams alp = new LinearLayout.LayoutParams(0, Ui.dp(this, 48), 1);
        alp.leftMargin = Ui.dp(this, 10);
        maxRow.addView(apply, alp);
        c.addView(maxRow, Ui.fillWidth(this, 0, 8));

        // Sätze
        c.addView(section(Exercise.timed(ex) ? L.t("Sets und Haltezeit (Sekunden)", "Sets and hold time (seconds)") : L.t("Sets und Wiederholungen", "Sets and reps")));
        setsBox = Ui.vertical(this);
        c.addView(setsBox);
        sumView = Ui.text(this, "", 14, Ui.MUTED, false);
        c.addView(sumView, Ui.fillWidth(this, 0, 4));
        Button addSet = Ui.secondary(this, L.t("+ Set", "+ Set"));
        addSet.setTextSize(16);
        addSet.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                targets.add(targets.isEmpty() ? 10 * Exercise.step(ex) : targets.get(targets.size() - 1));
                renderSets();
            }
        });
        c.addView(addSet, Ui.fillWidth(this, 48, 8));
        openBox = new CheckBox(this);
        openBox.setText(L.t("Letztes Set offen („mindestens“, so viele wie möglich)", "Last set open (“at least”, as many as possible)"));
        openBox.setTextColor(Ui.TEXT);
        openBox.setTextSize(16);
        openBox.setOnCheckedChangeListener(new android.widget.CompoundButton.OnCheckedChangeListener() {
            @Override public void onCheckedChanged(android.widget.CompoundButton b, boolean v) { renderSets(); }
        });
        c.addView(openBox, Ui.fillWidth(this, 0, 8));

        // Pause
        c.addView(section(L.t("Pause zwischen den Sets (Sekunden)", "Rest between sets (seconds)")));
        LinearLayout restRow = Ui.horizontal(this);
        restEdit = edit(InputType.TYPE_CLASS_NUMBER);
        restRow.addView(restEdit, new LinearLayout.LayoutParams(Ui.dp(this, 90), ViewGroup.LayoutParams.WRAP_CONTENT));
        int[] quick = {30, 60, 90, 120};
        for (final int q : quick) {
            TextView t = Ui.text(this, q + "", 16, Ui.ACCENT_TEXT, true);
            t.setGravity(Gravity.CENTER);
            t.setBackground(Ui.rounded(this, Ui.SURFACE, 8));
            t.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) { restEdit.setText(String.valueOf(q)); }
            });
            LinearLayout.LayoutParams qlp = new LinearLayout.LayoutParams(0, Ui.dp(this, 44), 1);
            qlp.leftMargin = Ui.dp(this, 8);
            restRow.addView(t, qlp);
        }
        c.addView(restRow);

        // Experten: Tempo für den geführten Modus
        c.addView(section(L.t("Experten: Tempo im geführten Modus (Sekunden)", "Expert: tempo in guided mode (seconds)")));
        c.addView(Ui.text(this, L.t("Gilt, wenn der geführte Modus an ist (Einstellungen oder \u201eTempo\u201c-Knopf in der Session). 0 = Phase überspringen.",
                "Used when guided mode is on (settings or the \u201cTempo\u201d button during training). 0 = skip phase."), 14, Ui.MUTED, false));
        tempoBox = Ui.vertical(this);
        c.addView(tempoBox);
        TextView tempoReset = Ui.text(this, L.t("Empfohlenes Tempo einsetzen", "Use recommended tempo"), 15, Ui.ACCENT_TEXT, true);
        tempoReset.setPadding(0, Ui.dp(this, 8), 0, Ui.dp(this, 4));
        tempoReset.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                tempo = Plan.defaultTempo(ex, original == null ? 0 : original.level);
                renderTempo();
            }
        });
        c.addView(tempoReset);
        if (Exercise.timed(ex)) { // Planks haben kein Tempo
            for (int i = c.indexOfChild(tempoBox) - 2; i < c.getChildCount(); i++) c.getChildAt(i).setVisibility(View.GONE);
        }

        // Aktionen
        Button save = Ui.primary(this, L.t("Speichern", "Save"));
        save.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { save(false); }
        });
        c.addView(save, Ui.fillWidth(this, 56, 28));
        if (original != null) {
            Button use = Ui.primary(this, L.t("Speichern und wählen", "Save and select"));
            use.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) { save(true); }
            });
            c.addView(use, Ui.fillWidth(this, 56, 12));
            if (original.custom() || original.modified) {
                Button del = Ui.secondary(this, original.custom() ? L.t("Level löschen", "Delete level") : L.t("Auf Originalwerte zurücksetzen", "Reset to original values"));
                del.setTextSize(16);
                del.setOnClickListener(new View.OnClickListener() {
                    @Override public void onClick(View v) { confirmDelete(); }
                });
                c.addView(del, Ui.fillWidth(this, 52, 12));
            }
        }

        scroll.addView(c);
        root.addView(scroll, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1));
        setContentView(root);

        boolean open;
        if (original != null) {
            nameEdit.setText(original.name);
            nameEdit.setEnabled(original.custom());
            for (int v : original.targets) targets.add(v);
            rest = original.restSeconds;
            open = original.lastSetOpen;
        } else {
            nameEdit.setText(L.t("Mein Level", "My level"));
            int[] def = Presets.build(0, Exercise.PULLUP.equals(ex) ? 8 : Exercise.timed(ex) ? 60 : 30, ex).targets;
            for (int v : def) targets.add(v);
            rest = Exercise.PULLUP.equals(ex) ? 90 : 60;
            open = true;
        }
        restEdit.setText(String.valueOf(rest));
        openBox.setChecked(open);
        tempo = original != null ? original.tempo.clone() : Plan.defaultTempo(ex, 0);
        renderTempo();
        renderSets();
        int max = getIntent().getIntExtra(EXTRA_MAX, 0);
        if (max <= 0 && original == null) max = settings.maxReps(ex);
        if (max > 0) {
            maxEdit.setText(String.valueOf(max));
            if (original == null) applyPreset();
        }
    }

    private void applyPreset() {
        int max;
        try { max = Integer.parseInt(maxEdit.getText().toString().trim()); } catch (NumberFormatException e) { max = 0; }
        if (max <= 0) {
            Toast.makeText(this, L.t("Bitte zuerst dein Maximum eintragen", "Please enter your max first"), Toast.LENGTH_SHORT).show();
            return;
        }
        int idx = presetSpinner.getSelectedItemPosition();
        Presets.Result r = Presets.build(idx, max, ex);
        targets.clear();
        for (int v : r.targets) targets.add(v);
        restEdit.setText(String.valueOf(r.rest));
        openBox.setChecked(r.open);
        if (original == null || original.custom()) {
            String n = Presets.names()[idx];
            int colon = n.indexOf(':');
            nameEdit.setText((colon > 0 ? n.substring(0, colon) : n) + " (Max " + Exercise.value(ex, max) + ")");
        }
        renderSets();
    }

    private void renderSets() {
        setsBox.removeAllViews();
        int sum = 0;
        for (int i = 0; i < targets.size(); i++) {
            final int idx = i;
            sum += targets.get(i);
            LinearLayout row = Ui.horizontal(this);
            row.setPadding(0, Ui.dp(this, 4), 0, Ui.dp(this, 4));
            boolean last = i == targets.size() - 1;
            row.addView(Ui.text(this, L.t("Set ", "Set ") + (i + 1) + (last && openBox.isChecked() ? L.t(" (mind.)", " (min.)") : ""), 16, Ui.TEXT, false), Ui.weight(1));
            row.addView(stepBtn("−", new View.OnClickListener() {
                @Override public void onClick(View v) { targets.set(idx, Math.max(Exercise.step(ex), targets.get(idx) - Exercise.step(ex))); renderSets(); }
            }));
            TextView val = Ui.text(this, String.valueOf(targets.get(i)), 20, Ui.ACCENT_TEXT, true);
            val.setGravity(Gravity.CENTER);
            row.addView(val, new LinearLayout.LayoutParams(Ui.dp(this, 56), ViewGroup.LayoutParams.WRAP_CONTENT));
            row.addView(stepBtn("+", new View.OnClickListener() {
                @Override public void onClick(View v) { targets.set(idx, targets.get(idx) + Exercise.step(ex)); renderSets(); }
            }));
            TextView del = Ui.text(this, "✕", 18, Ui.MUTED, false);
            del.setPadding(Ui.dp(this, 16), Ui.dp(this, 8), Ui.dp(this, 4), Ui.dp(this, 8));
            del.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    if (targets.size() > 1) { targets.remove(idx); renderSets(); }
                }
            });
            row.addView(del);
            setsBox.addView(row);
        }
        if (Exercise.timed(ex)) sumView.setText(L.t(targets.size() + " Sets, zusammen ", targets.size() + " sets, in total ") + Exercise.value(ex, sum));
        else sumView.setText(L.t(targets.size() + " Sets, zusammen " + sum + " Wiederholungen", targets.size() + " sets, " + sum + " reps in total"));
    }

    private void renderTempo() {
        tempoBox.removeAllViews();
        boolean pull = Exercise.PULLUP.equals(ex);
        String[] names = {L.t("Runter (absenken)", "Down (lower)"), L.t("Unten halten", "Hold at bottom"),
                pull ? L.t("Hoch (ziehen)", "Up (pull)") : Exercise.SITUP.equals(ex) ? L.t("Hoch (aufrichten)", "Up (sit up)") : L.t("Hoch (drücken)", "Up (push)"), L.t("Oben halten", "Hold at top")};
        for (int i = 0; i < 4; i++) {
            final int idx = i;
            LinearLayout row = Ui.horizontal(this);
            row.setPadding(0, Ui.dp(this, 4), 0, Ui.dp(this, 4));
            row.addView(Ui.text(this, names[i], 16, Ui.TEXT, false), Ui.weight(1));
            row.addView(stepBtn("\u2212", new View.OnClickListener() {
                @Override public void onClick(View v) { tempo[idx] = Math.max(0, tempo[idx] - 1); renderTempo(); }
            }));
            TextView val = Ui.text(this, tempo[i] + " s", 18, Ui.ACCENT_TEXT, true);
            val.setGravity(Gravity.CENTER);
            row.addView(val, new LinearLayout.LayoutParams(Ui.dp(this, 56), ViewGroup.LayoutParams.WRAP_CONTENT));
            row.addView(stepBtn("+", new View.OnClickListener() {
                @Override public void onClick(View v) { tempo[idx] = Math.min(10, tempo[idx] + 1); renderTempo(); }
            }));
            tempoBox.addView(row);
        }
    }

    private TextView stepBtn(String s, View.OnClickListener l) {
        TextView t = Ui.text(this, s, 22, Ui.ON_ACCENT, true);
        t.setGravity(Gravity.CENTER);
        t.setBackground(Ui.rounded(this, Ui.ACCENT, 12));
        t.setOnClickListener(l);
        t.setLayoutParams(new LinearLayout.LayoutParams(Ui.dp(this, 44), Ui.dp(this, 40)));
        return t;
    }

    private void save(boolean select) {
        int r;
        try { r = Integer.parseInt(restEdit.getText().toString().trim()); } catch (NumberFormatException e) { r = 60; }
        r = Math.max(5, Math.min(3600, r));
        int[] t = new int[targets.size()];
        for (int i = 0; i < t.length; i++) t[i] = targets.get(i);
        String name = nameEdit.getText().toString().trim();
        if (name.length() == 0) name = L.t("Mein Level", "My level");
        Plan p;
        if (original == null) {
            p = new Plan(PlanStore.newCustomId(), ex, name, t, r, openBox.isChecked(), 0, 0, 0, false, false);
            select = true;
        } else if (original.custom()) {
            p = original.withValues(name, t, r, openBox.isChecked(), false);
        } else {
            p = original.withValues(original.name, t, r, openBox.isChecked(), true);
        }
        p = p.withTempo(tempo.clone(), p.builtin());
        PlanStore.get(this).save(p);
        if (select) settings.setPlanId(ex, p.id);
        Toast.makeText(this, select ? L.t("Gespeichert und gewählt", "Saved and selected") : L.t("Gespeichert", "Saved"), Toast.LENGTH_SHORT).show();
        finish();
    }

    private void confirmDelete() {
        final boolean custom = original.custom();
        new AlertDialog.Builder(this)
                .setTitle(custom ? L.t("Level löschen?", "Delete level?") : L.t("Zurücksetzen?", "Reset?"))
                .setMessage(custom ? L.t(original.name + " wird gelöscht. Bisherige Trainings bleiben erhalten.", original.name + " will be deleted. Past workouts are kept.")
                        : L.t("Die Originalwerte von " + original.name + " werden wiederhergestellt.", "The original values of " + original.name + " will be restored."))
                .setPositiveButton(custom ? L.t("Löschen", "Delete") : L.t("Zurücksetzen", "Reset"), new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface d, int w) {
                        PlanStore.get(PlanEditActivity.this).delete(original);
                        if (custom && original.id.equals(settings.planId(ex))) settings.setPlanId(ex, PlanStore.builtinId(ex, 1, 1, 1));
                        finish();
                    }
                })
                .setNegativeButton(L.t("Abbrechen", "Cancel"), null)
                .show();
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

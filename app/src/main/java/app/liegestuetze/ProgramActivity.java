package app.liegestuetze;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.util.List;

import app.liegestuetze.data.Exercise;
import app.liegestuetze.data.Program;
import app.liegestuetze.data.ProgramStore;
import app.liegestuetze.data.Settings;

/** Liste der Trainingspläne: Standard-Level und eigene Pläne. Tippen = aktivieren, ✎ = bearbeiten. */
public class ProgramActivity extends Activity {
    private Settings settings;
    private LinearLayout list;

    @Override protected void onCreate(Bundle b) {
        Ui.init(this);
        super.onCreate(b);
        settings = new Settings(this);
        LinearLayout root = Ui.vertical(this);
        root.setBackgroundColor(Ui.BG);
        LinearLayout bar = Ui.topBar(this, L.t("Trainingspläne", "Training plans"));
        TextView add = Ui.text(this, L.t("+ Neu", "+ New"), 18, Ui.ACCENT_TEXT, true);
        add.setPadding(Ui.dp(this, 12), Ui.dp(this, 4), 0, Ui.dp(this, 4));
        add.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { startActivity(new Intent(ProgramActivity.this, ProgramEditActivity.class)); }
        });
        bar.addView(add);
        root.addView(bar);

        ScrollView scroll = new ScrollView(this);
        LinearLayout c = Ui.vertical(this);
        int p = Ui.dp(this, 20);
        c.setPadding(p, Ui.dp(this, 4), p, p);
        c.addView(Ui.text(this, L.t("Tippen = aktivieren · ✎ = bearbeiten", "Tap = activate · ✎ = edit"), 13, Ui.MUTED, false));
        list = Ui.vertical(this);
        c.addView(list, Ui.fillWidth(this, 0, 10));

        Button suggest = Ui.primary(this, L.t("Plan aus Ziel vorschlagen", "Suggest a plan from a goal"));
        suggest.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { startActivity(new Intent(ProgramActivity.this, ProgramEditActivity.class)); }
        });
        c.addView(suggest, Ui.fillWidth(this, 56, 18));
        c.addView(Ui.text(this, L.t("Gib dein aktuelles Maximum und dein Ziel (am Stück) an. Die App rechnet Wochen, Sets und Pausen aus und passt den Plan nach jedem Max-Check an.",
                "Enter your current max and your goal (in a row). The app works out weeks, sets and rest and adapts the plan after every max check."), 13, Ui.MUTED, false),
                Ui.fillWidth(this, 0, 8));
        scroll.addView(c);
        root.addView(scroll, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1));
        setContentView(root);
    }

    @Override protected void onResume() {
        super.onResume();
        render();
    }

    private void render() {
        list.removeAllViews();
        final String ex = settings.exercise();
        final ProgramStore ps = ProgramStore.get(this);
        String activeId = ps.activeId(ex);
        List<Program> all = ps.all(ex);
        for (final Program prog : all) {
            boolean sel = prog.id.equals(activeId) || (ps.find(ex, activeId) == null && prog.standard());
            LinearLayout row = Ui.horizontal(this);
            row.setBackground(Ui.rounded(this, sel ? Ui.ACCENT : Ui.SURFACE, 18));
            row.setPadding(Ui.dp(this, 16), Ui.dp(this, 14), Ui.dp(this, 4), Ui.dp(this, 14));
            int fg = sel ? Ui.ON_ACCENT : Ui.TEXT;
            LinearLayout left = Ui.vertical(this);
            left.addView(Ui.text(this, prog.name + (sel ? "  ✓" : ""), 17, fg, true));
            String sub;
            if (prog.standard()) {
                sub = L.t("8 Level × 3 Stufen, steigt nach jeder geschafften Session", "8 levels × 3 steps, moves up after each completed session");
            } else {
                sub = prog.weeks() + L.t(" Wochen · ", " weeks · ") + prog.steps.size() + L.t(" Einheiten", " units")
                        + (prog.goal > 0 ? L.t(" · Ziel ", " · goal ") + Exercise.value(ex, prog.goal) : "")
                        + "\n" + Programs.progressText(this, prog);
            }
            sub += "\n" + L.t("Trainingstage: ", "Training days: ") + prog.schedule.describe();
            left.addView(Ui.text(this, sub, 12, sel ? Ui.ON_ACCENT : Ui.MUTED, false), Ui.fillWidth(this, 0, 2));
            row.addView(left, Ui.weight(1));
            TextView pen = Ui.text(this, "✎", 22, fg, false);
            pen.setPadding(Ui.dp(this, 14), Ui.dp(this, 6), Ui.dp(this, 12), Ui.dp(this, 6));
            pen.setContentDescription(L.t("Bearbeiten", "Edit"));
            pen.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    Intent i = new Intent(ProgramActivity.this, ProgramEditActivity.class);
                    i.putExtra(ProgramEditActivity.EXTRA_ID, prog.id);
                    startActivity(i);
                }
            });
            row.addView(pen);
            row.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    ps.setActive(ex, prog.id);
                    Toast.makeText(ProgramActivity.this, L.t("Aktiv: ", "Active: ") + prog.name, Toast.LENGTH_SHORT).show();
                    finish();
                }
            });
            list.addView(row, Ui.fillWidth(this, 0, 8));
        }
    }
}

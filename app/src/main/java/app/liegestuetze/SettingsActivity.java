package app.liegestuetze;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.DialogInterface;
import android.content.Intent;
import android.content.res.ColorStateList;
import android.hardware.Sensor;
import android.hardware.SensorManager;
import android.net.Uri;
import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.CompoundButton;
import android.widget.LinearLayout;
import android.widget.RadioButton;
import android.widget.RadioGroup;
import android.widget.ScrollView;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;

import java.nio.charset.StandardCharsets;
import java.util.List;

import app.liegestuetze.data.CsvExport;
import app.liegestuetze.data.Exporter;
import app.liegestuetze.data.FitWriter;
import app.liegestuetze.data.PlanStore;
import app.liegestuetze.data.Session;
import app.liegestuetze.data.SessionRepository;
import app.liegestuetze.data.Settings;

/** Einstellungen: Sprache, Zählen, Sensor, Rückmeldung, geführter Modus, Exporte, Zurücksetzen. */
public class SettingsActivity extends Activity {
    private static final int REQ_CSV = 7001, REQ_DETAIL = 7002, REQ_FIT_DIR = 7003, REQ_AUTO_DIR = 7004;

    private Settings s;
    private TextView autoStatus;

    @Override protected void onCreate(Bundle b) {
        Ui.init(this);
        super.onCreate(b);
        s = new Settings(this);
        LinearLayout root = Ui.vertical(this);
        root.setBackgroundColor(Ui.BG);
        root.addView(Ui.topBar(this, L.t("Einstellungen", "Settings")));
        ScrollView scroll = new ScrollView(this);
        LinearLayout c = Ui.vertical(this);
        int p = Ui.dp(this, 20);
        c.setPadding(p, p / 2, p, p);

        // Sprache
        c.addView(section(L.t("Sprache", "Language")));
        RadioGroup lang = new RadioGroup(this);
        final String[] langCodes = {"", "de", "en"};
        String[] langNames = {L.t("Systemsprache", "System language"), "Deutsch", "English"};
        for (int i = 0; i < langCodes.length; i++) lang.addView(radio(langNames[i], 2000 + i));
        int cur = 0;
        for (int i = 0; i < langCodes.length; i++) if (langCodes[i].equals(s.language())) cur = i;
        lang.check(2000 + cur);
        lang.setOnCheckedChangeListener(new RadioGroup.OnCheckedChangeListener() {
            @Override public void onCheckedChanged(RadioGroup group, int id) {
                s.setLanguage(langCodes[id - 2000]);
                L.init(SettingsActivity.this);
                Intent i = new Intent(SettingsActivity.this, MainActivity.class);
                i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
                startActivity(i);
                startActivity(new Intent(SettingsActivity.this, SettingsActivity.class));
            }
        });
        c.addView(lang);

        // Erscheinungsbild
        c.addView(section(L.t("Erscheinungsbild", "Appearance")));
        RadioGroup theme = new RadioGroup(this);
        final int[] themeCodes = {Settings.THEME_SYSTEM, Settings.THEME_DARK, Settings.THEME_LIGHT};
        String[] themeNames = {L.t("Wie System (hell/dunkel automatisch)", "Same as system (light/dark automatically)"),
                L.t("Dunkel", "Dark"), L.t("Hell", "Light")};
        for (int i = 0; i < themeCodes.length; i++) theme.addView(radio(themeNames[i], 3000 + i));
        int curTheme = 0;
        for (int i = 0; i < themeCodes.length; i++) if (themeCodes[i] == s.theme()) curTheme = i;
        theme.check(3000 + curTheme);
        theme.setOnCheckedChangeListener(new RadioGroup.OnCheckedChangeListener() {
            @Override public void onCheckedChanged(RadioGroup group, int id) {
                s.setTheme(themeCodes[id - 3000]);
                Intent i = new Intent(SettingsActivity.this, MainActivity.class);
                i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
                startActivity(i);
                startActivity(new Intent(SettingsActivity.this, SettingsActivity.class));
            }
        });
        c.addView(theme);

        // Zählmodus
        c.addView(section(L.t("Liegestütze zählen per", "Count push-ups by")));
        RadioGroup g = new RadioGroup(this);
        String[] names = {L.t("Nasentipp und Näherungssensor", "Nose tap and proximity sensor"),
                L.t("Nur Nasentipp (Bildschirm)", "Nose tap only (screen)"), L.t("Nur Näherungssensor", "Proximity sensor only")};
        for (int i = 0; i < names.length; i++) g.addView(radio(names[i], 1000 + i));
        g.check(1000 + s.countMode());
        g.setOnCheckedChangeListener(new RadioGroup.OnCheckedChangeListener() {
            @Override public void onCheckedChanged(RadioGroup group, int id) { s.setCountMode(id - 1000); }
        });
        c.addView(g);
        SensorManager sm = (SensorManager) getSystemService(SENSOR_SERVICE);
        boolean hasProx = sm != null && sm.getDefaultSensor(Sensor.TYPE_PROXIMITY) != null;
        c.addView(Ui.text(this, hasProx
                ? L.t("Näherungssensor gefunden. Er sitzt meist oben neben der Frontkamera: Handy so hinlegen, dass Gesicht oder Brust ihn unten verdecken.",
                "Proximity sensor found. It usually sits at the top next to the front camera: place the phone so your face or chest covers it at the bottom.")
                : L.t("Kein Näherungssensor gefunden, es wird nur per Tippen gezählt.", "No proximity sensor found, counting by tap only."),
                14, Ui.MUTED, false), Ui.fillWidth(this, 0, 6));
        c.addView(Ui.text(this, L.t("Klimmzüge werden pro Set von Hand eingetragen.", "Pull-ups are entered by hand per set."), 14, Ui.MUTED, false), Ui.fillWidth(this, 0, 6));
        c.addView(button(L.t("Näherungssensor kalibrieren", "Calibrate proximity sensor"), false, new View.OnClickListener() {
            @Override public void onClick(View v) { startActivity(new Intent(SettingsActivity.this, CalibrationActivity.class)); }
        }), Ui.fillWidth(this, 52, 10));

        // Sit-ups
        c.addView(section(L.t("Sit-ups zählen per", "Count sit-ups by")));
        RadioGroup sg = new RadioGroup(this);
        sg.addView(radio(L.t("Bewegung (Handy an der Brust)", "Motion (phone on your chest)"), 2000));
        sg.addView(radio(L.t("Von Hand pro Set", "By hand per set"), 2001));
        sg.check(s.situpMotion() ? 2000 : 2001);
        sg.setOnCheckedChangeListener(new RadioGroup.OnCheckedChangeListener() {
            @Override public void onCheckedChanged(RadioGroup group, int id) { s.setSitupMotion(id == 2000); }
        });
        c.addView(sg);
        c.addView(Ui.text(this, sm != null && sm.getDefaultSensor(Sensor.TYPE_ACCELEROMETER) != null
                ? L.t("Halte das Handy an den Rändern flach an die Brust, Bildschirm nach außen. Bleib kurz ruhig liegen: Nach dem Ton zählt jede Wiederholung, sobald du wieder liegst.",
                "Hold the phone by its edges flat on your chest, screen facing out. Lie still for a moment: after the beep, each rep counts once you are back down.")
                : L.t("Kein Bewegungssensor gefunden, Sit-ups werden von Hand eingetragen.", "No motion sensor found, sit-ups are entered by hand."),
                14, Ui.MUTED, false), Ui.fillWidth(this, 0, 6));

        // Planks
        c.addView(section("Planks"));
        c.addView(toggle(L.t("Ton jede Sekunde", "Beep every second"), s.plankBeat(), new CompoundButton.OnCheckedChangeListener() {
            @Override public void onCheckedChanged(CompoundButton b, boolean v) { s.setPlankBeat(v); }
        }));
        c.addView(Ui.text(this, L.t("Gibt beim Halten den Takt vor, z. B. um die Beine abwechselnd zu heben. Nur hörbar, wenn der Ton in der Session an ist.",
                "Sets a rhythm while you hold, e.g. for alternating leg lifts. Only audible if sound is on during the session."), 14, Ui.MUTED, false));

        // Training
        c.addView(section(L.t("Session", "Session")));
        c.addView(toggle(L.t("Geführter Modus (Tempo-Vorgabe)", "Guided mode (tempo)"), s.guided(), new CompoundButton.OnCheckedChangeListener() {
            @Override public void onCheckedChanged(CompoundButton b, boolean v) { s.setGuided(v); }
        }));
        c.addView(Ui.text(this, L.t("Gibt mit Text und Tönen vor, wie lange runter, unten, hoch und oben. Das Tempo stellst du pro Level ein (Level wählen → ✎ → Experten). In der Session auch über den Tempo-Knopf oben umschaltbar.",
                "Shows and beeps how long to go down, hold, go up and hold. Set the tempo per level (Choose level → ✎ → Expert). Can also be toggled with the tempo button during a session."), 14, Ui.MUTED, false));
        c.addView(toggle(L.t("Ton beim Zählen", "Sound when counting"), s.sound(), new CompoundButton.OnCheckedChangeListener() {
            @Override public void onCheckedChanged(CompoundButton b, boolean v) { s.setSound(v); }
        }));
        c.addView(toggle(L.t("Vibration (Ziel erreicht, Pause vorbei)", "Vibration (goal reached, rest over)"), s.vibrate(), new CompoundButton.OnCheckedChangeListener() {
            @Override public void onCheckedChanged(CompoundButton b, boolean v) { s.setVibrate(v); }
        }));
        c.addView(toggle(L.t("Beim Set-Ziel automatisch in die Pause", "Go to rest automatically at set goal"), s.autoAdvance(), new CompoundButton.OnCheckedChangeListener() {
            @Override public void onCheckedChanged(CompoundButton b, boolean v) { s.setAutoAdvance(v); }
        }));
        c.addView(Ui.text(this, L.t("Die Pause stellst du pro Level ein. Standard: Level x.1 60 s, x.2 90 s, x.3 120 s.",
                "Rest is set per level. Default: level x.1 60 s, x.2 90 s, x.3 120 s."), 14, Ui.MUTED, false), Ui.fillWidth(this, 0, 6));

        // Export
        c.addView(section(L.t("Export", "Export")));
        c.addView(button(L.t("CSV: ein Training pro Zeile", "CSV: one workout per row"), true, new View.OnClickListener() {
            @Override public void onClick(View v) { createFile(REQ_CSV, "training-" + today() + ".csv", "text/csv"); }
        }), Ui.fillWidth(this, 52, 4));
        c.addView(button(L.t("CSV detailliert: jede Wiederholung", "Detailed CSV: every rep"), true, new View.OnClickListener() {
            @Override public void onClick(View v) { createFile(REQ_DETAIL, "training-details-" + today() + ".csv", "text/csv"); }
        }), Ui.fillWidth(this, 52, 10));
        c.addView(button(L.t("FIT-Dateien für Strava & Co.", "FIT files for Strava & co."), true, new View.OnClickListener() {
            @Override public void onClick(View v) { pickDir(REQ_FIT_DIR); }
        }), Ui.fillWidth(this, 52, 10));
        c.addView(Ui.text(this, L.t("Eine FIT-Datei pro Training (Krafttraining mit Sets). Bei Strava hochladen über strava.com/upload/select (bis 25 Dateien auf einmal). GPX passt nicht: das Format kennt nur GPS-Strecken, keine Sets.",
                "One FIT file per workout (strength training with sets). Upload to Strava at strava.com/upload/select (up to 25 files at once). GPX does not fit: it only holds GPS tracks, no sets."), 14, Ui.MUTED, false), Ui.fillWidth(this, 0, 6));

        // Automatischer Export
        c.addView(section(L.t("Automatischer Export", "Automatic export")));
        autoStatus = Ui.text(this, "", 14, Ui.TEXT, false);
        c.addView(autoStatus);
        c.addView(button(L.t("Ordner wählen", "Choose folder"), false, new View.OnClickListener() {
            @Override public void onClick(View v) { pickDir(REQ_AUTO_DIR); }
        }), Ui.fillWidth(this, 50, 8));
        c.addView(toggle(L.t("CSV (ein Training pro Zeile)", "CSV (one workout per row)"), s.autoCsv(), new CompoundButton.OnCheckedChangeListener() {
            @Override public void onCheckedChanged(CompoundButton b, boolean v) { s.setAutoCsv(v); }
        }));
        c.addView(toggle(L.t("CSV detailliert (jede Wiederholung)", "Detailed CSV (every rep)"), s.autoDetail(), new CompoundButton.OnCheckedChangeListener() {
            @Override public void onCheckedChanged(CompoundButton b, boolean v) { s.setAutoDetail(v); }
        }));
        c.addView(toggle(L.t("FIT-Datei pro Training", "FIT file per workout"), s.autoFit(), new CompoundButton.OnCheckedChangeListener() {
            @Override public void onCheckedChanged(CompoundButton b, boolean v) { s.setAutoFit(v); }
        }));
        LinearLayout autoRow = Ui.horizontal(this);
        Button now = button(L.t("Jetzt exportieren", "Export now"), false, new View.OnClickListener() {
            @Override public void onClick(View v) {
                if (s.exportTree() == null) { toast(L.t("Bitte zuerst einen Ordner wählen", "Choose a folder first")); return; }
                Exporter.autoExport(SettingsActivity.this, null);
                toast(L.t("Export gestartet", "Export started"));
                autoStatus.postDelayed(new Runnable() { @Override public void run() { updateAutoStatus(); } }, 1500);
            }
        });
        Button off = button(L.t("Ausschalten", "Turn off"), false, new View.OnClickListener() {
            @Override public void onClick(View v) {
                String t = s.exportTree();
                if (t != null) {
                    try {
                        getContentResolver().releasePersistableUriPermission(Uri.parse(t),
                                Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_GRANT_WRITE_URI_PERMISSION);
                    } catch (RuntimeException ignored) { }
                }
                s.setExportTree(null);
                updateAutoStatus();
            }
        });
        LinearLayout.LayoutParams al = new LinearLayout.LayoutParams(0, Ui.dp(this, 50), 1);
        al.rightMargin = Ui.dp(this, 8);
        autoRow.addView(now, al);
        autoRow.addView(off, new LinearLayout.LayoutParams(0, Ui.dp(this, 50), 1));
        c.addView(autoRow, Ui.fillWidth(this, 0, 8));
        c.addView(Ui.text(this, L.t("Nach jedem gespeicherten Training werden die gewählten Dateien in den Ordner geschrieben. Die CSV-Dateien werden jedes Mal komplett überschrieben, FIT-Dateien kommen pro Training dazu. Ein Ordner in Google Drive oder Dropbox synchronisiert so automatisch.",
                "After every saved workout the chosen files are written to the folder. CSV files are fully rewritten each time; one FIT file is added per workout. A Google Drive or Dropbox folder syncs automatically this way."), 14, Ui.MUTED, false), Ui.fillWidth(this, 0, 6));

        // Zurücksetzen
        c.addView(section(L.t("Daten zurücksetzen", "Reset data")));
        Button reset = button(L.t("Daten zurücksetzen …", "Reset data …"), false, new View.OnClickListener() {
            @Override public void onClick(View v) { confirmReset(); }
        });
        reset.setTextColor(Ui.RED);
        c.addView(reset, Ui.fillWidth(this, 52, 4));

        TextView about = Ui.text(this, L.t("Version ", "Version ") + BuildInfo.VERSION
                + L.t(". Alle Daten bleiben lokal auf dem Gerät.", ". All data stays on this device."), 13, Ui.MUTED, false);
        c.addView(about, Ui.fillWidth(this, 0, 32));

        scroll.addView(c);
        root.addView(scroll, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1));
        setContentView(root);
        updateAutoStatus();
    }

    private void updateAutoStatus() {
        String t = s.exportTree();
        if (t == null) {
            autoStatus.setText(L.t("Aus. Wähle einen Ordner, um ihn einzuschalten.", "Off. Choose a folder to turn it on."));
            return;
        }
        String dir = Uri.parse(t).getLastPathSegment();
        StringBuilder b = new StringBuilder(L.t("An: ", "On: ")).append(dir);
        if (s.exportTime() > 0) {
            b.append(L.t("\nLetzter Export: ", "\nLast export: "))
                    .append(java.text.DateFormat.getDateTimeInstance(java.text.DateFormat.SHORT, java.text.DateFormat.SHORT, L.locale()).format(new java.util.Date(s.exportTime())));
            if (s.exportError() != null) b.append(L.t(" – Fehler: ", " – error: ")).append(s.exportError());
            else b.append(" ✓");
        }
        autoStatus.setText(b.toString());
    }

    private void confirmReset() {
        final String[] options = {L.t("Nur Trainings löschen", "Delete workouts only"),
                L.t("Alles löschen (Trainings, eigene Levels, Ziele, Maxima, Einstellungen)", "Delete everything (workouts, own levels, goals, maxima, settings)")};
        final int[] choice = {0};
        new AlertDialog.Builder(this)
                .setTitle(L.t("Daten zurücksetzen", "Reset data"))
                .setSingleChoiceItems(options, 0, new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface d, int w) { choice[0] = w; }
                })
                .setPositiveButton(L.t("Weiter", "Next"), new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface d, int w) { reallyReset(choice[0] == 1); }
                })
                .setNegativeButton(L.t("Abbrechen", "Cancel"), null)
                .show();
    }

    private void reallyReset(final boolean all) {
        int n = SessionRepository.get(this).getSessions().size();
        new AlertDialog.Builder(this)
                .setTitle(L.t("Wirklich löschen?", "Really delete?"))
                .setMessage(L.t(n + " gespeicherte Trainings werden endgültig gelöscht. Tipp: vorher als CSV exportieren.",
                        n + " saved workouts will be deleted for good. Tip: export as CSV first."))
                .setPositiveButton(L.t("Endgültig löschen", "Delete for good"), new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface d, int w) {
                        SessionRepository.get(SettingsActivity.this).clear();
                        if (all) {
                            PlanStore.get(SettingsActivity.this).clear();
                            app.liegestuetze.data.ProgramStore.get(SettingsActivity.this).clear();
                            s.clearAll();
                            getSharedPreferences("reminder", MODE_PRIVATE).edit().clear().apply();
                        }
                        toast(L.t("Daten gelöscht", "Data deleted"));
                        Intent i = new Intent(SettingsActivity.this, MainActivity.class);
                        i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
                        startActivity(i);
                    }
                })
                .setNegativeButton(L.t("Abbrechen", "Cancel"), null)
                .show();
    }

    private static String today() {
        return new java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.US).format(new java.util.Date());
    }

    private void createFile(int req, String name, String mime) {
        if (SessionRepository.get(this).getSessions().isEmpty()) { toast(L.t("Noch keine Trainings gespeichert", "No workouts saved yet")); return; }
        Intent i = new Intent(Intent.ACTION_CREATE_DOCUMENT);
        i.addCategory(Intent.CATEGORY_OPENABLE);
        i.setType(mime);
        i.putExtra(Intent.EXTRA_TITLE, name);
        try { startActivityForResult(i, req); } catch (android.content.ActivityNotFoundException e) { toast(L.t("Kein Dateimanager gefunden", "No file manager found")); }
    }

    private void pickDir(int req) {
        Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT_TREE);
        i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_GRANT_WRITE_URI_PERMISSION
                | Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION);
        try { startActivityForResult(i, req); } catch (android.content.ActivityNotFoundException e) { toast(L.t("Kein Dateimanager gefunden", "No file manager found")); }
    }

    @Override protected void onActivityResult(int req, int res, Intent data) {
        super.onActivityResult(req, res, data);
        if (res != RESULT_OK || data == null || data.getData() == null) return;
        final Uri uri = data.getData();
        final List<Session> all = SessionRepository.get(this).getSessions();
        try {
            if (req == REQ_CSV || req == REQ_DETAIL) {
                String csv = req == REQ_CSV ? CsvExport.build(this, all) : CsvExport.buildDetail(this, all);
                java.io.OutputStream out;
                try { out = getContentResolver().openOutputStream(uri, "wt"); }
                catch (IllegalArgumentException | java.io.FileNotFoundException e) { out = getContentResolver().openOutputStream(uri); }
                if (out == null) throw new java.io.IOException("no stream");
                out.write(csv.getBytes(StandardCharsets.UTF_8));
                out.close();
                toast(L.t("CSV gespeichert", "CSV saved"));
            } else if (req == REQ_FIT_DIR) {
                int written = 0, skipped = 0;
                for (Session sess : all) {
                    String name = FitWriter.fileName(sess);
                    if (Exporter.exists(this, uri, name)) { skipped++; continue; }
                    Exporter.writeToTree(this, uri, name, "application/octet-stream", FitWriter.write(sess));
                    written++;
                }
                toast(L.t(written + " FIT-Dateien geschrieben" + (skipped > 0 ? ", " + skipped + " schon vorhanden" : ""),
                        written + " FIT files written" + (skipped > 0 ? ", " + skipped + " already there" : "")));
            } else if (req == REQ_AUTO_DIR) {
                getContentResolver().takePersistableUriPermission(uri,
                        Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_GRANT_WRITE_URI_PERMISSION);
                s.setExportTree(uri.toString());
                Exporter.autoExport(this, null);
                updateAutoStatus();
                autoStatus.postDelayed(new Runnable() { @Override public void run() { updateAutoStatus(); } }, 1500);
            }
        } catch (Exception e) {
            toast(L.t("Export fehlgeschlagen: ", "Export failed: ") + e.getMessage());
        }
    }

    private void toast(String m) { Toast.makeText(this, m, Toast.LENGTH_LONG).show(); }

    private RadioButton radio(String text, int id) {
        RadioButton r = new RadioButton(this);
        r.setText(text);
        r.setTextColor(Ui.TEXT);
        r.setTextSize(17);
        r.setId(id);
        return r;
    }

    private Button button(String label, boolean yellow, View.OnClickListener l) {
        Button b = yellow ? Ui.primary(this, label) : Ui.secondary(this, label);
        b.setTextSize(16);
        b.setOnClickListener(l);
        return b;
    }

    private TextView section(String t) {
        TextView v = Ui.text(this, t, 15, Ui.MUTED, true);
        v.setPadding(0, Ui.dp(this, 22), 0, Ui.dp(this, 6));
        return v;
    }

    private View toggle(String label, boolean value, CompoundButton.OnCheckedChangeListener l) {
        Switch sw = new Switch(this);
        sw.setText(label);
        sw.setTextColor(Ui.TEXT);
        sw.setTextSize(17);
        sw.setChecked(value);
        sw.setPadding(0, Ui.dp(this, 10), 0, Ui.dp(this, 10));
        sw.setOnCheckedChangeListener(l);
        return sw;
    }
}

package app.liegestuetze

import android.app.Activity
import android.app.AlertDialog
import android.content.ActivityNotFoundException
import android.content.Intent
import android.hardware.Sensor
import android.hardware.SensorManager
import android.net.Uri
import android.os.Bundle
import android.widget.LinearLayout
import android.widget.RadioButton
import android.widget.RadioGroup
import android.widget.ScrollView
import android.widget.Switch
import android.widget.TextView
import android.widget.Toast
import app.liegestuetze.data.CsvExport
import app.liegestuetze.data.Exporter
import app.liegestuetze.data.FitWriter
import app.liegestuetze.data.PlanStore
import app.liegestuetze.data.ProgramStore
import app.liegestuetze.data.Session
import app.liegestuetze.data.SessionRepository
import app.liegestuetze.data.Settings
import app.liegestuetze.reminder.ReminderSettings
import java.io.FileNotFoundException
import java.io.IOException
import java.text.DateFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Einstellungen: Sprache, Zählen, Sensor, Rückmeldung, geführter Modus, Exporte, Zurücksetzen. */
class SettingsActivity : Activity() {
    private lateinit var s: Settings
    private lateinit var autoStatus: TextView

    override fun onCreate(b: Bundle?) {
        Ui.init(this)
        super.onCreate(b)
        s = Settings(this)
        val content = vertical().apply { pad(20, 10, 20, 20) }
        addAppearance(content)
        addCounting(content)
        addSession(content)
        addExport(content)
        addAutoExport(content)
        addReset(content)
        setContentView(vertical().apply {
            setBackgroundColor(Ui.BG)
            addView(topBar(L.t("Einstellungen", "Settings")))
            addView(ScrollView(context).apply { addView(content) }, params(MATCH, 0, 1f))
        })
        updateAutoStatus()
    }

    // Abschnitte

    /** Sprache und Hell/Dunkel. */
    private fun addAppearance(c: LinearLayout) = with(c) {
        val languages = listOf("", "de", "en")
        addView(heading(L.t("Sprache", "Language")))
        addView(choice(2000, listOf(L.t("Systemsprache", "System language"), "Deutsch", "English"), languages.indexOf(s.language())) {
            s.setLanguage(languages[it])
            L.init(context)
            restart()
        })

        val themes = listOf(Settings.THEME_SYSTEM, Settings.THEME_DARK, Settings.THEME_LIGHT)
        addView(heading(L.t("Erscheinungsbild", "Appearance")))
        addView(choice(3000, listOf(L.t("Wie System (hell/dunkel automatisch)", "Same as system (light/dark automatically)"),
            L.t("Dunkel", "Dark"), L.t("Hell", "Light")), themes.indexOf(s.theme())) {
            s.setTheme(themes[it])
            restart()
        })
    }

    /** Zählen von Liegestützen und Sit-ups, Takt bei Planks. */
    private fun addCounting(c: LinearLayout) = with(c) {
        val sm = getSystemService(SENSOR_SERVICE) as SensorManager?
        addView(heading(L.t("Liegestütze zählen per", "Count push-ups by")))
        addView(choice(1000, listOf(L.t("Nasentipp und Näherungssensor", "Nose tap and proximity sensor"),
            L.t("Nur Nasentipp (Bildschirm)", "Nose tap only (screen)"), L.t("Nur Näherungssensor", "Proximity sensor only")), s.countMode(), s::setCountMode))
        addView(note(if (sm?.getDefaultSensor(Sensor.TYPE_PROXIMITY) != null)
            L.t("Näherungssensor gefunden. Er sitzt meist oben neben der Frontkamera: Handy so hinlegen, dass Gesicht oder Brust ihn unten verdecken.",
                "Proximity sensor found. It usually sits at the top next to the front camera: place the phone so your face or chest covers it at the bottom.")
            else L.t("Kein Näherungssensor gefunden, es wird nur per Tippen gezählt.", "No proximity sensor found, counting by tap only.")), fillWidth(0, 6))
        addView(note(L.t("Klimmzüge werden pro Set von Hand eingetragen.", "Pull-ups are entered by hand per set.")), fillWidth(0, 6))
        addView(secondary(L.t("Näherungssensor kalibrieren", "Calibrate proximity sensor")).onClick {
            startActivity(Intent(context, CalibrationActivity::class.java))
        }, fillWidth(52, 10))

        addView(heading(L.t("Sit-ups zählen per", "Count sit-ups by")))
        addView(choice(4000, listOf(L.t("Bewegung (Handy an der Brust)", "Motion (phone on your chest)"), L.t("Von Hand pro Set", "By hand per set")),
            if (s.situpMotion()) 0 else 1) { s.setSitupMotion(it == 0) })
        addView(note(if (sm?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER) != null)
            L.t("Halte das Handy an den Rändern flach an die Brust, Bildschirm nach außen. Bleib kurz ruhig liegen: Nach dem Ton zählt jede Wiederholung, sobald du wieder liegst.",
                "Hold the phone by its edges flat on your chest, screen facing out. Lie still for a moment: after the beep, each rep counts once you are back down.")
            else L.t("Kein Bewegungssensor gefunden, Sit-ups werden von Hand eingetragen.", "No motion sensor found, sit-ups are entered by hand.")), fillWidth(0, 6))

        addView(heading("Planks"))
        addView(toggle(L.t("Ton jede Sekunde", "Beep every second"), s.plankBeat(), s::setPlankBeat))
        addView(note(L.t("Gibt beim Halten den Takt vor, z. B. um die Beine abwechselnd zu heben. Nur hörbar, wenn der Ton in der Session an ist.",
            "Sets a rhythm while you hold, e.g. for alternating leg lifts. Only audible if sound is on during the session.")))
    }

    private fun addSession(c: LinearLayout) = with(c) {
        addView(heading("Session"))
        addView(toggle(L.t("Geführter Modus (Tempo-Vorgabe)", "Guided mode (tempo)"), s.guided(), s::setGuided))
        addView(note(L.t("Gibt mit Text und Tönen vor, wie lange runter, unten, hoch und oben. Das Tempo stellst du pro Level ein (Level wählen → ✎ → Experten). In der Session auch über den Tempo-Knopf oben umschaltbar.",
            "Shows and beeps how long to go down, hold, go up and hold. Set the tempo per level (Choose level → ✎ → Expert). Can also be toggled with the tempo button during a session.")))
        addView(toggle(L.t("Ton beim Zählen", "Sound when counting"), s.sound(), s::setSound))
        addView(toggle(L.t("Vibration (Ziel erreicht, Pause vorbei)", "Vibration (goal reached, rest over)"), s.vibrate(), s::setVibrate))
        addView(toggle(L.t("Beim Set-Ziel automatisch in die Pause", "Go to rest automatically at set goal"), s.autoAdvance(), s::setAutoAdvance))
        addView(note(L.t("Die Pause stellst du pro Level ein. Standard: Level x.1 60 s, x.2 90 s, x.3 120 s.",
            "Rest is set per level. Default: level x.1 60 s, x.2 90 s, x.3 120 s.")), fillWidth(0, 6))
    }

    private fun addExport(c: LinearLayout) = with(c) {
        addView(heading("Export"))
        addView(primary(L.t("CSV: ein Training pro Zeile", "CSV: one workout per row")).onClick { createCsv(REQ_CSV, "training") }, fillWidth(52, 4))
        addView(primary(L.t("CSV detailliert: jede Wiederholung", "Detailed CSV: every rep")).onClick { createCsv(REQ_DETAIL, "training-details") }, fillWidth(52, 10))
        addView(primary(L.t("FIT-Dateien für Strava & Co.", "FIT files for Strava & co.")).onClick { pickDir(REQ_FIT_DIR) }, fillWidth(52, 10))
        addView(note(L.t("Eine FIT-Datei pro Training (Krafttraining mit Sets). Bei Strava hochladen über strava.com/upload/select (bis 25 Dateien auf einmal). GPX passt nicht: das Format kennt nur GPS-Strecken, keine Sets.",
            "One FIT file per workout (strength training with sets). Upload to Strava at strava.com/upload/select (up to 25 files at once). GPX does not fit: it only holds GPS tracks, no sets.")), fillWidth(0, 6))
    }

    private fun addAutoExport(c: LinearLayout) = with(c) {
        autoStatus = label("", 14, Ui.TEXT)
        addView(heading(L.t("Automatischer Export", "Automatic export")))
        addView(autoStatus)
        addView(secondary(L.t("Ordner wählen", "Choose folder")).onClick { pickDir(REQ_AUTO_DIR) }, fillWidth(50, 8))
        addView(toggle(L.t("CSV (ein Training pro Zeile)", "CSV (one workout per row)"), s.autoCsv(), s::setAutoCsv))
        addView(toggle(L.t("CSV detailliert (jede Wiederholung)", "Detailed CSV (every rep)"), s.autoDetail(), s::setAutoDetail))
        addView(toggle(L.t("FIT-Datei pro Training", "FIT file per workout"), s.autoFit(), s::setAutoFit))
        addView(horizontal().apply {
            addView(secondary(L.t("Jetzt exportieren", "Export now")).onClick(::exportNow), params(0, 50, 1f, right = 8))
            addView(secondary(L.t("Ausschalten", "Turn off")).onClick(::autoExportOff), params(0, 50, 1f))
        }, fillWidth(0, 8))
        addView(note(L.t("Nach jedem gespeicherten Training werden die gewählten Dateien in den Ordner geschrieben. Die CSV-Dateien werden jedes Mal komplett überschrieben, FIT-Dateien kommen pro Training dazu. Ein Ordner in Google Drive oder Dropbox synchronisiert so automatisch.",
            "After every saved workout the chosen files are written to the folder. CSV files are fully rewritten each time; one FIT file is added per workout. A Google Drive or Dropbox folder syncs automatically this way.")), fillWidth(0, 6))
    }

    private fun addReset(c: LinearLayout) = with(c) {
        addView(heading(L.t("Daten zurücksetzen", "Reset data")))
        addView(secondary(L.t("Daten zurücksetzen …", "Reset data …")).apply { setTextColor(Ui.RED) }.onClick(::confirmReset), fillWidth(52, 4))
        addView(label("Version ${BuildInfo.VERSION}" + L.t(". Alle Daten bleiben lokal auf dem Gerät.", ". All data stays on this device."), 13, Ui.MUTED), fillWidth(0, 32))
    }

    // Bausteine

    private fun heading(t: String) = section(t, 22)

    private fun note(t: String) = label(t, 14, Ui.MUTED)

    /** Auswahl einer Option; firstId = View-ID der ersten. */
    private fun choice(firstId: Int, names: List<String>, selected: Int, onChange: (Int) -> Unit) = RadioGroup(this).apply {
        names.forEachIndexed { i, name ->
            addView(RadioButton(context).apply {
                text = name
                setTextColor(Ui.TEXT)
                textSize = 17f
                id = firstId + i
            })
        }
        check(firstId + if (selected in names.indices) selected else 0)
        setOnCheckedChangeListener { _, id -> onChange(id - firstId) }
    }

    private fun toggle(name: String, value: Boolean, onChange: (Boolean) -> Unit) = Switch(this).apply {
        text = name
        setTextColor(Ui.TEXT)
        textSize = 17f
        isChecked = value
        pad(0, 10, 0, 10)
        setOnCheckedChangeListener { _, on -> onChange(on) }
    }

    private fun toast(m: String) = Toast.makeText(this, m, Toast.LENGTH_LONG).show()

    /** Startseite neu öffnen, damit alle Bildschirme die Änderung zeigen. */
    private fun openHome() = startActivity(Intent(this, MainActivity::class.java)
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK))

    private fun restart() {
        openHome()
        startActivity(Intent(this, SettingsActivity::class.java))
    }

    // Automatischer Export

    private fun updateAutoStatus() {
        val tree = s.exportTree()
        if (tree == null) {
            autoStatus.text = L.t("Aus. Wähle einen Ordner, um ihn einzuschalten.", "Off. Choose a folder to turn it on.")
            return
        }
        val error = s.exportError()
        autoStatus.text = L.t("An: ", "On: ") + Uri.parse(tree).lastPathSegment + if (s.exportTime() <= 0) "" else
            L.t("\nLetzter Export: ", "\nLast export: ") +
                DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT, L.locale()).format(Date(s.exportTime())) +
                if (error != null) L.t(" – Fehler: ", " – error: ") + error else " ✓"
    }

    /** Der Export läuft im Hintergrund, der Status folgt kurz danach. */
    private fun updateAutoStatusSoon() {
        autoStatus.postDelayed(::updateAutoStatus, 1500)
    }

    private fun exportNow() {
        if (s.exportTree() == null) return toast(L.t("Bitte zuerst einen Ordner wählen", "Choose a folder first"))
        Exporter.autoExport(this, null)
        toast(L.t("Export gestartet", "Export started"))
        updateAutoStatusSoon()
    }

    private fun autoExportOff() {
        s.exportTree()?.let {
            try {
                contentResolver.releasePersistableUriPermission(Uri.parse(it), READ_WRITE)
            } catch (ignored: RuntimeException) {
                // Zugriff schon weg
            }
        }
        s.setExportTree(null)
        updateAutoStatus()
    }

    // Export von Hand

    private fun createCsv(req: Int, name: String) {
        if (SessionRepository.get(this).getSessions().isEmpty()) return toast(L.t("Noch keine Trainings gespeichert", "No workouts saved yet"))
        val today = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
        openPicker(req, Intent(Intent.ACTION_CREATE_DOCUMENT)
            .addCategory(Intent.CATEGORY_OPENABLE)
            .setType("text/csv")
            .putExtra(Intent.EXTRA_TITLE, "$name-$today.csv"))
    }

    private fun pickDir(req: Int) =
        openPicker(req, Intent(Intent.ACTION_OPEN_DOCUMENT_TREE).addFlags(READ_WRITE or Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION))

    private fun openPicker(req: Int, i: Intent) = try {
        startActivityForResult(i, req)
    } catch (e: ActivityNotFoundException) {
        toast(L.t("Kein Dateimanager gefunden", "No file manager found"))
    }

    override fun onActivityResult(req: Int, res: Int, data: Intent?) {
        super.onActivityResult(req, res, data)
        val uri = data?.data
        if (res != RESULT_OK || uri == null) return
        val all = SessionRepository.get(this).getSessions()
        try {
            when (req) {
                REQ_CSV -> writeCsv(uri, CsvExport.build(this, all))
                REQ_DETAIL -> writeCsv(uri, CsvExport.buildDetail(this, all))
                REQ_FIT_DIR -> writeFitFiles(uri, all)
                REQ_AUTO_DIR -> {
                    contentResolver.takePersistableUriPermission(uri, READ_WRITE)
                    s.setExportTree(uri.toString())
                    Exporter.autoExport(this, null)
                    updateAutoStatus()
                    updateAutoStatusSoon()
                }
            }
        } catch (e: Exception) {
            toast(L.t("Export fehlgeschlagen: ", "Export failed: ") + e.message)
        }
    }

    private fun writeCsv(uri: Uri, csv: String) {
        val out = try {
            contentResolver.openOutputStream(uri, "wt")
        } catch (e: IllegalArgumentException) {
            contentResolver.openOutputStream(uri)
        } catch (e: FileNotFoundException) {
            contentResolver.openOutputStream(uri)
        } ?: throw IOException("no stream")
        out.use { it.write(csv.toByteArray()) }
        toast(L.t("CSV gespeichert", "CSV saved"))
    }

    private fun writeFitFiles(dir: Uri, all: List<Session>) {
        val (existing, missing) = all.partition { Exporter.exists(this, dir, FitWriter.fileName(it)) }
        for (session in missing) Exporter.writeToTree(this, dir, FitWriter.fileName(session), "application/octet-stream", FitWriter.write(session))
        toast(L.t("${missing.size} FIT-Dateien geschrieben", "${missing.size} FIT files written") +
            if (existing.isEmpty()) "" else L.t(", ${existing.size} schon vorhanden", ", ${existing.size} already there"))
    }

    // Zurücksetzen

    private fun confirmReset() {
        val options = arrayOf(L.t("Nur Trainings löschen", "Delete workouts only"),
            L.t("Alles löschen (Trainings, eigene Levels, Ziele, Maxima, Einstellungen)", "Delete everything (workouts, own levels, goals, maxima, settings)"))
        var choice = 0
        AlertDialog.Builder(this)
            .setTitle(L.t("Daten zurücksetzen", "Reset data"))
            .setSingleChoiceItems(options, 0) { _, which -> choice = which }
            .setPositiveButton(L.t("Weiter", "Next")) { _, _ -> reallyReset(choice == 1) }
            .setNegativeButton(L.t("Abbrechen", "Cancel"), null)
            .show()
    }

    private fun reallyReset(all: Boolean) {
        val n = SessionRepository.get(this).getSessions().size
        AlertDialog.Builder(this)
            .setTitle(L.t("Wirklich löschen?", "Really delete?"))
            .setMessage(L.t("$n gespeicherte Trainings werden endgültig gelöscht. Tipp: vorher als CSV exportieren.",
                "$n saved workouts will be deleted for good. Tip: export as CSV first."))
            .setPositiveButton(L.t("Endgültig löschen", "Delete for good")) { _, _ ->
                SessionRepository.get(this).clear()
                if (all) {
                    PlanStore.get(this).clear()
                    ProgramStore.get(this).clear()
                    s.clearAll()
                    ReminderSettings.clear(this)
                }
                toast(L.t("Daten gelöscht", "Data deleted"))
                openHome()
            }
            .setNegativeButton(L.t("Abbrechen", "Cancel"), null)
            .show()
    }

    private companion object {
        const val REQ_CSV = 7001
        const val REQ_DETAIL = 7002
        const val REQ_FIT_DIR = 7003
        const val REQ_AUTO_DIR = 7004
        const val READ_WRITE = Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
    }
}

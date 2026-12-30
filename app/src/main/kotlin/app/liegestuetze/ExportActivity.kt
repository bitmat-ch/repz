package app.liegestuetze

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.widget.LinearLayout
import android.widget.Switch
import android.widget.TextView
import app.liegestuetze.data.CsvExport
import app.liegestuetze.data.Exporter
import app.liegestuetze.data.SessionRepository
import app.liegestuetze.data.Settings
import java.io.FileNotFoundException
import java.io.IOException
import java.text.DateFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Export: Formate einmal wählen, dann von Hand speichern oder nach jedem Training automatisch in einen Ordner. */
class ExportActivity : Activity() {
    private lateinit var s: Settings
    private lateinit var auto: Switch
    private lateinit var autoDetails: LinearLayout
    private lateinit var folder: SettingsRow
    private lateinit var status: TextView

    /** Beim Export von Hand noch offene Formate: jedes fragt einzeln nach dem Speicherort. */
    private var pending = emptyList<Int>()

    override fun onCreate(b: Bundle?) {
        Ui.init(this)
        super.onCreate(b)
        s = Settings(this)
        pending = b?.getIntegerArrayList(STATE_PENDING).orEmpty()
        settingsScreen("Export", vertical().apply {
            addView(heading(L.t("Formate", "Formats")))
            addView(toggle(L.t("CSV: ein Training pro Zeile", "CSV: one workout per row"), s.autoCsv(), s::setAutoCsv))
            addView(toggle(L.t("CSV detailliert: jede Wiederholung", "Detailed CSV: every rep"), s.autoDetail(), s::setAutoDetail))
            addView(toggle(L.t("FIT-Dateien für Strava & Co.", "FIT files for Strava & co."), s.autoFit(), s::setAutoFit))
            addView(note(L.t("Eine FIT-Datei pro Training. Bei Strava hochladen über strava.com/upload/select, bis 25 auf einmal.",
                "One FIT file per workout. Upload to Strava at strava.com/upload/select, up to 25 at once.")))
            addView(primary(L.t("Jetzt exportieren …", "Export now …")).onClick(::exportByHand), fillWidth(0, 16))

            addView(heading(L.t("Automatisch", "Automatic")))
            auto = toggle(L.t("Nach jedem Training", "After every workout"), s.exportTree() != null) { on -> if (on) turnOn() else turnOff() }
            addView(auto)
            addView(note(L.t("Schreibt die gewählten Formate in einen Ordner. Die CSV-Dateien werden dabei jedes Mal überschrieben, FIT-Dateien kommen dazu.",
                "Writes the chosen formats to a folder. CSV files are overwritten each time, FIT files are added.")))
            folder = SettingsRow(context, L.t("Ordner", "Folder")) { pickDir(REQ_AUTO_DIR) }
            status = label("", 14, Ui.TEXT)
            autoDetails = vertical().apply {
                addView(rowGroup(listOf(folder)))
                addView(status, fillWidth(0, 12))
                addView(secondary(L.t("Jetzt in den Ordner schreiben", "Write to the folder now")).onClick(::exportToFolder), fillWidth(0, 12))
            }
            addView(autoDetails, fillWidth(0, 12))
        })
    }

    override fun onSaveInstanceState(out: Bundle) {
        super.onSaveInstanceState(out)
        out.putIntegerArrayList(STATE_PENDING, ArrayList(pending))
    }

    override fun onResume() {
        super.onResume()
        refresh()
    }

    private fun refresh() {
        val tree = s.exportTree()
        if (auto.isChecked != (tree != null)) {
            auto.setOnCheckedChangeListener(null)
            auto.isChecked = tree != null
            auto.setOnCheckedChangeListener { _, on -> if (on) turnOn() else turnOff() }
        }
        autoDetails.showIf(tree != null)
        if (tree == null) return
        folder.value(Uri.parse(tree).lastPathSegment.orEmpty())
        val error = s.exportError()
        status.showIf(s.exportTime() > 0)
        status.setTextColor(if (error != null) Ui.WARN else Ui.TEXT)
        status.text = L.t("Letzter Export: ", "Last export: ") +
            DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT, L.locale()).format(Date(s.exportTime())) +
            if (error != null) L.t("\nFehler: ", "\nError: ") + error else " ✓"
    }

    private fun formats(): List<Int> = listOfNotNull(
        if (s.autoCsv()) REQ_CSV else null,
        if (s.autoDetail()) REQ_DETAIL else null,
        if (s.autoFit()) REQ_FIT_DIR else null,
    )

    private fun ready(): Boolean {
        val problem = when {
            formats().isEmpty() -> L.t("Bitte zuerst ein Format wählen", "Choose a format first")
            SessionRepository.get(this).getSessions().isEmpty() -> L.t("Noch keine Trainings gespeichert", "No workouts saved yet")
            else -> return true
        }
        toast(problem)
        return false
    }

    // Automatischer Export

    /** An ist der Export erst mit einem Ordner; bricht man die Auswahl ab, springt der Schalter in onResume zurück. */
    private fun turnOn() {
        if (!pickDir(REQ_AUTO_DIR)) refresh()
    }

    private fun turnOff() {
        s.exportTree()?.let(::release)
        s.setExportTree(null)
        refresh()
    }

    private fun release(tree: String) {
        try {
            contentResolver.releasePersistableUriPermission(Uri.parse(tree), READ_WRITE)
        } catch (ignored: SecurityException) {
            // Zugriff schon weg
        }
    }

    private fun setFolder(uri: Uri) {
        contentResolver.takePersistableUriPermission(uri, READ_WRITE)
        s.exportTree()?.takeIf { it != uri.toString() }?.let(::release)
        s.setExportTree(uri.toString())
        s.setExportStatus(0, null)
        Exporter.autoExport(this, null)
        refreshSoon()
    }

    private fun exportToFolder() {
        if (!ready()) return
        Exporter.exportAll(this)
        toast(L.t("Export gestartet", "Export started"))
        refreshSoon()
    }

    /** Der Export läuft im Hintergrund, der Status folgt kurz danach. */
    private fun refreshSoon() {
        refresh()
        status.postDelayed(::refresh, 1500)
    }

    // Export von Hand

    private fun exportByHand() {
        if (!ready()) return
        pending = formats()
        next()
    }

    private fun next() {
        val format = pending.firstOrNull() ?: return
        pending = pending.drop(1)
        val opened = when (format) {
            REQ_CSV -> createCsv(format, "training")
            REQ_DETAIL -> createCsv(format, "training-details")
            else -> pickDir(format)
        }
        if (!opened) pending = emptyList()
    }

    private fun createCsv(req: Int, name: String): Boolean {
        val today = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
        return openPicker(req, Intent(Intent.ACTION_CREATE_DOCUMENT)
            .addCategory(Intent.CATEGORY_OPENABLE)
            .setType("text/csv")
            .putExtra(Intent.EXTRA_TITLE, "$name-$today.csv"))
    }

    private fun pickDir(req: Int): Boolean =
        openPicker(req, Intent(Intent.ACTION_OPEN_DOCUMENT_TREE).addFlags(READ_WRITE or Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION))

    private fun openPicker(req: Int, i: Intent): Boolean = try {
        startActivityForResult(i, req)
        true
    } catch (e: ActivityNotFoundException) {
        toast(L.t("Kein Dateimanager gefunden", "No file manager found"))
        false
    }

    override fun onActivityResult(req: Int, res: Int, data: Intent?) {
        super.onActivityResult(req, res, data)
        val uri = data?.data
        if (res != RESULT_OK || uri == null) {
            pending = emptyList()
            return
        }
        try {
            val all = SessionRepository.get(this).getSessions()
            when (req) {
                REQ_CSV -> writeCsv(uri, CsvExport.build(this, all))
                REQ_DETAIL -> writeCsv(uri, CsvExport.buildDetail(this, all))
                REQ_FIT_DIR -> {
                    val written = Exporter.writeFitFiles(this, uri, all)
                    val existing = all.size - written
                    toast(L.t("$written FIT-Dateien geschrieben", "$written FIT files written") +
                        if (existing == 0) "" else L.t(", $existing schon vorhanden", ", $existing already there"))
                }
                REQ_AUTO_DIR -> setFolder(uri)
            }
            next()
        } catch (e: Exception) {
            pending = emptyList()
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

    private companion object {
        const val REQ_CSV = 7001
        const val REQ_DETAIL = 7002
        const val REQ_FIT_DIR = 7003
        const val REQ_AUTO_DIR = 7004
        const val STATE_PENDING = "pending"
        const val READ_WRITE = Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
    }
}

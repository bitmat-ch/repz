package app.liegestuetze.data

import android.content.ContentResolver
import android.content.Context
import android.net.Uri
import android.provider.DocumentsContract
import android.util.Log
import java.io.FileNotFoundException
import java.io.IOException
import kotlin.concurrent.thread

/**
 * Schreibt Exportdateien in einen vom Nutzer gewählten Ordner (Storage Access Framework).
 * Automatischer Export: nach jeder gespeicherten Session (Einstellung), im Hintergrund.
 */
object Exporter {
    const val CSV_NAME = "liegestuetze-trainings.csv"
    const val DETAIL_NAME = "liegestuetze-details.csv"

    /** Datei im Ordner anlegen oder überschreiben. */
    fun writeToTree(c: Context, tree: Uri, name: String, mime: String, bytes: ByteArray) {
        val cr = c.contentResolver
        val treeId = DocumentsContract.getTreeDocumentId(tree)
        val target = find(cr, tree, treeId, name)
            ?: DocumentsContract.createDocument(cr, DocumentsContract.buildDocumentUriUsingTree(tree, treeId), mime, name)
            ?: throw IOException("createDocument failed")
        write(cr, target, bytes)
    }

    /** Inhalt einer Datei ersetzen. "wt" kürzt sie dabei, manche Anbieter kennen den Modus aber nicht. */
    fun write(cr: ContentResolver, target: Uri, bytes: ByteArray) {
        val out = try {
            cr.openOutputStream(target, "wt")
        } catch (e: IllegalArgumentException) {
            cr.openOutputStream(target)
        } catch (e: FileNotFoundException) {
            cr.openOutputStream(target)
        } ?: throw IOException("no stream")
        out.use { it.write(bytes) }
    }

    /** Schreibt für jedes Training eine FIT-Datei, außer sie ist schon da. Liefert die Anzahl neuer Dateien. */
    fun writeFitFiles(c: Context, tree: Uri, all: List<Session>): Int {
        val existing = names(c.contentResolver, tree)
        val missing = all.filter { FitWriter.fileName(it) !in existing }
        for (s in missing) writeFit(c, tree, s)
        return missing.size
    }

    private fun writeFit(c: Context, tree: Uri, s: Session) =
        writeToTree(c, tree, FitWriter.fileName(s), "application/octet-stream", FitWriter.write(s))

    /** Alle Dateinamen im Ordner. */
    private fun names(cr: ContentResolver, tree: Uri): Set<String> {
        val children = DocumentsContract.buildChildDocumentsUriUsingTree(tree, DocumentsContract.getTreeDocumentId(tree))
        val out = mutableSetOf<String>()
        cr.query(children, arrayOf(DocumentsContract.Document.COLUMN_DISPLAY_NAME), null, null, null)?.use { cur ->
            while (cur.moveToNext()) cur.getString(0)?.let(out::add)
        }
        return out
    }

    private fun find(cr: ContentResolver, tree: Uri, treeId: String, name: String): Uri? {
        val children = DocumentsContract.buildChildDocumentsUriUsingTree(tree, treeId)
        val columns = arrayOf(DocumentsContract.Document.COLUMN_DOCUMENT_ID, DocumentsContract.Document.COLUMN_DISPLAY_NAME)
        cr.query(children, columns, null, null, null)?.use { cur ->
            while (cur.moveToNext()) {
                if (name == cur.getString(1)) return DocumentsContract.buildDocumentUriUsingTree(tree, cur.getString(0))
            }
        }
        return null
    }

    /** Wird nach jeder neuen Session aufgerufen. Fehler werden nur geloggt und als Status gemerkt. */
    fun autoExport(c: Context, s: Session?) = export(c) { tree -> if (s != null) writeFit(c, tree, s) }

    /** Von Hand angestoßen: auch FIT-Dateien früherer Trainings, die im Ordner noch fehlen. */
    fun exportAll(c: Context) = export(c) { tree -> writeFitFiles(c, tree, SessionRepository.get(c).getSessions()) }

    private fun export(c: Context, fit: (Uri) -> Unit) {
        val st = Settings(c)
        val tree = st.exportTree() ?: return
        thread {
            try {
                val t = Uri.parse(tree)
                val all = SessionRepository.get(c).getSessions()
                if (st.autoCsv()) writeToTree(c, t, CSV_NAME, "text/csv", CsvExport.build(c, all).toByteArray())
                if (st.autoDetail()) writeToTree(c, t, DETAIL_NAME, "text/csv", CsvExport.buildDetail(c, all).toByteArray())
                if (st.autoFit()) fit(t)
                st.setExportStatus(System.currentTimeMillis(), null)
            } catch (e: Exception) {
                Log.e("Exporter", "auto export failed", e)
                st.setExportStatus(System.currentTimeMillis(), e.message.toString())
            }
        }
    }
}

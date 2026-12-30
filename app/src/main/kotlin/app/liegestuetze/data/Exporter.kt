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
    @JvmStatic
    @Throws(IOException::class)
    fun writeToTree(c: Context, tree: Uri, name: String, mime: String, bytes: ByteArray) {
        val cr = c.contentResolver
        val treeId = DocumentsContract.getTreeDocumentId(tree)
        val target = find(cr, tree, treeId, name)
            ?: DocumentsContract.createDocument(cr, DocumentsContract.buildDocumentUriUsingTree(tree, treeId), mime, name)
            ?: throw IOException("createDocument failed")
        val out = try {
            cr.openOutputStream(target, "wt")
        } catch (e: IllegalArgumentException) {
            cr.openOutputStream(target)
        } catch (e: FileNotFoundException) {
            cr.openOutputStream(target)
        } ?: throw IOException("no stream")
        out.use { it.write(bytes) }
    }

    @JvmStatic
    fun exists(c: Context, tree: Uri, name: String): Boolean = try {
        find(c.contentResolver, tree, DocumentsContract.getTreeDocumentId(tree), name) != null
    } catch (e: RuntimeException) {
        false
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
    @JvmStatic
    fun autoExport(c: Context, s: Session?) {
        val st = Settings(c)
        val tree = st.exportTree() ?: return
        thread {
            try {
                val t = Uri.parse(tree)
                val all = SessionRepository.get(c).getSessions()
                if (st.autoCsv()) writeToTree(c, t, CSV_NAME, "text/csv", CsvExport.build(c, all).toByteArray())
                if (st.autoDetail()) writeToTree(c, t, DETAIL_NAME, "text/csv", CsvExport.buildDetail(c, all).toByteArray())
                if (st.autoFit() && s != null) writeToTree(c, t, FitWriter.fileName(s), "application/octet-stream", FitWriter.write(s))
                st.setExportStatus(System.currentTimeMillis(), null)
            } catch (e: Exception) {
                Log.e("Exporter", "auto export failed", e)
                st.setExportStatus(System.currentTimeMillis(), e.message.toString())
            }
        }
    }
}

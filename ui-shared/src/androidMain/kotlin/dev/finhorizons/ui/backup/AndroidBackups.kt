package dev.finhorizons.ui.backup

import android.content.Context
import android.net.Uri
import android.provider.DocumentsContract
import dev.finhorizons.core.db.AndroidDatabaseFactory
import dev.finhorizons.core.db.AutoBackup
import java.io.File

object AndroidBackups {

    private const val PREFS = "backup_prefs"
    private const val KEY_TREE = "backup_tree_uri"

    fun backupDir(context: Context): File = File(context.getExternalFilesDir("backups") ?: context.filesDir, "backups")

    fun treeUri(context: Context): Uri? {
        val s = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY_TREE, null) ?: return null
        return try {
            Uri.parse(s)
        } catch (e: Exception) {
            null
        }
    }

    fun saveTreeUri(context: Context, uri: Uri) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString(KEY_TREE, uri.toString()).apply()
    }

    fun backupDirLabel(context: Context): String = treeUri(context)?.lastPathSegment ?: backupDir(context).absolutePath

    fun backupNow(context: Context, keepCopies: Int, keepDays: Int): Boolean {
        val dbPath = context.getDatabasePath(AndroidDatabaseFactory.DEFAULT_NAME).absolutePath
        val tree = treeUri(context) ?: return false
        return backupToTree(context, tree, dbPath, keepCopies, keepDays)
    }


    fun writeArchiveFiles(context: Context, xlsxBytes: ByteArray): Boolean {
        val tree = treeUri(context) ?: return false
        val resolver = context.contentResolver
        val rootDocId = DocumentsContract.getTreeDocumentId(tree)
        val dir = DocumentsContract.buildDocumentUriUsingTree(tree, rootDocId)
        val ts = AutoBackup.timestampName()

        fun write(name: String, mime: String, bytes: ByteArray): Boolean = try {
            val doc = DocumentsContract.createDocument(resolver, dir, mime, name) ?: return false
            val ok = resolver.openOutputStream(doc)?.use { it.write(bytes) } != null
            if (!ok) DocumentsContract.deleteDocument(resolver, doc)
            ok
        } catch (e: Exception) {
            false
        }

        val okXlsx = write(
            "finhorizons-archive-$ts.xlsx",
            "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
            xlsxBytes,
        )
        val dbPath = context.getDatabasePath(AndroidDatabaseFactory.DEFAULT_NAME).absolutePath
        val okDb = try {
            write("finhorizons-archive-$ts.sqlite", "application/x-sqlite3", File(dbPath).readBytes())
        } catch (e: Exception) {
            false
        }
        return okXlsx && okDb
    }
    private fun childrenUri(tree: Uri): Uri {
        val docId = DocumentsContract.getTreeDocumentId(tree)
        return DocumentsContract.buildChildDocumentsUriUsingTree(tree, docId)
    }

    fun backupToTree(context: Context, tree: Uri, dbPath: String, keepCopies: Int, keepDays: Int): Boolean {
        val resolver = context.contentResolver
        val rootDocId = DocumentsContract.getTreeDocumentId(tree)
        val displayName = "finhorizons-backup-${AutoBackup.timestampName()}.sqlite"
        val created = try {
            DocumentsContract.createDocument(
                resolver,
                DocumentsContract.buildDocumentUriUsingTree(tree, rootDocId),
                "application/x-sqlite3",
                displayName,
            )
        } catch (e: Exception) {
            null
        } ?: return false
        val ok = try {
            resolver.openOutputStream(created)?.use { out ->
                File(dbPath).inputStream().use { it.copyTo(out) }
            } != null
        } catch (e: Exception) {
            false
        }
        if (!ok) {
            try {
                DocumentsContract.deleteDocument(resolver, created)
            } catch (e: Exception) {
            }
            return false
        }
        pruneTree(context, tree, keepCopies, keepDays)
        return true
    }

    fun pruneTree(context: Context, tree: Uri, keepCopies: Int, keepDays: Int) {
        val resolver = context.contentResolver
        val rootDocId = DocumentsContract.getTreeDocumentId(tree)
        val entries = mutableListOf<Pair<Uri, String>>()
        try {
            resolver.query(
                childrenUri(tree),
                arrayOf(DocumentsContract.Document.COLUMN_DOCUMENT_ID, DocumentsContract.Document.COLUMN_DISPLAY_NAME),
                null,
                null,
                null,
            )?.use { c ->
                while (c.moveToNext()) {
                    val id = c.getString(0)
                    val name = c.getString(1)
                    if (id != null && name != null) {
                        entries.add(DocumentsContract.buildDocumentUriUsingTree(tree, id) to name)
                    }
                }
            }
        } catch (e: Exception) {
            return
        }
        val backups = entries.filter { AutoBackup.isBackupName(it.second) }
        var kept = backups.sortedByDescending { it.second }
        if (keepDays > 0) {
            val cutoff = java.time.Instant.now().minusSeconds(keepDays * 24L * 3600)
            kept = kept.filter { (AutoBackup.timestampOf(it.second) ?: return@filter false).isAfter(cutoff) }
        }
        val keep = kept.take(keepCopies.coerceAtLeast(1)).map { it.first }.toSet()
        backups.forEach { (uri, _) ->
            if (uri !in keep) {
                try {
                    DocumentsContract.deleteDocument(resolver, uri)
                } catch (e: Exception) {
                }
            }
        }
    }

    fun initialDelayMillis(atTime: String): Long {
        val now = java.time.LocalDateTime.now()
        val parts = atTime.split(":")
        val h = parts.getOrNull(0)?.toIntOrNull() ?: 3
        val m = parts.getOrNull(1)?.toIntOrNull() ?: 0
        var next = now.toLocalDate().atTime(h.coerceIn(0, 23), m.coerceIn(0, 59))
        if (!next.isAfter(now)) next = next.plusDays(1)
        return java.time.Duration.between(now, next).toMillis()
    }
}

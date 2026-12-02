package dev.finhorizons.ui.backup

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import androidx.work.Worker
import androidx.work.WorkerParameters
import dev.finhorizons.core.db.AndroidDatabaseFactory

class BackupWorker(context: Context, params: WorkerParameters) : Worker(context, params) {

    override fun doWork(): Result {
        val ctx = applicationContext
        val path = ctx.getDatabasePath(AndroidDatabaseFactory.DEFAULT_NAME).absolutePath
        if (!java.io.File(path).exists()) return Result.success()
        val prefs = readMeta(path)
        val keepCopies = prefs["backup_keep_copies"]?.toIntOrNull() ?: 10
        val keepDays = prefs["backup_keep_days"]?.toIntOrNull() ?: 0
        return try {
            AndroidBackups.backupNow(ctx, keepCopies, keepDays)
            Result.success()
        } catch (e: Exception) {
            Result.retry()
        }
    }

    private fun readMeta(dbPath: String): Map<String, String> {
        val out = mutableMapOf<String, String>()
        return try {
            val db = SQLiteDatabase.openDatabase(dbPath, null, SQLiteDatabase.OPEN_READONLY)
            try {
                db.rawQuery("SELECT key, value FROM meta", null).use { c ->
                    while (c.moveToNext()) out[c.getString(0)] = c.getString(1)
                }
            } finally {
                db.close()
            }
            out
        } catch (e: Exception) {
            emptyMap()
        }
    }
}

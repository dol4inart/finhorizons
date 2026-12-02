package dev.finhorizons.ui

import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.ComponentActivity
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.FileProvider
import dev.finhorizons.core.db.AndroidDatabaseFactory
import dev.finhorizons.core.db.AppDatabase
import dev.finhorizons.core.db.PlatformFiles
import dev.finhorizons.core.repo.CoreRepository
import java.io.File
import kotlin.coroutines.Continuation
import kotlin.coroutines.resume
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext

actual class PlatformActions(
    private val activity: ComponentActivity,
    private val dbName: String,
    private val backupDir: String,
) {
    private var driver: app.cash.sqldelight.db.SqlDriver? = null

    private var pending: Continuation<Pair<String, ByteArray>?>? = null
    private val picker: ActivityResultLauncher<Array<String>> =
        activity.registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
            val cont = pending
            pending = null
            if (uri != null && cont != null) {
                val name = activity.contentResolver.query(uri, null, null, null, null)?.use { c ->
                    if (c.moveToFirst()) c.getString(c.getColumnIndexOrThrow(OpenableColumns.DISPLAY_NAME)) else uri.lastPathSegment
                } ?: "file"
                val bytes = activity.contentResolver.openInputStream(uri)?.use { it.readBytes() } ?: ByteArray(0)
                cont.resume(Pair(name, bytes))
            } else {
                cont?.resume(null)
            }
        }

    fun initialRepo(): CoreRepository {
        val (db, drv) = AndroidDatabaseFactory.createWithDriver(activity, dbName, backupDir)
        driver = drv
        return CoreRepository(db)
    }

    actual suspend fun initialRepoAsync(): CoreRepository = withContext(Dispatchers.IO) { initialRepo() }

    actual fun shareBytes(bytes: ByteArray, fileName: String, mimeType: String) {
        val file = File(activity.cacheDir, fileName)
        file.writeBytes(bytes)
        val uri = FileProvider.getUriForFile(activity, "${activity.packageName}.fileprovider", file)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = mimeType
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        activity.startActivity(Intent.createChooser(intent, fileName))
    }

    actual suspend fun pickBytes(mimeType: String): Pair<String, ByteArray>? =
        suspendCancellableCoroutine { cont ->
            pending = cont
            picker.launch(arrayOf(mimeType))
        }

    actual fun currentDbPath(): String = activity.getDatabasePath(dbName).absolutePath

    actual fun defaultBackupDir(): String = backupDir

    actual fun closeDatabase() {
        driver?.close()
        driver = null
    }

    actual fun reopenDatabase(): CoreRepository {
        driver?.close()
        val (db, drv) = AndroidDatabaseFactory.createWithDriver(activity, dbName, backupDir)
        driver = drv
        return CoreRepository(db)
    }
}

package dev.finhorizons.ui

import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.provider.OpenableColumns
import androidx.fragment.app.FragmentActivity
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.contract.ActivityResultContracts
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import dev.finhorizons.ui.backup.AndroidBackups
import dev.finhorizons.ui.backup.BackupWorker
import dev.finhorizons.ui.security.BiometricAuth
import java.util.concurrent.TimeUnit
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
    private val activity: FragmentActivity,
    private val dbName: String,
    private val backupDir: String,
) {
    private var driver: app.cash.sqldelight.db.SqlDriver? = null

    private var pending: Continuation<Pair<String, ByteArray>?>? = null
    private var pendingFolder: ((String?) -> Unit)? = null
    private val treePicker: ActivityResultLauncher<Uri?> =
        activity.registerForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
            val cb = pendingFolder
            pendingFolder = null
            if (uri != null) {
                activity.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION,
                )
                AndroidBackups.saveTreeUri(activity, uri)
                cb?.invoke(AndroidBackups.backupDirLabel(activity))
            } else {
                cb?.invoke(null)
            }
        }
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

    fun initialRepo(): CoreRepository {
        val (db, drv) = AndroidDatabaseFactory.createWithDriver(activity, dbName, backupDir)
        driver = drv
        return CoreRepository(db)
    }

    actual suspend fun initialRepoAsync(): CoreRepository = withContext(Dispatchers.IO) { initialRepo() }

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

    actual fun chooseBackupFolder(onPicked: (String?) -> Unit) {
        pendingFolder = onPicked
        treePicker.launch(null)
    }

    actual fun backupNow(keepCopies: Int, keepDays: Int): Boolean =
        AndroidBackups.backupNow(activity, keepCopies, keepDays)

    actual fun hasBackupFolder(): Boolean = AndroidBackups.treeUri(activity) != null

    actual fun scheduledBackupSupported(): Boolean = true

    actual fun scheduleBackups(everyDays: Int, atTime: String) {
        val days = everyDays.coerceIn(1, 30)
        val request = PeriodicWorkRequestBuilder<BackupWorker>(days.toLong(), TimeUnit.DAYS)
            .setInitialDelay(AndroidBackups.initialDelayMillis(atTime), TimeUnit.MILLISECONDS)
            .build()
        WorkManager.getInstance(activity).enqueueUniquePeriodicWork(
            "finhorizons-backup",
            ExistingPeriodicWorkPolicy.UPDATE,
            request,
        )
    }

    actual fun cancelScheduledBackups() {
        WorkManager.getInstance(activity).cancelUniqueWork("finhorizons-backup")
    }

    actual fun biometricAvailable(): Boolean =
        BiometricAuth.available(activity)

    actual fun authenticateBiometric(onResult: (Boolean) -> Unit) {
        BiometricAuth.authenticate(activity, onResult)
    }

    actual fun quickWidgetSupported(): Boolean = true

    actual fun writeArchiveFiles(xlsxBytes: ByteArray): Boolean =
        dev.finhorizons.ui.backup.AndroidBackups.writeArchiveFiles(activity, xlsxBytes)

    actual fun setStatusBarIconsDark(dark: Boolean) {
        val controller = androidx.core.view.WindowCompat.getInsetsController(activity.window, activity.window.decorView)
        controller.isAppearanceLightStatusBars = !dark
    }

}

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

    actual suspend fun fetchLatestUpdate(): UpdateInfo? = withContext(Dispatchers.IO) {
        try {
            val beta = activity.packageName.endsWith(".beta")
            val url = java.net.URL("https://api.github.com/repos/dol4inart/finhorizons/releases?per_page=30")
            val conn = url.openConnection() as java.net.HttpURLConnection
            conn.setRequestProperty("User-Agent", "finhorizons-android")
            conn.connectTimeout = 10000
            conn.readTimeout = 10000
            val body = conn.inputStream.bufferedReader().use { it.readText() }
            conn.disconnect()
            val current = dev.finhorizons.ui.AppInfo.VERSION
            val releases = body.split("\"tag_name\":").drop(1)
            for (chunk in releases) {
                val tag = Regex("^\"([^\"]+)\"").find(chunk.trim())?.groupValues?.get(1) ?: continue
                val isBetaTag = tag.contains("-beta")
                if (isBetaTag != beta) continue
                val version = tag.removePrefix("v").substringBefore("-beta")
                if (compareVersions(version, current) <= 0) continue
                val apk = Regex("\\\"browser_download_url\\\":\\\"([^\\\"]+\\.apk)\\\"").find(chunk)?.groupValues?.get(1) ?: continue
                val rawNotes = Regex("\\\"body\\\":\\\"(.*?)\\\",\\\"draft\\\"").find(chunk)?.groupValues?.get(1) ?: ""
                val notes = rawNotes.replace("\\n", "\n").replace("\\\"", "\"")
                return@withContext UpdateInfo(version, apk, notes)
            }
            null
        } catch (e: Throwable) {
            dev.finhorizons.ui.AppLog.add("update check failed: $e")
            null
        }
    }

    private fun compareVersions(a: String, b: String): Int {
        val pa = a.split('.').map { it.toIntOrNull() ?: 0 }
        val pb = b.split('.').map { it.toIntOrNull() ?: 0 }
        for (i in 0 until maxOf(pa.size, pb.size)) {
            val x = pa.getOrNull(i) ?: 0
            val y = pb.getOrNull(i) ?: 0
            if (x != y) return x.compareTo(y)
        }
        return 0
    }

    actual fun installUpdate(info: UpdateInfo, onProgress: (Int) -> Unit, onError: (String) -> Unit) {
        val appContext = activity.applicationContext
        Thread {
            try {
                val conn = java.net.URL(info.apkUrl).openConnection() as java.net.HttpURLConnection
                conn.connectTimeout = 15000
                conn.readTimeout = 60000
                val file = java.io.File(appContext.cacheDir, "finhorizons-${info.version}.apk")
                val total = conn.contentLength.toLong()
                var copied = 0L
                conn.inputStream.use { input -> file.outputStream().use { out ->
                    val buf = ByteArray(64 * 1024)
                    while (true) {
                        val n = input.read(buf)
                        if (n < 0) break
                        out.write(buf, 0, n)
                        copied += n
                        if (total > 0) onProgress(((copied * 100) / total).toInt().coerceIn(0, 100))
                    }
                } }
                conn.disconnect()
                onProgress(100)
                val uri = androidx.core.content.FileProvider.getUriForFile(appContext, "${appContext.packageName}.fileprovider", file)
                val intent = android.content.Intent(android.content.Intent.ACTION_VIEW).apply {
                    setDataAndType(uri, "application/vnd.android.package-archive")
                    addFlags(android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION or android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                activity.startActivity(intent)
            } catch (e: Throwable) {
                dev.finhorizons.ui.AppLog.add("update download failed: $e")
                onError(e.message ?: "error")
            }
        }.start()
    }

}

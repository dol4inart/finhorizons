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
import dev.finhorizons.ui.security.EncryptionManager
import dev.finhorizons.ui.AppLog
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

    private var lastPassphrase: ByteArray? = null

    private fun cipherFactory(rawKey: ByteArray): net.sqlcipher.database.SupportFactory {
        net.sqlcipher.database.SQLiteDatabase.loadLibs(activity)
        return net.sqlcipher.database.SupportFactory(EncryptionManager.hexKey(rawKey).toByteArray())
    }

    private fun resolveKey(secret: String?): ByteArray? {
        if (secret == null) return null
        val byPin = EncryptionManager.unwrapWithPin(activity, secret)
        if (byPin != null) return byPin
        return EncryptionManager.unwrapWithMaster(activity, secret)
    }

    fun initialRepo(secret: String? = null): CoreRepository {
        val rawKey = resolveKey(secret)
        if (EncryptionManager.isEncryptedFile(activity) && rawKey == null) {
            AppLog.add("db: encrypted file, key unwrap failed (wrong secret?)")
        }
        val factory = rawKey?.let { cipherFactory(it) }
        val (db, drv) = AndroidDatabaseFactory.createWithDriver(activity, dbName, backupDir, factory)
        driver = drv
        if (rawKey != null) lastPassphrase = rawKey
        return CoreRepository(db)
    }

    actual suspend fun initialRepoAsync(passphrase: String?): CoreRepository =
        withContext(Dispatchers.IO) { initialRepo(passphrase) }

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
        val pass = lastPassphrase
        if (pass != null) {
            try {
                net.sqlcipher.database.SQLiteDatabase.loadLibs(activity)
                val (db, drv) = AndroidDatabaseFactory.createWithDriver(
                    activity,
                    dbName,
                    backupDir,
                    cipherFactory(pass),
                )
                driver = drv
                return CoreRepository(db)
            } catch (e: Exception) {
                lastPassphrase = null
            }
        }
        return initialRepo()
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

    actual fun isDbEncrypted(): Boolean = EncryptionManager.isEncryptedFile(activity)

    actual fun canEncryptDb(): Boolean = true

    actual fun dbEncrypted(): Boolean = EncryptionManager.hasPinWrap(activity)

    actual fun hasMasterWrap(): Boolean = EncryptionManager.hasMasterWrap(activity)

    actual fun setDbEncryption(enabled: Boolean, pin: String): Boolean {
        AppLog.add("setDbEncryption: enabled=$enabled")
        driver?.close()
        driver = null
        return try {
            val ok = if (enabled) {
                val rawKey = dev.finhorizons.core.security.KeyVault.newKey()
                val encrypted = EncryptionManager.encrypt(activity, rawKey)
                if (encrypted) {
                    EncryptionManager.wrapPin(activity, rawKey, pin)
                    lastPassphrase = rawKey
                }
                encrypted
            } else {
                val rawKey = lastPassphrase ?: EncryptionManager.unwrapWithPin(activity, pin)
                if (rawKey == null) {
                    AppLog.add("setDbEncryption: cannot unwrap key")
                    return false
                }
                val decrypted = EncryptionManager.decrypt(activity, rawKey)
                if (decrypted) lastPassphrase = null
                decrypted
            }
            AppLog.add("setDbEncryption: result=$ok")
            ok
        } catch (e: Throwable) {
            AppLog.add("setDbEncryption: failed: $e")
            false
        }
    }

    actual fun rekeyDb(newPin: String) {
        val rawKey = lastPassphrase ?: return
        EncryptionManager.rewrapPin(activity, rawKey, newPin)
    }

    actual fun rewrapMaster(masterKey: String) {
        val rawKey = lastPassphrase ?: return
        EncryptionManager.wrapMaster(activity, rawKey, masterKey)
    }

    actual fun clearPinWrap() {
        EncryptionManager.clearPinWrap(activity)
    }

    actual fun syncEncryptionState() {
        EncryptionManager.syncEncryptionState(activity)
    }

    actual fun importEncryptedDb(bytes: ByteArray): Boolean {
        val rawKey = lastPassphrase ?: run {
            AppLog.add("importEncrypted: no session key, app db is not encrypted")
            return false
        }
        val path = currentDbPath()
        val old = File("$path.import-bak")
        old.delete()
        val current = File(path)
        val hadCurrent = current.exists()
        if (hadCurrent) current.copyTo(old, overwrite = true)
        val tmp = File("$path.import-tmp")
        tmp.writeBytes(bytes)
        var ok = false
        try {
            driver?.close()
            driver = null
            if (!EncryptionManager.verifyCipherOpen(activity, tmp.name, rawKey)) {
                AppLog.add("importEncrypted: backup does not open with the current key")
            } else {
                listOf("$path-journal", "$path-wal", "$path-shm").forEach { File(it).delete() }
                if (hadCurrent) current.delete()
                if (tmp.renameTo(File(path))) {
                    val (db, drv) = AndroidDatabaseFactory.createWithDriver(activity, dbName, backupDir, cipherFactory(rawKey))
                    driver = drv
                    ok = true
                    AppLog.add("importEncrypted: done")
                }
            }
        } catch (e: Throwable) {
            AppLog.add("importEncrypted: failed: $e")
        } finally {
            if (!ok) {
                try {
                    driver?.close()
                } catch (e: Throwable) {
                }
                driver = null
                tmp.delete()
                listOf("$path-journal", "$path-wal", "$path-shm").forEach { File(it).delete() }
                if (File(path).exists()) File(path).delete()
                if (hadCurrent) old.renameTo(File(path))
                try {
                    reopenDatabase()
                } catch (e: Throwable) {
                    AppLog.add("importEncrypted: restore reopen failed: $e")
                }
            } else {
                old.delete()
            }
        }
        return ok
    }
}

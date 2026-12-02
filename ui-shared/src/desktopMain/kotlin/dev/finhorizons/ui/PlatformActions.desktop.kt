package dev.finhorizons.ui

import app.cash.sqldelight.db.SqlDriver
import dev.finhorizons.core.db.AutoBackup
import dev.finhorizons.core.db.DesktopDatabaseFactory
import dev.finhorizons.core.repo.CoreRepository
import java.awt.FileDialog
import java.io.File
import javax.swing.JFileChooser
import javax.swing.JFrame
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

actual class PlatformActions(
    private val dbPath: String,
    private val backupDir: String,
) {
    private var driver: SqlDriver? = null

    fun initialRepo(): CoreRepository {
        val (db, drv) = DesktopDatabaseFactory.createWithDriver(dbPath, backupDir)
        driver = drv
        return CoreRepository(db)
    }

    actual suspend fun initialRepoAsync(passphrase: String?): CoreRepository = withContext(Dispatchers.IO) { initialRepo() }

    actual fun shareBytes(bytes: ByteArray, fileName: String, mimeType: String) {
        val chooser = JFileChooser().apply {
            dialogTitle = fileName
            selectedFile = File(fileName)
            fileSelectionMode = JFileChooser.FILES_ONLY
        }
        if (chooser.showSaveDialog(JFrame()) == JFileChooser.APPROVE_OPTION) {
            chooser.selectedFile.writeBytes(bytes)
        }
    }

    actual suspend fun pickBytes(mimeType: String): Pair<String, ByteArray>? = withContext(Dispatchers.IO) {
        val fd = FileDialog(JFrame(), "", FileDialog.LOAD)
        fd.isVisible = true
        val dir = fd.directory
        val file = fd.file
        if (dir != null && file != null) {
            val f = File(dir, file)
            f.name to f.readBytes()
        } else null
    }

    actual fun currentDbPath(): String = dbPath

    actual fun defaultBackupDir(): String = backupDir

    actual fun closeDatabase() {
        driver?.close()
        driver = null
    }

    actual fun reopenDatabase(): CoreRepository {
        driver?.close()
        val (db, drv) = DesktopDatabaseFactory.createWithDriver(dbPath, backupDir)
        driver = drv
        return CoreRepository(db)
    }

    private val backupDirCfg: File get() = File(File(dbPath).parentFile ?: File("."), "backup-dir.cfg")

    private fun customBackupDir(): String? =
        if (backupDirCfg.exists()) backupDirCfg.readText().trim().takeIf { it.isNotEmpty() } else null

    actual fun chooseBackupFolder(onPicked: (String?) -> Unit) {
        val chooser = JFileChooser().apply {
            fileSelectionMode = JFileChooser.DIRECTORIES_ONLY
            dialogTitle = "Backups"
        }
        if (chooser.showSaveDialog(JFrame()) == JFileChooser.APPROVE_OPTION) {
            val dir = chooser.selectedFile.absolutePath
            backupDirCfg.writeText(dir)
            onPicked(dir)
        } else {
            onPicked(null)
        }
    }

    actual fun backupNow(keepCopies: Int, keepDays: Int): Boolean {
        val dir = customBackupDir() ?: backupDir
        val ok = AutoBackup.snapshot(dbPath, dir) != null
        if (ok) AutoBackup.prune(dir, keepCopies, keepDays)
        return ok
    }

    actual fun hasBackupFolder(): Boolean = customBackupDir() != null

    actual fun scheduledBackupSupported(): Boolean = false

    actual fun scheduleBackups(everyDays: Int, atTime: String) {}

    actual fun cancelScheduledBackups() {}

    actual fun biometricAvailable(): Boolean = false

    actual fun authenticateBiometric(onResult: (Boolean) -> Unit) = onResult(false)

    actual fun isDbEncrypted(): Boolean = false

    actual fun canEncryptDb(): Boolean = false

    actual fun dbEncrypted(): Boolean = false

    actual fun hasMasterWrap(): Boolean = false

    actual fun setDbEncryption(enabled: Boolean, pin: String): Boolean = false

    actual fun rekeyDb(newPin: String) {}

    actual fun rewrapMaster(masterKey: String) {}

    actual fun clearPinWrap() {}

    actual fun syncEncryptionState() {}

    actual fun importEncryptedDb(bytes: ByteArray): Boolean = false
}

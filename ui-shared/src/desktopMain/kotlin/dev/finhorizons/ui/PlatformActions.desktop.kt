package dev.finhorizons.ui

import app.cash.sqldelight.db.SqlDriver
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

    override suspend fun initialRepoAsync(): CoreRepository = withContext(Dispatchers.IO) { initialRepo() }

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
}

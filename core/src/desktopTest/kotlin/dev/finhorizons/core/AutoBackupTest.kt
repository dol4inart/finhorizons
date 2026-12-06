package dev.finhorizons.core

import dev.finhorizons.core.db.AutoBackup
import java.io.File
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class AutoBackupTest {

    @Test
    fun snapshotCreatesBackupWithPrefixAndPrunesByCopies() {
        val dir = Files.createTempDirectory("finhorizons-bk").toFile()
        val db = File(dir, "db.sqlite")
        db.writeBytes(ByteArray(64) { it.toByte() })

        AutoBackup.snapshot(db.absolutePath, dir.absolutePath, "20260101-030000")
        AutoBackup.snapshot(db.absolutePath, dir.absolutePath, "20260102-030000")
        AutoBackup.snapshot(db.absolutePath, dir.absolutePath, "20260103-030000")

        val backups = dir.listFiles()!!.map { it.name }.filter { AutoBackup.isBackupName(it) }
        assertEquals(3, backups.size)

        AutoBackup.prune(dir.absolutePath, keepCopies = 2, keepDays = 0)
        val after = dir.listFiles()!!.map { it.name }.filter { AutoBackup.isBackupName(it) }.sorted()
        assertEquals(2, after.size)
        assertTrue(after.contains("finhorizons-backup-20260102-030000.sqlite"))
        assertTrue(after.contains("finhorizons-backup-20260103-030000.sqlite"))

        val ts = AutoBackup.timestampOf("finhorizons-backup-20260103-030000.sqlite")
        assertNotNull(ts)
        assertNull(AutoBackup.timestampOf("not-a-backup.sqlite"))
    }
}

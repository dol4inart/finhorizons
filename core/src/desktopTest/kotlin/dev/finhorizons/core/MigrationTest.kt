package dev.finhorizons.core

import app.cash.sqldelight.driver.jdbc.sqlite.JdbcSqliteDriver
import dev.finhorizons.core.db.AppDatabase
import dev.finhorizons.core.db.DatabaseOpener
import dev.finhorizons.core.repo.CoreRepository
import java.io.File
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

class MigrationTest {

    private val legacyDdl = listOf(
        "CREATE TABLE articles(id INTEGER PRIMARY KEY, name TEXT NOT NULL UNIQUE, kind TEXT NOT NULL, temporal INTEGER NOT NULL DEFAULT 0, critical INTEGER NOT NULL DEFAULT 0, sort_order INTEGER NOT NULL DEFAULT 0, hidden INTEGER NOT NULL DEFAULT 0)",
        "CREATE TABLE checks(id INTEGER PRIMARY KEY, date TEXT NOT NULL, title TEXT NOT NULL, note TEXT NOT NULL DEFAULT '')",
        "CREATE TABLE entries(id INTEGER PRIMARY KEY, date TEXT NOT NULL, name TEXT NOT NULL, article_id INTEGER NOT NULL REFERENCES articles(id), amount REAL NOT NULL, note TEXT NOT NULL DEFAULT '', grp TEXT NOT NULL DEFAULT '', sort_order REAL NOT NULL, fact REAL)",
        "CREATE INDEX idx_entries_date ON entries(date)",
        "CREATE TABLE meta(key TEXT PRIMARY KEY, value TEXT NOT NULL)",
    )

    private fun createLegacyDb(path: File) {
        val driver = JdbcSqliteDriver("jdbc:sqlite:${path.absolutePath}")
        legacyDdl.forEach { driver.execute(null, it, 0) }
        driver.execute(null, "INSERT INTO meta(key, value) VALUES('schema_version', '2')", 0)
        driver.execute(null, "INSERT INTO meta(key, value) VALUES('start_balance', '1000.50')", 0)
        driver.execute(null, "INSERT INTO articles(name, kind) VALUES('Еда', 'расход')", 0)
        driver.execute(null, "INSERT INTO entries(date, name, article_id, amount, note, grp, sort_order, fact) VALUES('2026-11-16', 'обед', 1, -500.25, '', '', 1.0, -480.0)", 0)
        driver.close()
    }

    @Test
    fun legacyV0MigratesToLatestWithBackupAndKeepsData() {
        val tmp = Files.createTempDirectory("finhorizons-mig").toFile()
        val dbFile = File(tmp, "legacy.sqlite")
        createLegacyDb(dbFile)
        val backupDir = File(tmp, "backups")

        val driver = JdbcSqliteDriver("jdbc:sqlite:${dbFile.absolutePath}")
        val db = DatabaseOpener.open(driver, dbFile.absolutePath, backupDir.absolutePath)

        assertEquals(AppDatabase.Schema.version.toLong(), DatabaseOpener.userVersion(driver))
        assertTrue(backupDir.listFiles()?.any { it.name.endsWith(".sqlite") } == true)

        val repo = CoreRepository(db)
        assertEquals(100050L, repo.settings().startBalanceK)
        val entries = repo.entries()
        assertEquals(1, entries.size)
        assertEquals(-50025L, entries[0].entry.amountK)
        assertEquals(-48000L, entries[0].entry.factK)

        repo.setPillowStart(5000L)
        assertEquals(5000L, repo.pillowBalanceK())
        val opId = repo.insertPillowOp(kotlinx.datetime.LocalDate(2026, 12, 1), 10000L, "into")
        val pillowEntry = repo.entries().firstOrNull { it.entry.note == "into" }
        assertEquals(-10000L, pillowEntry?.entry?.amountK)
        assertEquals(0L, pillowEntry?.entry?.factK)
        assertEquals(dev.finhorizons.core.model.ArticleKind.EXPENSE, pillowEntry?.articleKind)
        assertEquals(5000L, repo.pillowBalanceK(), "fact 0 must not move the pillow")
        repo.setFact(pillowEntry!!.entry.id, -10000L)
        assertEquals(15000L, repo.pillowBalanceK(), "fact moves the pillow")
        repo.deleteEntry(pillowEntry.entry.id)
        assertEquals(5000L, repo.pillowBalanceK(), "deleting the flow entry must remove the pillow op")
        assertEquals(0, repo.pillowOps().size)
        val opId2 = repo.insertPillowOp(kotlinx.datetime.LocalDate(2026, 12, 2), -3000L, "out")
        val outEntry = repo.entries().first { it.entry.note == "out" }
        assertEquals(3000L, outEntry.entry.amountK)
        assertEquals(0L, outEntry.entry.factK)
        assertEquals(dev.finhorizons.core.model.ArticleKind.INCOME, outEntry.articleKind)
        assertEquals(5000L, repo.pillowBalanceK())
        repo.setFact(outEntry.entry.id, 3000L)
        assertEquals(2000L, repo.pillowBalanceK())
        repo.deletePillowOp(opId2)
        assertEquals(5000L, repo.pillowBalanceK(), "deleting the pillow op must remove the flow entry")
        assertTrue(repo.entries().none { it.entry.note == "out" })
        val opId3 = repo.insertPillowOp(kotlinx.datetime.LocalDate(2026, 12, 3), 5000L, "upd")
        repo.updatePillowOp(opId3, kotlinx.datetime.LocalDate(2026, 12, 4), 7000L, "upd2")
        val updEntry = repo.entries().first { it.entry.note == "upd2" }
        assertEquals(-7000L, updEntry.entry.amountK)
        assertEquals(0L, updEntry.entry.factK)
        assertEquals(kotlinx.datetime.LocalDate(2026, 12, 4), updEntry.entry.date)
        assertEquals(5000L, repo.pillowBalanceK())
                driver.close()
    }

    @Test
    fun newerSchemaOpensReadOnly() {
        val tmp = Files.createTempDirectory("finhorizons-ro").toFile()
        val dbFile = File(tmp, "future.sqlite")
        createLegacyDb(dbFile)
        val driver = JdbcSqliteDriver("jdbc:sqlite:${dbFile.absolutePath}")
        DatabaseOpener.open(driver, dbFile.absolutePath, null)
        driver.execute(null, "PRAGMA user_version = 99", 0)
        driver.close()

        val driver2 = JdbcSqliteDriver("jdbc:sqlite:${dbFile.absolutePath}")
        val db = DatabaseOpener.open(driver2, dbFile.absolutePath, null)
        val repo = CoreRepository(db)
        assertEquals(1, repo.entries().size)
        assertFailsWith<IllegalStateException> {
            repo.insertEntry(kotlinx.datetime.LocalDate(2027, 1, 1), "x", 1L, -100L, null, "", "", 1.0)
        }
        driver2.close()
    }

    @Test
    fun sqliteMagicCheck() {
        val header = "SQLite format 3\u0000..............".toByteArray(Charsets.US_ASCII)
        assertTrue(DatabaseOpener.isSqliteFile(header))
        assertTrue(!DatabaseOpener.isSqliteFile("not a database at all......".toByteArray()))
    }
}

package dev.finhorizons.core

import app.cash.sqldelight.driver.jdbc.sqlite.JdbcSqliteDriver
import dev.finhorizons.core.db.DatabaseOpener
import dev.finhorizons.core.io.CsvIO
import dev.finhorizons.core.io.ExportService
import dev.finhorizons.core.io.ImportService
import dev.finhorizons.core.io.XlsxIO
import dev.finhorizons.core.repo.CoreRepository
import java.io.File
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class RoundTripTest {

    private fun openLegacyCopy(): Triple<dev.finhorizons.core.db.AppDatabase, CoreRepository, File> {
        val src = Samples.file("money_plan_backup_2026-11-30_2250.sqlite")
        val tmp = Files.createTempDirectory("finhorizons-rt").toFile()
        val copy = File(tmp, "db.sqlite")
        src.copyTo(copy, overwrite = true)
        val db = DatabaseOpener.open(JdbcSqliteDriver("jdbc:sqlite:${copy.absolutePath}"), copy.absolutePath, File(tmp, "bk").absolutePath)
        return Triple(db, CoreRepository(db), copy)
    }

    @Test
    fun csvRoundTripPreservesEntries() {
        val (db, repo, _) = openLegacyCopy()
        val settings = repo.settings()
        val entries = repo.entries()
        val csv = ExportService.buildCsv(settings.startBalanceK, entries)
        assertTrue(csv.startsWith("\uFEFFДата;День;"))
        val parsed = CsvIO.parse(csv)
        assertEquals(entries.size, parsed.size)
        val expected = entries.sortedWith(compareBy({ it.entry.date }, { it.entry.sortOrder }, { it.entry.id }))
        parsed.forEachIndexed { i, row ->
            val e = expected[i]
            assertEquals(e.entry.date, row.date)
            assertEquals(e.entry.name, row.name)
            assertEquals(e.articleName, row.article)
            assertEquals(e.entry.amountK, row.planK)
            assertEquals(e.entry.factK, row.factK)
            assertEquals(e.entry.group, row.group)
            assertEquals(e.entry.note, row.note)
        }
        db.driver.close()
    }

    @Test
    fun legacyCsvMatchesDatabase() {
        val (db, repo, _) = openLegacyCopy()
        val parsed = CsvIO.parse(Samples.file("money_plan.csv").readText(Charsets.UTF_8))
        val entries = repo.entries().sortedWith(compareBy({ it.entry.date }, { it.entry.sortOrder }, { it.entry.id }))
        assertEquals(130, parsed.size)
        assertEquals(entries.size, parsed.size)
        parsed.forEachIndexed { i, row ->
            assertEquals(entries[i].entry.date, row.date)
            assertEquals(entries[i].entry.amountK, row.planK)
            assertEquals(entries[i].entry.factK, row.factK)
        }
        db.driver.close()
    }

    @Test
    fun xlsxRoundTripPreservesEntriesAndSummary() {
        val (db, repo, _) = openLegacyCopy()
        val settings = repo.settings()
        val entries = repo.entries()
        val bytes = ExportService.buildXlsx(settings, entries)
        val sheets = XlsxIO.read(bytes)
        assertEquals(2, sheets.size)
        assertEquals(ExportService.SHEET_CALENDAR, sheets[0].name)
        assertEquals(ExportService.SHEET_SUMMARY, sheets[1].name)

        val incoming = ImportService.parseXlsx(bytes)
        assertEquals(130, incoming.size)
        val expected = entries.sortedWith(compareBy({ it.entry.date }, { it.entry.sortOrder }, { it.entry.id }))
        incoming.forEachIndexed { i, inc ->
            assertEquals(expected[i].entry.date, inc.date)
            assertEquals(expected[i].entry.name, inc.name)
            assertEquals(expected[i].articleName, inc.articleName)
            assertEquals(expected[i].entry.amountK, inc.planK)
            assertEquals(expected[i].entry.factK, inc.factK)
        }

        val summary = sheets[1]
        assertEquals(5, summary.rows.size)
        assertEquals("Ноябрь 2026", summary.rows[1][0].text)
        assertEquals(21555.99, summary.rows[1][1].number)
        assertEquals(30264.93, summary.rows[1][2].number)
        assertEquals(8129.68, summary.rows[1][3].number)
        db.driver.close()
    }

    @Test
    fun legacyXlsxParsesToSameEntries() {
        val (db, repo, _) = openLegacyCopy()
        val incoming = ImportService.parseXlsx(Samples.file("money_plan.xlsx").readBytes())
        assertEquals(130, incoming.size)
        val entries = repo.entries().sortedWith(compareBy({ it.entry.date }, { it.entry.sortOrder }, { it.entry.id }))
        incoming.forEachIndexed { i, inc ->
            assertEquals(entries[i].entry.date, inc.date)
            assertEquals(entries[i].entry.amountK, inc.planK)
            assertEquals(entries[i].entry.factK, inc.factK)
        }
        db.driver.close()
    }
}

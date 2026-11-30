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

    private class Fixture(val db: dev.finhorizons.core.db.AppDatabase, val repo: CoreRepository, val driver: JdbcSqliteDriver) {
        fun close() = driver.close()
    }

    private fun openLegacyCopy(): Fixture {
        val src = Samples.file("money_plan_backup_2026-11-30_2250.sqlite")
        val tmp = Files.createTempDirectory("finhorizons-rt").toFile()
        val copy = File(tmp, "db.sqlite")
        src.copyTo(copy, overwrite = true)
        val driver = JdbcSqliteDriver("jdbc:sqlite:${copy.absolutePath}")
        val db = DatabaseOpener.open(driver, copy.absolutePath, File(tmp, "bk").absolutePath)
        return Fixture(db, CoreRepository(db), driver)
    }

    @Test
    fun csvRoundTripPreservesEntries() {
        val f = openLegacyCopy()
        val repo = f.repo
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
        f.close()
    }

    @Test
    fun legacyCsvMatchesDatabase() {
        val f = openLegacyCopy()
        val repo = f.repo
        val parsed = CsvIO.parse(Samples.file("money_plan.csv").readText(Charsets.UTF_8))
        val entries = repo.entries().sortedWith(compareBy({ it.entry.date }, { it.entry.sortOrder }, { it.entry.id }))
        assertEquals(130, parsed.size)
        assertEquals(entries.size, parsed.size)
        parsed.forEachIndexed { i, row ->
            assertEquals(entries[i].entry.date, row.date)
            assertEquals(entries[i].entry.amountK, row.planK)
            assertEquals(entries[i].entry.factK, row.factK)
        }
        f.close()
    }

    @Test
    fun xlsxRoundTripPreservesEntriesAndSummary() {
        val f = openLegacyCopy()
        val repo = f.repo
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
        f.close()
    }

    @Test
    fun legacyXlsxParsesToSameEntries() {
        val f = openLegacyCopy()
        val repo = f.repo
        val incoming = ImportService.parseXlsx(Samples.file("money_plan.xlsx").readBytes())
        assertEquals(130, incoming.size)
        val entries = repo.entries().sortedWith(compareBy({ it.entry.date }, { it.entry.sortOrder }, { it.entry.id }))
        incoming.forEachIndexed { i, inc ->
            assertEquals(entries[i].entry.date, inc.date)
            assertEquals(entries[i].entry.amountK, inc.planK)
            assertEquals(entries[i].entry.factK, inc.factK)
        }
        f.close()
    }
}

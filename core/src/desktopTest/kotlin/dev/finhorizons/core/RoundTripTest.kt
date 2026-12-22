package dev.finhorizons.core

import app.cash.sqldelight.driver.jdbc.sqlite.JdbcSqliteDriver
import dev.finhorizons.core.db.DatabaseOpener
import dev.finhorizons.core.io.CsvIO
import dev.finhorizons.core.io.ExportService
import dev.finhorizons.core.io.ImportApply
import dev.finhorizons.core.io.ImportService
import dev.finhorizons.core.io.XlsxIO
import dev.finhorizons.core.repo.CoreRepository
import java.io.ByteArrayInputStream
import java.io.File
import java.nio.file.Files
import java.util.zip.ZipInputStream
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
        val uuid = Regex("[0-9a-f]{8}-[0-9a-f]{4}-4[0-9a-f]{3}-[89ab][0-9a-f]{3}-[0-9a-f]{12}")
        assertTrue(parsed.all { uuid.matches(it.uuid) && uuid.matches(it.articleUuid) && !it.deleted })
        assertEquals(entries.size, parsed.distinctBy { it.uuid }.size)
        assertTrue(csv.lineSequence().first().endsWith(";УИДстатьи;Удален;УИДоперации"))
        val expected = entries.sortedWith(compareBy({ it.entry.date }, { it.entry.sortOrder }, { it.entry.id }))
        parsed.forEachIndexed { i, row ->
            val e = expected[i]
            assertEquals(e.entry.uuid, row.uuid)
            assertEquals(e.articleUuid, row.articleUuid)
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
    fun deletionAndUndoPreserveIdentityAndBalances() {
        val driver = JdbcSqliteDriver(JdbcSqliteDriver.IN_MEMORY)
        try {
            val repo = CoreRepository(DatabaseOpener.open(driver))
            val date = kotlinx.datetime.LocalDate(2026, 12, 1)
            val aid = repo.ensureArticle("Обед", -100L)
            fun insert() = repo.insertEntry(date, "Обед", aid, -100L, null, "", "", 1.0)
            val id = insert()
            val original = repo.entries().single()
            val article = repo.articles().single { it.id == aid }
            repo.updateArticle(article.copy(name = "Обеды"))
            assertEquals(article.uuid, repo.entries().single().articleUuid)
            repo.setFact(id, -90L)
            repo.updateEntry(repo.entries().single().entry.copy(name = "Кафе"))
            assertEquals(original.entry.uuid, repo.entriesBetween(date, date).single().entry.uuid)
            repo.deleteEntry(id)
            insert()
            val csv = ExportService.buildCsv(500L, repo.entries(), repo)
            val rows = CsvIO.parse(csv)
            assertEquals(2, rows.size)
            assertEquals(400L, rows.first().balancePlanK)
            assertTrue(rows.first().uuid != original.entry.uuid)
            assertTrue(rows.last().deleted)
            assertEquals(original.entry.uuid, rows.last().uuid)
            assertEquals(original.articleUuid, rows.last().articleUuid)
            assertEquals(1, ImportService.parseCsv(csv).size)
            repo.restoreEntry(original.entry.uuid)
            assertEquals(2, repo.entries().size)
            assertTrue(repo.queries.selectDeletedEntries().executeAsList().isEmpty())
            val pillow = repo.insertPillowOp(date, 100L, "Подушка")
            val uid = repo.entries().single { it.entry.note == "Подушка" }.entry.uuid
            assertEquals(36, uid.length)
            repo.deletePillowOp(pillow)
            assertEquals(uid, repo.queries.selectDeletedEntries().executeAsOne().uuid)
            repo.restoreEntry(uid)
            assertEquals(repo.pillowOps().single().entryId, repo.entries().single { it.entry.uuid == uid }.entry.id)
        } finally {
            driver.close()
        }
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
    fun xlsxStylesMatchUi() {
        val f = openLegacyCopy()
        val repo = f.repo
        val bytes = ExportService.buildXlsx(repo.settings(), repo.entries())
        val styles = ZipInputStream(ByteArrayInputStream(bytes)).use { zip ->
            var out = ""
            var e = zip.nextEntry
            while (e != null) {
                if (e.name == "xl/styles.xml") out = String(zip.readBytes(), Charsets.UTF_8)
                e = zip.nextEntry
            }
            out
        }
        assertTrue(styles.contains("formatCode=\"#,##0.00"), "money number format expected")
        assertTrue(styles.contains("FF9C0006"), "red negative font expected")
        assertTrue(styles.contains("FF303030"), "dark header fill expected")
        assertTrue(styles.contains("FFFFA07A"), "fact highlight fill expected")
        assertTrue(styles.contains("FFFFF6C9"), "group yellow fill expected")
        assertTrue(styles.contains("FFE2EFDA"), "group green fill expected")
        f.close()
    }

    @Test
    fun applyImportHandlesConflictsAndCreatesArticles() {
        val f = openLegacyCopy()
        val repo = f.repo
        val entries = repo.entries()
        val first = entries.first()
        val incoming = listOf(
            dev.finhorizons.core.io.IncomingEntry(
                first.entry.date, "обновлено", first.articleName, -777L, -777L, "", "основной",
            ),
            dev.finhorizons.core.io.IncomingEntry(
                first.entry.date, "новая строка", "Совершенно новая статья", 15000L, null, "", "",
            ),
        )
        val plan = dev.finhorizons.core.io.ImportPlanner.plan(entries, incoming)
        assertEquals(2, plan.size)
        assertEquals(dev.finhorizons.core.io.ImportAction.ASK, plan[0].defaultAction)
        assertEquals(dev.finhorizons.core.io.ImportAction.ADD, plan[1].defaultAction)

        val before = repo.entries().size
        val result = ImportApply.apply(repo, plan.zip(listOf(dev.finhorizons.core.io.ImportAction.REPLACE, dev.finhorizons.core.io.ImportAction.ADD)), false)
        assertEquals(1L to 1L, result.first.toLong() to result.second.toLong())
        val after = repo.entries()
        assertEquals(before + 1, after.size)
        val replaced = after.first { it.entry.name == "обновлено" }
        assertEquals(-777L, replaced.entry.amountK)
        val added = after.first { it.entry.name == "новая строка" }
        assertEquals("Совершенно новая статья", added.articleName)
        assertEquals(dev.finhorizons.core.model.ArticleKind.INCOME, added.articleKind)
        assertEquals(-777L, repo.entries().first { it.entry.name == "обновлено" }.entry.factK)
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

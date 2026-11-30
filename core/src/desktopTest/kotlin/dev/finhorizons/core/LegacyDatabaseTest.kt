package dev.finhorizons.core

import app.cash.sqldelight.driver.jdbc.sqlite.JdbcSqliteDriver
import dev.finhorizons.core.db.AppDatabase
import dev.finhorizons.core.db.DatabaseOpener
import dev.finhorizons.core.finance.FinanceEngine
import dev.finhorizons.core.repo.CoreRepository
import java.io.File
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

object Samples {
    fun file(name: String): File {
        val prop = System.getProperty("finhorizons.samples")
        val candidates = listOfNotNull(prop, "../samples", "../../samples", "samples", "core/../samples")
            .map { File(it, name) }
        return candidates.first { it.exists() }
    }
}

class LegacyDatabaseTest {

    @Test
    fun openLegacyMigratesWithBackupAndMatchesGoldenSums() {
        val src = Samples.file("money_plan_backup_2026-11-30_2250.sqlite")
        val tmp = Files.createTempDirectory("finhorizons-test").toFile()
        val copy = File(tmp, "db.sqlite")
        src.copyTo(copy, overwrite = true)
        val backupDir = File(tmp, "backups")

        val driver = JdbcSqliteDriver("jdbc:sqlite:${copy.absolutePath}")
        assertEquals(0L, DatabaseOpener.userVersion(driver))
        val db = DatabaseOpener.open(driver, filePath = copy.absolutePath, backupDir = backupDir.absolutePath)

        assertEquals(AppDatabase.Schema.version.toLong(), DatabaseOpener.userVersion(driver))
        assertTrue(backupDir.listFiles()?.isNotEmpty() == true, "backup file must be created before migration")

        val repo = CoreRepository(db)
        val settings = repo.settings()
        assertEquals(1683862L, settings.startBalanceK)
        assertEquals("2026-11-14", settings.periodStart.toString())

        val entries = repo.entries()
        assertEquals(130, entries.size)
        assertEquals(12, repo.checks().size)

        val months = FinanceEngine.monthSummaries(settings.startBalanceK, entries.map { it.entry })
        assertEquals(4, months.size)

        val nov = months[0]
        assertEquals("2026-11", nov.month)
        assertEquals(2347699L, nov.incomePlanK)
        assertEquals(2995005L, nov.expensePlanK)
        assertEquals(2155599L, nov.incomeEffK)
        assertEquals(3026493L, nov.expenseEffK)
        assertEquals(1036556L, nov.endPlanK)
        assertEquals(812968L, nov.endEffK)
        assertEquals(208961L, nov.bottomPlan!!.valueK)
        assertEquals("2026-11-24", nov.bottomPlan!!.date.toString())
        assertEquals(63163L, nov.bottomEff!!.valueK)

        val dec = months[1]
        assertEquals(14300000L, dec.incomePlanK)
        assertEquals(7078700L, dec.expensePlanK)
        assertEquals(7064400L, dec.expenseEffK)
        assertEquals(8257856L, dec.endPlanK)
        assertEquals(8048568L, dec.endEffK)
        assertEquals(615256L, dec.bottomPlan!!.valueK)
        assertEquals(405968L, dec.bottomEff!!.valueK)
        assertEquals("2026-12-04", dec.bottomEff!!.date.toString())

        val jan = months[2]
        assertEquals(3400000L, jan.incomePlanK)
        assertEquals(7615400L, jan.expensePlanK)
        assertEquals(4042456L, jan.endPlanK)
        assertEquals(3833168L, jan.endEffK)
        assertEquals(2241156L, jan.bottomPlan!!.valueK)
        assertEquals(2031868L, jan.bottomEff!!.valueK)

        val feb = months[3]
        assertEquals(9400000L, feb.incomePlanK)
        assertEquals(11654700L, feb.expensePlanK)
        assertEquals(1787756L, feb.endPlanK)
        assertEquals(1578468L, feb.endEffK)
        assertEquals(1387756L, feb.bottomPlan!!.valueK)
        assertEquals(1178468L, feb.bottomEff!!.valueK)

        val tl = FinanceEngine.timeline(settings.startBalanceK, entries.map { it.entry })
        assertEquals(1483862L, tl.first().balancePlanK)
        assertEquals(1485962L, tl.first().balanceEffK)
        assertEquals(1787756L, tl.last().balancePlanK)

        db.driver.close()
    }
}

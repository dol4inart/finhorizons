package dev.finhorizons.core

import dev.finhorizons.core.finance.FinanceEngine
import dev.finhorizons.core.finance.RuFormats
import dev.finhorizons.core.model.Entry
import dev.finhorizons.core.model.Money
import kotlinx.datetime.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class FinanceEngineTest {

    private fun e(
        id: Long,
        date: String,
        amountK: Long,
        factK: Long? = null,
        sort: Double = 1.0,
        name: String = "op$id",
    ) = Entry(id, LocalDate.parse(date), name, 1L, amountK, factK, "", "", sort)

    @Test
    fun factHasPriorityOverPlan() {
        val entry = e(1, "2026-11-16", -200000L, factK = -197900L)
        assertEquals(-197900L, FinanceEngine.effectiveK(entry))
        val tl = FinanceEngine.timeline(1000000L, listOf(entry))
        assertEquals(800000L, tl[0].balancePlanK)
        assertEquals(802100L, tl[0].balanceEffK)
    }

    @Test
    fun zeroFactIsAFactNotNull() {
        val zero = e(1, "2026-11-20", 200000L, factK = 0L)
        assertEquals(0L, FinanceEngine.effectiveK(zero))
        val noFact = e(2, "2026-11-21", 200000L, factK = null)
        assertEquals(200000L, FinanceEngine.effectiveK(noFact))
        val tl = FinanceEngine.timeline(0L, listOf(zero, noFact))
        assertEquals(200000L, tl[0].balancePlanK)
        assertEquals(0L, tl[0].balanceEffK)
    }

    @Test
    fun timelineSortsByDateThenFractionalSortOrder() {
        val entries = listOf(
            e(3, "2026-11-16", -100L, sort = 2.0),
            e(1, "2026-11-16", -100L, sort = 1.0),
            e(2, "2026-11-15", -100L, sort = 9.0),
        )
        val tl = FinanceEngine.timeline(1000L, entries)
        assertEquals(listOf(2L, 1L, 3L), tl.map { it.entry.id })
    }

    @Test
    fun insertBetweenUsesMidpoint() {
        assertEquals(1.5, FinanceEngine.sortOrderBetween(1.0, 2.0))
        assertEquals(2.0, FinanceEngine.sortOrderBetween(1.0, null))
        assertEquals(0.5, FinanceEngine.sortOrderBetween(null, 1.0))
    }

    @Test
    fun monthSummariesComputeBothPathsAndBottoms() {
        val entries = listOf(
            e(1, "2026-11-10", 1000000L, factK = 900000L, name = "зарплата"),
            e(2, "2026-11-20", -400000L, name = "аренда"),
            e(3, "2026-11-25", -700000L, factK = -650000L, name = "еда"),
            e(4, "2026-12-05", -200000L, name = "январь расход"),
        )
        val months = FinanceEngine.monthSummaries(500000L, entries)
        assertEquals(2, months.size)
        val nov = months[0]
        assertEquals("2026-11", nov.month)
        assertEquals(1000000L, nov.incomePlanK)
        assertEquals(1100000L, nov.expensePlanK)
        assertEquals(900000L, nov.incomeEffK)
        assertEquals(1050000L, nov.expenseEffK)
        assertEquals(400000L, nov.endPlanK)
        assertEquals(350000L, nov.endEffK)
        assertNotNull(nov.bottomPlan)
        assertEquals(400000L, nov.bottomPlan!!.valueK)
        assertEquals("еда", nov.bottomPlan!!.cause)
        assertEquals(LocalDate(2026, 11, 25), nov.bottomPlan!!.date)
        assertEquals(350000L, nov.bottomEff!!.valueK)
        assertEquals(150000L, months[1].endPlanK)
        assertEquals(150000L, months[1].bottomPlan!!.valueK)
    }

    @Test
    fun planStartsFromPreviousEffectiveBalanceOncePerMonth() {
        val entries = listOf(
            e(1, "2026-12-31", -200L, factK = 0L),
            e(2, "2027-01-01", -100L, factK = -150L),
            e(3, "2027-01-01", -50L),
            e(4, "2027-01-31", 100L, factK = 200L),
            e(5, "2027-03-05", -20L, factK = -30L),
            e(6, "2028-03-01", -10L),
        )
        val timeline = FinanceEngine.timeline(1000L, entries.reversed())
        assertEquals(listOf(800L, 900L, 850L, 950L, 980L, 960L), timeline.map { it.balancePlanK })
        assertEquals(listOf(1000L, 850L, 800L, 1000L, 970L, 960L), timeline.map { it.balanceEffK })
    }

    @Test
    fun whatIfAppliesDeltaOncePerDateEvenWithSeveralEntries() {
        val entries = listOf(
            e(1, "2026-11-10", -100000L, name = "a"),
            e(2, "2026-11-10", -100000L, name = "b"),
            e(3, "2026-11-20", -100000L, name = "c"),
        )
        val before = FinanceEngine.timeline(1000000L, entries).last()
        assertEquals(700000L, before.balancePlanK)
        val res = FinanceEngine.whatIf(1000000L, entries, LocalDate(2026, 11, 10), -50000L)
        val last = res.months[0]
        assertEquals(650000L, last.endPlanK)
        assertEquals(650000L, last.endEffK)
        assertEquals(650000L, last.bottomPlan!!.valueK)
    }

    @Test
    fun whatIfOnEmptyDateAppliesBeforeNextEntries() {
        val entries = listOf(e(1, "2026-11-20", -100000L))
        val res = FinanceEngine.whatIf(1000000L, entries, LocalDate(2026, 11, 15), -250000L)
        assertEquals(650000L, res.months[0].endPlanK)
    }

    @Test
    fun bottomInWindowRespectsRange() {
        val entries = listOf(
            e(1, "2026-11-10", -900000L, name = "big"),
            e(2, "2026-11-20", 100000L, name = "inc"),
            e(3, "2026-12-01", -500000L, name = "dec"),
        )
        val (bp, be) = FinanceEngine.bottomInWindow(1000000L, entries, LocalDate(2026, 11, 1), LocalDate(2026, 11, 30))
        assertEquals(100000L, bp!!.valueK)
        assertEquals("big", bp.cause)
        assertEquals(100000L, be!!.valueK)
    }

    @Test
    fun emptyEntriesKeepStartBalance() {
        val months = FinanceEngine.monthSummaries(12345L, emptyList())
        assertTrue(months.isEmpty())
        val tl = FinanceEngine.timeline(12345L, emptyList())
        assertTrue(tl.isEmpty())
    }

    @Test
    fun leapDatesParseAndInvalidRejected() {
        assertNotNull(RuFormats.parseDate("29.02.2028"))
        assertNull(RuFormats.parseDate("29.02.2027"))
        assertEquals(LocalDate(2028, 2, 29), RuFormats.parseDate("29.02.2028"))
        assertEquals(LocalDate(2026, 11, 16), RuFormats.parseDate("2026-11-16"))
    }

    @Test
    fun moneyRoundTripRuFormat() {
        assertEquals("14838,62", Money.formatRu(1483862L))
        assertEquals("-2000", Money.formatRu(-200000L))
        assertEquals(1483862L, Money.parseRu("14838,62"))
        assertEquals(-200000L, Money.parseRu("-2000"))
        assertEquals(0L, Money.parseRu("0"))
        assertNull(Money.parseRu(""))
        assertEquals(123456L, Money.parseRu("1 234,56"))
        assertEquals(123400L, Money.parseRu("1234"))
    }
}

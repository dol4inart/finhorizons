package dev.finhorizons.core

import dev.finhorizons.core.finance.FinanceEngine
import dev.finhorizons.core.model.Entry
import kotlin.test.Test
import kotlin.test.assertEquals

class SandboxOrderingTest {

    private fun entry(id: Long, amountK: Long, sortOrder: Double) = Entry(
        id = id,
        date = kotlinx.datetime.LocalDate(2026, 12, 25),
        name = "test",
        articleId = 1L,
        amountK = amountK,
        factK = null,
        note = "",
        group = "",
        sortOrder = sortOrder,
    )

    @Test
    fun sandboxOrdersAfterRealEntriesSameDayOnSortTie() {
        val start = 8_837_00L
        val real = entry(1L, 15_000_00L, sortOrder = 1.0)
        val sandbox = entry(-1L, 5_000_00L, sortOrder = 1.0)
        // sandbox first in the input list on purpose — ordering must not depend on input order
        val tl = FinanceEngine.timeline(start, listOf(sandbox, real))
        assertEquals(23_837_00L, tl[0].balanceEffK)
        assertEquals(28_837_00L, tl[1].balanceEffK)
        assertEquals(real.id, tl[0].entry.id)
        assertEquals(sandbox.id, tl[1].entry.id)
    }

    @Test
    fun sandboxWithHigherSortStillGoesLast() {
        val start = 1_000_00L
        val real1 = entry(1L, 500_00L, sortOrder = 1.0)
        val real2 = entry(2L, -200_00L, sortOrder = 2.0)
        val sandbox = entry(-1L, 5_000_00L, sortOrder = 3.0)
        val tl = FinanceEngine.timeline(start, listOf(sandbox, real2, real1))
        assertEquals(real1.id, tl[0].entry.id)
        assertEquals(real2.id, tl[1].entry.id)
        assertEquals(sandbox.id, tl[2].entry.id)
        assertEquals(6_300_00L, tl[2].balanceEffK)
    }
}

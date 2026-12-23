package dev.finhorizons.core.finance

import dev.finhorizons.core.model.Entry
import kotlinx.datetime.LocalDate

data class TimelineItem(
    val entry: Entry,
    val balancePlanK: Long,
    val balanceEffK: Long,
)

data class Bottom(
    val valueK: Long,
    val date: LocalDate,
    val cause: String,
)

data class MonthSummary(
    val month: String,
    val incomePlanK: Long,
    val expensePlanK: Long,
    val incomeEffK: Long,
    val expenseEffK: Long,
    val endPlanK: Long,
    val endEffK: Long,
    val bottomPlan: Bottom?,
    val bottomEff: Bottom?,
)

data class WhatIfResult(
    val date: LocalDate,
    val deltaK: Long,
    val months: List<MonthSummary>,
    val bottomPlan: Bottom?,
    val bottomEff: Bottom?,
)

object FinanceEngine {
    val entryComparator: Comparator<Entry> =
        // Within a day, real entries (positive id) sort before sandbox ones (negative id)
        // when sortOrder ties, so experiment balances never skip same-day operations.
        compareBy({ it.date }, { it.sortOrder }, { it.id < 0 }, { it.id })

    fun effectiveK(entry: Entry): Long = entry.factK ?: entry.amountK

    fun timeline(startK: Long, entries: List<Entry>): List<TimelineItem> {
        var balancePlan = startK
        var balanceEff = startK
        var previousDate: LocalDate? = null
        return entries.sortedWith(entryComparator).map { e ->
            val previous = previousDate
            if (previous == null || previous.year != e.date.year || previous.monthNumber != e.date.monthNumber) {
                // Use the opening balance before applying the first operation of the month.
                balancePlan = balanceEff
            }
            previousDate = e.date
            balancePlan += e.amountK
            balanceEff += effectiveK(e)
            TimelineItem(e, balancePlan, balanceEff)
        }
    }

    fun monthSummaries(startK: Long, entries: List<Entry>): List<MonthSummary> {
        val tl = timeline(startK, entries)
        val byMonth = tl.groupBy { RuFormats.monthKey(it.entry.date) }
        return byMonth.toSortedMap().map { (month, items) ->
            var incomePlan = 0L
            var expensePlan = 0L
            var incomeEff = 0L
            var expenseEff = 0L
            var bottomPlan: Bottom? = null
            var bottomEff: Bottom? = null
            for (item in items) {
                if (item.entry.amountK >= 0) incomePlan += item.entry.amountK
                else expensePlan -= item.entry.amountK
                val ev = effectiveK(item.entry)
                if (ev >= 0) incomeEff += ev else expenseEff -= ev
                if (bottomPlan == null || item.balancePlanK < bottomPlan.valueK) {
                    bottomPlan = Bottom(item.balancePlanK, item.entry.date, item.entry.name)
                }
                if (bottomEff == null || item.balanceEffK < bottomEff.valueK) {
                    bottomEff = Bottom(item.balanceEffK, item.entry.date, item.entry.name)
                }
            }
            MonthSummary(
                month = month,
                incomePlanK = incomePlan,
                expensePlanK = expensePlan,
                incomeEffK = incomeEff,
                expenseEffK = expenseEff,
                endPlanK = items.last().balancePlanK,
                endEffK = items.last().balanceEffK,
                bottomPlan = bottomPlan,
                bottomEff = bottomEff,
            )
        }
    }

    fun bottomInWindow(startK: Long, entries: List<Entry>, from: LocalDate, to: LocalDate): Pair<Bottom?, Bottom?> {
        val tl = timeline(startK, entries).filter { it.entry.date >= from && it.entry.date <= to }
        if (tl.isEmpty()) return null to null
        val bp = tl.minBy { it.balancePlanK }
        val be = tl.minBy { it.balanceEffK }
        return Bottom(bp.balancePlanK, bp.entry.date, bp.entry.name) to
            Bottom(be.balanceEffK, be.entry.date, be.entry.name)
    }

    fun whatIf(startK: Long, entries: List<Entry>, date: LocalDate, deltaK: Long): WhatIfResult {
        val sorted = entries.sortedWith(entryComparator)
        val insertAt = sorted.indexOfFirst { it.date >= date }
        val virtual = Entry(
            id = -1L,
            date = date,
            name = "что-если",
            articleId = -1L,
            amountK = deltaK,
            factK = deltaK,
            note = "",
            group = "",
            sortOrder = -1.0,
        )
        val modified = if (insertAt < 0) sorted + virtual else sorted.toMutableList().apply { add(insertAt, virtual) }
        val months = monthSummaries(startK, modified)
        val tl = timeline(startK, modified)
        val bp = tl.minByOrNull { it.balancePlanK }
        val be = tl.minByOrNull { it.balanceEffK }
        return WhatIfResult(
            date = date,
            deltaK = deltaK,
            months = months,
            bottomPlan = bp?.let { Bottom(it.balancePlanK, it.entry.date, it.entry.name) },
            bottomEff = be?.let { Bottom(it.balanceEffK, it.entry.date, it.entry.name) },
        )
    }

    fun sortOrderBetween(prev: Double?, next: Double?): Double {
        val p = prev ?: 0.0
        val n = next
        return if (n == null) p + 1.0 else (p + n) / 2.0
    }
}

package dev.finhorizons.core

import dev.finhorizons.core.io.ImportAction
import dev.finhorizons.core.io.ImportPlanner
import dev.finhorizons.core.io.IncomingEntry
import dev.finhorizons.core.model.ArticleKind
import dev.finhorizons.core.model.Entry
import dev.finhorizons.core.model.EntryView
import kotlinx.datetime.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class ImportPlannerTest {

    private fun view(id: Long, date: String, article: String) = EntryView(
        entry = Entry(id, LocalDate.parse(date), "n$id", 1L, -100L, null, "", "", 1.0),
        articleName = article,
        articleKind = ArticleKind.EXPENSE,
    )

    @Test
    fun conflictIsDatePlusArticleNameCaseInsensitive() {
        val existing = listOf(view(7, "2026-11-16", "Еда/быт"))
        val incoming = listOf(
            IncomingEntry(LocalDate(2026, 11, 16), "x", "еда/БЫТ ", -500L, null, "", ""),
            IncomingEntry(LocalDate(2026, 11, 17), "y", "Еда/быт", -500L, null, "", ""),
        )
        val plan = ImportPlanner.plan(existing, incoming)
        assertEquals(ImportAction.ASK, plan[0].defaultAction)
        assertEquals(7L, plan[0].conflictEntryId)
        assertEquals(ImportAction.ADD, plan[1].defaultAction)
        assertNull(plan[1].conflictEntryId)
    }
}

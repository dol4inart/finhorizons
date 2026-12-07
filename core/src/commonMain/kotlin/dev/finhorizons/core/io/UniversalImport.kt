package dev.finhorizons.core.io

import dev.finhorizons.core.finance.RuFormats
import dev.finhorizons.core.model.Money
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.minus
import kotlinx.datetime.plus

data class UniversalMapping(
    val dateCol: Int = -1,
    val nameCol: Int = -1,
    val articleCol: Int = -1,
    val amountCol: Int = -1,
    val planCol: Int = -1,
    val factCol: Int = -1,
    val noteCol: Int = -1,
    val firstRowIsHeader: Boolean = true,
)

data class UniversalRow(
    val rowNo: Int,
    val date: LocalDate?,
    val name: String,
    val article: String,
    val planK: Long?,
    val factK: Long?,
    val note: String,
) {
    val skipped: Boolean get() = date == null
}

object UniversalImportService {

    fun grid(xlsxSheets: List<XlsxSheet>): List<List<String>> {
        val sheet = xlsxSheets.firstOrNull() ?: return emptyList()
        return sheet.rows.map { row -> row.map { cellText(it) } }
    }

    private fun cellText(cell: XlsxCell): String = when {
        cell.text != null -> cell.text
        cell.number != null -> {
            val d = cell.number
            if (d == d.toLong().toDouble()) d.toLong().toString() else d.toString()
        }
        else -> ""
    }

    fun parse(grid: List<List<String>>, mapping: UniversalMapping): List<UniversalRow> {
        val dataRows = if (mapping.firstRowIsHeader) {
            val firstDate = (0 until minOf(5, grid.size))
                .firstOrNull { i -> grid[i].any { parseDate(it.trim()) != null } } ?: 1
            grid.drop(firstDate)
        } else {
            grid
        }
        val result = mutableListOf<UniversalRow>()
        dataRows.forEachIndexed { i, row ->
            fun col(c: Int): String = row.getOrNull(c)?.trim().orEmpty()
            if (col(mapping.dateCol).isEmpty() && col(mapping.nameCol).isEmpty() && col(mapping.articleCol).isEmpty()) {
                return@forEachIndexed
            }
            val date = parseDate(col(mapping.dateCol))
            val name = col(mapping.nameCol)
            val article = col(mapping.articleCol)
            val planK: Long?
            val factK: Long?
            if (mapping.amountCol >= 0) {
                planK = parseAmount(col(mapping.amountCol))
                factK = null
            } else {
                planK = parseAmount(col(mapping.planCol))
                factK = if (mapping.factCol >= 0) parseAmount(col(mapping.factCol)) else null
            }
            val row = UniversalRow(
                rowNo = i + (if (mapping.firstRowIsHeader) 2 else 1),
                date = date,
                name = name,
                article = article,
                planK = planK,
                factK = factK,
                note = if (mapping.noteCol >= 0) col(mapping.noteCol) else "",
            )
            if (!row.skipped || row.name.isNotEmpty() || row.article.isNotEmpty()) result += row
        }
        return result
    }

    fun parseDate(raw: String): LocalDate? {
        val t = raw.trim()
        if (t.isEmpty()) return null
        RuFormats.parseDate(t)?.let { return it }
        // ISO yyyy-MM-dd
        Regex("^(\\d{4})-(\\d{2})-(\\d{2})").find(t)?.let { m ->
            return LocalDate(m.groupValues[1].toInt(), m.groupValues[2].toInt(), m.groupValues[3].toInt())
        }
        // Excel serial date (days since 1899-12-30)
        t.toDoubleOrNull()?.let { serial ->
            val d = serial.toLong()
            if (d in 30000..80000) { // ~1982..2118
                return LocalDate(1899, 12, 30).plus(d, DateTimeUnit.DAY)
            }
        }
        return null
    }

    fun parseAmount(raw: String): Long? {
        val t = raw.trim()
        if (t.isEmpty()) return null
        Money.parseRu(t)?.let { return it }
        val negative = t.startsWith("(") && t.endsWith(")")
        val body = t.removePrefix("(").removeSuffix(")").trim()
        val value = Money.parseRu(body)
        return if (negative) value?.let { -it } else value
    }
}

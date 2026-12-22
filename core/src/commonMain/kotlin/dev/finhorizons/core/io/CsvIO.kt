package dev.finhorizons.core.io

import dev.finhorizons.core.finance.FinanceEngine
import dev.finhorizons.core.finance.RuFormats
import dev.finhorizons.core.model.EntryView
import dev.finhorizons.core.model.Money
import kotlinx.datetime.LocalDate

data class CsvRow(
    val date: LocalDate,
    val day: String,
    val name: String,
    val article: String,
    val planK: Long,
    val factK: Long?,
    val balancePlanK: Long,
    val balanceEffK: Long,
    val group: String,
    val note: String,
    val articleUuid: String,
    val deleted: Boolean,
    val uuid: String,
)

object CsvIO {
    const val BOM = "\uFEFF"
    val HEADER = listOf("Дата", "День", "Название", "Статья", "План", "Факт", "Баланс план", "Баланс факт", "Группа", "Примечание", "УИДстатьи", "Удален", "УИДоперации")

    fun buildRows(startK: Long, entries: List<EntryView>): List<CsvRow> =
        FinanceEngine.timeline(startK, entries.map { it.entry }).map { item ->
            val view = entries.first { it.entry.id == item.entry.id }
            CsvRow(
                date = item.entry.date,
                day = RuFormats.dayName(item.entry.date),
                name = item.entry.name,
                article = view.articleName,
                planK = item.entry.amountK,
                factK = item.entry.factK,
                balancePlanK = item.balancePlanK,
                balanceEffK = item.balanceEffK,
                group = item.entry.group,
                note = item.entry.note,
                articleUuid = view.articleUuid,
                deleted = false,
                uuid = item.entry.uuid,
            )
        }

    fun export(rows: List<CsvRow>): String {
        val sb = StringBuilder(BOM)
        sb.append(HEADER.joinToString(";", transform = ::escape)).append("\r\n")
        for (r in rows) {
            sb.append(
                listOf(
                    RuFormats.formatDate(r.date),
                    r.day,
                    r.name,
                    r.article,
                    Money.formatRu(r.planK),
                    r.factK?.let { Money.formatRu(it) } ?: "",
                    if (r.deleted) "" else Money.formatRu(r.balancePlanK),
                    if (r.deleted) "" else Money.formatRu(r.balanceEffK),
                    r.group,
                    r.note,
                    r.articleUuid,
                    if (r.deleted) "1" else "0",
                    r.uuid,
                ).joinToString(";", transform = ::escape),
            ).append("\r\n")
        }
        return sb.toString()
    }

    fun parse(text: String): List<CsvRow> {
        val clean = text.removePrefix(BOM)
        val lines = clean.split("\r\n", "\n").filter { it.isNotEmpty() }
        if (lines.isEmpty()) return emptyList()
        val header = splitLine(lines[0])
        val idx = HEADER.map { h -> header.indexOf(h).takeIf { it >= 0 } ?: HEADER.indexOf(h) }
        return lines.drop(1).mapNotNull { line ->
            val cells = splitLine(line)
            fun cell(i: Int): String = cells.getOrNull(idx[i]) ?: ""
            val date = RuFormats.parseDate(cell(0)) ?: return@mapNotNull null
            CsvRow(
                date = date,
                day = cell(1),
                name = cell(2),
                article = cell(3),
                planK = Money.parseRu(cell(4)) ?: 0L,
                factK = Money.parseRu(cell(5)),
                balancePlanK = Money.parseRu(cell(6)) ?: 0L,
                balanceEffK = Money.parseRu(cell(7)) ?: 0L,
                group = cell(8),
                note = cell(9),
                articleUuid = cell(10),
                deleted = cell(11) == "1",
                uuid = cell(12),
            )
        }
    }

    private fun escape(field: String): String =
        if (field.contains(';') || field.contains('"') || field.contains('\n') || field.contains('\r')) {
            "\"" + field.replace("\"", "\"\"") + "\""
        } else field

    private fun splitLine(line: String): List<String> {
        val out = mutableListOf<String>()
        val sb = StringBuilder()
        var inQuotes = false
        var i = 0
        while (i < line.length) {
            val c = line[i]
            if (inQuotes) {
                if (c == '"') {
                    if (i + 1 < line.length && line[i + 1] == '"') {
                        sb.append('"')
                        i++
                    } else inQuotes = false
                } else sb.append(c)
            } else if (c == '"') {
                inQuotes = true
            } else if (c == ';') {
                out.add(sb.toString())
                sb.setLength(0)
            } else sb.append(c)
            i++
        }
        out.add(sb.toString())
        return out
    }
}

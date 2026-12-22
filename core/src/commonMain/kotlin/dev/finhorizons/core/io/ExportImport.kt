package dev.finhorizons.core.io

import dev.finhorizons.core.finance.FinanceEngine
import dev.finhorizons.core.finance.RuFormats
import dev.finhorizons.core.model.EntryView
import dev.finhorizons.core.model.Money
import dev.finhorizons.core.model.Settings
import dev.finhorizons.core.repo.CoreRepository
import kotlinx.datetime.LocalDate

object ExportService {
    const val SHEET_CALENDAR = "Календарь платежей"
    const val SHEET_SUMMARY = "Сводка"

    fun buildCsv(startK: Long, entries: List<EntryView>, repo: CoreRepository? = null): String {
        val removed = repo?.queries?.selectDeletedEntries()?.executeAsList().orEmpty().map { row ->
            val date = requireNotNull(RuFormats.parseDate(row.date))
            CsvRow(
                date, RuFormats.dayName(date), row.name, row.article_name,
                Money.fromRoubles(row.amount), row.fact?.let { Money.fromRoubles(it) },
                balancePlanK = 0L, balanceEffK = 0L, group = row.grp, note = row.note,
                articleUuid = row.article_uuid, deleted = true, uuid = row.uuid,
            )
        }
        return CsvIO.export(CsvIO.buildRows(startK, entries) + removed)
    }

    fun buildXlsx(settings: Settings, entries: List<EntryView>): ByteArray {
        val startK = settings.startBalanceK
        val timeline = FinanceEngine.timeline(startK, entries.map { it.entry })
        val byId = entries.associateBy { it.entry.id }

        val calendar = mutableListOf<List<XlsxCell>>()
        calendar.add(listOf(XlsxCell.text("Финансовый план (выгрузка из_finhorizons)".replace("_", " "), CellStyle.TITLE)))
        calendar.add(emptyList())
        calendar.add(
            listOf("Дата", "День", "Название", "Статья", "План", "Факт", "Баланс план", "Баланс факт", "Группа", "Примечание")
                .map { XlsxCell.text(it, CellStyle.BOLD) },
        )
        calendar.add(
            listOf(
                XlsxCell.text(RuFormats.formatDate(settings.periodStart)),
                XlsxCell.text(RuFormats.dayName(settings.periodStart)),
                XlsxCell.text("Старт: деньги на руках"),
                XlsxCell.text(""),
                XlsxCell.number(Money.toRoubles(startK), CellStyle.MONEY),
                XlsxCell.empty(),
                XlsxCell.number(Money.toRoubles(startK), CellStyle.MONEY),
                XlsxCell.number(Money.toRoubles(startK), CellStyle.MONEY),
                XlsxCell.text(""),
                XlsxCell.text(settings.startNote),
            ),
        )
        for (item in timeline) {
            val view = byId[item.entry.id] ?: continue
            val factCell = when {
                item.entry.factK == null -> XlsxCell.empty()
                item.entry.factK < 0 -> XlsxCell.number(Money.toRoubles(item.entry.factK), CellStyle.NEGATIVE)
                else -> XlsxCell.number(Money.toRoubles(item.entry.factK), CellStyle.FACT)
            }
            calendar.add(
                listOf(
                    XlsxCell.text(RuFormats.formatDate(item.entry.date)),
                    XlsxCell.text(RuFormats.dayName(item.entry.date)),
                    XlsxCell.text(item.entry.name),
                    XlsxCell.text(view.articleName),
                    XlsxCell.number(Money.toRoubles(item.entry.amountK), if (item.entry.amountK < 0) CellStyle.NEGATIVE else CellStyle.MONEY),
                    factCell,
                    XlsxCell.number(Money.toRoubles(item.balancePlanK), if (item.balancePlanK < 0) CellStyle.NEGATIVE else CellStyle.MONEY),
                    XlsxCell.number(Money.toRoubles(item.balanceEffK), if (item.balanceEffK < 0) CellStyle.NEGATIVE else CellStyle.MONEY),
                    XlsxCell.text(item.entry.group, groupStyle(item.entry.group)),
                    XlsxCell.text(item.entry.note),
                ),
            )
        }

        val summary = mutableListOf<List<XlsxCell>>()
        summary.add(listOf("Месяц", "Доходы", "Расходы", "Баланс на конец").map { XlsxCell.text(it, CellStyle.BOLD) })
        var running = startK
        for (m in FinanceEngine.monthSummaries(startK, entries.map { it.entry })) {
            running = m.endEffK
            summary.add(
                listOf(
                    XlsxCell.text(monthLabel(m.month)),
                    XlsxCell.number(Money.toRoubles(m.incomeEffK), CellStyle.MONEY),
                    XlsxCell.number(Money.toRoubles(m.expenseEffK), CellStyle.MONEY),
                    XlsxCell.number(Money.toRoubles(running), if (running < 0) CellStyle.NEGATIVE else CellStyle.MONEY),
                ),
            )
        }

        return XlsxIO.write(listOf(XlsxSheet(SHEET_CALENDAR, calendar), XlsxSheet(SHEET_SUMMARY, summary)))
    }

    private fun groupStyle(group: String): CellStyle = when (group.trim().lowercase()) {
        "основной" -> CellStyle.GROUP_GREEN
        "временный" -> CellStyle.GROUP_YELLOW
        "", "-" -> CellStyle.DEFAULT
        else -> CellStyle.GROUP_SALMON
    }

    private fun monthLabel(monthKey: String): String {
        val (y, m) = monthKey.split("-")
        val date = LocalDate(y.toInt(), m.toInt(), 1)
        return RuFormats.monthLabel(date)
    }
}

data class IncomingEntry(
    val date: LocalDate,
    val name: String,
    val articleName: String,
    val planK: Long,
    val factK: Long?,
    val note: String,
    val group: String,
)

enum class ImportAction { ADD, REPLACE, SKIP, ASK }

data class ImportItem(
    val incoming: IncomingEntry,
    val conflictEntryId: Long?,
    val defaultAction: ImportAction,
)

object ImportApply {
    fun apply(repo: CoreRepository, items: List<Pair<ImportItem, ImportAction>>, replaceAll: Boolean): Triple<Int, Int, Int> {
        var added = 0
        var replaced = 0
        var skipped = 0
        val existingById = repo.entries().associateBy { it.entry.id }
        repo.transaction {
            if (replaceAll) existingById.values.forEach { repo.deleteEntry(it.entry.id) }
            for ((item, action) in items) {
                val inc = item.incoming
                when (action) {
                    ImportAction.SKIP -> skipped++
                    ImportAction.ADD -> {
                        val aid = repo.ensureArticle(inc.articleName, inc.planK)
                        repo.insertEntry(inc.date, inc.name, aid, inc.planK, inc.factK, inc.note, inc.group, repo.nextSortOrder(inc.date))
                        added++
                    }
                    ImportAction.REPLACE -> {
                        val ex = item.conflictEntryId?.let { existingById[it] }
                        val aid = repo.ensureArticle(inc.articleName, inc.planK)
                        if (ex != null) {
                            repo.updateEntry(
                                ex.entry.copy(
                                    date = inc.date,
                                    name = inc.name,
                                    articleId = aid,
                                    amountK = inc.planK,
                                    factK = inc.factK,
                                    note = inc.note,
                                    group = inc.group,
                                ),
                            )
                            replaced++
                        } else {
                            repo.insertEntry(inc.date, inc.name, aid, inc.planK, inc.factK, inc.note, inc.group, repo.nextSortOrder(inc.date))
                            added++
                        }
                    }
                    ImportAction.ASK -> {}
                }
            }
        }
        return Triple(added, replaced, skipped)
    }
}

object ImportPlanner {
    fun conflictKey(date: LocalDate, articleName: String): String =
        date.toString() + "|" + articleName.trim().lowercase()

    fun plan(existing: List<EntryView>, incoming: List<IncomingEntry>): List<ImportItem> {
        val byKey = existing.groupBy { conflictKey(it.entry.date, it.articleName) }
        return incoming.map { inc ->
            val conflict = byKey[conflictKey(inc.date, inc.articleName)]?.firstOrNull()
            ImportItem(
                incoming = inc,
                conflictEntryId = conflict?.entry?.id,
                defaultAction = if (conflict != null) ImportAction.ASK else ImportAction.ADD,
            )
        }
    }
}

object ImportService {
    fun parseCsv(text: String): List<IncomingEntry> =
        CsvIO.parse(text).filterNot { it.deleted }.map {
            IncomingEntry(it.date, it.name, it.article, it.planK, it.factK, it.note, it.group)
        }

    fun parseXlsx(bytes: ByteArray): List<IncomingEntry> {
        val sheets = XlsxIO.read(bytes)
        val calendar = sheets.firstOrNull { it.name.contains("Календарь") } ?: sheets.firstOrNull() ?: return emptyList()
        val headerRow = calendar.rows.indexOfFirst { row -> row.any { it.text == "Дата" } }
        if (headerRow < 0) return emptyList()
        val header = calendar.rows[headerRow].map { it.text ?: "" }
        fun col(row: List<XlsxCell>, name: String): XlsxCell {
            val i = header.indexOf(name).takeIf { it >= 0 } ?: return XlsxCell()
            return row.getOrNull(i) ?: XlsxCell()
        }
        return calendar.rows.drop(headerRow + 1).mapNotNull { row ->
            val dateCell = col(row, "Дата")
            val dateText = dateCell.text ?: return@mapNotNull null
            val date = RuFormats.parseDate(dateText) ?: return@mapNotNull null
            if (col(row, "Название").text?.contains("Старт:") == true) return@mapNotNull null
            val plan = col(row, "План").number?.let { Money.fromRoubles(it) }
                ?: col(row, "План").text?.let { Money.parseRu(it) }
                ?: return@mapNotNull null
            val factCell = col(row, "Факт")
            val fact = factCell.number?.let { Money.fromRoubles(it) }
                ?: factCell.text?.let { Money.parseRu(it) }
            IncomingEntry(
                date = date,
                name = col(row, "Название").text ?: "",
                articleName = col(row, "Статья").text ?: "",
                planK = plan,
                factK = fact,
                note = col(row, "Примечание").text ?: "",
                group = col(row, "Группа").text ?: "",
            )
        }
    }
}

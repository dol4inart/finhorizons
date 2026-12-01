package dev.finhorizons.core.repo

import app.cash.sqldelight.TransactionWithoutReturn
import dev.finhorizons.core.db.AppDatabase
import dev.finhorizons.core.finance.RuFormats
import dev.finhorizons.core.model.Article
import dev.finhorizons.core.model.ArticleKind
import dev.finhorizons.core.model.CheckPoint
import dev.finhorizons.core.model.Entry
import dev.finhorizons.core.model.EntryView
import dev.finhorizons.core.model.Money
import dev.finhorizons.core.model.PillowOp
import dev.finhorizons.core.model.RecurringPeriod
import dev.finhorizons.core.model.RecurringRule
import dev.finhorizons.core.model.Settings
import kotlinx.datetime.LocalDate

class CoreRepository(private val db: AppDatabase) {

    val queries get() = db.appDatabaseQueries

    private fun articleNameById(id: Long): String? = queries.selectArticleById(id).executeAsOneOrNull()?.name

    private fun syncPillowOp(entryId: Long, date: LocalDate, amountK: Long, note: String, isPillow: Boolean) {
        queries.deletePillowOpByEntry(entryId)
        if (isPillow) insertPillowOp(date, -amountK, note, entryId)
    }

    fun transaction(block: TransactionWithoutReturn.() -> Unit) {
        db.transaction { block() }
    }

    fun meta(key: String): String? = queries.getMeta(key).executeAsOneOrNull()

    fun setMeta(key: String, value: String) = queries.setMeta(key, value)

    fun settings(): Settings = Settings(
        startBalanceK = meta("start_balance")?.let { Money.parseRu(it) } ?: 0L,
        periodStart = meta("period_start")?.let { RuFormats.parseDate(it) } ?: LocalDate(2000, 1, 1),
        startNote = meta("start_note") ?: "",
        theme = meta("ui_theme") ?: "light",
        highlightFact = meta("hl_fact") == "1",
        appVersion = meta("app_last_version") ?: "",
        dynamicColor = meta("dynamic_color") != "0",
        flowFilter = meta("flow_filter") ?: "all",
        flowView = meta("flow_view") ?: "days",
    )

    fun saveSettings(settings: Settings) {
        setMeta("start_balance", Money.formatRu(settings.startBalanceK))
        setMeta("period_start", settings.periodStart.toString())
        setMeta("start_note", settings.startNote)
        setMeta("ui_theme", settings.theme)
        setMeta("hl_fact", if (settings.highlightFact) "1" else "0")
        setMeta("dynamic_color", if (settings.dynamicColor) "1" else "0")
        setMeta("flow_filter", settings.flowFilter)
        setMeta("flow_view", settings.flowView)
    }

    fun articles(): List<Article> = queries.selectAllArticles().executeAsList().map { it.toArticle() }

    fun findArticleByName(name: String): Article? =
        queries.findArticleByName(name).executeAsOneOrNull()?.toArticle()

    fun insertArticle(name: String, kind: ArticleKind, temporal: Boolean, critical: Boolean): Long {
        val nextSort = (queries.selectAllArticles().executeAsList().maxOfOrNull { it.sort_order } ?: 0L) + 1
        queries.insertArticle(
            name = name,
            kind = kind.raw,
            temporal = if (temporal) 1L else 0L,
            critical = if (critical) 1L else 0L,
            sort_order = nextSort,
            hidden = 0L,
        )
        return queries.findArticleByName(name).executeAsOne().id
    }

    fun ensureArticle(name: String, amountK: Long): Long =
        findArticleByName(name)?.id ?: insertArticle(name, ArticleKind.fromAmount(amountK), temporal = false, critical = false)

    fun entries(): List<EntryView> = queries.selectAllEntries().executeAsList().map { it.toEntryView() }

    fun entriesBetween(from: LocalDate, to: LocalDate): List<EntryView> =
        queries.selectEntriesBetween(from.toString(), to.toString()).executeAsList().map { it.toEntryView() }

    fun insertEntry(
        date: LocalDate,
        name: String,
        articleId: Long,
        amountK: Long,
        factK: Long?,
        note: String,
        group: String,
        sortOrder: Double,
    ): Long {
        queries.insertEntry(
            date = date.toString(),
            name = name,
            article_id = articleId,
            amount = Money.toRoubles(amountK),
            note = note,
            grp = group,
            sort_order = sortOrder,
            fact = factK?.let { Money.toRoubles(it) },
        )
        val id = queries.selectMaxEntryId().executeAsOne().max_id ?: 0L
        syncPillowOp(id, date, amountK, note, articleNameById(articleId) == PILLOW_ARTICLE)
        return id
    }

    fun updateEntry(entry: Entry, articleId: Long = entry.articleId) {
        queries.updateEntry(
            date = entry.date.toString(),
            name = entry.name,
            article_id = articleId,
            amount = Money.toRoubles(entry.amountK),
            note = entry.note,
            grp = entry.group,
            sort_order = entry.sortOrder,
            fact = entry.factK?.let { Money.toRoubles(it) },
            id = entry.id,
        )
        syncPillowOp(entry.id, entry.date, entry.amountK, entry.note, articleNameById(articleId) == PILLOW_ARTICLE)
    }

    fun setFact(id: Long, factK: Long?) {
        queries.setFact(fact = factK?.let { Money.toRoubles(it) }, id = id)
    }

    fun deleteEntry(id: Long) {
        queries.deletePillowOpByEntry(id)
        queries.deleteEntry(id)
    }

    fun lastInsertId(): Long = queries.lastInsertId().executeAsOne()

    fun articleEntryCount(articleId: Long): Long = queries.countEntriesByArticle(articleId).executeAsOne()

    fun updateArticle(article: Article) {
        queries.updateArticle(
            name = article.name,
            kind = article.kind.raw,
            temporal = if (article.temporal) 1L else 0L,
            critical = if (article.critical) 1L else 0L,
            sort_order = article.sortOrder,
            hidden = if (article.hidden) 1L else 0L,
            id = article.id,
        )
    }

    fun deleteArticle(id: Long) = queries.deleteArticle(id)

    fun nextSortOrder(date: LocalDate): Double =
        (queries.maxSortOrderOnDate(date.toString()).executeAsOne() + 1.0)

    fun checks(): List<CheckPoint> = queries.selectAllChecks().executeAsList().map {
        CheckPoint(it.id, RuFormats.parseDate(it.date) ?: LocalDate(2000, 1, 1), it.title, it.note)
    }

    fun insertCheck(date: LocalDate, title: String, note: String): Long {
        queries.insertCheck(date.toString(), title, note)
        return queries.selectAllChecks().executeAsList().last().id
    }

    fun deleteCheck(id: Long) = queries.deleteCheck(id)

    fun pillowOps(): List<PillowOp> = queries.selectPillowOps().executeAsList().map {
        PillowOp(it.id, RuFormats.parseDate(it.date) ?: LocalDate(2000, 1, 1), Money.fromRoubles(it.amount), it.note, it.entry_id)
    }

    fun pillowStartK(): Long = meta("pillow_start")?.let { Money.parseRu(it) } ?: 0L

    fun setPillowStart(amountK: Long) = setMeta("pillow_start", Money.formatRu(amountK))

    fun pillowBalanceK(): Long = pillowStartK() - Money.fromRoubles(queries.pillowEntriesSum().executeAsOne())

    fun insertPillowOp(date: LocalDate, amountK: Long, note: String, entryId: Long?) {
        queries.insertPillowOp(date.toString(), Money.toRoubles(amountK), note, entryId)
    }

    fun updateCheck(check: CheckPoint) {
        queries.updateCheck(check.date.toString(), check.title, check.note, check.id)
    }

    fun updateRecurringRule(rule: RecurringRule) {
        queries.updateRecurringRule(
            article_id = rule.articleId,
            name = rule.name,
            amount = Money.toRoubles(rule.amountK),
            period = rule.period.raw,
            every_n = rule.everyN,
            start_date = rule.startDate.toString(),
            note = rule.note,
            id = rule.id,
        )
    }

    fun deletePillowOp(id: Long) = queries.deletePillowOp(id)

    companion object {
        const val PILLOW_ARTICLE = "Подушка"
    }

    fun recurringRules(): List<RecurringRule> = queries.selectRecurringRules().executeAsList().map {
        RecurringRule(
            id = it.id,
            articleId = it.article_id,
            name = it.name,
            amountK = Money.fromRoubles(it.amount),
            period = RecurringPeriod.fromRaw(it.period),
            everyN = it.every_n,
            startDate = RuFormats.parseDate(it.start_date) ?: LocalDate(2000, 1, 1),
            note = it.note,
            articleName = it.article_name,
            articleKind = ArticleKind.fromRaw(it.article_kind),
        )
    }

    fun insertRecurringRule(
        articleId: Long,
        name: String,
        amountK: Long,
        period: RecurringPeriod,
        everyN: Long,
        startDate: LocalDate,
        note: String,
    ): Long {
        queries.insertRecurringRule(articleId, name, Money.toRoubles(amountK), period.raw, everyN, startDate.toString(), note)
        return queries.selectRecurringRules().executeAsList().last().id
    }

    fun deleteRecurringRule(id: Long) = queries.deleteRecurringRule(id)

    fun syncValue(key: String): String? = queries.getSync(key).executeAsOneOrNull()

    fun setSyncValue(key: String, value: String) = queries.setSync(key, value)

    private fun dev.finhorizons.core.db.Articles.toArticle() = Article(
        id = id,
        name = name,
        kind = ArticleKind.fromRaw(kind),
        temporal = temporal != 0L,
        critical = critical != 0L,
        sortOrder = sort_order,
        hidden = hidden != 0L,
    )

    private fun dev.finhorizons.core.db.SelectEntriesBetween.toEntryView() = toEntryViewShared()

    private fun dev.finhorizons.core.db.SelectAllEntries.toEntryView() = toEntryViewShared()

    private fun Any.toEntryViewShared(): EntryView = when (this) {
        is dev.finhorizons.core.db.SelectAllEntries -> entryView(id, date, name, article_id, amount, note, grp, sort_order, fact, article_name, article_kind, article_temporal != 0L, article_critical != 0L)
        is dev.finhorizons.core.db.SelectEntriesBetween -> entryView(id, date, name, article_id, amount, note, grp, sort_order, fact, article_name, article_kind, article_temporal != 0L, article_critical != 0L)
        else -> throw IllegalStateException()
    }

    private fun entryView(
        id: Long,
        date: String,
        name: String,
        articleId: Long,
        amount: Double,
        note: String,
        grp: String,
        sortOrder: Double,
        fact: Double?,
        articleName: String,
        articleKind: String,
        articleTemporal: Boolean,
        articleCritical: Boolean,
    ) = EntryView(
        entry = Entry(
            id = id,
            date = RuFormats.parseDate(date) ?: LocalDate(2000, 1, 1),
            name = name,
            articleId = articleId,
            amountK = Money.fromRoubles(amount),
            factK = fact?.let { Money.fromRoubles(it) },
            note = note,
            group = grp,
            sortOrder = sortOrder,
        ),
        articleName = articleName,
        articleKind = ArticleKind.fromRaw(articleKind),
        articleTemporal = articleTemporal,
        articleCritical = articleCritical,
    )
}

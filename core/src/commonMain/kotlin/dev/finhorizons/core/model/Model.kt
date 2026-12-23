package dev.finhorizons.core.model

import kotlinx.datetime.LocalDate

enum class ArticleKind(val raw: String) {
    INCOME("доход"),
    EXPENSE("расход");

    companion object {
        fun fromRaw(raw: String): ArticleKind =
            if (raw.trim().lowercase() == INCOME.raw) INCOME else EXPENSE

        fun fromAmount(amountK: Long): ArticleKind =
            if (amountK >= 0) INCOME else EXPENSE
    }
}

data class Article(
    val id: Long,
    val name: String,
    val kind: ArticleKind,
    val temporal: Boolean,
    val critical: Boolean,
    val sortOrder: Long,
    val hidden: Boolean,
    val uuid: String = "",
)

data class Entry(
    val id: Long,
    val date: LocalDate,
    val name: String,
    val articleId: Long,
    val amountK: Long,
    val factK: Long?,
    val note: String,
    val group: String,
    val sortOrder: Double,
    val uuid: String = "",
)

data class EntryView(
    val entry: Entry,
    val articleName: String,
    val articleKind: ArticleKind,
    val articleTemporal: Boolean = false,
    val articleCritical: Boolean = false,
    val articleUuid: String = "",
)

data class CheckPoint(
    val id: Long,
    val date: LocalDate,
    val title: String,
    val note: String,
)

data class PillowOp(
    val id: Long,
    val date: LocalDate,
    val amountK: Long,
    val note: String,
    val entryId: Long?,
)

enum class RecurringPeriod(val raw: String) {
    DAILY("ежедневно"),
    WEEKLY("еженедельно"),
    BIWEEKLY("раз в 2 недели"),
    MONTHLY("ежемесячно"),
    N_MONTHS("каждые N месяцев"),
    YEARLY("ежегодно");

    companion object {
        fun fromRaw(raw: String): RecurringPeriod =
            values().firstOrNull { it.raw == raw.trim().lowercase() } ?: MONTHLY
    }
}

data class RecurringRule(
    val id: Long,
    val articleId: Long,
    val name: String,
    val amountK: Long,
    val period: RecurringPeriod,
    val everyN: Long,
    val startDate: LocalDate,
    val note: String,
    val articleName: String,
    val articleKind: ArticleKind,
)

data class Settings(
    val startBalanceK: Long,
    val periodStart: LocalDate,
    val startNote: String,
    val theme: String,
    val highlightFact: Boolean,
    val appVersion: String,
    val dynamicColor: Boolean = true,
    val flowFilter: String = "all",
    val flowView: String = "days",
    val backupMode: String = "off",
    val backupKeepCopies: Int = 10,
    val backupKeepDays: Int = 0,
    val backupEveryDays: Int = 1,
    val backupAtTime: String = "03:00",
    val quickDays: Int = 7,
    val quickOpenAfter: Boolean = false,
    val quickArticleIncome: String = "",
    val quickArticleExpense: String = "",
    val horizonEnd: LocalDate? = null,
)

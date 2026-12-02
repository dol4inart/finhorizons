package dev.finhorizons.ui.viewmodel

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import dev.finhorizons.core.db.DatabaseOpener
import dev.finhorizons.core.db.PlatformFiles
import dev.finhorizons.core.finance.FinanceEngine
import dev.finhorizons.core.finance.RuFormats
import dev.finhorizons.core.io.ExportService
import dev.finhorizons.core.io.ImportAction
import dev.finhorizons.core.io.ImportApply
import dev.finhorizons.core.io.ImportItem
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
import dev.finhorizons.core.repo.CoreRepository
import dev.finhorizons.core.security.PinHash
import dev.finhorizons.ui.PlatformActions
import kotlin.time.Clock
import kotlin.time.ExperimentalTime
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.plus
import kotlinx.datetime.plus
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlin.time.TimeSource
import kotlinx.datetime.todayIn

class AppViewModel(initialRepo: CoreRepository, val platform: PlatformActions) {
    var repo by mutableStateOf(initialRepo)
        private set

    var settings by mutableStateOf(repo.settings())
        private set
    var pillowBalance by mutableStateOf(repo.pillowBalanceK())
        private set
    var pillowStartK by mutableStateOf(repo.pillowStartK())
        private set
    var months by mutableStateOf<List<dev.finhorizons.core.finance.MonthSummary>>(emptyList())
        private set
    var balanceByEntryId by mutableStateOf<Map<Long, Pair<Long, Long>>>(emptyMap())
        private set
    var monthFactSums by mutableStateOf<Map<String, Pair<Long, Long>>>(emptyMap())
        private set
    var articleEntryCounts by mutableStateOf<Map<Long, Long>>(emptyMap())
        private set
    var proposals by mutableStateOf<List<Pair<RecurringRule, LocalDate>>>(emptyList())
        private set
    val entries = mutableStateListOf<EntryView>()
    val checks = mutableStateListOf<CheckPoint>()
    val articles = mutableStateListOf<Article>()
    val pillowOps = mutableStateListOf<PillowOp>()
    val recurring = mutableStateListOf<RecurringRule>()

    var loaded by mutableStateOf(false)
        private set
    var dirty by mutableStateOf(false)
        private set
    var securityPinSet by mutableStateOf(false)
        private set
    var securityBiometric by mutableStateOf(false)
        private set
    var unlocked by mutableStateOf(false)
        private set

    init {
        settings = repo.settings()
        pillowBalance = repo.pillowBalanceK()
        pillowStartK = repo.pillowStartK()
    }

    private fun noteEdited() {
        dirty = true
        if (settings.backupMode == "each_edit") performBackup()
    }

    fun onAppExit() {
        if (settings.backupMode == "on_exit" && dirty) performBackup()
    }

    private fun performBackup() {
        if (platform.backupNow(settings.backupKeepCopies, settings.backupKeepDays)) dirty = false
    }

    var dbEncrypted by mutableStateOf(false)
        private set

    fun refreshSecurity() {
        securityPinSet = !repo.meta("security_pin_hash").isNullOrBlank()
        securityBiometric = repo.meta("security_biometric") == "1"
        dbEncrypted = platform.dbEncrypted()
    }

    fun checkPin(pin: String): Boolean {
        val salt = repo.meta("security_pin_salt") ?: return false
        val hash = repo.meta("security_pin_hash") ?: return false
        return if (PinHash.verify(pin, salt, hash)) {
            unlocked = true
            true
        } else {
            false
        }
    }

    fun setPin(pin: String) {
        val salt = PinHash.newSalt()
        repo.setMeta("security_pin_salt", salt)
        repo.setMeta("security_pin_hash", PinHash.hash(pin, salt))
        if (platform.dbEncrypted()) platform.rekeyDb(pin)
        refreshSecurity()
        unlocked = true
    }

    fun clearPin() {
        repo.setMeta("security_pin_salt", "")
        repo.setMeta("security_pin_hash", "")
        repo.setMeta("security_biometric", "0")
        refreshSecurity()
    }

    fun setBiometricEnabled(enabled: Boolean) {
        repo.setMeta("security_biometric", if (enabled) "1" else "0")
        refreshSecurity()
    }

    fun hasMasterKey(): Boolean = !repo.meta("security_master_hash").isNullOrBlank()

    fun setMasterKey(key: String) {
        val salt = PinHash.newSalt()
        repo.setMeta("security_master_salt", salt)
        repo.setMeta("security_master_hash", PinHash.hash(key, salt))
        if (platform.dbEncrypted()) platform.rewrapMaster(key)
    }

    fun setDbEncryption(enabled: Boolean, pin: String): Boolean {
        val ok = try {
            platform.setDbEncryption(enabled, pin)
        } catch (e: Throwable) {
            dev.finhorizons.ui.AppLog.add("setDbEncryption: platform threw: $e")
            false
        }
        try {
            replaceRepo(platform.reopenDatabase())
        } catch (e: Throwable) {
            dev.finhorizons.ui.AppLog.add("setDbEncryption: reopen failed: $e")
        }
        if (ok && enabled) setBiometricEnabled(false)
        refreshSecurity()
        return ok
    }

    fun verifyMaster(key: String): Boolean {
        val salt = repo.meta("security_master_salt") ?: return false
        val hash = repo.meta("security_master_hash") ?: return false
        return PinHash.verify(key, salt, hash)
    }

    fun unlockWithMaster(key: String): Boolean {
        val salt = repo.meta("security_master_salt") ?: return false
        val hash = repo.meta("security_master_hash") ?: return false
        return if (PinHash.verify(key, salt, hash)) {
            if (platform.dbEncrypted()) platform.clearPinWrap()
            clearPin()
            unlocked = true
            true
        } else {
            false
        }
    }

    fun lockNow() {
        unlocked = false
    }

    fun unlock() {
        unlocked = true
    }

    suspend fun loadInitial(minSplashMillis: Long = 0L) {
        val mark = TimeSource.Monotonic.markNow()
        withContext(Dispatchers.Default) { reload() }
        val remaining = minSplashMillis - mark.elapsedNow().inWholeMilliseconds
        if (remaining > 0) delay(remaining)
        loaded = true
    }

    fun reload() {
        settings = repo.settings()
        pillowBalance = repo.pillowBalanceK()
        pillowStartK = repo.pillowStartK()
        entries.clear()
        entries.addAll(repo.entries())
        checks.clear()
        checks.addAll(repo.checks())
        articles.clear()
        articles.addAll(repo.articles())
        pillowOps.clear()
        pillowOps.addAll(repo.pillowOps())
        recurring.clear()
        recurring.addAll(repo.recurringRules())
        val tl = FinanceEngine.timeline(startK, entryList)
        balanceByEntryId = tl.associate { it.entry.id to (it.balancePlanK to it.balanceEffK) }
        months = FinanceEngine.monthSummaries(startK, entryList)
        monthFactSums = entries.groupBy { RuFormats.monthKey(it.entry.date) }.mapValues { (_, list) ->
            val inc = list.sumOf { it.entry.factK?.takeIf { f -> f > 0 } ?: 0L }
            val exp = list.sumOf { it.entry.factK?.takeIf { f -> f < 0 }?.let { -it } ?: 0L }
            inc to exp
        }
        articleEntryCounts = repo.articleEntryCounts()
        proposals = computeProposals()
        refreshSecurity()
    }

    fun replaceRepo(newRepo: CoreRepository) {
        repo = newRepo
        reload()
    }

    val startK: Long get() = settings.startBalanceK
    val entryList: List<Entry> get() = entries.map { it.entry }

    @OptIn(ExperimentalTime::class)
    fun today(): LocalDate = Clock.System.todayIn(TimeZone.currentSystemDefault())

    fun saveSettings(newSettings: Settings) {
        repo.saveSettings(newSettings)
        settings = newSettings
    }

    fun addEntry(
        date: LocalDate,
        name: String,
        articleId: Long,
        amountK: Long,
        factK: Long?,
        note: String,
        group: String,
    ) {
        repo.insertEntry(date, name, articleId, amountK, factK, note, group, repo.nextSortOrder(date))
        noteEdited()
        reload()
    }

    fun updateEntry(entry: Entry, name: String, articleId: Long, amountK: Long, factK: Long?, note: String, group: String, date: LocalDate) {
        repo.updateEntry(entry.copy(name = name, articleId = articleId, amountK = amountK, factK = factK, note = note, group = group, date = date))
        noteEdited()
        reload()
    }

    fun deleteEntry(id: Long) {
        repo.deleteEntry(id)
        noteEdited()
        reload()
    }

    fun setFact(id: Long, factK: Long?) {
        repo.setFact(id, factK)
        noteEdited()
        reload()
    }

    fun addArticle(name: String, kind: ArticleKind, temporal: Boolean, critical: Boolean) {
        repo.insertArticle(name, kind, temporal, critical)
        noteEdited()
        reload()
    }

    fun updateArticle(article: Article, name: String, kind: ArticleKind, temporal: Boolean, critical: Boolean) {
        repo.updateArticle(article.copy(name = name, kind = kind, temporal = temporal, critical = critical))
        noteEdited()
        reload()
    }

    fun articleEntryCount(articleId: Long): Long = repo.articleEntryCount(articleId)

    fun articleEntryCountByName(name: String): Long = entries.count { it.articleName == name }.toLong()

    fun deleteArticle(articleId: Long): Boolean {
        if (repo.articleEntryCount(articleId) > 0L) return false
        repo.deleteArticle(articleId)
        noteEdited()
        reload()
        return true
    }

    fun addCheck(date: LocalDate, title: String, note: String) {
        repo.insertCheck(date, title, note)
        noteEdited()
        reload()
    }

    fun updateCheck(check: CheckPoint, date: LocalDate, title: String, note: String) {
        repo.updateCheck(check.copy(date = date, title = title, note = note))
        noteEdited()
        reload()
    }

    fun deleteCheck(id: Long) {
        repo.deleteCheck(id)
        noteEdited()
        reload()
    }

    fun setPillowStart(amountK: Long) {
        repo.setPillowStart(amountK)
        noteEdited()
        reload()
    }

    fun addPillowOp(date: LocalDate, amountK: Long, note: String) {
        repo.insertPillowOp(date, amountK, note)
        noteEdited()
        reload()
    }

    fun updatePillowOp(op: PillowOp, date: LocalDate, amountK: Long, note: String) {
        repo.updatePillowOp(op.id, date, amountK, note)
        noteEdited()
        reload()
    }

    fun deletePillowOp(id: Long) {
        repo.deletePillowOp(id)
        noteEdited()
        reload()
    }

    fun addRecurring(articleId: Long, name: String, amountK: Long, period: RecurringPeriod, everyN: Long, startDate: LocalDate, note: String) {
        repo.insertRecurringRule(articleId, name, amountK, period, everyN, startDate, note)
        noteEdited()
        reload()
    }

    fun updateRecurring(rule: RecurringRule, articleId: Long, name: String, amountK: Long, period: RecurringPeriod, everyN: Long, startDate: LocalDate, note: String) {
        repo.updateRecurringRule(rule.copy(articleId = articleId, name = name, amountK = amountK, period = period, everyN = everyN, startDate = startDate, note = note))
        noteEdited()
        reload()
    }

    fun deleteRecurring(id: Long) {
        repo.deleteRecurringRule(id)
        noteEdited()
        reload()
    }

    fun ruleDates(rule: RecurringRule, from: LocalDate, to: LocalDate): List<LocalDate> {
        val out = mutableListOf<LocalDate>()
        var d = rule.startDate
        var guard = 0
        while (d <= to && guard < 10000) {
            if (d >= from) out.add(d)
            d = when (rule.period) {
                RecurringPeriod.DAILY -> d.plus(rule.everyN.toInt(), DateTimeUnit.DAY)
                RecurringPeriod.WEEKLY -> d.plus(rule.everyN.toInt(), DateTimeUnit.WEEK)
                RecurringPeriod.BIWEEKLY -> d.plus(2 * rule.everyN.toInt(), DateTimeUnit.WEEK)
                RecurringPeriod.MONTHLY, RecurringPeriod.N_MONTHS -> d.plus(rule.everyN.toInt(), DateTimeUnit.MONTH)
                RecurringPeriod.YEARLY -> d.plus(rule.everyN.toInt(), DateTimeUnit.YEAR)
            }
            guard++
        }
        return out
    }

    private fun computeProposals(): List<Pair<RecurringRule, LocalDate>> {
        val today = today()
        val horizonEnd = entries.maxOfOrNull { it.entry.date } ?: today
        val from = maxOf(today, entries.minOfOrNull { it.entry.date } ?: today)
        val existingKeys = entries.map { it.entry.date.toString() + "|" + it.articleName.trim().lowercase() }.toSet()
        return recurring.flatMap { rule ->
            ruleDates(rule, from, horizonEnd)
                .filter { (it.toString() + "|" + rule.articleName.trim().lowercase()) !in existingKeys }
                .map { rule to it }
        }
    }

    fun confirmProposal(rule: RecurringRule, date: LocalDate) {
        addEntry(date, rule.name, rule.articleId, rule.amountK, null, rule.note, "")
    }

    fun whatIf(date: LocalDate, deltaK: Long) = FinanceEngine.whatIf(startK, entryList, date, deltaK)

    fun exportCsvBytes(): ByteArray = ExportService.buildCsv(startK, entries).toByteArray(Charsets.UTF_8)

    fun exportXlsxBytes(): ByteArray = ExportService.buildXlsx(settings, entries)

    fun exportCsvText(): String = ExportService.buildCsv(startK, entries)

    fun shareDb() {
        val path = platform.currentDbPath()
        platform.shareBytes(PlatformFiles.readBytes(path), "finhorizons.sqlite", "application/x-sqlite3")
    }

    fun backupNow() {
        performBackup()
    }

    suspend fun importDatabase(bytes: ByteArray): String {
        if (!DatabaseOpener.isSqliteFile(bytes.copyOfRange(0, minOf(100, bytes.size)))) {
            return if (platform.importEncryptedDb(bytes)) "import_db_done" else "import_db_encrypted_bad"
        }
        val path = platform.currentDbPath()
        platform.closeDatabase()
        DatabaseOpener.backup(path, platform.defaultBackupDir())
        PlatformFiles.writeBytesAtomic(path, bytes)
        replaceRepo(platform.reopenDatabase())
        platform.syncEncryptionState()
        noteEdited()
        return "import_db_done"
    }

    fun applyImport(items: List<Pair<ImportItem, ImportAction>>, replaceAll: Boolean): Triple<Int, Int, Int> {
        val result = ImportApply.apply(repo, items, replaceAll)
        reload()
        noteEdited()
        return result
    }

    fun money(k: Long): String = Money.formatRu(k) + " ₽"



    fun monthLabel(monthKey: String): String {
        val parts = monthKey.split("-")
        return RuFormats.monthLabel(LocalDate(parts[0].toInt(), parts[1].toInt(), 1))
    }
}

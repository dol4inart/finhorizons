package dev.finhorizons.ui.viewmodel

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import dev.finhorizons.core.db.DatabaseOpener
import dev.finhorizons.core.db.PlatformFiles
import dev.finhorizons.core.finance.FinanceEngine
import dev.finhorizons.core.finance.MonthSummary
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
    var sandbox by mutableStateOf<List<EntryView>>(emptyList())
    var baseMonths by mutableStateOf<List<MonthSummary>>(emptyList())
    var analysisMonths by mutableStateOf<List<MonthSummary>>(emptyList())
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
    var securityLockTimeout by mutableStateOf(0)
    var onboardingDone by mutableStateOf(true)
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

    fun refreshSecurity() {
        securityPinSet = !repo.meta("security_pin_hash").isNullOrBlank()
        securityBiometric = repo.meta("security_biometric") == "1"
        securityLockTimeout = repo.meta("security_lock_timeout")?.toIntOrNull() ?: 0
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

    private var backgroundedAtMs: Long = 0L

    @OptIn(kotlin.time.ExperimentalTime::class)
    private fun nowMillis(): Long =
        kotlin.time.Clock.System.now().toEpochMilliseconds()

    fun lockTimeoutSeconds(): Int = securityLockTimeout

    fun setLockTimeout(seconds: Int) {
        repo.setMeta("security_lock_timeout", seconds.toString())
        securityLockTimeout = seconds
    }

    fun noteBackground() {
        backgroundedAtMs = nowMillis()
    }

    fun onAppResume() {
        val timeout = lockTimeoutSeconds()
        if (securityPinSet && unlocked && timeout >= 0 &&
            nowMillis() - backgroundedAtMs > timeout * 1000L
        ) {
            unlocked = false
        }
    }

    fun reloadIfUnlocked() {
        if (!unlocked) return
        reload()
    }

    private fun extendMonths(list: List<MonthSummary>): List<MonthSummary> {
        val end = settings.horizonEnd ?: return list
        if (list.isEmpty()) return list
        val result = list.toMutableList()
        val last = result.last()
        val parts = last.month.split("-")
        var y = parts[0].toInt()
        var m = parts[1].toInt()
        var endPlan = last.endPlanK
        var endEff = last.endEffK
        while (true) {
            m += 1
            if (m == 13) { m = 1; y += 1 }
            val key = "%04d-%02d".format(y, m)
            if (kotlinx.datetime.LocalDate(y, m, 1) > end) break
            result += MonthSummary(key, 0, 0, 0, 0, endPlan, endEff, null, null)
        }
        return result
    }

    fun setHorizonEnd(date: kotlinx.datetime.LocalDate?) {
        saveSettings(settings.copy(horizonEnd = date))
        reload()
    }

    fun horizonReached(): Boolean {
        val end = settings.horizonEnd ?: return false
        return today() >= end
    }

    fun extendHorizon(months: Int) {
        val base = maxOf(
            today(),
            settings.horizonEnd ?: today(),
            entries.maxOfOrNull { it.entry.date } ?: today(),
        )
        saveSettings(settings.copy(horizonEnd = base.plus(months.toLong(), DateTimeUnit.MONTH)))
        reload()
    }

    fun completeOnboarding() {
        repo.setMeta("onboarding_done", "1")
        onboardingDone = true
    }

    fun seedBasicArticles() {
        val defaults = listOf(
            "Зарплата" to ArticleKind.INCOME,
            "Прочие доходы" to ArticleKind.INCOME,
            "Продукты" to ArticleKind.EXPENSE,
            "Транспорт" to ArticleKind.EXPENSE,
            "Жильё" to ArticleKind.EXPENSE,
            "Связь" to ArticleKind.EXPENSE,
            "Развлечения" to ArticleKind.EXPENSE,
            "Здоровье" to ArticleKind.EXPENSE,
            "Прочие расходы" to ArticleKind.EXPENSE,
        )
        defaults.forEach { (name, kind) ->
            repo.ensureArticle(name, if (kind == ArticleKind.INCOME) 1L else -1L)
        }
        reload()
    }

    fun addSandboxEntry(date: kotlinx.datetime.LocalDate, name: String, articleId: Long, amountK: Long, factK: Long?, note: String, group: String) {
        repo.insertSandboxEntry(date, name, articleId, amountK, factK, note, group, repo.sandboxNextSort(date))
        dev.finhorizons.ui.AppLog.add("sandbox entry added: $date \"$name\"")
        reload()
    }

    fun updateSandboxEntry(entry: Entry, name: String, articleId: Long, amountK: Long, factK: Long?, note: String, group: String, date: kotlinx.datetime.LocalDate) {
        repo.updateSandboxEntry(kotlin.math.abs(entry.id), date, name, articleId, amountK, factK, note, group, entry.sortOrder)
        reload()
    }

    fun deleteSandboxEntry(id: Long) {
        repo.deleteSandboxEntry(kotlin.math.abs(id))
        reload()
    }

    fun clearSandbox() {
        dev.finhorizons.ui.AppLog.add("sandbox cleared")
        repo.clearSandbox()
        reload()
    }

    var pendingUpdate by mutableStateOf<dev.finhorizons.ui.UpdateInfo?>(null)

    /** Download progress of the pending update APK, -1 = not downloading. */
    var updateProgress by mutableStateOf(-1)

    fun startUpdateDownload() {
        val info = pendingUpdate ?: return
        updateProgress = 0
        dev.finhorizons.ui.AppLog.add("update download start: v${info.version}")
        platform.installUpdate(
            info,
            onProgress = { updateProgress = it },
            onError = {
                updateProgress = -1
                dev.finhorizons.ui.AppLog.add("update download error: $it")
            },
        )
    }

    /**
     * Applies universal xlsx import rows. Article kinds are resolved from existing entries;
     * when an article name is used with both kinds, two articles are created ("<name> (доход)" / "<name> (расход)").
     * unknownKinds: user answers for articles with no existing operations (name -> isIncome).
     */
    fun applyUniversalImport(rows: List<dev.finhorizons.core.io.UniversalRow>, unknownKinds: Map<String, Boolean>): Int {
        val existing = repo.entries()
        val kindByName = existing.groupBy { it.articleName.trim().lowercase() }
            .mapValues { (_, views) ->
                val kinds = views.map { it.articleKind }.toSet()
                when {
                    kinds.size == 1 -> kinds.first()
                    else -> null
                }
            }
        // resolve article id per (name, isIncome)
        fun articleId(name: String, isIncome: Boolean): Long {
            val key = name.trim().lowercase()
            val existingKind = kindByName[key]
            return if (existingKind != null && (existingKind == ArticleKind.INCOME) == isIncome) {
                repo.ensureArticle(name, if (isIncome) 1L else -1L)
            } else if (existingKind != null) {
                // opposite kind of an existing article: separate suffixed article
                val suffixed = "$name ${if (isIncome) "(доход)" else "(расход)"}"
                repo.ensureArticle(suffixed, if (isIncome) 1L else -1L)
            } else {
                repo.ensureArticle(name, if (isIncome) 1L else -1L)
            }
        }

        dev.finhorizons.ui.AppLog.add("universal import: applying ${rows.count { !it.skipped }} rows")
        var added = 0
        rows.filter { !it.skipped }.forEach { row ->
            val key = row.article.trim().lowercase()
            val existingKind = kindByName[key]
            val isIncome = when {
                existingKind != null -> existingKind == ArticleKind.INCOME
                unknownKinds.containsKey(key) -> unknownKinds.getValue(key)
                else -> (row.planK ?: row.factK ?: 0L) >= 0
            }
            val aid = articleId(row.article.ifBlank { "Прочие" }, isIncome)
            val sign = if (isIncome) 1L else -1L
            val planK = row.planK?.let { sign * kotlin.math.abs(it) } ?: 0L
            val factK = row.factK?.let { sign * kotlin.math.abs(it) }
            val d = row.date!!
            repo.insertEntry(d, row.name, aid, planK, factK, row.note, "", repo.nextSortOrder(d))
            added++
        }
        reload()
        return added
    }

    suspend fun checkForUpdates(manual: Boolean): Boolean {
        val info = platform.fetchLatestUpdate()
        if (info != null) pendingUpdate = info
        if (manual && info == null) return false
        return info != null
    }

    fun archiveHorizon(): Boolean {
        val end = settings.horizonEnd ?: return false
        val exported = platform.writeArchiveFiles(exportXlsxBytes())
        if (!exported) return false
        val balance = startK + entries.toList().filter { it.entry.date <= end }
            .sumOf { FinanceEngine.effectiveK(it.entry) }
        repo.clearEntries()
        saveSettings(
            settings.copy(
                startBalanceK = balance,
                periodStart = end,
                horizonEnd = end.plus(6, DateTimeUnit.MONTH),
            ),
        )
        reload()
        return true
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
        onboardingDone = repo.meta("onboarding_done") == "1"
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
        months = extendMonths(months)
        baseMonths = months
        // Sandbox ids are mirrored as negatives so they can never collide with real entry ids
        // (sandbox_entries and entries have independent autoincrement starting from 1).
        sandbox = repo.sandboxEntries().map { it.copy(entry = it.entry.copy(id = -it.entry.id)) }
        analysisMonths = extendMonths(FinanceEngine.monthSummaries(startK, entryList + sandbox.map { it.entry }))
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
        dev.finhorizons.ui.AppLog.add("entry added: $date \"$name\" ${Money.formatRu(amountK)}")
        noteEdited()
        reload()
    }

    fun updateEntry(entry: Entry, name: String, articleId: Long, amountK: Long, factK: Long?, note: String, group: String, date: LocalDate) {
        repo.updateEntry(entry.copy(name = name, articleId = articleId, amountK = amountK, factK = factK, note = note, group = group, date = date))
        noteEdited()
        reload()
    }

    fun restoreEntry(uuid: String) {
        repo.restoreEntry(uuid)
        noteEdited()
        reload()
    }

    fun deleteEntry(id: Long) {
        dev.finhorizons.ui.AppLog.add("entry deleted: id=$id")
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
        val horizonEnd = settings.horizonEnd ?: entries.maxOfOrNull { it.entry.date } ?: today
        val from = maxOf(today, entries.minOfOrNull { it.entry.date } ?: today)
        val existingKeys = entries.map { it.entry.date.toString() + "|" + it.articleName.trim().lowercase() }.toSet()
        return recurring.flatMap { rule ->
            ruleDates(rule, from, horizonEnd)
                .filter { (it.toString() + "|" + rule.articleName.trim().lowercase()) !in existingKeys }
                .map { rule to it }
        }
    }

    fun confirmProposal(rule: RecurringRule, date: LocalDate) {
        // Apply the article kind sign so expense rules create negative entries
        val signed = if (rule.articleKind == dev.finhorizons.core.model.ArticleKind.EXPENSE) {
            -kotlin.math.abs(rule.amountK)
        } else {
            kotlin.math.abs(rule.amountK)
        }
        addEntry(date, rule.name, rule.articleId, signed, null, rule.note, "")
    }

    fun whatIf(date: LocalDate, deltaK: Long) = FinanceEngine.whatIf(startK, entryList, date, deltaK)

    fun exportCsvBytes(): ByteArray = exportCsvText().toByteArray(Charsets.UTF_8)

    fun exportXlsxBytes(): ByteArray = ExportService.buildXlsx(settings, entries)

    fun exportCsvText(): String = ExportService.buildCsv(startK, entries, repo)

    fun shareDb() {
        val path = platform.currentDbPath()
        platform.shareBytes(PlatformFiles.readBytes(path), "finhorizons.sqlite", "application/x-sqlite3")
    }

    fun backupNow() {
        performBackup()
    }

    suspend fun importDatabase(bytes: ByteArray): Boolean {
        if (!DatabaseOpener.isSqliteFile(bytes.copyOfRange(0, minOf(100, bytes.size)))) return false
        val path = platform.currentDbPath()
        platform.closeDatabase()
        DatabaseOpener.backup(path, platform.defaultBackupDir())
        PlatformFiles.writeBytesAtomic(path, bytes)
        replaceRepo(platform.reopenDatabase())
        noteEdited()
        return true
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

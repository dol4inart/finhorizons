package dev.finhorizons.ui.flow

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.PlaylistAddCheck
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import dev.finhorizons.core.finance.RuFormats
import dev.finhorizons.core.model.ArticleKind
import dev.finhorizons.core.model.EntryView
import dev.finhorizons.core.model.Money
import dev.finhorizons.ui.components.FhAlertDialog
import dev.finhorizons.ui.components.FhDateField
import dev.finhorizons.ui.components.FhCard
import dev.finhorizons.ui.components.FhSectionHeader
import dev.finhorizons.ui.strings.Strings
import dev.finhorizons.ui.viewmodel.AppViewModel
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import kotlinx.datetime.LocalDate
import kotlinx.datetime.minus
import kotlinx.datetime.plus

enum class PeriodFilter(val raw: String) {
    ALL("all"), MONTH("month"), WEEK("week");

    companion object {
        fun fromRaw(v: String): PeriodFilter = values().firstOrNull { it.raw == v } ?: ALL
    }
}

enum class ViewMode(val raw: String) {
    DAYS("days"), ARTICLES("articles");

    companion object {
        fun fromRaw(v: String): ViewMode = values().firstOrNull { it.raw == v } ?: DAYS
    }
}

private val factColor = Color(0xFFFFA07A)
private val temporalColor = Color(0xFFFFF6C9)
private val criticalColor = Color(0xFFB00020)
private val darkTextOnPalette = Color(0xFF202020)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FlowScreen(
    vm: AppViewModel,
    snackbarHostState: SnackbarHostState,
    scope: CoroutineScope,
    modifier: Modifier = Modifier,
) {
    var filter by remember { mutableStateOf(PeriodFilter.fromRaw(vm.settings.flowFilter)) }
    var viewMode by remember { mutableStateOf(ViewMode.fromRaw(vm.settings.flowView)) }
    fun setFilter(f: PeriodFilter) {
        filter = f
        vm.saveSettings(vm.settings.copy(flowFilter = f.raw))
    }
    fun setViewMode(v: ViewMode) {
        viewMode = v
        vm.saveSettings(vm.settings.copy(flowView = v.raw))
    }
    var editor by remember { mutableStateOf<EntryEditorState?>(null) }
    var factFor by remember { mutableStateOf<EntryView?>(null) }
    var whatIfOpen by remember { mutableStateOf(false) }
    var proposalsVisible by remember(vm.settings.horizonEnd) { mutableStateOf(true) }

    val today = vm.today()
    val entriesSnapshot = vm.entries.toList()
    val filtered = remember(entriesSnapshot, filter) { entriesSnapshot.filter { view ->
        when (filter) {
            PeriodFilter.ALL -> true
            PeriodFilter.MONTH -> RuFormats.monthKey(view.entry.date) == RuFormats.monthKey(today)
            PeriodFilter.WEEK -> {
                val dow = view.entry.date.dayOfWeek.ordinal
                val weekStart = today.minus(dow, kotlinx.datetime.DateTimeUnit.DAY)
                view.entry.date >= weekStart && view.entry.date <= weekStart.plus(6, kotlinx.datetime.DateTimeUnit.DAY)
            }
        }
    } }
    val balances = vm.balanceByEntryId
    val proposals = vm.proposals

    Column(modifier.fillMaxSize()) {
        Row(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            var filterMenu by remember { mutableStateOf(false) }
            TextButton(onClick = { filterMenu = true }) {
                Text(
                    when (filter) {
                        PeriodFilter.ALL -> Strings.t("all_horizon")
                        PeriodFilter.MONTH -> Strings.t("current_month")
                        PeriodFilter.WEEK -> Strings.t("current_week")
                    },
                )
            }
            androidx.compose.material3.DropdownMenu(expanded = filterMenu, onDismissRequest = { filterMenu = false }) {
                DropdownMenuItem(text = { Text(Strings.t("all_horizon")) }, onClick = { setFilter(PeriodFilter.ALL); filterMenu = false })
                DropdownMenuItem(text = { Text(Strings.t("current_month")) }, onClick = { setFilter(PeriodFilter.MONTH); filterMenu = false })
                DropdownMenuItem(text = { Text(Strings.t("current_week")) }, onClick = { setFilter(PeriodFilter.WEEK); filterMenu = false })
            }
            TextButton(onClick = { setViewMode(if (viewMode == ViewMode.DAYS) ViewMode.ARTICLES else ViewMode.DAYS) }) {
                Text(if (viewMode == ViewMode.DAYS) Strings.t("by_days") else Strings.t("by_articles"))
            }
            IconButton(onClick = { whatIfOpen = true }) {
                Icon(Icons.Default.PlaylistAddCheck, contentDescription = Strings.t("what_if"))
            }
        }
        Box(Modifier.weight(1f)) {
            if (viewMode == ViewMode.DAYS) {
                DaysView(
                    vm = vm,
                    entries = filtered,
                    balances = balances,
                    proposals = proposals,
                    proposalsVisible = proposalsVisible,
                    onHideProposals = { proposalsVisible = false },
                    onAddForDate = { date -> editor = EntryEditorState(date = date) },
                    onEntryClick = { view -> editor = EntryEditorState(entry = view) },
                    onFactClick = { view -> factFor = view },
                    onDelete = { view ->
                        vm.deleteEntry(view.entry.id)
                        scope.launch {
                            val res = snackbarHostState.showSnackbar(
                                Strings.t("deleted"),
                                actionLabel = Strings.t("undo"),
                                withDismissAction = true,
                                duration = SnackbarDuration.Long,
                            )
                            if (res == SnackbarResult.ActionPerformed) {
                                vm.addEntry(view.entry.date, view.entry.name, view.entry.articleId, view.entry.amountK, view.entry.factK, view.entry.note, view.entry.group)
                            }
                        }
                    },
                )
            } else {
                ArticlesView(vm = vm, entries = filtered)
            }
            FloatingActionButton(
                onClick = { editor = EntryEditorState(date = vm.today()) },
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(16.dp),
            ) {
                Icon(Icons.Default.Add, contentDescription = Strings.t("add_entry"))
            }
        }
    }

    editor?.let { st ->
        EntryEditorDialog(vm = vm, state = st, onDismiss = { editor = null }, onSave = { editor = null })
    }
    factFor?.let { view -> FactDialog(vm = vm, view = view, onDismiss = { factFor = null }) }
    if (whatIfOpen) WhatIfDialog(vm = vm, onDismiss = { whatIfOpen = false })
}

@Composable
private fun DaysView(
    vm: AppViewModel,
    entries: List<EntryView>,
    balances: Map<Long, Pair<Long, Long>>,
    proposals: List<Pair<dev.finhorizons.core.model.RecurringRule, LocalDate>>,
    proposalsVisible: Boolean,
    onHideProposals: () -> Unit,
    onAddForDate: (LocalDate) -> Unit,
    onEntryClick: (EntryView) -> Unit,
    onFactClick: (EntryView) -> Unit,
    onDelete: (EntryView) -> Unit,
) {
    val byMonth = remember(entries) { entries.groupBy { RuFormats.monthKey(it.entry.date) }.toSortedMap() }
    val byMonthDay = remember(byMonth) { byMonth.mapValues { (_, me) -> me.groupBy { it.entry.date }.toSortedMap() } }
    val months = remember(vm.months) { vm.months.associateBy { it.month } }
    val listState = rememberLazyListState()
    val today = vm.today()
    LaunchedEffect(Unit) {
        var index = if (proposals.isNotEmpty() && proposalsVisible) 1 else 0
        var target = -1
        outer@ for ((_, dayMap) in byMonthDay) {
            index++
            for ((date, dayEntries) in dayMap) {
                if (date >= today) {
                    target = index
                    break@outer
                }
                index += 1 + vm.checks.count { it.date == date } + dayEntries.size
            }
        }
        if (target == -1) target = index - 1
        if (target >= 0) listState.scrollToItem(target)
    }
    var showExtendDialog by remember { mutableStateOf(false) }
    var showArchiveDialog by remember { mutableStateOf(false) }
    var archiveMessage by remember { mutableStateOf<String?>(null) }
    if (showExtendDialog) HorizonExtendDialog(vm, onDismiss = { showExtendDialog = false })
    if (showArchiveDialog) HorizonArchiveDialog(
        vm,
        onDone = { msg -> archiveMessage = msg },
        onDismiss = { showArchiveDialog = false },
    )
    archiveMessage?.let { msg ->
        FhAlertDialog(
            onDismissRequest = { archiveMessage = null },
            title = { Text(Strings.t("horizon_archive_title")) },
            text = { Text(msg) },
            confirmButton = { TextButton(onClick = { archiveMessage = null }) { Text("OK") } },
        )
    }
    LazyColumn(Modifier.fillMaxSize(), state = listState) {
        if (vm.horizonReached()) {
            item(key = "horizon-edge") {
                val cs = MaterialTheme.colorScheme
                FhCard(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
                    color = cs.tertiaryContainer,
                    contentPadding = PaddingValues(12.dp),
                ) {
                    Text(Strings.t("horizon_reached_title"), color = cs.onTertiaryContainer, style = MaterialTheme.typography.titleSmall)
                    Text(Strings.t("horizon_reached_text"), color = cs.onTertiaryContainer, style = MaterialTheme.typography.bodySmall)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth().padding(top = 6.dp)) {
                        FilledTonalButton(onClick = { showExtendDialog = true }, modifier = Modifier.weight(1f)) {
                            Text(Strings.t("horizon_continue"))
                        }
                        OutlinedButton(onClick = { showArchiveDialog = true }, modifier = Modifier.weight(1f)) {
                            Text(Strings.t("horizon_archive"))
                        }
                    }
                }
            }
        }
        if (proposals.isNotEmpty() && proposalsVisible) {
            item(key = "proposals") {
                val cs = MaterialTheme.colorScheme
                FhCard(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
                    color = cs.secondaryContainer,
                    contentPadding = PaddingValues(12.dp),
                ) {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            "${Strings.t("proposals_title")}: ${proposals.size}",
                            Modifier.weight(1f),
                            color = cs.onSecondaryContainer,
                            style = MaterialTheme.typography.titleSmall,
                        )
                        TextButton(onClick = onHideProposals) { Text(Strings.t("hide"), color = cs.onSecondaryContainer) }
                    }
                    androidx.compose.material3.FilledTonalButton(
                        onClick = { proposals.forEach { (rule, date) -> vm.confirmProposal(rule, date) } },
                        modifier = Modifier.fillMaxWidth().padding(top = 2.dp),
                    ) {
                        Text(Strings.t("confirm_all"))
                    }
                    proposals.take(10).forEach { (rule, date) ->
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                "${RuFormats.formatDate(date)} — ${rule.name} ${vm.money(rule.amountK)}",
                                Modifier.weight(1f),
                                color = cs.onSecondaryContainer,
                                style = MaterialTheme.typography.bodySmall,
                            )
                            TextButton(onClick = { vm.confirmProposal(rule, date) }) { Text(Strings.t("confirm"), color = cs.onSecondaryContainer) }
                        }
                    }
                }
            }
        }
        byMonthDay.forEach { (monthKey, dayMap) ->
            item(key = "m-$monthKey") {
                val summary = months[monthKey]
                val cs = MaterialTheme.colorScheme
                Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
                    FhSectionHeader(vm.monthLabel(monthKey))
                    if (summary != null) {
                        val (fInc, fExp) = vm.monthFactSums[monthKey] ?: (0L to 0L)
                        Text(
                            "${Strings.t("month_income")}: ${vm.money(summary.incomePlanK)} / ${vm.money(fInc)} · ${Strings.t("month_expense")}: ${vm.money(summary.expensePlanK)} / ${vm.money(fExp)} · ${Strings.t("month_end")}: ${vm.money(summary.endEffK)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = cs.onSurfaceVariant,
                            modifier = Modifier.padding(start = 4.dp, bottom = 2.dp),
                        )
                        val bottom = summary.bottomEff
                        if (bottom != null) {
                            Text(
                                "${Strings.t("bottom")}: ${vm.money(bottom.valueK)} (${RuFormats.formatDate(bottom.date)} — ${bottom.cause})",
                                style = MaterialTheme.typography.bodySmall,
                                color = if (bottom.valueK < 0) cs.error else cs.onSurfaceVariant,
                                modifier = Modifier.padding(start = 4.dp, bottom = 4.dp),
                            )
                        }
                    }
                }
            }
            dayMap.forEach { (date, dayEntries) ->
                val dayChecks = vm.checks.filter { it.date == date }
                item(key = "d-$date") {
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .background(MaterialTheme.colorScheme.surfaceVariant)
                            .padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text("${RuFormats.formatDate(date)}, ${RuFormats.dayName(date)}", style = MaterialTheme.typography.titleSmall)
                        Spacer(Modifier.width(8.dp))
                        IconButton(onClick = { onAddForDate(date) }) {
                            Icon(Icons.Default.Add, contentDescription = Strings.t("add_entry"))
                        }
                    }
                }
                dayChecks.forEach { check ->
                    item(key = "c-${check.id}") {
                        val cs = MaterialTheme.colorScheme
                        Text(
                            "★ ${check.title}${if (check.note.isNotEmpty()) " — ${check.note}" else ""} (${RuFormats.formatDate(check.date)})",
                            Modifier
                                .fillMaxWidth()
                                .background(cs.tertiaryContainer)
                                .padding(horizontal = 8.dp, vertical = 4.dp),
                            style = MaterialTheme.typography.bodySmall,
                            color = cs.onTertiaryContainer,
                        )
                    }
                }
                items(dayEntries, key = { "e-${it.entry.id}" }) { view ->
                    EntryRow(
                        vm = vm,
                        view = view,
                        balances = balances[view.entry.id],
                        onClick = { onEntryClick(view) },
                        onFactClick = { onFactClick(view) },
                        onDelete = { onDelete(view) },
                    )
                }
            }
        }
        if (entries.isEmpty()) {
            item { Text(Strings.t("empty"), Modifier.padding(16.dp)) }
        }
    }
}

@Composable
private fun EntryRow(
    vm: AppViewModel,
    view: EntryView,
    balances: Pair<Long, Long>?,
    onClick: () -> Unit,
    onFactClick: () -> Unit,
    onDelete: () -> Unit,
) {
    val e = view.entry
    val hasFact = e.factK != null
    val bg = when {
        hasFact && vm.settings.highlightFact -> factColor
        view.articleTemporal -> temporalColor
        else -> Color.Transparent
    }
    val textColor = if (bg != Color.Transparent) darkTextOnPalette else LocalContentColor.current
    var menu by remember { mutableStateOf(false) }
    Box(Modifier.fillMaxWidth().background(bg).clickable { menu = true }.padding(horizontal = 8.dp, vertical = 6.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Column(Modifier.weight(1f)) {
                Text(e.name, style = MaterialTheme.typography.bodyMedium, color = textColor)
                Text(
                        view.articleName,
                        style = MaterialTheme.typography.bodySmall,
                        color = if (view.articleCritical) criticalColor else if (bg != Color.Transparent) darkTextOnPalette.copy(alpha = 0.75f) else MaterialTheme.colorScheme.secondary,
                    )
                if (e.note.isNotEmpty()) Text(e.note, style = MaterialTheme.typography.bodySmall, color = textColor)
            }
            Column(horizontalAlignment = Alignment.End) {
                Text("${Strings.t("plan")}: ${vm.money(e.amountK)}  ${Strings.t("fact")}: ${if (hasFact) vm.money(e.factK!!) else "—"}", style = MaterialTheme.typography.bodySmall, color = textColor)
                if (balances != null) {
                    Text("${vm.money(balances.first)} / ${vm.money(balances.second)}", style = MaterialTheme.typography.bodySmall, color = textColor)
                }
            }
        }
        if (menu) {
            androidx.compose.material3.DropdownMenu(expanded = true, onDismissRequest = { menu = false }) {
                DropdownMenuItem(text = { Text(Strings.t("enter_fact")) }, onClick = { menu = false; onFactClick() })
                DropdownMenuItem(text = { Text(Strings.t("edit_entry")) }, onClick = { menu = false; onClick() })
                DropdownMenuItem(text = { Text(Strings.t("delete_entry")) }, onClick = { menu = false; onDelete() })
            }
        }
    }
}

@Composable
private fun ArticlesView(vm: AppViewModel, entries: List<EntryView>) {
    val byMonth = remember(entries) { entries.groupBy { RuFormats.monthKey(it.entry.date) }.toSortedMap() }
    val listState = rememberLazyListState()
    LaunchedEffect(Unit) {
        val currentMonth = RuFormats.monthKey(vm.today())
        var index = 0
        var target = -1
        outer@ for ((monthKey, monthEntries) in byMonth) {
            if (monthKey >= currentMonth) {
                target = index
                break@outer
            }
            index += 1 + monthEntries.groupBy { it.articleName }.size
        }
        if (target == -1) target = index - 1
        if (target >= 0) listState.scrollToItem(target)
    }
    LazyColumn(Modifier.fillMaxSize(), state = listState) {
        byMonth.forEach { (monthKey, monthEntries) ->
            item(key = "m-$monthKey") {
                FhSectionHeader(vm.monthLabel(monthKey), Modifier.padding(horizontal = 16.dp))
            }
            val byArticle = monthEntries.groupBy { it.articleName }.toSortedMap()
            byArticle.forEach { (article, list) ->
                item(key = "a-$monthKey-$article") {
                    val planSum = list.sumOf { it.entry.amountK }
                    val factSum = list.sumOf { it.entry.factK ?: 0L }
                    Text(
                        "$article — ${Strings.t("plan")}: ${vm.money(planSum)}, ${Strings.t("fact")}: ${vm.money(factSum)} (${list.size})",
                        Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surfaceVariant).padding(horizontal = 8.dp, vertical = 4.dp),
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
            }
        }
        if (entries.isEmpty()) item { Text(Strings.t("empty"), Modifier.padding(16.dp)) }
    }
}

data class EntryEditorState(
    val entry: EntryView? = null,
    val date: LocalDate = LocalDate(2000, 1, 1),
    val defaultArticleId: Long? = null,
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EntryEditorDialog(vm: AppViewModel, state: EntryEditorState, onDismiss: () -> Unit, onSave: () -> Unit, sandbox: Boolean = false) {
    val existing = state.entry
    var dateText by remember { mutableStateOf(if (existing != null) RuFormats.formatDate(existing.entry.date) else RuFormats.formatDate(state.date)) }
    var name by remember { mutableStateOf(existing?.entry?.name ?: "") }
    var articleExpanded by remember { mutableStateOf(false) }
    var selectedArticleId by remember {
        mutableStateOf(
            existing?.entry?.articleId
                ?: state.defaultArticleId
                ?: vm.articles.firstOrNull { it.kind == ArticleKind.EXPENSE }?.id
                ?: vm.articles.firstOrNull()?.id,
        )
    }
    var newArticle by remember { mutableStateOf("") }
    var useNewArticle by remember { mutableStateOf(false) }
    var planText by remember { mutableStateOf(existing?.let { Money.formatRu(it.entry.amountK) } ?: "") }
    var factText by remember { mutableStateOf(existing?.entry?.factK?.let { Money.formatRu(it) } ?: "") }
    var note by remember { mutableStateOf(existing?.entry?.note ?: "") }

    FhAlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (existing == null) Strings.t("add_entry") else Strings.t("edit_entry")) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                FhDateField(dateText, { dateText = it }, Strings.t("date"), Modifier.fillMaxWidth())
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text(Strings.t("name")) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                ExposedDropdownMenuBox(expanded = articleExpanded, onExpandedChange = { articleExpanded = it }) {
                    OutlinedTextField(
                        value = if (useNewArticle) newArticle else (vm.articles.firstOrNull { it.id == selectedArticleId }?.name ?: ""),
                        onValueChange = { if (useNewArticle) newArticle = it },
                        readOnly = !useNewArticle,
                        label = { Text(Strings.t("article")) },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = articleExpanded) },
                        modifier = Modifier.fillMaxWidth().menuAnchor(),
                    )
                    androidx.compose.material3.DropdownMenu(expanded = articleExpanded, onDismissRequest = { articleExpanded = false }) {
                        val expenses = vm.articles.filter { it.kind == ArticleKind.EXPENSE }
                        val incomes = vm.articles.filter { it.kind == ArticleKind.INCOME }
                        if (expenses.isNotEmpty()) {
                            DropdownMenuItem(
                                text = { Text(Strings.t("articles_expenses"), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant) },
                                onClick = {},
                                enabled = false,
                            )
                            expenses.forEach { a ->
                                DropdownMenuItem(text = { Text(a.name) }, onClick = { selectedArticleId = a.id; useNewArticle = false; articleExpanded = false })
                            }
                        }
                        if (incomes.isNotEmpty()) {
                            DropdownMenuItem(
                                text = { Text(Strings.t("articles_income"), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant) },
                                onClick = {},
                                enabled = false,
                            )
                            incomes.forEach { a ->
                                DropdownMenuItem(text = { Text(a.name) }, onClick = { selectedArticleId = a.id; useNewArticle = false; articleExpanded = false })
                            }
                        }
                        DropdownMenuItem(
                            text = { Text("+ ${Strings.t("new_article_name")}") },
                            onClick = { useNewArticle = true; articleExpanded = false },
                        )
                    }
                }
                OutlinedTextField(value = planText, onValueChange = { planText = it }, label = { Text("${Strings.t("plan")}, ₽") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = factText, onValueChange = { factText = it }, label = { Text("${Strings.t("fact")}, ₽ (${Strings.t("fact_zero_note")})") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = note, onValueChange = { note = it }, label = { Text(Strings.t("note")) }, modifier = Modifier.fillMaxWidth())
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val date = RuFormats.parseDate(dateText) ?: state.date
                val rawPlanK = Money.parseRu(planText) ?: 0L
                val rawFactK = Money.parseRu(factText)
                val article = if (useNewArticle) null else vm.articles.firstOrNull { it.id == selectedArticleId }
                val articleName = if (useNewArticle) newArticle else article?.name ?: ""
                val kind = article?.kind ?: ArticleKind.fromAmount(rawPlanK)
                val articleId = article?.id ?: run {
                    vm.addArticle(articleName, kind, temporal = false, critical = false)
                    vm.articles.first { it.name == articleName }.id
                }
                val sign = if (kind == ArticleKind.EXPENSE) -1L else 1L
                val planK = sign * kotlin.math.abs(rawPlanK)
                val factK = rawFactK?.let { sign * kotlin.math.abs(it) }
                val group = existing?.entry?.group ?: ""
                if (existing == null) {
                    if (sandbox) {
                        vm.addSandboxEntry(date, name, articleId, planK, factK, note, group)
                    } else {
                        vm.addEntry(date, name, articleId, planK, factK, note, group)
                    }
                } else {
                    if (sandbox) {
                        vm.updateSandboxEntry(existing.entry, name, articleId, planK, factK, note, group, date)
                    } else {
                        vm.updateEntry(existing.entry, name, articleId, planK, factK, note, group, date)
                    }
                }
                onSave()
            }) { Text(Strings.t("save")) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(Strings.t("cancel")) } },
    )
}

@Composable
private fun HorizonExtendDialog(vm: AppViewModel, onDismiss: () -> Unit) {
    var text by remember { mutableStateOf("") }
    FhAlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(Strings.t("horizon_extend_title")) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(Strings.t("horizon_extend_hint"))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(3, 6, 12).forEach { n ->
                        FilledTonalButton(onClick = {
                            vm.extendHorizon(n)
                            onDismiss()
                        }) { Text("+$n") }
                    }
                }
                FhDateField(text, { text = it }, Strings.t("date"), Modifier.fillMaxWidth())
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val date = RuFormats.parseDate(text)
                if (date != null) {
                    vm.setHorizonEnd(date)
                    onDismiss()
                }
            }) { Text(Strings.t("save")) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(Strings.t("cancel")) } },
    )
}

@Composable
private fun HorizonArchiveDialog(vm: AppViewModel, onDone: (String) -> Unit, onDismiss: () -> Unit) {
    FhAlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(Strings.t("horizon_archive_title")) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(Strings.t("horizon_archive_text"))
                if (!vm.platform.hasBackupFolder()) {
                    Text(Strings.t("horizon_archive_no_folder"), color = MaterialTheme.colorScheme.error)
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val ok = vm.archiveHorizon()
                onDismiss()
                onDone(if (ok) Strings.t("horizon_archived") else Strings.t("horizon_archive_no_folder"))
            }) { Text(Strings.t("horizon_archive_confirm")) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(Strings.t("cancel")) } },
    )
}

@Composable
fun FactDialog(vm: AppViewModel, view: EntryView, onDismiss: () -> Unit) {
    var factText by remember { mutableStateOf(view.entry.factK?.let { Money.formatRu(it) } ?: "") }
    FhAlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("${Strings.t("enter_fact")}: ${view.entry.name}") },
        text = {
            OutlinedTextField(
                value = factText,
                onValueChange = { factText = it },
                label = { Text("${Strings.t("fact")}, ₽ (${Strings.t("fact_zero_note")})") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
        },
        confirmButton = {
            TextButton(onClick = {
                val parsed = Money.parseRu(factText)
                val signed = if (view.articleKind == ArticleKind.INCOME) {
                    parsed?.let { kotlin.math.abs(it) }
                } else {
                    parsed?.let { -kotlin.math.abs(it) }
                }
                vm.setFact(view.entry.id, signed)
                onDismiss()
            }) { Text(Strings.t("save")) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(Strings.t("cancel")) } },
    )
}

@Composable
fun WhatIfDialog(vm: AppViewModel, onDismiss: () -> Unit) {
    var dateText by remember { mutableStateOf(RuFormats.formatDate(vm.today())) }
    var amountText by remember { mutableStateOf("") }
    var result by remember { mutableStateOf<dev.finhorizons.core.finance.WhatIfResult?>(null) }
    FhAlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(Strings.t("what_if")) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(Strings.t("what_if_hint"), style = MaterialTheme.typography.bodySmall)
                FhDateField(dateText, { dateText = it }, Strings.t("date"), Modifier.fillMaxWidth())
                OutlinedTextField(value = amountText, onValueChange = { amountText = it }, label = { Text("± ₽") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                TextButton(onClick = {
                    val d = RuFormats.parseDate(dateText) ?: vm.today()
                    val delta = Money.parseRu(amountText) ?: 0L
                    result = vm.whatIf(d, delta)
                }) { Text(Strings.t("apply")) }
                result?.let { r ->
                    Column {
                        val bp = r.bottomPlan
                        val be = r.bottomEff
                        val neg = Color(0xFFB00020)
                        if (bp != null) Text("${Strings.t("bottom")} ${Strings.t("plan")}: ${vm.money(bp.valueK)} (${RuFormats.formatDate(bp.date)})", color = if (bp.valueK < 0) neg else LocalContentColor.current)
                        if (be != null) Text("${Strings.t("bottom")} ${Strings.t("fact")}: ${vm.money(be.valueK)} (${RuFormats.formatDate(be.date)})", color = if (be.valueK < 0) neg else LocalContentColor.current)
                        r.months.forEach { m ->
                            Text("${vm.monthLabel(m.month)}: ${Strings.t("month_end")} ${vm.money(m.endPlanK)} / ${vm.money(m.endEffK)}", style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text(Strings.t("close")) } },
    )
}

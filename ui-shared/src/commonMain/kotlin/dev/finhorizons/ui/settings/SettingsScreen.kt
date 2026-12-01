package dev.finhorizons.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.ColorLens
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.GridOn
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Savings
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.TableView
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import dev.finhorizons.core.finance.RuFormats
import dev.finhorizons.core.model.Article
import dev.finhorizons.core.model.ArticleKind
import dev.finhorizons.core.model.CheckPoint
import dev.finhorizons.core.model.Money
import dev.finhorizons.core.model.RecurringPeriod
import dev.finhorizons.core.model.RecurringRule
import dev.finhorizons.ui.components.FhCard
import dev.finhorizons.ui.components.FhDivider
import dev.finhorizons.ui.components.FhSectionHeader
import dev.finhorizons.ui.components.FhSettingsRow
import dev.finhorizons.ui.strings.Strings
import dev.finhorizons.ui.viewmodel.AppViewModel
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    vm: AppViewModel,
    snackbarHostState: SnackbarHostState,
    scope: CoroutineScope,
    modifier: Modifier = Modifier,
) {
    var showStart by remember { mutableStateOf(false) }
    var showArticle by remember { mutableStateOf(false) }
    var editArticle by remember { mutableStateOf<Article?>(null) }
    var showCheck by remember { mutableStateOf(false) }
    var editCheck by remember { mutableStateOf<CheckPoint?>(null) }
    var showRule by remember { mutableStateOf(false) }
    var editRule by remember { mutableStateOf<RecurringRule?>(null) }
    var showPillow by remember { mutableStateOf(false) }

    LazyColumn(
        modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        item { FhSectionHeader(Strings.t("start")) }
        item {
            FhCard(contentPadding = PaddingValues(vertical = 4.dp)) {
                FhSettingsRow(
                    headline = "${Strings.t("start_balance")}: ${vm.money(vm.startK)}",
                    supporting = "${Strings.t("start_date")}: ${RuFormats.formatDate(vm.settings.periodStart)}",
                    icon = Icons.Default.PlayArrow,
                    onClick = { showStart = true },
                    trailing = { Chevron() },
                )
            }
        }
        item { FhSectionHeader(Strings.t("section_theme")) }
        item {
            FhCard(contentPadding = PaddingValues(vertical = 4.dp)) {
                listOf("light" to "theme_light", "dark" to "theme_dark", "auto" to "theme_auto").forEachIndexed { i, (value, key) ->
                    if (i > 0) FhDivider()
                    FhSettingsRow(
                        headline = Strings.t(key),
                        onClick = { vm.saveSettings(vm.settings.copy(theme = value)) },
                        trailing = { RadioButton(selected = vm.settings.theme == value, onClick = { vm.saveSettings(vm.settings.copy(theme = value)) }) },
                    )
                }
                FhDivider()
                FhSettingsRow(
                    headline = Strings.t("dynamic_color"),
                    icon = Icons.Default.ColorLens,
                    trailing = { Switch(checked = vm.settings.dynamicColor, onCheckedChange = { vm.saveSettings(vm.settings.copy(dynamicColor = it)) }) },
                )
            }
        }
        item { FhSectionHeader(Strings.t("section_flow_appearance")) }
        item {
            FhCard(contentPadding = PaddingValues(vertical = 4.dp)) {
                FhSettingsRow(
                    headline = Strings.t("highlight_fact"),
                    icon = Icons.Default.Visibility,
                    trailing = { Switch(checked = vm.settings.highlightFact, onCheckedChange = { vm.saveSettings(vm.settings.copy(highlightFact = it)) }) },
                )
                FhDivider()
                Text(
                    Strings.t("default_period"),
                    Modifier.padding(start = 16.dp, top = 6.dp),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                listOf("all" to "all_horizon", "month" to "current_month", "week" to "current_week").forEach { (value, key) ->
                    FhSettingsRow(
                        headline = Strings.t(key),
                        onClick = { vm.saveSettings(vm.settings.copy(flowFilter = value)) },
                        trailing = { RadioButton(selected = vm.settings.flowFilter == value, onClick = { vm.saveSettings(vm.settings.copy(flowFilter = value)) }) },
                    )
                }
                FhDivider()
                Text(
                    Strings.t("default_view"),
                    Modifier.padding(start = 16.dp, top = 6.dp),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                listOf("days" to "by_days", "articles" to "by_articles").forEach { (value, key) ->
                    FhSettingsRow(
                        headline = Strings.t(key),
                        onClick = { vm.saveSettings(vm.settings.copy(flowView = value)) },
                        trailing = { RadioButton(selected = vm.settings.flowView == value, onClick = { vm.saveSettings(vm.settings.copy(flowView = value)) }) },
                    )
                }
            }
        }
        item { FhSectionHeader(Strings.t("language")) }
        item {
            FhCard(contentPadding = PaddingValues(vertical = 4.dp)) {
                FhSettingsRow(
                    headline = "Русский",
                    icon = Icons.Default.Language,
                    onClick = { Strings.lang = "ru" },
                    trailing = { RadioButton(selected = Strings.lang == "ru", onClick = { Strings.lang = "ru" }) },
                )
                FhDivider()
                FhSettingsRow(
                    headline = "English",
                    onClick = { Strings.lang = "en" },
                    trailing = { RadioButton(selected = Strings.lang == "en", onClick = { Strings.lang = "en" }) },
                )
            }
        }
        item { FhSectionHeader(Strings.t("articles")) }
        item {
            FhCard(contentPadding = PaddingValues(vertical = 4.dp)) {
                FhSettingsRow(
                    headline = Strings.t("add_article"),
                    icon = Icons.Default.Add,
                    onClick = { showArticle = true },
                    trailing = { Chevron() },
                )
                val grouped = listOf(
                    "articles_expenses" to vm.articles.filter { it.kind == ArticleKind.EXPENSE },
                    "articles_income" to vm.articles.filter { it.kind == ArticleKind.INCOME },
                ).filter { it.second.isNotEmpty() }
                grouped.forEach { (labelKey, arts) ->
                    FhDivider()
                    Text(
                        Strings.t(labelKey),
                        Modifier.padding(start = 16.dp, top = 6.dp),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    arts.forEach { a ->
                        FhDivider()
                        FhSettingsRow(
                            headline = a.name,
                            supporting = "${if (a.temporal) "${Strings.t("temporal")}, " else ""}${if (a.critical) Strings.t("critical") else ""}" +
                                if (vm.articleEntryCount(a.id) > 0L) " · ${vm.articleEntryCount(a.id)}" else "",
                            trailing = {
                                Row {
                                    IconButton(onClick = { editArticle = a }) { Icon(Icons.Default.Edit, contentDescription = Strings.t("edit_entry")) }
                                    IconButton(onClick = {
                                        if (!vm.deleteArticle(a.id)) {
                                            scope.launch { snackbarHostState.showSnackbar(Strings.t("article_in_use")) }
                                        }
                                    }) { Icon(Icons.Default.Delete, contentDescription = Strings.t("delete")) }
                                }
                            },
                        )
                    }
                }
            }
        }
        item { FhSectionHeader(Strings.t("export")) }
        item {
            FhCard(contentPadding = PaddingValues(vertical = 4.dp)) {
                FhSettingsRow(
                    headline = Strings.t("export_csv"),
                    icon = Icons.Default.TableView,
                    onClick = { vm.platform.shareBytes(vm.exportCsvBytes(), "money_plan.csv", "text/csv") },
                    trailing = { Chevron() },
                )
                FhDivider()
                FhSettingsRow(
                    headline = Strings.t("export_xlsx"),
                    icon = Icons.Default.GridOn,
                    onClick = { vm.platform.shareBytes(vm.exportXlsxBytes(), "money_plan.xlsx", "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet") },
                    trailing = { Chevron() },
                )
                FhDivider()
                FhSettingsRow(
                    headline = Strings.t("share_db"),
                    icon = Icons.Default.Share,
                    onClick = { vm.shareDb() },
                    trailing = { Chevron() },
                )
                FhDivider()
                FhSettingsRow(
                    headline = Strings.t("import_db"),
                    icon = Icons.Default.FileDownload,
                    onClick = {
                        scope.launch {
                            val picked = vm.platform.pickBytes("*/*")
                            if (picked != null) {
                                val ok = vm.importDatabase(picked.second)
                                snackbarHostState.showSnackbar(Strings.t(if (ok) "import_db_done" else "import_db_bad"))
                            }
                        }
                    },
                    trailing = { Chevron() },
                )
                FhDivider()
                FhSettingsRow(
                    headline = Strings.t("backup_now"),
                    icon = Icons.Default.Save,
                    onClick = { vm.backupNow(); scope.launch { snackbarHostState.showSnackbar(Strings.t("backup_done")) } },
                    trailing = { Chevron() },
                )
            }
        }
        item { FhSectionHeader(Strings.t("pillow")) }
        item {
            FhCard(contentPadding = PaddingValues(vertical = 4.dp)) {
                FhSettingsRow(
                    headline = "${Strings.t("pillow_balance")}: ${vm.money(vm.pillowBalanceK())}",
                    supporting = "${Strings.t("pillow_start")}: ${vm.money(vm.pillowStartK())}",
                    icon = Icons.Default.Savings,
                    onClick = { showPillow = true },
                    trailing = { Chevron() },
                )
                Text(
                    Strings.t("pillow_hint"),
                    Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        item { FhSectionHeader(Strings.t("recurring")) }
        item {
            FhCard(contentPadding = PaddingValues(vertical = 4.dp)) {
                FhSettingsRow(
                    headline = Strings.t("add_rule"),
                    icon = Icons.Default.Repeat,
                    onClick = { showRule = true },
                    trailing = { Chevron() },
                )
                vm.recurring.forEach { r ->
                    FhDivider()
                    FhSettingsRow(
                        headline = r.name,
                        supporting = "${vm.money(r.amountK)}, ${r.period.raw} ×${r.everyN}, с ${RuFormats.formatDate(r.startDate)}",
                        trailing = {
                            Row {
                                IconButton(onClick = { editRule = r }) { Icon(Icons.Default.Edit, contentDescription = Strings.t("edit_entry")) }
                                IconButton(onClick = { vm.deleteRecurring(r.id) }) { Icon(Icons.Default.Delete, contentDescription = Strings.t("delete")) }
                            }
                        },
                    )
                }
            }
        }
        item { FhSectionHeader(Strings.t("checks")) }
        item {
            FhCard(contentPadding = PaddingValues(vertical = 4.dp)) {
                FhSettingsRow(
                    headline = Strings.t("add_check"),
                    icon = Icons.Default.Flag,
                    onClick = { showCheck = true },
                    trailing = { Chevron() },
                )
                vm.checks.forEach { c ->
                    FhDivider()
                    FhSettingsRow(
                        headline = "${RuFormats.formatDate(c.date)} — ${c.title}",
                        supporting = c.note.ifEmpty { null },
                        trailing = {
                            Row {
                                IconButton(onClick = { editCheck = c }) { Icon(Icons.Default.Edit, contentDescription = Strings.t("edit_entry")) }
                                IconButton(onClick = { vm.deleteCheck(c.id) }) { Icon(Icons.Default.Delete, contentDescription = Strings.t("delete")) }
                            }
                        },
                    )
                }
            }
        }
    }

    if (showStart) StartDialog(vm, onDismiss = { showStart = false })
    if (showArticle) ArticleDialog(vm, article = null, onDismiss = { showArticle = false })
    editArticle?.let { a -> ArticleDialog(vm, article = a, onDismiss = { editArticle = null }) }
    if (showCheck) CheckDialog(vm, check = null, onDismiss = { showCheck = false })
    editCheck?.let { c -> CheckDialog(vm, check = c, onDismiss = { editCheck = null }) }
    if (showRule) RuleDialog(vm, rule = null, onDismiss = { showRule = false })
    editRule?.let { r -> RuleDialog(vm, rule = r, onDismiss = { editRule = null }) }
    if (showPillow) PillowStartDialog(vm, onDismiss = { showPillow = false })
}

@Composable
private fun Chevron() {
    Icon(Icons.Default.ChevronRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
}

@Composable
private fun StartDialog(vm: AppViewModel, onDismiss: () -> Unit) {
    var balance by remember { mutableStateOf(Money.formatRu(vm.startK)) }
    var date by remember { mutableStateOf(RuFormats.formatDate(vm.settings.periodStart)) }
    var note by remember { mutableStateOf(vm.settings.startNote) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(Strings.t("start")) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(balance, { balance = it }, label = { Text("${Strings.t("start_balance")}, ₽") }, singleLine = true)
                OutlinedTextField(date, { date = it }, label = { Text(Strings.t("start_date")) }, singleLine = true)
                OutlinedTextField(note, { note = it }, label = { Text(Strings.t("start_note")) })
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val d = RuFormats.parseDate(date) ?: vm.settings.periodStart
                vm.saveSettings(vm.settings.copy(startBalanceK = Money.parseRu(balance) ?: vm.startK, periodStart = d, startNote = note))
                onDismiss()
            }) { Text(Strings.t("save")) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(Strings.t("cancel")) } },
    )
}

@Composable
private fun ArticleDialog(vm: AppViewModel, article: Article?, onDismiss: () -> Unit) {
    var name by remember { mutableStateOf(article?.name ?: "") }
    var kind by remember { mutableStateOf(article?.kind ?: ArticleKind.EXPENSE) }
    var temporal by remember { mutableStateOf(article?.temporal ?: false) }
    var critical by remember { mutableStateOf(article?.critical ?: false) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (article == null) Strings.t("add_article") else Strings.t("edit_entry")) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(name, { name = it }, label = { Text(Strings.t("name")) }, singleLine = true)
                Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                    RadioButton(selected = kind == ArticleKind.INCOME, onClick = { kind = ArticleKind.INCOME })
                    Text(Strings.t("income"))
                    RadioButton(selected = kind == ArticleKind.EXPENSE, onClick = { kind = ArticleKind.EXPENSE }, modifier = Modifier.padding(start = 16.dp))
                    Text(Strings.t("expense"))
                }
                Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                    Checkbox(temporal, { temporal = it })
                    Text(Strings.t("temporal"), Modifier.padding(start = 4.dp))
                }
                Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                    Checkbox(critical, { critical = it })
                    Text(Strings.t("critical"), Modifier.padding(start = 4.dp))
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                if (name.isNotBlank()) {
                    if (article == null) vm.addArticle(name.trim(), kind, temporal, critical)
                    else vm.updateArticle(article, name.trim(), kind, temporal, critical)
                }
                onDismiss()
            }) { Text(Strings.t("save")) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(Strings.t("cancel")) } },
    )
}

@Composable
private fun CheckDialog(vm: AppViewModel, check: CheckPoint?, onDismiss: () -> Unit) {
    var date by remember { mutableStateOf(RuFormats.formatDate(check?.date ?: vm.today())) }
    var title by remember { mutableStateOf(check?.title ?: "") }
    var note by remember { mutableStateOf(check?.note ?: "") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (check == null) Strings.t("add_check") else Strings.t("edit_entry")) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(date, { date = it }, label = { Text(Strings.t("date")) }, singleLine = true)
                OutlinedTextField(title, { title = it }, label = { Text(Strings.t("title")) }, singleLine = true)
                OutlinedTextField(note, { note = it }, label = { Text(Strings.t("note")) })
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val d = RuFormats.parseDate(date) ?: (check?.date ?: vm.today())
                if (title.isNotBlank()) {
                    if (check == null) vm.addCheck(d, title.trim(), note)
                    else vm.updateCheck(check, d, title.trim(), note)
                }
                onDismiss()
            }) { Text(Strings.t("save")) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(Strings.t("cancel")) } },
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun RuleDialog(vm: AppViewModel, rule: RecurringRule?, onDismiss: () -> Unit) {
    var articleExpanded by remember { mutableStateOf(false) }
    var article by remember { mutableStateOf(rule?.let { r -> vm.articles.firstOrNull { it.id == r.articleId }?.name } ?: vm.articles.firstOrNull()?.name ?: "") }
    var name by remember { mutableStateOf(rule?.name ?: "") }
    var amount by remember { mutableStateOf(rule?.let { Money.formatRu(it.amountK) } ?: "") }
    var periodExpanded by remember { mutableStateOf(false) }
    var period by remember { mutableStateOf(rule?.period ?: RecurringPeriod.MONTHLY) }
    var everyN by remember { mutableStateOf(rule?.everyN?.toString() ?: "1") }
    var start by remember { mutableStateOf(RuFormats.formatDate(rule?.startDate ?: vm.today())) }
    var note by remember { mutableStateOf(rule?.note ?: "") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (rule == null) Strings.t("add_rule") else Strings.t("edit_entry")) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                ExposedDropdownMenuBox(expanded = articleExpanded, onExpandedChange = { articleExpanded = it }) {
                    OutlinedTextField(article, {}, label = { Text(Strings.t("article")) }, trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(articleExpanded) }, modifier = Modifier.fillMaxWidth().menuAnchor(), readOnly = true)
                    androidx.compose.material3.DropdownMenu(expanded = articleExpanded, onDismissRequest = { articleExpanded = false }) {
                        vm.articles.forEach { a -> DropdownMenuItem(text = { Text(a.name) }, onClick = { article = a.name; articleExpanded = false }) }
                    }
                }
                OutlinedTextField(name, { name = it }, label = { Text(Strings.t("name")) }, singleLine = true)
                OutlinedTextField(amount, { amount = it }, label = { Text("${Strings.t("amount")}, ₽") }, singleLine = true)
                ExposedDropdownMenuBox(expanded = periodExpanded, onExpandedChange = { periodExpanded = it }) {
                    OutlinedTextField(period.raw, {}, label = { Text(Strings.t("period")) }, trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(periodExpanded) }, modifier = Modifier.fillMaxWidth().menuAnchor(), readOnly = true)
                    androidx.compose.material3.DropdownMenu(expanded = periodExpanded, onDismissRequest = { periodExpanded = false }) {
                        RecurringPeriod.values().forEach { p -> DropdownMenuItem(text = { Text(p.raw) }, onClick = { period = p; periodExpanded = false }) }
                    }
                }
                OutlinedTextField(everyN, { everyN = it }, label = { Text(Strings.t("every_n")) }, singleLine = true)
                OutlinedTextField(start, { start = it }, label = { Text(Strings.t("start_date")) }, singleLine = true)
                OutlinedTextField(note, { note = it }, label = { Text(Strings.t("note")) })
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val a = vm.articles.firstOrNull { it.name == article } ?: return@TextButton
                val d = RuFormats.parseDate(start) ?: (rule?.startDate ?: vm.today())
                val parsedAmount = Money.parseRu(amount) ?: 0L
                val parsedN = everyN.toLongOrNull() ?: 1L
                if (rule == null) vm.addRecurring(a.id, name.ifBlank { a.name }, parsedAmount, period, parsedN, d, note)
                else vm.updateRecurring(rule, a.id, name.ifBlank { a.name }, parsedAmount, period, parsedN, d, note)
                onDismiss()
            }) { Text(Strings.t("save")) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(Strings.t("cancel")) } },
    )
}

@Composable
private fun PillowStartDialog(vm: AppViewModel, onDismiss: () -> Unit) {
    var start by remember { mutableStateOf(Money.formatRu(vm.pillowStartK())) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(Strings.t("pillow")) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("${Strings.t("pillow_balance")}: ${vm.money(vm.pillowBalanceK())}")
                OutlinedTextField(start, { start = it }, label = { Text("${Strings.t("pillow_start")}, ₽") }, singleLine = true)
                Text(Strings.t("pillow_hint"), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                vm.pillowEntries.sortedByDescending { it.entry.date }.take(10).forEach { e ->
                    Text("${RuFormats.formatDate(e.entry.date)} ${vm.money(e.entry.factK ?: e.entry.amountK)} ${e.entry.note}", style = MaterialTheme.typography.bodySmall)
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                vm.setPillowStart(Money.parseRu(start) ?: vm.pillowStartK())
                onDismiss()
            }) { Text(Strings.t("save")) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(Strings.t("cancel")) } },
    )
}

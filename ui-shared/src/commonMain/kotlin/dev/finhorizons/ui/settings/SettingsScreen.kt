package dev.finhorizons.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import dev.finhorizons.core.finance.RuFormats
import dev.finhorizons.core.model.ArticleKind
import dev.finhorizons.core.model.Money
import dev.finhorizons.core.model.RecurringPeriod
import dev.finhorizons.ui.strings.Strings
import dev.finhorizons.ui.viewmodel.AppViewModel
import kotlinx.coroutines.launch
import kotlinx.datetime.LocalDate

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(vm: AppViewModel, modifier: Modifier = Modifier) {
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    var showStart by remember { mutableStateOf(false) }
    var showArticle by remember { mutableStateOf(false) }
    var showCheck by remember { mutableStateOf(false) }
    var showRule by remember { mutableStateOf(false) }
    var showPillow by remember { mutableStateOf(false) }

    androidx.compose.material3.Scaffold(
        modifier = modifier,
        snackbarHost = { SnackbarHost(snackbarHostState) },
    ) { padding ->
        LazyColumn(Modifier.padding(padding).fillMaxSize(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            item {
                Section(Strings.t("start")) {
                    Row(Modifier.fillMaxWidth().padding(8.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("${Strings.t("start_balance")}: ${vm.money(vm.startK)} · ${Strings.t("start_date")}: ${RuFormats.formatDate(vm.settings.periodStart)}")
                        TextButton(onClick = { showStart = true }) { Text(Strings.t("edit_entry")) }
                    }
                }
            }
            item {
                Section(Strings.t("theme")) {
                    listOf("light" to "theme_light", "dark" to "theme_dark", "auto" to "theme_auto").forEach { (value, key) ->
                        Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                            androidx.compose.material3.RadioButton(
                                selected = vm.settings.theme == value,
                                onClick = { vm.saveSettings(vm.settings.copy(theme = value)) },
                            )
                            Text(Strings.t(key))
                        }
                    }
                    Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Switch(checked = vm.settings.highlightFact, onCheckedChange = { vm.saveSettings(vm.settings.copy(highlightFact = it)) })
                        Text(Strings.t("highlight_fact"))
                    }
                    Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                        androidx.compose.material3.RadioButton(selected = Strings.lang == "ru", onClick = { Strings.lang = "ru"; vm.reload() })
                        Text("Русский")
                        androidx.compose.material3.RadioButton(selected = Strings.lang == "en", onClick = { Strings.lang = "en"; vm.reload() })
                        Text("English")
                    }
                }
            }
            item {
                Section(Strings.t("articles")) {
                    TextButton(onClick = { showArticle = true }, modifier = Modifier.padding(horizontal = 8.dp)) { Text(Strings.t("add_article")) }
                    vm.articles.forEach { a ->
                        Text("${a.name} — ${if (a.kind == ArticleKind.INCOME) Strings.t("income") else Strings.t("expense")}${if (a.temporal) ", ${Strings.t("temporal")}" else ""}${if (a.critical) ", ${Strings.t("critical")}" else ""}${if (a.hidden) " (hidden)" else ""}", Modifier.padding(horizontal = 12.dp, vertical = 2.dp), style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
            item {
                Section(Strings.t("export")) {
                    Row(Modifier.fillMaxWidth().padding(8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(onClick = { vm.platform.shareBytes(vm.exportCsvBytes(), "money_plan.csv", "text/csv") }) { Text(Strings.t("export_csv")) }
                        Button(onClick = { vm.platform.shareBytes(vm.exportXlsxBytes(), "money_plan.xlsx", "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet") }) { Text(Strings.t("export_xlsx")) }
                    }
                    Row(Modifier.fillMaxWidth().padding(8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(onClick = { vm.shareDb() }) { Text(Strings.t("share_db")) }
                        Button(onClick = {
                            scope.launch {
                                val picked = vm.platform.pickBytes("application/x-sqlite3")
                                if (picked != null) {
                                    val ok = vm.importDatabase(picked.second)
                                    snackbarHostState.showSnackbar(Strings.t(if (ok) "import_db_done" else "import_db_bad"))
                                }
                            }
                        }) { Text(Strings.t("import_db")) }
                        Button(onClick = { vm.backupNow(); scope.launch { snackbarHostState.showSnackbar(Strings.t("backup_done")) } }) { Text(Strings.t("backup_now")) }
                    }
                }
            }
            item {
                Section(Strings.t("pillow")) {
                    Row(Modifier.fillMaxWidth().padding(8.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("${Strings.t("pillow_balance")}: ${vm.money(vm.pillowBalanceK())}")
                        TextButton(onClick = { showPillow = true }) { Text(Strings.t("apply")) }
                    }
                }
            }
            item {
                Section(Strings.t("recurring")) {
                    TextButton(onClick = { showRule = true }, modifier = Modifier.padding(horizontal = 8.dp)) { Text(Strings.t("add_rule")) }
                    vm.recurring.forEach { r ->
                        Text("${r.name} — ${vm.money(r.amountK)}, ${r.period.raw} ×${r.everyN}, с ${RuFormats.formatDate(r.startDate)}", Modifier.padding(horizontal = 12.dp, vertical = 2.dp), style = MaterialTheme.typography.bodySmall)
                    }
                    val proposals = vm.proposals()
                    if (proposals.isNotEmpty()) {
                        Row(Modifier.fillMaxWidth().padding(8.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text("${Strings.t("proposals")}: ${proposals.size}")
                            TextButton(onClick = { proposals.forEach { (rule, date) -> vm.confirmProposal(rule, date) } }) { Text(Strings.t("confirm_all")) }
                        }
                        proposals.take(20).forEach { (rule, date) ->
                            Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("${RuFormats.formatDate(date)} — ${rule.name} ${vm.money(rule.amountK)}", style = MaterialTheme.typography.bodySmall)
                                TextButton(onClick = { vm.confirmProposal(rule, date) }) { Text(Strings.t("confirm")) }
                            }
                        }
                    }
                }
            }
            item {
                Section(Strings.t("checks")) {
                    TextButton(onClick = { showCheck = true }, modifier = Modifier.padding(horizontal = 8.dp)) { Text(Strings.t("add_check")) }
                    vm.checks.forEach { c ->
                        Text("★ ${RuFormats.formatDate(c.date)} — ${c.title}", Modifier.padding(horizontal = 12.dp, vertical = 2.dp), style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }
    }

    if (showStart) StartDialog(vm, onDismiss = { showStart = false })
    if (showArticle) ArticleDialog(vm, onDismiss = { showArticle = false })
    if (showCheck) CheckDialog(vm, onDismiss = { showCheck = false })
    if (showRule) RuleDialog(vm, onDismiss = { showRule = false })
    if (showPillow) PillowDialog(vm, onDismiss = { showPillow = false })
}

@Composable
private fun Section(title: String, content: @Composable () -> Unit) {
    Column(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
        Text(title, Modifier.padding(horizontal = 8.dp, vertical = 4.dp), style = MaterialTheme.typography.titleMedium)
        content()
        HorizontalDivider()
    }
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
private fun ArticleDialog(vm: AppViewModel, onDismiss: () -> Unit) {
    var name by remember { mutableStateOf("") }
    var kind by remember { mutableStateOf(ArticleKind.EXPENSE) }
    var temporal by remember { mutableStateOf(false) }
    var critical by remember { mutableStateOf(false) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(Strings.t("add_article")) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(name, { name = it }, label = { Text(Strings.t("name")) }, singleLine = true)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    androidx.compose.material3.RadioButton(selected = kind == ArticleKind.INCOME, onClick = { kind = ArticleKind.INCOME })
                    Text(Strings.t("income"))
                    androidx.compose.material3.RadioButton(selected = kind == ArticleKind.EXPENSE, onClick = { kind = ArticleKind.EXPENSE })
                    Text(Strings.t("expense"))
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(temporal, { temporal = it })
                    Text(Strings.t("temporal"))
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(critical, { critical = it })
                    Text(Strings.t("critical"))
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                if (name.isNotBlank()) vm.addArticle(name.trim(), kind, temporal, critical)
                onDismiss()
            }) { Text(Strings.t("save")) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(Strings.t("cancel")) } },
    )
}

@Composable
private fun CheckDialog(vm: AppViewModel, onDismiss: () -> Unit) {
    var date by remember { mutableStateOf(RuFormats.formatDate(vm.today())) }
    var title by remember { mutableStateOf("") }
    var note by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(Strings.t("add_check")) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(date, { date = it }, label = { Text(Strings.t("date")) }, singleLine = true)
                OutlinedTextField(title, { title = it }, label = { Text(Strings.t("title")) }, singleLine = true)
                OutlinedTextField(note, { note = it }, label = { Text(Strings.t("note")) })
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val d = RuFormats.parseDate(date) ?: vm.today()
                if (title.isNotBlank()) vm.addCheck(d, title.trim(), note)
                onDismiss()
            }) { Text(Strings.t("save")) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(Strings.t("cancel")) } },
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun RuleDialog(vm: AppViewModel, onDismiss: () -> Unit) {
    var articleExpanded by remember { mutableStateOf(false) }
    var article by remember { mutableStateOf(vm.articles.firstOrNull()?.name ?: "") }
    var name by remember { mutableStateOf("") }
    var amount by remember { mutableStateOf("") }
    var periodExpanded by remember { mutableStateOf(false) }
    var period by remember { mutableStateOf(RecurringPeriod.MONTHLY) }
    var everyN by remember { mutableStateOf("1") }
    var start by remember { mutableStateOf(RuFormats.formatDate(vm.today())) }
    var note by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(Strings.t("add_rule")) },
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
                val d = RuFormats.parseDate(start) ?: vm.today()
                vm.addRecurring(a.id, name.ifBlank { a.name }, Money.parseRu(amount) ?: 0L, period, everyN.toLongOrNull() ?: 1L, d, note)
                onDismiss()
            }) { Text(Strings.t("save")) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(Strings.t("cancel")) } },
    )
}

@Composable
private fun PillowDialog(vm: AppViewModel, onDismiss: () -> Unit) {
    var amount by remember { mutableStateOf("") }
    var note by remember { mutableStateOf("") }
    var date by remember { mutableStateOf(RuFormats.formatDate(vm.today())) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(Strings.t("pillow")) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("${Strings.t("pillow_balance")}: ${vm.money(vm.pillowBalanceK())}")
                OutlinedTextField(date, { date = it }, label = { Text(Strings.t("date")) }, singleLine = true)
                OutlinedTextField(amount, { amount = it }, label = { Text("${Strings.t("amount")}, ₽ (>0 — ${Strings.t("pillow_in")}, <0 — ${Strings.t("pillow_out")})") }, singleLine = true)
                OutlinedTextField(note, { note = it }, label = { Text(Strings.t("note")) })
                vm.pillowOps.sortedByDescending { it.date }.take(10).forEach { op ->
                    Text("${RuFormats.formatDate(op.date)} ${vm.money(op.amountK)} ${op.note}", style = MaterialTheme.typography.bodySmall)
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val k = Money.parseRu(amount) ?: 0L
                val d = RuFormats.parseDate(date) ?: vm.today()
                if (k != 0L) vm.pillowTransfer(d, k, note)
                onDismiss()
            }) { Text(Strings.t("save")) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(Strings.t("cancel")) } },
    )
}

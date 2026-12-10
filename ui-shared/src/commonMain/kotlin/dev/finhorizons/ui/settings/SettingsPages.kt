package dev.finhorizons.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.Save
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledTonalButton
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import dev.finhorizons.core.finance.RuFormats
import dev.finhorizons.core.model.Article
import dev.finhorizons.core.model.ArticleKind
import dev.finhorizons.core.model.CheckPoint
import dev.finhorizons.core.model.Money
import dev.finhorizons.core.model.RecurringPeriod
import dev.finhorizons.core.model.RecurringRule
import dev.finhorizons.ui.components.FhAlertDialog
import dev.finhorizons.ui.components.FhDateField
import dev.finhorizons.ui.components.FhCard
import dev.finhorizons.ui.components.FhChevron
import dev.finhorizons.ui.components.FhDivider
import dev.finhorizons.ui.components.FhSectionHeader
import dev.finhorizons.ui.components.FhSettingsRow
import dev.finhorizons.ui.components.SecretTextField
import dev.finhorizons.ui.strings.Strings
import dev.finhorizons.ui.viewmodel.AppViewModel
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsSubPage(
    vm: AppViewModel,
    page: String,
    snackbarHostState: SnackbarHostState,
    scope: CoroutineScope,
    modifier: Modifier = Modifier,
) {
    var showArticle by remember { mutableStateOf(false) }
    var editArticle by remember { mutableStateOf<Article?>(null) }
    var showCheck by remember { mutableStateOf(false) }
    var editCheck by remember { mutableStateOf<CheckPoint?>(null) }
    var showRule by remember { mutableStateOf(false) }
    var editRule by remember { mutableStateOf<RecurringRule?>(null) }
    var showLogs by remember { mutableStateOf(false) }
    var versionTaps by remember { mutableStateOf(0) }
    var showPinDialog by remember { mutableStateOf(false) }
    var showMasterDialog by remember { mutableStateOf(false) }

    LazyColumn(
        modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        when (page) {
            "appearance" -> {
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
                            trailing = { Switch(checked = vm.settings.dynamicColor, onCheckedChange = { vm.saveSettings(vm.settings.copy(dynamicColor = it)) }) },
                        )
                    }
                }
            }
            "flow" -> {
                item { FhSectionHeader(Strings.t("section_flow_appearance")) }
                item {
                    FhCard(contentPadding = PaddingValues(vertical = 4.dp)) {
                        var horizonText by remember { mutableStateOf(vm.settings.horizonEnd?.let { RuFormats.formatDate(it) } ?: "") }
                        FhDateField(
                            horizonText,
                            { horizonText = it },
                            Strings.t("settings_horizon"),
                            Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 2.dp),
                            supportingText = { Text(if (vm.settings.horizonEnd == null) Strings.t("settings_horizon_none") else "") },
                        )
                        Row(Modifier.fillMaxWidth().padding(start = 12.dp, end = 12.dp, bottom = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            TextButton(onClick = { vm.setHorizonEnd(RuFormats.parseDate(horizonText)) }) { Text(Strings.t("save")) }
                            TextButton(onClick = { horizonText = ""; vm.setHorizonEnd(null) }) { Text(Strings.t("delete")) }
                        }
                    }
                }
                item {
                    FhCard(contentPadding = PaddingValues(vertical = 4.dp)) {
                        FhSettingsRow(
                            headline = Strings.t("highlight_fact"),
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
                if (vm.platform.quickWidgetSupported()) {
                    item { FhSectionHeader(Strings.t("quick_widget")) }
                    item {
                        FhCard(contentPadding = PaddingValues(vertical = 4.dp)) {
                            var days by remember { mutableStateOf(vm.settings.quickDays.toString()) }
                            OutlinedTextField(
                                days,
                                { days = it; it.toIntOrNull()?.let { n -> vm.saveSettings(vm.settings.copy(quickDays = n.coerceIn(1, 30))) } },
                                label = { Text(Strings.t("quick_days")) },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 2.dp),
                            )
                            FhDivider()
                            FhSettingsRow(
                                headline = Strings.t("quick_open_after"),
                                trailing = { Switch(checked = vm.settings.quickOpenAfter, onCheckedChange = { vm.saveSettings(vm.settings.copy(quickOpenAfter = it)) }) },
                            )
                            FhDivider()
                            ArticlePickerRow(Strings.t("quick_article_income"), vm, isIncome = true)
                            FhDivider()
                            ArticlePickerRow(Strings.t("quick_article_expense"), vm, isIncome = false)
                        }
                    }
                }
            }
            "language" -> {
                item { FhSectionHeader(Strings.t("language")) }
                item {
                    FhCard(contentPadding = PaddingValues(vertical = 4.dp)) {
                        FhSettingsRow(
                            headline = "Русский",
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
            }
            "security" -> {
                item { FhSectionHeader(Strings.t("security")) }
                item {
                    FhCard(contentPadding = PaddingValues(vertical = 4.dp)) {
                        FhSettingsRow(
                            headline = Strings.t("security_pin"),
                            supporting = if (vm.securityPinSet) Strings.t("security_pin_change") else Strings.t("security_pin_on"),
                            onClick = { showPinDialog = true },
                            trailing = { FhChevron() },
                        )
                        if (vm.securityPinSet) {
                            FhDivider()
                            FhSettingsRow(
                                headline = Strings.t("security_pin_off"),
                                onClick = {
                                    vm.clearPin()
                                    scope.launch { snackbarHostState.showSnackbar("OK") }
                                },
                                trailing = { FhChevron() },
                            )
                        }
                        if (vm.securityPinSet && vm.platform.biometricAvailable()) {
                            FhDivider()
                            FhSettingsRow(
                                headline = Strings.t("security_biometric"),
                                trailing = { Switch(checked = vm.securityBiometric, onCheckedChange = { vm.setBiometricEnabled(it) }) },
                            )
                        }
                        if (vm.securityPinSet) {
                            FhDivider()
                            Text(
                                Strings.t("security_lock_timeout"),
                                Modifier.padding(start = 16.dp, top = 6.dp),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            listOf(
                                0 to "security_lock_instant",
                                60 to "security_lock_min_1",
                                300 to "security_lock_min_5",
                                -1 to "security_lock_recents",
                            ).forEach { (seconds, key) ->
                                FhSettingsRow(
                                    headline = Strings.t(key),
                                    onClick = { vm.setLockTimeout(seconds) },
                                    trailing = {
                                        RadioButton(
                                            selected = vm.lockTimeoutSeconds() == seconds,
                                            onClick = { vm.setLockTimeout(seconds) },
                                        )
                                    },
                                )
                            }
                        }
                        FhDivider()
                        FhSettingsRow(
                            headline = Strings.t("security_master"),
                            supporting = if (vm.hasMasterKey()) Strings.t("security_master_installed") else Strings.t("security_master_hint"),
                            onClick = { showMasterDialog = true },
                            trailing = { FhChevron() },
                        )
                    }
                }
                item {
                    if (showPinDialog) {
                        PinDialog(vm, onDismiss = { showPinDialog = false })
                    }
                    if (showMasterDialog) {
                        MasterKeyDialog(
                            vm,
                            onDismiss = { showMasterDialog = false },
                            onResult = { ok ->
                                if (ok) scope.launch { snackbarHostState.showSnackbar(Strings.t("quick_saved")) }
                            },
                        )
                    }
                }
            }
            "backups" -> {
                item { FhSectionHeader(Strings.t("backups")) }
                item {
                    FhCard(contentPadding = PaddingValues(vertical = 4.dp)) {
                        Text(
                            Strings.t("backup_mode"),
                            Modifier.padding(start = 16.dp, top = 6.dp),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        listOf("off" to "backup_mode_off", "each_edit" to "backup_mode_each_edit", "on_exit" to "backup_mode_on_exit").forEach { (value, key) ->
                            FhSettingsRow(
                                headline = Strings.t(key),
                                onClick = { vm.saveSettings(vm.settings.copy(backupMode = value)) },
                                trailing = { RadioButton(selected = vm.settings.backupMode == value, onClick = { vm.saveSettings(vm.settings.copy(backupMode = value)) }) },
                            )
                        }
                        if (vm.platform.scheduledBackupSupported()) {
                            FhSettingsRow(
                                headline = Strings.t("backup_mode_scheduled"),
                                onClick = { vm.saveSettings(vm.settings.copy(backupMode = "scheduled")) },
                                trailing = { RadioButton(selected = vm.settings.backupMode == "scheduled", onClick = { vm.saveSettings(vm.settings.copy(backupMode = "scheduled")) }) },
                            )
                        }
                        if (!vm.platform.hasBackupFolder()) {
                            Text(
                                Strings.t("backup_folder_required"),
                                Modifier.padding(start = 16.dp, end = 16.dp, bottom = 6.dp),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.error,
                            )
                        }
                        FhDivider()
                        FhSettingsRow(
                            headline = Strings.t("backup_folder"),
                            supporting = if (vm.platform.hasBackupFolder()) Strings.t("backup_folder_pick") else Strings.t("backup_folder_none"),
                            onClick = { vm.platform.chooseBackupFolder { } },
                            trailing = { FhChevron() },
                        )
                        FhDivider()
                        var keepCopies by remember { mutableStateOf(vm.settings.backupKeepCopies.toString()) }
                        var keepDays by remember { mutableStateOf(vm.settings.backupKeepDays.toString()) }
                        OutlinedTextField(
                            keepCopies,
                            { keepCopies = it; it.toIntOrNull()?.let { n -> vm.saveSettings(vm.settings.copy(backupKeepCopies = n.coerceIn(1, 100))) } },
                            label = { Text(Strings.t("backup_keep_copies")) },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 2.dp),
                        )
                        OutlinedTextField(
                            keepDays,
                            { keepDays = it; it.toIntOrNull()?.let { n -> vm.saveSettings(vm.settings.copy(backupKeepDays = n.coerceIn(0, 3650))) } },
                            label = { Text(Strings.t("backup_keep_days")) },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 2.dp),
                        )
                        if (vm.settings.backupMode == "scheduled" && vm.platform.scheduledBackupSupported()) {
                            var everyDays by remember { mutableStateOf(vm.settings.backupEveryDays.toString()) }
                            var atTime by remember { mutableStateOf(vm.settings.backupAtTime) }
                            OutlinedTextField(
                                everyDays,
                                { everyDays = it; it.toIntOrNull()?.let { n -> vm.saveSettings(vm.settings.copy(backupEveryDays = n.coerceIn(1, 30))) } },
                                label = { Text(Strings.t("backup_every_days")) },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 2.dp),
                            )
                            OutlinedTextField(
                                atTime,
                                { atTime = it; vm.saveSettings(vm.settings.copy(backupAtTime = it)) },
                                label = { Text(Strings.t("backup_at_time")) },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 2.dp),
                            )
                        }
                        FhDivider()
                        FhSettingsRow(
                            headline = Strings.t("backup_now"),
                            icon = Icons.Default.Save,
                            onClick = { vm.backupNow() },
                            trailing = { FhChevron() },
                        )
                    }
                }
            }
            "import_universal" -> {
                item {
                    UniversalImportScreen(vm, snackbarHostState, scope, Modifier.fillMaxSize())
                }
            }
            "articles" -> {
                item { FhSectionHeader(Strings.t("articles")) }
                item {
                    FhCard(contentPadding = PaddingValues(vertical = 4.dp)) {
                        FhSettingsRow(
                            headline = Strings.t("add_article"),
                            icon = Icons.Default.Add,
                            onClick = { showArticle = true },
                            trailing = { FhChevron() },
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
                                        if ((vm.articleEntryCounts[a.id] ?: 0L) > 0L) " · ${vm.articleEntryCounts[a.id]}" else "",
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
            }
            "recurring" -> {
                item { FhSectionHeader(Strings.t("recurring")) }
                item {
                    FhCard(contentPadding = PaddingValues(vertical = 4.dp)) {
                        FhSettingsRow(
                            headline = Strings.t("add_rule"),
                            icon = Icons.Default.Repeat,
                            onClick = { showRule = true },
                            trailing = { FhChevron() },
                        )
                        vm.recurring.forEach { r ->
                            FhDivider()
                            FhSettingsRow(
                                headline = r.name,
                                supporting = "${r.articleName} (${if (r.articleKind == ArticleKind.EXPENSE) Strings.t("expense") else Strings.t("income")}), ${vm.money(r.amountK)}, ${r.period.raw} ×${r.everyN}, с ${RuFormats.formatDate(r.startDate)}",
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
                if (vm.recurring.isNotEmpty()) {
                    item {
                        FhCard(contentPadding = PaddingValues(16.dp)) {
                            Text(Strings.t("recurring_extend_title"), style = MaterialTheme.typography.titleMedium)
                            Text(
                                Strings.t("recurring_extend_hint"),
                                Modifier.padding(top = 2.dp),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.fillMaxWidth().padding(top = 10.dp),
                            ) {
                                listOf(1, 2, 3).forEach { n ->
                                    FilledTonalButton(
                                        onClick = {
                                            vm.extendHorizon(n)
                                            scope.launch { snackbarHostState.showSnackbar(Strings.t("recurring_extended")) }
                                        },
                                        modifier = Modifier.weight(1f),
                                    ) { Text("+$n") }
                                }
                            }
                        }
                    }
                }
            }
            "about" -> {
                item { FhSectionHeader(Strings.t("about")) }
                item {
                    FhCard(contentPadding = PaddingValues(vertical = 4.dp)) {
                        FhSettingsRow(
                            headline = Strings.t("update_check"),
                            onClick = {
                                scope.launch {
                                    val found = vm.checkForUpdates(manual = true)
                                    snackbarHostState.showSnackbar(Strings.t(if (found) "update_available" else "update_none"))
                                }
                            },
                            trailing = { FhChevron() },
                        )
                        FhDivider()
                        FhSettingsRow(
                            headline = Strings.t("version"),
                            supporting = dev.finhorizons.ui.AppInfo.VERSION,
                            onClick = {
                                versionTaps++
                                if (versionTaps >= 5) {
                                    versionTaps = 0
                                    showLogs = true
                                }
                            },
                        )
                        FhDivider()
                        FhSettingsRow(
                            headline = Strings.t("save_logs"),
                            icon = Icons.Default.Save,
                            onClick = { showLogs = true },
                            trailing = { FhChevron() },
                        )
                    }
                }
                item { FhSectionHeader(Strings.t("changelog")) }
                item {
                    FhCard(contentPadding = PaddingValues(vertical = 4.dp)) {
                        dev.finhorizons.ui.AppInfo.RECENT_CHANGELOG.forEach { entry ->
                            Text(
                                entry,
                                Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                        }
                    }
                }
            }
            "checks" -> {
                item { FhSectionHeader(Strings.t("checks")) }
                item {
                    FhCard(contentPadding = PaddingValues(vertical = 4.dp)) {
                        FhSettingsRow(
                            headline = Strings.t("add_check"),
                            icon = Icons.Default.Flag,
                            onClick = { showCheck = true },
                            trailing = { FhChevron() },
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
        }
    }

    if (showArticle) ArticleDialog(vm, article = null, onDismiss = { showArticle = false })
    editArticle?.let { a -> ArticleDialog(vm, article = a, onDismiss = { editArticle = null }) }
    if (showCheck) CheckDialog(vm, check = null, onDismiss = { showCheck = false })
    editCheck?.let { c -> CheckDialog(vm, check = c, onDismiss = { editCheck = null }) }
    if (showRule) RuleDialog(vm, rule = null, onDismiss = { showRule = false })
    editRule?.let { r -> RuleDialog(vm, rule = r, onDismiss = { editRule = null }) }
    if (showLogs) LogsDialog(vm, onDismiss = { showLogs = false })
}

@Composable
private fun LogsDialog(vm: AppViewModel, onDismiss: () -> Unit) {
    FhAlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(Strings.t("save_logs")) },
        text = {
            Column(
                Modifier.fillMaxWidth().heightIn(max = 420.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text("${Strings.t("logs_hint")} (${dev.finhorizons.ui.AppLog.size()})", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(
                    dev.finhorizons.ui.AppLog.dump().takeLast(2000),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }
        },
        confirmButton = {
            TextButton(onClick = {
                vm.platform.shareBytes(dev.finhorizons.ui.AppLog.dump().toByteArray(Charsets.UTF_8), "finhorizons-log.txt", "text/plain")
                onDismiss()
            }) { Text(Strings.t("save_logs")) }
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
    FhAlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (article == null) Strings.t("add_article") else Strings.t("edit_entry")) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(name, { name = it }, label = { Text(Strings.t("name")) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Row(verticalAlignment = Alignment.CenterVertically) {
                    RadioButton(selected = kind == ArticleKind.INCOME, onClick = { kind = ArticleKind.INCOME })
                    Text(Strings.t("income"))
                    RadioButton(selected = kind == ArticleKind.EXPENSE, onClick = { kind = ArticleKind.EXPENSE }, modifier = Modifier.padding(start = 16.dp))
                    Text(Strings.t("expense"))
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(temporal, { temporal = it })
                    Text(Strings.t("temporal"), Modifier.padding(start = 4.dp))
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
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
    FhAlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (check == null) Strings.t("add_check") else Strings.t("edit_entry")) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                FhDateField(date, { date = it }, Strings.t("date"), Modifier.fillMaxWidth())
                OutlinedTextField(title, { title = it }, label = { Text(Strings.t("title")) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(note, { note = it }, label = { Text(Strings.t("note")) }, modifier = Modifier.fillMaxWidth())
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
    var selectedArticleId by remember { mutableStateOf(rule?.articleId ?: vm.articles.firstOrNull()?.id) }
    var name by remember { mutableStateOf(rule?.name ?: "") }
    var amount by remember { mutableStateOf(rule?.let { Money.formatRu(it.amountK) } ?: "") }
    var periodExpanded by remember { mutableStateOf(false) }
    var period by remember { mutableStateOf(rule?.period ?: RecurringPeriod.MONTHLY) }
    var everyN by remember { mutableStateOf(rule?.everyN?.toString() ?: "1") }
    var start by remember { mutableStateOf(RuFormats.formatDate(rule?.startDate ?: vm.today())) }
    var note by remember { mutableStateOf(rule?.note ?: "") }
    FhAlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (rule == null) Strings.t("add_rule") else Strings.t("edit_entry")) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                ExposedDropdownMenuBox(expanded = articleExpanded, onExpandedChange = { articleExpanded = it }) {
                    OutlinedTextField(
                        vm.articles.firstOrNull { it.id == selectedArticleId }?.name ?: "",
                        {},
                        label = { Text(Strings.t("article")) },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(articleExpanded) },
                        modifier = Modifier.fillMaxWidth().menuAnchor(),
                        readOnly = true,
                    )
                    androidx.compose.material3.DropdownMenu(expanded = articleExpanded, onDismissRequest = { articleExpanded = false }) {
                        // Grouped exactly like the entry editor: Расходы / Доходы headers
                        val expenses = vm.articles.filter { it.kind == ArticleKind.EXPENSE }
                        val incomes = vm.articles.filter { it.kind == ArticleKind.INCOME }
                        if (expenses.isNotEmpty()) {
                            DropdownMenuItem(
                                text = { Text(Strings.t("articles_expenses"), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant) },
                                onClick = {},
                                enabled = false,
                            )
                            expenses.forEach { a ->
                                DropdownMenuItem(text = { Text(a.name) }, onClick = { selectedArticleId = a.id; articleExpanded = false })
                            }
                        }
                        if (incomes.isNotEmpty()) {
                            DropdownMenuItem(
                                text = { Text(Strings.t("articles_income"), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant) },
                                onClick = {},
                                enabled = false,
                            )
                            incomes.forEach { a ->
                                DropdownMenuItem(text = { Text(a.name) }, onClick = { selectedArticleId = a.id; articleExpanded = false })
                            }
                        }
                    }
                }
                OutlinedTextField(name, { name = it }, label = { Text(Strings.t("name")) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(amount, { amount = it }, label = { Text("${Strings.t("amount")}, ₽") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                ExposedDropdownMenuBox(expanded = periodExpanded, onExpandedChange = { periodExpanded = it }) {
                    OutlinedTextField(period.raw, {}, label = { Text(Strings.t("period")) }, trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(periodExpanded) }, modifier = Modifier.fillMaxWidth().menuAnchor(), readOnly = true)
                    androidx.compose.material3.DropdownMenu(expanded = periodExpanded, onDismissRequest = { periodExpanded = false }) {
                        RecurringPeriod.values().forEach { p -> DropdownMenuItem(text = { Text(p.raw) }, onClick = { period = p; periodExpanded = false }) }
                    }
                }
                OutlinedTextField(everyN, { everyN = it }, label = { Text(Strings.t("every_n")) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                FhDateField(start, { start = it }, Strings.t("start_date"), Modifier.fillMaxWidth())
                OutlinedTextField(note, { note = it }, label = { Text(Strings.t("note")) }, modifier = Modifier.fillMaxWidth())
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val a = vm.articles.firstOrNull { it.id == selectedArticleId } ?: return@TextButton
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
private fun PinDialog(vm: AppViewModel, onDismiss: () -> Unit) {
    var first by remember { mutableStateOf("") }
    var current by remember { mutableStateOf("") }
    var confirmStage by remember { mutableStateOf(false) }
    var wrong by remember { mutableStateOf(false) }
    FhAlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(Strings.t("security_pin")) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                SecretTextField(
                    current,
                    { current = it; wrong = false },
                    Strings.t(if (confirmStage) "security_pin_confirm" else "security_pin_new"),
                    numeric = true,
                    isError = wrong,
                )
                if (wrong) Text(Strings.t("security_pin_wrong"), color = MaterialTheme.colorScheme.error)
            }
        },
        confirmButton = {
            TextButton(onClick = {
                if (!confirmStage) {
                    first = current
                    current = ""
                    confirmStage = true
                } else {
                    if (current == first && current.length == 4) {
                        vm.setPin(current)
                        onDismiss()
                    } else {
                        wrong = true
                        first = ""
                        current = ""
                        confirmStage = false
                    }
                }
            }) { Text(Strings.t("save")) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(Strings.t("cancel")) } },
    )
}

@Composable
private fun MasterKeyDialog(vm: AppViewModel, onDismiss: () -> Unit, onResult: (Boolean) -> Unit) {
    var currentKey by remember { mutableStateOf("") }
    var first by remember { mutableStateOf("") }
    var confirm by remember { mutableStateOf("") }
    var checked by remember { mutableStateOf(!vm.hasMasterKey()) }
    var wrongCurrent by remember { mutableStateOf(false) }
    var mismatch by remember { mutableStateOf(false) }
    FhAlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(Strings.t(if (checked) "security_master_set" else "security_master")) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(Strings.t("security_master_hint"), style = MaterialTheme.typography.bodySmall)
                if (!checked) {
                    SecretTextField(
                        currentKey,
                        { currentKey = it; wrongCurrent = false },
                        Strings.t("lock_master_current"),
                        isError = wrongCurrent,
                    )
                    if (wrongCurrent) Text(Strings.t("lock_master_bad"), color = MaterialTheme.colorScheme.error)
                } else {
                    SecretTextField(first, { first = it; mismatch = false }, Strings.t("security_master_new"))
                    SecretTextField(confirm, { confirm = it; mismatch = false }, Strings.t("security_master_confirm"), isError = mismatch)
                    if (mismatch) Text(Strings.t("security_pin_wrong"), color = MaterialTheme.colorScheme.error)
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                if (!checked) {
                    if (vm.verifyMaster(currentKey)) {
                        checked = true
                    } else {
                        wrongCurrent = true
                    }
                } else {
                    if (first.isNotBlank() && first == confirm) {
                        vm.setMasterKey(first)
                        onResult(true)
                        onDismiss()
                    } else {
                        mismatch = true
                        first = ""
                        confirm = ""
                    }
                }
            }) { Text(Strings.t("save")) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(Strings.t("cancel")) } },
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ArticlePickerRow(label: String, vm: AppViewModel, isIncome: Boolean) {
    val names = vm.articles.filter { if (isIncome) it.kind == ArticleKind.INCOME else it.kind == ArticleKind.EXPENSE }.map { it.name }
    val current = if (isIncome) vm.settings.quickArticleIncome else vm.settings.quickArticleExpense
    var expanded by remember { mutableStateOf(false) }
    ExposedDropdownMenuBox(expanded = expanded, onExpandedChange = { expanded = it }) {
        OutlinedTextField(
            current.ifEmpty { names.firstOrNull() ?: "" },
            {},
            readOnly = true,
            label = { Text(label) },
            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded) },
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 2.dp).menuAnchor(),
        )
        ExposedDropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            names.forEach { name ->
                DropdownMenuItem(
                    text = { Text(name) },
                    onClick = {
                        vm.saveSettings(
                            if (isIncome) vm.settings.copy(quickArticleIncome = name) else vm.settings.copy(quickArticleExpense = name),
                        )
                        expanded = false
                    },
                )
            }
        }
    }
}

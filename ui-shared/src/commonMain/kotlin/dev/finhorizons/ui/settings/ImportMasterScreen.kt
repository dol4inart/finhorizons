package dev.finhorizons.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.SnackbarHostState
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
import dev.finhorizons.core.io.ImportAction
import dev.finhorizons.core.io.ImportItem
import dev.finhorizons.core.io.ImportPlanner
import dev.finhorizons.core.io.ImportService
import dev.finhorizons.ui.components.FhCard
import dev.finhorizons.ui.components.FhSectionHeader
import dev.finhorizons.ui.strings.Strings
import dev.finhorizons.ui.viewmodel.AppViewModel
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun ImportMasterScreen(
    vm: AppViewModel,
    snackbarHostState: SnackbarHostState,
    scope: CoroutineScope,
    modifier: Modifier = Modifier,
) {
    var items by remember { mutableStateOf<List<ImportItem>?>(null) }
    var actions by remember { mutableStateOf(listOf<ImportAction>()) }
    var replaceAll by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }

    fun pickFile() {
        busy = true
        scope.launch {
            val picked = withContext(Dispatchers.IO) { vm.platform.pickBytes("*/*") }
            if (picked != null) {
                val incoming = withContext(Dispatchers.Default) {
                    if (picked.first.endsWith(".csv", ignoreCase = true)) {
                        ImportService.parseCsv(String(picked.second, Charsets.UTF_8))
                    } else {
                        ImportService.parseXlsx(picked.second)
                    }
                }
                val plan = ImportPlanner.plan(vm.entries.toList(), incoming)
                items = plan
                actions = plan.map { it.defaultAction }
                replaceAll = false
                if (plan.isEmpty()) snackbarHostState.showSnackbar(Strings.t("import_empty"))
            }
            busy = false
        }
    }

    Column(modifier.fillMaxSize().padding(horizontal = 16.dp)) {
        FhSectionHeader(Strings.t("import_master"))
        val current = items
        if (current == null) {
            Button(onClick = { pickFile() }, enabled = !busy, modifier = Modifier.padding(top = 12.dp)) {
                Text(Strings.t("import_pick"))
            }
            return@Column
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            RadioButton(selected = replaceAll, onClick = { replaceAll = true })
            Text(Strings.t("import_replace_mode"), Modifier.padding(end = 12.dp))
            RadioButton(selected = !replaceAll, onClick = { replaceAll = false })
            Text(Strings.t("import_append_mode"))
        }
        if (current.isEmpty()) {
            Text(
                Strings.t("import_empty"),
                Modifier.padding(top = 12.dp),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Button(onClick = { pickFile() }, enabled = !busy, modifier = Modifier.padding(top = 12.dp)) {
                Text(Strings.t("import_pick"))
            }
            return@Column
        }
        LazyColumn(
            Modifier.weight(1f),
            contentPadding = PaddingValues(vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            itemsIndexed(current) { i, item ->
                ImportRow(
                    item = item,
                    action = if (replaceAll) ImportAction.ADD else actions[i],
                    replaceAllowed = !replaceAll && item.conflictEntryId != null,
                    onAction = { a ->
                        actions = actions.toMutableList().also { it[i] = a }
                    },
                )
            }
        }
        Button(
            onClick = {
                busy = true
                scope.launch {
                    val (added, replaced, skipped) = withContext(Dispatchers.Default) {
                        vm.applyImport(current.zip(actions), replaceAll)
                    }
                    snackbarHostState.showSnackbar(
                        Strings.t("import_result")
                            .replace("%1", added.toString())
                            .replace("%2", replaced.toString())
                            .replace("%3", skipped.toString()),
                    )
                    items = null
                    actions = emptyList()
                    busy = false
                }
            },
            enabled = !busy,
            modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp),
        ) {
            Text(Strings.t("import_apply"))
        }
    }
}

@Composable
private fun ImportRow(
    item: ImportItem,
    action: ImportAction,
    replaceAllowed: Boolean,
    onAction: (ImportAction) -> Unit,
) {
    val inc = item.incoming
    var menu by remember { mutableStateOf(false) }
    FhCard(contentPadding = PaddingValues(12.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("${RuFormats.formatDate(inc.date)} — ${inc.name}", style = MaterialTheme.typography.bodyMedium)
                Text(
                    "${inc.articleName} · ${Strings.t("plan")}: ${dev.finhorizons.core.model.Money.formatRu(inc.planK)}" +
                        (inc.factK?.let { " · ${Strings.t("fact")}: ${dev.finhorizons.core.model.Money.formatRu(it)}" } ?: "") +
                        if (item.conflictEntryId != null) " · ${Strings.t("import_conflict")}" else "",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (replaceAllowed) {
                TextButton(onClick = { menu = true }) { Text(actionLabel(action)) }
                DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                    ImportAction.values().filter { it != ImportAction.ASK }.forEach { a ->
                        DropdownMenuItem(text = { Text(actionLabel(a)) }, onClick = { onAction(a); menu = false })
                    }
                }
            } else {
                Text(actionLabel(action), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

private fun actionLabel(action: ImportAction): String = when (action) {
    ImportAction.ADD -> Strings.t("action_add")
    ImportAction.REPLACE -> Strings.t("action_replace")
    ImportAction.SKIP -> Strings.t("action_skip")
    ImportAction.ASK -> ""
}

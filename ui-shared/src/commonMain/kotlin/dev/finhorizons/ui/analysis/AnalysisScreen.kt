package dev.finhorizons.ui.analysis

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Science
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import dev.finhorizons.core.finance.FinanceEngine
import dev.finhorizons.core.finance.RuFormats
import dev.finhorizons.core.model.EntryView
import dev.finhorizons.ui.components.FhAlertDialog
import dev.finhorizons.ui.components.FhCard
import dev.finhorizons.ui.flow.EntryEditorDialog
import dev.finhorizons.ui.flow.EntryEditorState
import dev.finhorizons.ui.strings.Strings
import dev.finhorizons.ui.viewmodel.AppViewModel

@Composable
fun AnalysisScreen(vm: AppViewModel, modifier: Modifier = Modifier) {
    var editor by remember { mutableStateOf<EntryEditorState?>(null) }
    var deleteTarget by remember { mutableStateOf<EntryView?>(null) }

    val base = vm.entries.toList()
    val sandbox = vm.sandbox.toList()
    val combined = base + sandbox
    val timeline = remember(combined) { FinanceEngine.timeline(vm.startK, combined.map { it.entry }) }
    val balanceById = remember(timeline) { timeline.associate { it.entry.id to it.balanceEffK } }
    val byMonth = remember(combined) {
        combined.groupBy { RuFormats.monthKey(it.entry.date) }.toSortedMap()
    }

    Scaffold(
        modifier,
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = { editor = EntryEditorState(date = vm.today()) },
                icon = { Icon(Icons.Default.Add, contentDescription = null) },
                text = { Text(Strings.t("analysis_add")) },
            )
        },
    ) { padding ->
        LazyColumn(
            Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(bottom = 96.dp),
        ) {
            item(key = "analysis-header") {
                // Thin inline header (Cushion-style): scrolls away with the list, no pinned space
                Row(
                    Modifier
                        // No statusBarsPadding here: the Scaffold already provides the status-bar
                        // inset to content when the pinned top bar is empty; adding it again
                        // created a pinned empty band at the top of the tab.
                        .fillMaxWidth()
                        .padding(start = 20.dp, end = 8.dp, top = 4.dp, bottom = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(Strings.t("analysis"), style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onBackground)
                    Spacer(Modifier.weight(1f))
                    AnalysisSandboxHeader(vm)
                }
            }
            byMonth.forEach { (monthKey, monthEntries) ->
                item(key = "m-$monthKey") {
                    val merged = vm.analysisMonths.firstOrNull { it.month == monthKey }
                    val baseM = vm.baseMonths.firstOrNull { it.month == monthKey }
                    val delta = if (merged != null && baseM != null) merged.endEffK - baseM.endEffK else 0L
                    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
                        AnalysisMonthHeader(vm.monthLabel(monthKey))
                        if (merged != null) {
                            Text(
                                "${Strings.t("month_income")}: ${vm.money(merged.incomePlanK)} / ${vm.money(merged.incomeEffK)}" +
                                    " · ${Strings.t("month_expense")}: ${vm.money(merged.expensePlanK)} / ${vm.money(merged.expenseEffK)}" +
                                    " · ${Strings.t("month_end")}: ${vm.money(merged.endEffK)}" +
                                    " · Δ ${if (delta >= 0) "+" else ""}${vm.money(delta)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
                val byDay = monthEntries.groupBy { it.entry.date }.toSortedMap()
                byDay.forEach { (date, dayEntries) ->
                    item(key = "d-$monthKey-${date.toString()}") {
                        Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
                            dayEntries.forEach { view ->
                                val isSandbox = view.entry.id < 0 || sandbox.any { it.entry.id == view.entry.id }
                                FhCard(
                                    onClick = { if (isSandbox) editor = EntryEditorState(entry = view) },
                                    modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp),
                                    color = if (isSandbox) MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.55f) else MaterialTheme.colorScheme.surface,
                                ) {
                                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                        Column(Modifier.weight(1f)) {
                                            Text(
                                                "${RuFormats.formatDate(date)} · ${view.entry.name.ifEmpty { view.articleName }}" +
                                                    if (isSandbox) " · ${Strings.t("analysis_badge")}" else "",
                                                style = MaterialTheme.typography.bodyMedium,
                                            )
                                            Text(
                                                "${Strings.t("plan")}: ${vm.money(view.entry.amountK)}" +
                                                    (view.entry.factK?.let { " · ${Strings.t("fact")}: ${vm.money(it)}" } ?: "") +
                                                    " · ${Strings.t("balance")}: ${vm.money(balanceById[view.entry.id] ?: vm.startK)}",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                        }
                                        if (isSandbox) {
                                            IconButton(onClick = { deleteTarget = view }) {
                                                Icon(Icons.Default.Delete, contentDescription = Strings.t("delete"))
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
            if (combined.isEmpty()) {
                item {
                    Text(
                        Strings.t("analysis_empty"),
                        Modifier.padding(16.dp),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }

    editor?.let { state ->
        EntryEditorDialog(
            vm,
            state,
            onDismiss = { editor = null },
            onSave = { editor = null },
            sandbox = true,
        )
    }
    deleteTarget?.let { view ->
        FhAlertDialog(
            onDismissRequest = { deleteTarget = null },
            title = { Text(Strings.t("delete")) },
            text = { Text(Strings.t("delete_entry_confirm")) },
            confirmButton = {
                TextButton(onClick = {
                    vm.deleteSandboxEntry(view.entry.id)
                    deleteTarget = null
                }) { Text(Strings.t("delete")) }
            },
            dismissButton = { TextButton(onClick = { deleteTarget = null }) { Text(Strings.t("cancel")) } },
        )
    }
}

/** Compact sandbox banner for the app top bar: experiments count + opaque reset button. */
@Composable
fun AnalysisSandboxHeader(vm: AppViewModel, modifier: Modifier = Modifier) {
    var resetConfirm by remember { mutableStateOf(false) }
    val cs = MaterialTheme.colorScheme
    val count = vm.sandbox.size
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        Icon(
            Icons.Default.Science,
            contentDescription = null,
            tint = cs.onSurfaceVariant,
            modifier = Modifier.height(16.dp),
        )
        Text(
            "${Strings.t("analysis_experiments")}: $count",
            style = MaterialTheme.typography.labelMedium,
            color = cs.onSurfaceVariant,
            modifier = Modifier.padding(start = 6.dp),
        )
        FilledTonalButton(
            onClick = { resetConfirm = true },
            enabled = count > 0,
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
            modifier = Modifier.padding(start = 8.dp).height(32.dp),
        ) {
            Text(Strings.t("analysis_reset"), style = MaterialTheme.typography.labelMedium)
        }
    }

    if (resetConfirm) {
        FhAlertDialog(
            onDismissRequest = { resetConfirm = false },
            title = { Text(Strings.t("analysis_reset")) },
            text = { Text(Strings.t("analysis_reset_confirm")) },
            confirmButton = {
                TextButton(onClick = {
                    vm.clearSandbox()
                    resetConfirm = false
                }) { Text(Strings.t("delete")) }
            },
            dismissButton = { TextButton(onClick = { resetConfirm = false }) { Text(Strings.t("cancel")) } },
        )
    }
}

/** Compact month section header — minimal vertical padding so data starts right below the top bar. */
@Composable
private fun AnalysisMonthHeader(text: String) {
    Row(
        Modifier.padding(start = 4.dp, top = 0.dp, bottom = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier
                .size(width = 14.dp, height = 3.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.primary),
        )
        Spacer(Modifier.width(8.dp))
        Text(
            text.uppercase(),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

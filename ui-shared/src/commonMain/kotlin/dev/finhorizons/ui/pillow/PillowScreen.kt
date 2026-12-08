package dev.finhorizons.ui.pillow

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Savings
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import dev.finhorizons.core.model.Money
import dev.finhorizons.core.model.PillowOp
import dev.finhorizons.ui.components.FhAlertDialog
import dev.finhorizons.ui.components.FhCard
import dev.finhorizons.ui.components.FhChevron
import dev.finhorizons.ui.components.FhDivider
import dev.finhorizons.ui.components.FhSectionHeader
import dev.finhorizons.ui.components.FhSettingsRow
import dev.finhorizons.ui.strings.Strings
import dev.finhorizons.ui.viewmodel.AppViewModel

@Composable
fun PillowScreen(vm: AppViewModel, modifier: Modifier = Modifier) {
    var showStart by remember { mutableStateOf(false) }
    var showOp by remember { mutableStateOf(false) }
    var editOp by remember { mutableStateOf<PillowOp?>(null) }

    LazyColumn(
        modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        item { FhSectionHeader(Strings.t("pillow")) }
        item {
            FhCard(contentPadding = PaddingValues(vertical = 4.dp)) {
                FhSettingsRow(
                    headline = "${Strings.t("pillow_balance")}: ${vm.money(vm.pillowBalance)}",
                    supporting = "${Strings.t("pillow_start")}: ${vm.money(vm.pillowStartK)}",
                    icon = Icons.Default.Savings,
                    onClick = { showStart = true },
                    trailing = { FhChevron() },
                )
                Text(
                    Strings.t("pillow_hint"),
                    Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        item { FhSectionHeader(Strings.t("pillow_ops")) }
        item {
            FhCard(contentPadding = PaddingValues(vertical = 4.dp)) {
                FhSettingsRow(
                    headline = Strings.t("add_pillow_op"),
                    icon = Icons.Default.Add,
                    onClick = { showOp = true },
                    trailing = { FhChevron() },
                )
                vm.pillowOps.sortedByDescending { it.date }.forEach { op ->
                    FhDivider()
                    FhSettingsRow(
                        headline = "${RuFormats.formatDate(op.date)}${if (op.note.isNotEmpty()) " — ${op.note}" else ""}",
                        supporting = vm.money(op.amountK),
                        trailing = {
                            Row {
                                IconButton(onClick = { editOp = op }) { Icon(Icons.Default.Edit, contentDescription = Strings.t("edit_entry")) }
                                IconButton(onClick = { vm.deletePillowOp(op.id) }) { Icon(Icons.Default.Delete, contentDescription = Strings.t("delete")) }
                            }
                        },
                    )
                }
            }
        }
    }

    if (showStart) PillowStartDialog(vm, onDismiss = { showStart = false })
    if (showOp) PillowOpDialog(vm, op = null, onDismiss = { showOp = false })
    editOp?.let { op -> PillowOpDialog(vm, op = op, onDismiss = { editOp = null }) }
}

@Composable
private fun PillowStartDialog(vm: AppViewModel, onDismiss: () -> Unit) {
    var start by remember { mutableStateOf(Money.formatRu(vm.pillowStartK)) }
    FhAlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(Strings.t("pillow")) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("${Strings.t("pillow_balance")}: ${vm.money(vm.pillowBalance)}")
                OutlinedTextField(start, { start = it }, label = { Text("${Strings.t("pillow_start")}, ₽") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Text(Strings.t("pillow_hint"), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        },
        confirmButton = {
            TextButton(onClick = {
                vm.setPillowStart(Money.parseRu(start) ?: vm.pillowStartK)
                onDismiss()
            }) { Text(Strings.t("save")) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(Strings.t("cancel")) } },
    )
}

@Composable
private fun PillowOpDialog(vm: AppViewModel, op: PillowOp?, onDismiss: () -> Unit) {
    var date by remember { mutableStateOf(RuFormats.formatDate(op?.date ?: vm.today())) }
    var amount by remember { mutableStateOf(op?.let { Money.formatRu(it.amountK) } ?: "") }
    var note by remember { mutableStateOf(op?.note ?: "") }
    FhAlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (op == null) Strings.t("add_pillow_op") else Strings.t("edit_entry")) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(date, { date = it }, label = { Text(Strings.t("date")) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(amount, { amount = it }, label = { Text("${Strings.t("amount")}, ₽ (>0 — ${Strings.t("pillow_in")}, <0 — ${Strings.t("pillow_out")})") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(note, { note = it }, label = { Text(Strings.t("note")) }, modifier = Modifier.fillMaxWidth())
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val k = Money.parseRu(amount) ?: 0L
                val d = RuFormats.parseDate(date) ?: (op?.date ?: vm.today())
                if (k != 0L) {
                    if (op == null) vm.addPillowOp(d, k, note) else vm.updatePillowOp(op, d, k, note)
                }
                onDismiss()
            }) { Text(Strings.t("save")) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(Strings.t("cancel")) } },
    )
}

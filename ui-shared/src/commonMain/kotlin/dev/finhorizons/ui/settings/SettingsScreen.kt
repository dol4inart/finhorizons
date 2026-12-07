package dev.finhorizons.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Article
import androidx.compose.material.icons.filled.ColorLens
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.TableView
import androidx.compose.material.icons.filled.GridOn
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import dev.finhorizons.core.finance.RuFormats
import dev.finhorizons.core.model.Money
import dev.finhorizons.ui.components.FhAlertDialog
import dev.finhorizons.ui.components.FhDateField
import dev.finhorizons.ui.components.FhCard
import dev.finhorizons.ui.components.FhChevron
import dev.finhorizons.ui.components.FhDivider
import dev.finhorizons.ui.components.FhSectionHeader
import dev.finhorizons.ui.components.FhSettingsRow
import dev.finhorizons.ui.strings.Strings
import dev.finhorizons.ui.viewmodel.AppViewModel
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

@Composable
fun SettingsScreen(
    vm: AppViewModel,
    snackbarHostState: SnackbarHostState,
    scope: CoroutineScope,
    onNavigate: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    var showStart by remember { mutableStateOf(false) }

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
                    trailing = { FhChevron() },
                )
            }
        }
        item { FhSectionHeader(Strings.t("section_theme")) }
        item { NavCard(Strings.t("section_theme"), Icons.Default.ColorLens) { onNavigate("appearance") } }
        item { FhSectionHeader(Strings.t("section_flow_appearance")) }
        item { NavCard(Strings.t("section_flow_appearance"), Icons.Default.Visibility) { onNavigate("flow") } }
        item { FhSectionHeader(Strings.t("language")) }
        item { NavCard(Strings.t("language"), Icons.Default.Language) { onNavigate("language") } }
        item { FhSectionHeader(Strings.t("articles")) }
        item { NavCard(Strings.t("articles"), Icons.Default.Article) { onNavigate("articles") } }
        item { FhSectionHeader(Strings.t("security")) }
        item { NavCard(Strings.t("security"), Icons.Default.Lock) { onNavigate("security") } }
        item { FhSectionHeader(Strings.t("backups")) }
        item { NavCard(Strings.t("backups"), Icons.Default.Save) { onNavigate("backups") } }
        item { FhSectionHeader(Strings.t("export")) }
        item {
            FhCard(contentPadding = PaddingValues(vertical = 4.dp)) {
                FhSettingsRow(
                    headline = Strings.t("export_csv"),
                    icon = Icons.Default.TableView,
                    onClick = { vm.platform.shareBytes(vm.exportCsvBytes(), "money_plan.csv", "text/csv") },
                    trailing = { FhChevron() },
                )
                FhDivider()
                FhSettingsRow(
                    headline = Strings.t("export_xlsx"),
                    icon = Icons.Default.GridOn,
                    onClick = { vm.platform.shareBytes(vm.exportXlsxBytes(), "money_plan.xlsx", "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet") },
                    trailing = { FhChevron() },
                )
                FhDivider()
                FhSettingsRow(
                    headline = Strings.t("share_db"),
                    icon = Icons.Default.Share,
                    onClick = { vm.shareDb() },
                    trailing = { FhChevron() },
                )
                FhDivider()
                FhSettingsRow(
                    headline = Strings.t("import_universal"),
                    icon = Icons.Default.TableView,
                    onClick = { onNavigate("import_universal") },
                    trailing = { FhChevron() },
                )
                FhDivider()
                FhSettingsRow(
                    headline = Strings.t("import_master"),
                    icon = Icons.Default.TableView,
                    onClick = { onNavigate("import_master") },
                    trailing = { FhChevron() },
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
                    trailing = { FhChevron() },
                )
                FhDivider()
                FhSettingsRow(
                    headline = Strings.t("backup_now"),
                    icon = Icons.Default.Save,
                    onClick = { vm.backupNow(); scope.launch { snackbarHostState.showSnackbar(Strings.t("backup_done")) } },
                    trailing = { FhChevron() },
                )
            }
        }
        item { FhSectionHeader(Strings.t("recurring")) }
        item { NavCard(Strings.t("recurring"), Icons.Default.Repeat) { onNavigate("recurring") } }
        item { FhSectionHeader(Strings.t("checks")) }
        item { NavCard(Strings.t("checks"), Icons.Default.Flag) { onNavigate("checks") } }
        item { FhSectionHeader(Strings.t("about")) }
        item { NavCard(Strings.t("about"), Icons.Default.Info) { onNavigate("about") } }
    }

    if (showStart) StartDialog(vm, onDismiss = { showStart = false })
}

@Composable
private fun NavCard(title: String, icon: ImageVector, onClick: () -> Unit) {
    FhCard(contentPadding = PaddingValues(vertical = 4.dp)) {
        FhSettingsRow(headline = title, icon = icon, onClick = onClick, trailing = { FhChevron() })
    }
}

@Composable
private fun StartDialog(vm: AppViewModel, onDismiss: () -> Unit) {
    var balance by remember { mutableStateOf(Money.formatRu(vm.startK)) }
    var date by remember { mutableStateOf(RuFormats.formatDate(vm.settings.periodStart)) }
    var note by remember { mutableStateOf(vm.settings.startNote) }
    FhAlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(Strings.t("start")) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(balance, { balance = it }, label = { Text("${Strings.t("start_balance")}, ₽") }, singleLine = true)
                FhDateField(date, { date = it }, Strings.t("start_date"), Modifier.fillMaxWidth())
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

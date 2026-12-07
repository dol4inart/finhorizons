package dev.finhorizons.ui.settings

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import dev.finhorizons.core.io.UniversalImportService
import dev.finhorizons.core.io.UniversalMapping
import dev.finhorizons.core.io.UniversalRow
import dev.finhorizons.core.io.XlsxIO
import dev.finhorizons.ui.components.FhCard
import dev.finhorizons.ui.components.FhSectionHeader
import dev.finhorizons.ui.strings.Strings
import dev.finhorizons.ui.viewmodel.AppViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import androidx.compose.runtime.rememberCoroutineScope

private val FIELDS = listOf(
    "date" to "ui_field_date",
    "name" to "ui_field_name",
    "article" to "ui_field_article",
    "amount" to "ui_field_amount",
    "plan" to "ui_field_plan",
    "fact" to "ui_field_fact",
    "note" to "ui_field_note",
)
private val REQUIRED = setOf("date", "name", "article")

@Composable
fun UniversalImportScreen(
    vm: AppViewModel,
    snackbarHostState: SnackbarHostState,
    scope: kotlinx.coroutines.CoroutineScope,
    modifier: Modifier = Modifier,
) {
    var grid by remember { mutableStateOf<List<List<String>>?>(null) }
    var headerRow by remember { mutableStateOf(true) }
    var mapping by remember { mutableStateOf(mapOf<String, Int>()) }
    var rows by remember { mutableStateOf<List<UniversalRow>?>(null) }
    var unknownKinds by remember { mutableStateOf(mapOf<String, Boolean>()) }
    var busy by remember { mutableStateOf(false) }

    fun pickFile() {
        busy = true
        scope.launch {
            val picked = withContext(Dispatchers.IO) { vm.platform.pickBytes("*/*") }
            if (picked != null) {
                dev.finhorizons.ui.AppLog.add("universal import: file picked \"${picked.first}\" (${picked.second.size} bytes)")
                try {
                    val g = withContext(Dispatchers.Default) {
                        UniversalImportService.grid(XlsxIO.read(picked.second))
                    }
                    if (g.isEmpty()) {
                        dev.finhorizons.ui.AppLog.add("universal import: no sheets/rows")
                        snackbarHostState.showSnackbar(Strings.t("import_empty"))
                    } else {
                        dev.finhorizons.ui.AppLog.add("universal import: grid ${g.size} rows x ${g.maxOfOrNull { it.size } ?: 0} cols")
                        grid = g
                        rows = null
                        // auto-suggest header: second row has parseable date, first doesn't
                        headerRow = suggestHeader(g)
                        mapping = autoMap(g, headerRow)
                        dev.finhorizons.ui.AppLog.add("universal import: headerRow=$headerRow, autoMap=$mapping")
                    }
                } catch (e: Throwable) {
                    dev.finhorizons.ui.AppLog.exception("universal import: failed to read file", e)
                    snackbarHostState.showSnackbar(Strings.t("import_read_failed"))
                }
            }
            busy = false
        }
    }

    Column(modifier.fillMaxSize().padding(horizontal = 16.dp)) {
        FhSectionHeader(Strings.t("import_universal"))
        val g = grid
        if (g == null) {
            Button(onClick = { pickFile() }, enabled = !busy, modifier = Modifier.padding(top = 12.dp)) {
                Text(Strings.t("import_pick"))
            }
            Text(
                Strings.t("import_universal_hint"),
                Modifier.padding(top = 8.dp),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            return@Column
        }

        Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
            Checkbox(checked = headerRow, onCheckedChange = { headerRow = it; mapping = autoMap(g, headerRow) })
            Text(Strings.t("import_first_row_header"))
        }

        // preview
        FhCard(contentPadding = PaddingValues(8.dp), modifier = Modifier.fillMaxWidth()) {
            Text(Strings.t("import_preview"), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Column(Modifier.horizontalScroll(rememberScrollState())) {
                g.take(12).forEachIndexed { ri, row ->
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        row.take(10).forEach { cell ->
                            Text(cell.ifEmpty { "·" }, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(vertical = 1.dp))
                        }
                    }
                }
            }
        }

        val parsed = rows
        if (parsed == null) {
            // mapping step
            MappingSection(g, headerRow, mapping) { field, col -> mapping = mapping + (field to col) }
            val amountReady = (mapping["amount"] ?: -1) >= 0 || (mapping["plan"] ?: -1) >= 0
            val ready = REQUIRED.all { (mapping[it] ?: -1) >= 0 } && amountReady
            Button(
                onClick = {
                    rows = UniversalImportService.parse(g, UniversalMapping(
                        dateCol = mapping["date"] ?: -1,
                        nameCol = mapping["name"] ?: -1,
                        articleCol = mapping["article"] ?: -1,
                        amountCol = mapping["amount"] ?: -1,
                        planCol = mapping["plan"] ?: -1,
                        factCol = mapping["fact"] ?: -1,
                        noteCol = mapping["note"] ?: -1,
                        firstRowIsHeader = headerRow,
                    ))
                },
                enabled = ready,
                modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
            ) {
                dev.finhorizons.ui.AppLog.add("universal import: parse with mapping=$mapping headerRow=$headerRow")
                Text(Strings.t("onboarding_next"))
            }
        } else {
            // summary + unknown article kinds + apply
            val ok = parsed.filter { !it.skipped }
            val bad = parsed.filter { it.skipped }
            Text("${Strings.t("import_rows_ok")}: ${ok.size}", Modifier.padding(top = 8.dp), style = MaterialTheme.typography.bodyMedium)
            if (bad.isNotEmpty()) {
                Text(
                    "${Strings.t("import_rows_skipped")}: ${bad.joinToString { it.rowNo.toString() }}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                )
            }
            val existingArticles = vm.articles.map { it.name.trim().lowercase() }
            val unknown = ok.map { it.article.trim().lowercase() }.filter { it.isNotBlank() }.distinct()
                .filterNot { a -> existingArticles.any { it == a } }
            if (unknown.isNotEmpty()) {
                Text(Strings.t("import_unknown_articles"), Modifier.padding(top = 8.dp), style = MaterialTheme.typography.titleSmall)
                unknown.forEach { name ->
                    Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                        Text(name, Modifier.weight(1f))
                        RadioButton(
                            selected = unknownKinds[name] == true,
                            onClick = { unknownKinds = unknownKinds + (name to true) },
                        )
                        Text(Strings.t("articles_income"))
                        RadioButton(
                            selected = unknownKinds[name] == false,
                            onClick = { unknownKinds = unknownKinds + (name to false) },
                        )
                        Text(Strings.t("articles_expenses"))
                    }
                }
            }
            if (ok.isNotEmpty()) {
                FilledTonalButton(
                    onClick = {
                        try {
                            val added = vm.applyUniversalImport(ok, unknownKinds)
                            dev.finhorizons.ui.AppLog.add("universal import: applied $added rows, unknownKinds=$unknownKinds")
                            rows = null
                            grid = null
                            scope.launch { snackbarHostState.showSnackbar("${Strings.t("import_db_done")}: $added") }
                        } catch (e: Throwable) {
                            dev.finhorizons.ui.AppLog.exception("universal import: apply failed", e)
                            scope.launch { snackbarHostState.showSnackbar(Strings.t("import_read_failed")) }
                        }
                    },
                    enabled = unknown.all { unknownKinds.containsKey(it) },
                    modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                ) { Text(Strings.t("import_apply")) }
            }
            TextButton(onClick = { rows = null }) { Text(Strings.t("back")) }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MappingSection(
    grid: List<List<String>>,
    headerRow: Boolean,
    mapping: Map<String, Int>,
    onMap: (String, Int) -> Unit,
) {
    val headers = grid.firstOrNull().orEmpty()
    val colCount = grid.maxOfOrNull { it.size } ?: 0
    fun colLabel(i: Int): String {
        val h = headers.getOrNull(i)?.trim().orEmpty()
        return if (headerRow && h.isNotEmpty()) h else "${Strings.t("import_column")} ${i + 1}"
    }
    LazyColumn(Modifier.fillMaxWidth(), contentPadding = PaddingValues(vertical = 8.dp)) {
        itemsIndexed(FIELDS) { _, (field, labelKey) ->
            var expanded by remember { mutableStateOf(false) }
            val required = field in REQUIRED
            Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                Text(
                    Strings.t(labelKey) + if (required) " *" else "",
                    Modifier.weight(1f),
                    style = MaterialTheme.typography.bodyMedium,
                )
                ExposedDropdownMenuBox(expanded = expanded, onExpandedChange = { expanded = it }, modifier = Modifier.weight(1.2f)) {
                    OutlinedTextField(
                        value = if ((mapping[field] ?: -1) >= 0) colLabel(mapping[field]!!) else "—",
                        onValueChange = {},
                        readOnly = true,
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded) },
                        modifier = Modifier.fillMaxWidth().menuAnchor(),
                    )
                    androidx.compose.material3.DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                        DropdownMenuItem(
                            text = { Text("—") },
                            onClick = { onMap(field, -1); expanded = false },
                        )
                        (0 until colCount).forEach { i ->
                            DropdownMenuItem(
                                text = { Text(colLabel(i)) },
                                onClick = { onMap(field, i); expanded = false },
                            )
                        }
                    }
                }
            }
        }
    }
}

private fun suggestHeader(grid: List<List<String>>): Boolean {
    if (grid.size < 2) return false
    val first = grid[0]
    val second = grid[1]
    val dateCols = (0 until maxOf(first.size, second.size)).filter { c ->
        UniversalImportService.parseDate(first.getOrNull(c).orEmpty()) == null &&
            UniversalImportService.parseDate(second.getOrNull(c).orEmpty()) != null
    }
    return dateCols.isNotEmpty()
}

private fun autoMap(grid: List<List<String>>, headerRow: Boolean): Map<String, Int> {
    val headers = (if (headerRow) grid.firstOrNull() else null).orEmpty()
    val sample = grid.drop(if (headerRow) 1 else 0)
    fun find(pred: (String) -> Boolean): Int =
        headers.indexOfFirst(pred).takeIf { it >= 0 } ?: -1

    val dateCol = find {
        val l = it.trim().lowercase()
        l.contains("дата") || l.contains("date")
    }.takeIf { it >= 0 } ?: sample.firstOrNull()?.indexOfFirst { UniversalImportService.parseDate(it.trim()) != null } ?: -1

    val nameCol = find { val l = it.trim().lowercase(); l.contains("операция") || l.contains("наименование") || l.contains("name") }
    val articleCol = find { val l = it.trim().lowercase(); l.contains("статья") || l.contains("категория") || l.contains("article") }
    val planCol = find { val l = it.trim().lowercase(); l.contains("план") || l.contains("plan") }
    val factCol = find { val l = it.trim().lowercase(); l.contains("факт") || l.contains("fact") }
    val amountCol = find { val l = it.trim().lowercase(); l.contains("сумма") || l.contains("amount") }
    val noteCol = find { val l = it.trim().lowercase(); l.contains("примечание") || l.contains("заметка") || l.contains("note") }

    return mapOf(
        "date" to dateCol,
        "name" to nameCol,
        "article" to articleCol,
        "plan" to planCol,
        "fact" to factCol,
        "amount" to amountCol,
        "note" to noteCol,
    ).filterValues { it >= 0 }
}

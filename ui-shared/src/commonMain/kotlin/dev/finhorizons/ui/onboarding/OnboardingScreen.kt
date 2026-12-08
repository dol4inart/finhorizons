package dev.finhorizons.ui.onboarding

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Savings
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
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
import dev.finhorizons.ui.components.FhCard
import dev.finhorizons.ui.components.FhDateField
import dev.finhorizons.ui.settings.UniversalImportScreen
import dev.finhorizons.ui.strings.Strings
import dev.finhorizons.ui.viewmodel.AppViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import androidx.compose.material3.SnackbarHostState
import kotlinx.coroutines.launch
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.plus

@Composable
fun OnboardingScreen(vm: AppViewModel, modifier: Modifier = Modifier) {
    var page by remember { mutableStateOf(0) }
    val scope = rememberCoroutineScope()
    val snackbar = remember { SnackbarHostState() }

    Surface(modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column(
            Modifier.fillMaxSize().padding(24.dp).verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Spacer(Modifier.height(48.dp))
            when (page) {
                0 -> {
                    Icon(Icons.Default.Savings, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.height(72.dp))
                    Spacer(Modifier.height(16.dp))
                    Text(Strings.t("app_name"), style = MaterialTheme.typography.headlineMedium)
                    Spacer(Modifier.height(12.dp))
                    Text(Strings.t("onboarding_welcome"), style = MaterialTheme.typography.bodyLarge)
                    Spacer(Modifier.height(24.dp))
                    Button(onClick = { page = 1 }, Modifier.fillMaxWidth()) { Text(Strings.t("onboarding_next")) }
                }
                1 -> {
                    Text(Strings.t("onboarding_start_title"), style = MaterialTheme.typography.headlineSmall)
                    Spacer(Modifier.height(16.dp))
                    FhCard(onClick = { page = 2 }, contentPadding = androidx.compose.foundation.layout.PaddingValues(16.dp), modifier = Modifier.fillMaxWidth()) {
                        Text(Strings.t("onboarding_import_db"), style = MaterialTheme.typography.titleMedium)
                        Text(Strings.t("onboarding_import_db_hint"), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Spacer(Modifier.height(8.dp))
                    FhCard(onClick = { page = 3 }, contentPadding = androidx.compose.foundation.layout.PaddingValues(16.dp), modifier = Modifier.fillMaxWidth()) {
                        Text(Strings.t("onboarding_import_xlsx"), style = MaterialTheme.typography.titleMedium)
                        Text(Strings.t("onboarding_import_xlsx_hint"), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Spacer(Modifier.height(8.dp))
                    FhCard(onClick = { page = 4 }, contentPadding = androidx.compose.foundation.layout.PaddingValues(16.dp), modifier = Modifier.fillMaxWidth()) {
                        Text(Strings.t("onboarding_setup_new"), style = MaterialTheme.typography.titleMedium)
                        Text(Strings.t("onboarding_setup_new_hint"), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Spacer(Modifier.height(16.dp))
                    TextButton(onClick = { vm.completeOnboarding() }) { Text(Strings.t("onboarding_skip")) }
                }
                2 -> {
                    Text(Strings.t("onboarding_import_db"), style = MaterialTheme.typography.headlineSmall)
                    Spacer(Modifier.height(12.dp))
                    Text(Strings.t("onboarding_import_db_hint"), style = MaterialTheme.typography.bodyMedium)
                    Spacer(Modifier.height(16.dp))
                    var busy by remember { mutableStateOf(false) }
                    Button(
                        onClick = {
                            busy = true
                            scope.launch {
                                val picked = withContext(Dispatchers.IO) { vm.platform.pickBytes("*/*") }
                                var ok = false
                                if (picked != null) ok = vm.importDatabase(picked.second)
                                busy = false
                                if (ok) {
                                    vm.completeOnboarding()
                                } else {
                                    snackbar.showSnackbar(Strings.t("import_db_bad"))
                                }
                            }
                        },
                        enabled = !busy,
                        modifier = Modifier.fillMaxWidth(),
                    ) { Text(Strings.t("import_pick")) }
                    TextButton(onClick = { page = 1 }) { Text(Strings.t("back")) }
                }
                3 -> {
                    Text(Strings.t("onboarding_import_xlsx"), style = MaterialTheme.typography.headlineSmall)
                    Spacer(Modifier.height(8.dp))
                    UniversalImportScreen(vm, snackbar, scope, Modifier.fillMaxWidth())
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        TextButton(onClick = { page = 1 }) { Text(Strings.t("back")) }
                        FilledTonalButton(onClick = { vm.completeOnboarding() }) { Text(Strings.t("onboarding_done")) }
                    }
                }
                4 -> {
                    Text(Strings.t("onboarding_setup_new"), style = MaterialTheme.typography.headlineSmall)
                    Spacer(Modifier.height(12.dp))
                    val today = vm.today()
                    val defaultEnd = today.plus(6, DateTimeUnit.MONTH)
                    var startDateText by remember { mutableStateOf(RuFormats.formatDate(today)) }
                    var balanceText by remember { mutableStateOf("") }
                    var horizonText by remember { mutableStateOf(RuFormats.formatDate(defaultEnd)) }
                    var seed by remember { mutableStateOf(true) }
                    FhDateField(
                        startDateText,
                        { startDateText = it },
                        Strings.t("onboarding_start_date"),
                        Modifier.fillMaxWidth(),
                        supportingText = { Text(Strings.t("onboarding_start_date_hint")) },
                    )
                    OutlinedTextField(
                        balanceText,
                        { balanceText = it },
                        label = { Text(Strings.t("onboarding_start_balance")) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        supportingText = { Text(Strings.t("onboarding_start_balance_hint")) },
                    )
                    Spacer(Modifier.height(8.dp))
                    FhDateField(
                        horizonText,
                        { horizonText = it },
                        Strings.t("onboarding_horizon"),
                        Modifier.fillMaxWidth(),
                        supportingText = { Text(Strings.t("onboarding_horizon_hint")) },
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = seed, onCheckedChange = { seed = it })
                        Text(Strings.t("onboarding_seed_articles"))
                    }
                    Spacer(Modifier.height(8.dp))
                    Text(Strings.t("onboarding_later_hint"), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.height(16.dp))
                    Button(
                        onClick = {
                            val date = RuFormats.parseDate(horizonText) ?: defaultEnd
                            val startDate = RuFormats.parseDate(startDateText) ?: today
                            val balance = dev.finhorizons.core.model.Money.parseRu(balanceText) ?: 0L
                            if (seed) vm.seedBasicArticles()
                            vm.setHorizonEnd(date)
                            vm.saveSettings(vm.settings.copy(periodStart = startDate, startBalanceK = balance))
                            vm.completeOnboarding()
                        },
                        modifier = Modifier.fillMaxWidth(),
                    ) { Text(Strings.t("onboarding_start")) }
                    TextButton(onClick = { page = 1 }) { Text(Strings.t("back")) }
                }
            }
            Spacer(Modifier.height(32.dp))
        }
    }
}

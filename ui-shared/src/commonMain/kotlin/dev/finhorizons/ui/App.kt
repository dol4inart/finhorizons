package dev.finhorizons.ui

import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.List
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Summarize
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.material3.ExperimentalMaterial3Api
import dev.finhorizons.core.repo.CoreRepository
import dev.finhorizons.ui.flow.FlowScreen
import dev.finhorizons.ui.settings.SettingsScreen
import dev.finhorizons.ui.strings.Strings
import dev.finhorizons.ui.summary.SummaryScreen
import dev.finhorizons.ui.theme.FinHorizonsTheme
import dev.finhorizons.ui.viewmodel.AppViewModel
import kotlinx.coroutines.CoroutineScope

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FinHorizonsApp(repo: CoreRepository, platform: PlatformActions) {
    val vm = remember { AppViewModel(repo, platform) }
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    FinHorizonsTheme(vm.settings.theme, vm.settings.dynamicColor) {
        var tab by remember { mutableStateOf(0) }
        Scaffold(
            topBar = {
                TopAppBar(title = {
                    Text(
                        when (tab) {
                            0 -> Strings.t("flow")
                            1 -> Strings.t("summary")
                            else -> Strings.t("settings")
                        },
                    )
                })
            },
            bottomBar = {
                NavigationBar {
                    NavigationBarItem(
                        selected = tab == 0,
                        onClick = { tab = 0 },
                        icon = { Icon(Icons.Default.List, contentDescription = null) },
                        label = { Text(Strings.t("flow")) },
                    )
                    NavigationBarItem(
                        selected = tab == 1,
                        onClick = { tab = 1 },
                        icon = { Icon(Icons.Default.Summarize, contentDescription = null) },
                        label = { Text(Strings.t("summary")) },
                    )
                    NavigationBarItem(
                        selected = tab == 2,
                        onClick = { tab = 2 },
                        icon = { Icon(Icons.Default.Settings, contentDescription = null) },
                        label = { Text(Strings.t("settings")) },
                    )
                }
            },
            snackbarHost = { SnackbarHost(snackbarHostState) },
        ) { padding ->
            when (tab) {
                0 -> FlowScreen(vm, snackbarHostState, scope, Modifier.padding(padding))
                1 -> SummaryScreen(vm, Modifier.padding(padding))
                else -> SettingsScreen(vm, snackbarHostState, scope, Modifier.padding(padding))
            }
        }
    }
}

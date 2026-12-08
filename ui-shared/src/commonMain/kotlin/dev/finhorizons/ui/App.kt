package dev.finhorizons.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.List
import androidx.compose.material.icons.filled.QueryStats
import androidx.compose.material.icons.filled.Savings
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Summarize
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton

import dev.finhorizons.ui.components.FhAlertDialog
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import dev.finhorizons.core.repo.CoreRepository
import dev.finhorizons.ui.analysis.AnalysisScreen
import dev.finhorizons.ui.analysis.AnalysisSandboxHeader
import dev.finhorizons.ui.flow.FlowScreen
import dev.finhorizons.ui.onboarding.OnboardingScreen
import dev.finhorizons.ui.pillow.PillowScreen
import dev.finhorizons.ui.settings.SettingsScreen
import dev.finhorizons.ui.security.LockScreen
import dev.finhorizons.ui.settings.SettingsSubPage
import dev.finhorizons.ui.splash.SplashScreen
import dev.finhorizons.ui.strings.Strings
import dev.finhorizons.ui.summary.SummaryScreen
import dev.finhorizons.ui.theme.FinHorizonsTheme
import dev.finhorizons.ui.viewmodel.AppViewModel
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun FinHorizonsApp(repoFactory: suspend () -> CoreRepository, platform: PlatformActions) {
    var vm by remember { mutableStateOf<AppViewModel?>(null) }
    if (vm == null) {
        LaunchedEffect(Unit) {
            val v = withContext(Dispatchers.Default) { AppViewModel(repoFactory(), platform) }
            v.loadInitial()
            vm = v
        }
    }
    val currentVm = vm
    FinHorizonsTheme(currentVm?.settings?.theme ?: "auto", currentVm?.settings?.dynamicColor ?: true) {
        if (currentVm == null) {
            SplashScreen(Modifier.fillMaxSize())
            return@FinHorizonsTheme
        }
        val vm = currentVm
        val darkTheme = when (vm.settings.theme) {
            "dark" -> true
            "auto" -> androidx.compose.foundation.isSystemInDarkTheme()
            else -> false
        }
        androidx.compose.runtime.SideEffect { platform.setStatusBarIconsDark(darkTheme) }
        if (!vm.onboardingDone) {
            OnboardingScreen(vm, Modifier.fillMaxSize())
            return@FinHorizonsTheme
        }
        LaunchedEffect(vm) {
            vm.checkForUpdates(manual = false)
        }
        vm.pendingUpdate?.let { info ->
            val downloading = vm.updateProgress >= 0
            FhAlertDialog(
                onDismissRequest = { if (!downloading) vm.pendingUpdate = null },
                title = { Text(Strings.t("update_available")) },
                text = {
                    androidx.compose.foundation.layout.Column {
                        Text("v${info.version}")
                        if (downloading) {
                            Spacer(Modifier.height(12.dp))
                            LinearProgressIndicator(
                                progress = { vm.updateProgress / 100f },
                                modifier = Modifier.fillMaxWidth(),
                            )
                            Text(
                                Strings.t("update_downloading") + " ${vm.updateProgress}%",
                                style = MaterialTheme.typography.bodySmall,
                            )
                        }
                    }
                },
                confirmButton = {
                    TextButton(
                        onClick = { vm.startUpdateDownload() },
                        enabled = !downloading,
                    ) { Text(Strings.t("update_download")) }
                },
                dismissButton = {
                    TextButton(
                        onClick = { vm.pendingUpdate = null },
                        enabled = !downloading,
                    ) { Text(Strings.t("update_later")) }
                },
            )
        }
        if (vm.securityPinSet && !vm.unlocked) {
            FinHorizonsTheme(vm.settings.theme, vm.settings.dynamicColor) {
                LockScreen(vm, Modifier.fillMaxSize())
            }
            return@FinHorizonsTheme
        }
        LaunchedEffect(vm.settings.backupMode, vm.settings.backupEveryDays, vm.settings.backupAtTime) {
            if (vm.settings.backupMode == "scheduled" && platform.scheduledBackupSupported()) {
                platform.scheduleBackups(vm.settings.backupEveryDays, vm.settings.backupAtTime)
            } else {
                platform.cancelScheduledBackups()
            }
        }
        val lifecycleScope = rememberCoroutineScope()
        DisposableEffect(vm) {
            UiBackState.onExit = {
                vm.onAppExit()
                if (vm.securityPinSet && vm.lockTimeoutSeconds() == 0) vm.lockNow()
                vm.noteBackground()
            }
            UiBackState.onResume = {
                vm.onAppResume()
                lifecycleScope.launch {
                    withContext(Dispatchers.Default) { vm.reloadIfUnlocked() }
                }
            }
            onDispose {
                UiBackState.onExit = null
                UiBackState.onResume = null
            }
        }
        val snackbarHostState = remember { SnackbarHostState() }
        val scope = rememberCoroutineScope()
        var tab by remember { mutableStateOf(0) }
        var settingsPage by remember { mutableStateOf<String?>(null) }
        SideEffect {
            UiBackState.subPageOpen = settingsPage != null
            UiBackState.closeSubPage = { settingsPage = null }
        }
        val title = when (settingsPage) {
            "appearance" -> Strings.t("section_theme")
            "security" -> Strings.t("security")
            "backups" -> Strings.t("backups")
            "import_master" -> Strings.t("import_master")
            "flow" -> Strings.t("section_flow_appearance")
            "language" -> Strings.t("language")
            "articles" -> Strings.t("articles")
            "recurring" -> Strings.t("recurring")
            "checks" -> Strings.t("checks")
            "about" -> Strings.t("about")
            else -> when (tab) {
                0 -> Strings.t("flow")
                1 -> Strings.t("analysis")
                2 -> Strings.t("summary")
                3 -> Strings.t("pillow")
                else -> Strings.t("settings")
            }
        }
        Scaffold(
            containerColor = MaterialTheme.colorScheme.background,
            topBar = {
                val compact = settingsPage == null && tab == 1
                Row(
                    Modifier
                        .fillMaxWidth()
                        .background(MaterialTheme.colorScheme.background)
                        .statusBarsPadding()
                        .padding(
                            start = 20.dp,
                            end = 8.dp,
                            top = if (compact) 2.dp else 16.dp,
                            bottom = if (compact) 0.dp else 10.dp,
                        ),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (settingsPage != null) {
                        IconButton(onClick = { settingsPage = null }) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = Strings.t("back"), tint = MaterialTheme.colorScheme.onBackground)
                        }
                        Text(title, style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onBackground)
                    } else if (compact) {
                        // Analysis: compact pinned top bar — small title + sandbox chip in one thin line
                        Text(title, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onBackground)
                        Spacer(Modifier.weight(1f))
                        AnalysisSandboxHeader(vm, Modifier.padding(end = 4.dp))
                    } else {
                        Text(title, style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onBackground)
                    }
                }
            },
            bottomBar = {
                NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
                    NavigationBarItem(
                        selected = tab == 0,
                        onClick = { tab = 0; settingsPage = null },
                        icon = { Icon(Icons.Default.List, contentDescription = null) },
                        label = { Text(Strings.t("flow")) },
                    )
                    NavigationBarItem(
                        selected = tab == 1,
                        onClick = { tab = 1; settingsPage = null },
                        icon = { Icon(Icons.Default.QueryStats, contentDescription = null) },
                        label = { Text(Strings.t("analysis")) },
                    )
                    NavigationBarItem(
                        selected = tab == 2,
                        onClick = { tab = 2; settingsPage = null },
                        icon = { Icon(Icons.Default.Summarize, contentDescription = null) },
                        label = { Text(Strings.t("summary")) },
                    )
                    NavigationBarItem(
                        selected = tab == 3,
                        onClick = { tab = 3; settingsPage = null },
                        icon = { Icon(Icons.Default.Savings, contentDescription = null) },
                        label = { Text(Strings.t("pillow")) },
                    )
                    NavigationBarItem(
                        selected = tab == 4,
                        onClick = { tab = 4; settingsPage = null },
                        icon = { Icon(Icons.Default.Settings, contentDescription = null) },
                        label = { Text(Strings.t("settings")) },
                    )
                }
            },
            snackbarHost = { SnackbarHost(snackbarHostState) },
        ) { padding ->
            when (tab) {
                0 -> FlowScreen(vm, snackbarHostState, scope, Modifier.padding(padding))
                1 -> AnalysisScreen(vm, Modifier.padding(padding))
                2 -> SummaryScreen(vm, Modifier.padding(padding))
                3 -> PillowScreen(vm, Modifier.padding(padding))
                4 -> if (settingsPage == null) {
                    SettingsScreen(vm, snackbarHostState, scope, onNavigate = { settingsPage = it }, Modifier.padding(padding))
                } else {
                    SettingsSubPage(vm, settingsPage!!, snackbarHostState, scope, Modifier.padding(padding))
                }
                else -> {}
            }
        }
    }
}

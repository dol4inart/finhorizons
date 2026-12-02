package dev.finhorizons.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.List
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
import dev.finhorizons.ui.AppLog
import dev.finhorizons.ui.flow.FlowScreen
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
import dev.finhorizons.ui.security.PreLoadLockScreen
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun FinHorizonsApp(repoFactory: suspend (String?) -> CoreRepository, platform: PlatformActions) {
    var vm by remember { mutableStateOf<AppViewModel?>(null) }
    var needPinBeforeLoad by remember { mutableStateOf(platform.isDbEncrypted()) }
    var wrongPinBeforeLoad by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    fun trySecret(secret: String) {
        scope.launch {
            try {
                val v = withContext(Dispatchers.Default) { AppViewModel(repoFactory(secret), platform) }
                v.loadInitial()
                v.unlock()
                vm = v
                needPinBeforeLoad = false
            } catch (e: Exception) {
                AppLog.add("db open with secret failed: $e")
                wrongPinBeforeLoad = true
            }
        }
    }
    if (needPinBeforeLoad) {
        FinHorizonsTheme("auto", true) {
            PreLoadLockScreen(
                wrong = wrongPinBeforeLoad,
                hasMasterWrap = platform.hasMasterWrap(),
                onPin = { secret -> trySecret(secret) },
                onMaster = { secret -> trySecret(secret) },
                modifier = Modifier.fillMaxSize(),
            )
        }
        return
    }
    if (vm == null) {
        LaunchedEffect(Unit) {
            val v = withContext(Dispatchers.Default) { AppViewModel(repoFactory(null), platform) }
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
        DisposableEffect(vm) {
            UiBackState.onExit = {
                vm.onAppExit()
                if (vm.securityPinSet) vm.lockNow()
            }
            onDispose { }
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
                1 -> Strings.t("summary")
                2 -> Strings.t("pillow")
                else -> Strings.t("settings")
            }
        }
        Scaffold(
            containerColor = MaterialTheme.colorScheme.background,
            topBar = {
                Row(
                    Modifier
                        .fillMaxWidth()
                        .background(MaterialTheme.colorScheme.background)
                        .statusBarsPadding()
                        .padding(start = 20.dp, end = 8.dp, top = 16.dp, bottom = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (settingsPage != null) {
                        IconButton(onClick = { settingsPage = null }) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = Strings.t("back"), tint = MaterialTheme.colorScheme.onBackground)
                        }
                    }
                    Text(title, style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onBackground)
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
                        icon = { Icon(Icons.Default.Summarize, contentDescription = null) },
                        label = { Text(Strings.t("summary")) },
                    )
                    NavigationBarItem(
                        selected = tab == 2,
                        onClick = { tab = 2; settingsPage = null },
                        icon = { Icon(Icons.Default.Savings, contentDescription = null) },
                        label = { Text(Strings.t("pillow")) },
                    )
                    NavigationBarItem(
                        selected = tab == 3,
                        onClick = { tab = 3; settingsPage = null },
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
                2 -> PillowScreen(vm, Modifier.padding(padding))
                3 -> if (settingsPage == null) {
                    SettingsScreen(vm, snackbarHostState, scope, onNavigate = { settingsPage = it }, Modifier.padding(padding))
                } else {
                    SettingsSubPage(vm, settingsPage!!, snackbarHostState, scope, Modifier.padding(padding))
                }
                else -> {}
            }
        }
    }
}

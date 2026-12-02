package dev.finhorizons.ui.security

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import dev.finhorizons.ui.components.FhAlertDialog
import dev.finhorizons.ui.components.SecretTextField
import dev.finhorizons.ui.strings.Strings
import dev.finhorizons.ui.viewmodel.AppViewModel

@Composable
fun LockScreen(vm: AppViewModel, modifier: Modifier = Modifier) {
    val cs = MaterialTheme.colorScheme
    var pin by remember { mutableStateOf("") }
    var error by remember { mutableStateOf(false) }
    var showMaster by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        if (vm.securityBiometric && vm.platform.biometricAvailable()) {
            vm.platform.authenticateBiometric { ok -> if (ok) vm.unlock() }
        }
    }

    Column(
        modifier.fillMaxSize().background(cs.background),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Text(Strings.t("app_name"), style = MaterialTheme.typography.headlineMedium, color = cs.onBackground)
        Text(
            if (error) Strings.t("lock_wrong_pin") else Strings.t("lock_enter_pin"),
            Modifier.padding(top = 8.dp, bottom = 16.dp),
            style = MaterialTheme.typography.bodyMedium,
            color = if (error) cs.error else cs.onSurfaceVariant,
        )
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            repeat(4) { i ->
                Box(
                    Modifier.size(14.dp).background(
                        if (i < pin.length) cs.primary else cs.surfaceVariant,
                        CircleShape,
                    ),
                )
            }
        }
        PinPad(
            Modifier.padding(top = 24.dp),
            onDigit = { d ->
                error = false
                if (pin.length < 4) {
                    pin += d.toString()
                    if (pin.length == 4) {
                        if (!vm.checkPin(pin)) {
                            error = true
                            pin = ""
                        }
                    }
                }
            },
            onBack = { if (pin.isNotEmpty()) pin = pin.dropLast(1) },
        )
        if (vm.hasMasterKey()) {
            TextButton(onClick = { showMaster = true }, Modifier.padding(top = 16.dp)) {
                Text(Strings.t("lock_forgot_pin"))
            }
        }
    }

    if (showMaster) {
        var key by remember { mutableStateOf("") }
        var bad by remember { mutableStateOf(false) }
        FhAlertDialog(
            onDismissRequest = { showMaster = false },
            title = { Text(Strings.t("lock_master_title")) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(Strings.t("lock_master_hint"))
                    SecretTextField(key, { key = it; bad = false }, Strings.t("lock_master_key"), isError = bad)
                    if (bad) Text(Strings.t("lock_master_bad"), color = MaterialTheme.colorScheme.error)
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    if (vm.unlockWithMaster(key)) {
                        showMaster = false
                    } else {
                        bad = true
                    }
                }) { Text(Strings.t("unlock")) }
            },
            dismissButton = { TextButton(onClick = { showMaster = false }) { Text(Strings.t("cancel")) } },
        )
    }
}

@Composable
internal fun PinPad(modifier: Modifier = Modifier, onDigit: (Int) -> Unit, onBack: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    Column(modifier, verticalArrangement = Arrangement.spacedBy(10.dp)) {
        listOf(
            listOf(1, 2, 3),
            listOf(4, 5, 6),
            listOf(7, 8, 9),
        ).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(18.dp)) {
                row.forEach { d ->
                    Surface(
                        shape = CircleShape,
                        color = cs.surfaceVariant,
                        modifier = Modifier.size(72.dp),
                        onClick = { onDigit(d) },
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(d.toString(), style = MaterialTheme.typography.headlineSmall, color = cs.onSurface)
                        }
                    }
                }
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(18.dp)) {
            Box(Modifier.size(72.dp))
            Surface(
                shape = CircleShape,
                color = cs.surfaceVariant,
                modifier = Modifier.size(72.dp),
                onClick = { onDigit(0) },
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text("0", style = MaterialTheme.typography.headlineSmall, color = cs.onSurface)
                }
            }
            Surface(
                shape = CircleShape,
                color = cs.surface,
                modifier = Modifier.size(72.dp),
                onClick = onBack,
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text("⌫", style = MaterialTheme.typography.headlineSmall, color = cs.onSurface)
                }
            }
        }
    }
}

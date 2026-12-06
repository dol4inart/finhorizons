package dev.finhorizons.ui.security

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Backspace
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.filled.Savings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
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
    val biometric = vm.securityBiometric && vm.platform.biometricAvailable()

    LaunchedEffect(Unit) {
        if (biometric) {
            vm.platform.authenticateBiometric { ok -> if (ok) vm.unlock() }
        }
    }

    Surface(modifier.fillMaxSize(), color = cs.background) {
        Column(
            Modifier
                .fillMaxSize()
                .padding(horizontal = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Spacer(Modifier.weight(1.1f))
            Surface(shape = CircleShape, color = cs.secondaryContainer, modifier = Modifier.size(72.dp)) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(Icons.Default.Savings, contentDescription = null, tint = cs.onSecondaryContainer, modifier = Modifier.size(34.dp))
                }
            }
            Spacer(Modifier.height(20.dp))
            Text(Strings.t("app_name"), style = MaterialTheme.typography.headlineSmall, color = cs.onBackground)
            Spacer(Modifier.height(8.dp))
            Text(
                if (error) Strings.t("lock_wrong_pin") else Strings.t("lock_enter_pin"),
                style = MaterialTheme.typography.bodyLarge,
                color = if (error) cs.error else cs.onSurfaceVariant,
            )
            Spacer(Modifier.height(28.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(20.dp)) {
                repeat(4) { i ->
                    Box(
                        Modifier
                            .size(14.dp)
                            .background(
                                when {
                                    i < pin.length -> cs.primary
                                    error -> cs.error
                                    else -> cs.outlineVariant
                                },
                                CircleShape,
                            ),
                    )
                }
            }
            Spacer(Modifier.height(32.dp))
            PinPad(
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
                onBiometric = { vm.platform.authenticateBiometric { ok -> if (ok) vm.unlock() } },
                showBiometric = biometric,
            )
            Spacer(Modifier.height(12.dp))
            if (vm.hasMasterKey()) {
                TextButton(onClick = { showMaster = true }) {
                    Text(Strings.t("lock_forgot_pin"))
                }
            }
            Spacer(Modifier.weight(1f))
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
private fun PinPad(
    onDigit: (Int) -> Unit,
    onBack: () -> Unit,
    onBiometric: () -> Unit,
    showBiometric: Boolean,
) {
    val cs = MaterialTheme.colorScheme
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        listOf(
            listOf(1, 2, 3),
            listOf(4, 5, 6),
            listOf(7, 8, 9),
        ).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(24.dp)) {
                row.forEach { d ->
                    PinKey(d.toString(), Modifier.weight(1f)) { onDigit(d) }
                }
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(24.dp), modifier = Modifier.fillMaxWidth()) {
            Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                if (showBiometric) {
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.surface,
                        modifier = Modifier.size(64.dp),
                        onClick = onBiometric,
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(Icons.Default.Fingerprint, contentDescription = Strings.t("security_biometric"), tint = cs.primary)
                        }
                    }
                }
            }
            PinKey("0", Modifier.weight(1f)) { onDigit(0) }
            Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.surface,
                    modifier = Modifier.size(64.dp),
                    onClick = onBack,
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(Icons.AutoMirrored.Filled.Backspace, contentDescription = null, tint = cs.onSurfaceVariant)
                    }
                }
            }
        }
    }
}

@Composable
private fun PinKey(label: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    Box(modifier, contentAlignment = Alignment.Center) {
        Surface(
            shape = CircleShape,
            color = cs.secondaryContainer,
            modifier = Modifier.size(64.dp),
            onClick = onClick,
        ) {
            Box(contentAlignment = Alignment.Center) {
                Text(label, style = MaterialTheme.typography.headlineMedium, color = cs.onSecondaryContainer)
            }
        }
    }
}

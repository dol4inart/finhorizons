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
import dev.finhorizons.ui.components.FhAlertDialog
import dev.finhorizons.ui.components.SecretTextField
import dev.finhorizons.ui.strings.Strings

@Composable
fun PreLoadLockScreen(
    wrong: Boolean,
    hasMasterWrap: Boolean,
    onPin: (String) -> Unit,
    onMaster: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val cs = MaterialTheme.colorScheme
    var pin by remember { mutableStateOf("") }
    var showMaster by remember { mutableStateOf(false) }

    Column(
        modifier.fillMaxSize().background(cs.background),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Text(Strings.t("app_name"), style = MaterialTheme.typography.headlineMedium, color = cs.onBackground)
        Text(
            if (wrong) Strings.t("lock_wrong_pin") else Strings.t("lock_enter_pin"),
            Modifier.padding(top = 8.dp, bottom = 16.dp),
            style = MaterialTheme.typography.bodyMedium,
            color = if (wrong) cs.error else cs.onSurfaceVariant,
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
                if (pin.length < 4) {
                    pin += d.toString()
                    if (pin.length == 4) {
                        onPin(pin)
                        pin = ""
                    }
                }
            },
            onBack = { if (pin.isNotEmpty()) pin = pin.dropLast(1) },
        )
        if (hasMasterWrap) {
            TextButton(onClick = { showMaster = true }, Modifier.padding(top = 16.dp)) {
                Text(Strings.t("lock_forgot_pin"))
            }
        }
    }

    if (showMaster) {
        var key by remember { mutableStateOf("") }
        FhAlertDialog(
            onDismissRequest = { showMaster = false },
            title = { Text(Strings.t("lock_master_title")) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(Strings.t("lock_master_hint"))
                    SecretTextField(key, { key = it }, Strings.t("lock_master_key"))
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    onMaster(key)
                    showMaster = false
                }) { Text(Strings.t("unlock")) }
            },
            dismissButton = { TextButton(onClick = { showMaster = false }) { Text(Strings.t("cancel")) } },
        )
    }
}

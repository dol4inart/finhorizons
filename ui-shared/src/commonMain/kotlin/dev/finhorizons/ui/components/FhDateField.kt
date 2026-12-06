package dev.finhorizons.ui.components

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import dev.finhorizons.core.finance.RuFormats
import dev.finhorizons.ui.strings.Strings
import kotlinx.datetime.LocalDate

fun maskDate(raw: String): String {
    val digits = raw.filter { it.isDigit() }.take(8)
    return buildString {
        digits.forEachIndexed { i, c ->
            append(c)
            if ((i == 1 || i == 3) && digits.length > i + 1) append('.')
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FhDateField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    supportingText: (@Composable () -> Unit)? = null,
) {
    var showPicker by remember { mutableStateOf(false) }
    var field by remember { mutableStateOf(TextFieldValue(value)) }
    LaunchedEffect(value) {
        if (field.text != value) field = TextFieldValue(value)
    }
    OutlinedTextField(
        value = field,
        onValueChange = { v ->
            val masked = maskDate(v.text)
            field = TextFieldValue(masked, TextRange(masked.length))
            if (masked != value) onValueChange(masked)
        },
        label = { Text(label) },
        singleLine = true,
        modifier = modifier,
        supportingText = supportingText,
        trailingIcon = {
            IconButton(onClick = { showPicker = true }) {
                Icon(Icons.Default.CalendarMonth, contentDescription = null)
            }
        },
    )
    if (showPicker) {
        val init = RuFormats.parseDate(value)
        val state = rememberDatePickerState(
            initialSelectedDateMillis = init?.let { it.toEpochDays() * 86_400_000L + 3_600_000L },
        )
        DatePickerDialog(
            onDismissRequest = { showPicker = false },
            confirmButton = {
                TextButton(onClick = {
                    val ms = state.selectedDateMillis
                    if (ms != null) {
                        val days = (ms / 86_400_000L).toInt()
                        onValueChange(RuFormats.formatDate(LocalDate.fromEpochDays(days)))
                    }
                    showPicker = false
                }) { Text(Strings.t("save")) }
            },
            dismissButton = { TextButton(onClick = { showPicker = false }) { Text(Strings.t("cancel")) } },
        ) {
            DatePicker(state = state)
        }
    }
}

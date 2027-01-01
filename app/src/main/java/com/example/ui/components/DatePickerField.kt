package com.example.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import com.example.domain.DateDisplayFormat

/**
 * Reusable read-only date field that displays dates in DD-MM-YYYY format and opens
 * the native Material 3 DatePickerDialog on tap. Internally reads/writes ISO YYYY-MM-DD.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SffDatePickerField(
    isoDate: String,
    onIsoDateSelected: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    confirmLabel: String = "OK",
    cancelLabel: String = "Cancel",
    testTag: String = "date_picker_field",
) {
    var showPicker by remember { mutableStateOf(false) }
    val displayText = remember(isoDate) { DateDisplayFormat.toDisplay(isoDate) }

    Box(modifier = modifier) {
        OutlinedTextField(
            value = displayText,
            onValueChange = {},
            readOnly = true,
            enabled = false,
            label = { Text(label) },
            trailingIcon = {
                Icon(
                    imageVector = Icons.Default.CalendarMonth,
                    contentDescription = label,
                    tint = MaterialTheme.colorScheme.primary,
                )
            },
            singleLine = true,
            colors = OutlinedTextFieldDefaults.colors(
                disabledTextColor = MaterialTheme.colorScheme.onSurface,
                disabledBorderColor = MaterialTheme.colorScheme.outline,
                disabledLabelColor = MaterialTheme.colorScheme.onSurfaceVariant,
                disabledTrailingIconColor = MaterialTheme.colorScheme.primary,
            ),
            modifier = Modifier
                .fillMaxWidth()
                .testTag(testTag),
        )
        // Transparent overlay ensures single-tap opens dialog reliably even on disabled field
        Box(
            modifier = Modifier
                .matchParentSize()
                .clickable { showPicker = true }
                .testTag("${testTag}_trigger"),
        )
    }

    if (showPicker) {
        val pickerState = rememberDatePickerState(
            initialSelectedDateMillis = DateDisplayFormat.isoToUtcMillis(isoDate),
        )
        DatePickerDialog(
            onDismissRequest = { showPicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        pickerState.selectedDateMillis?.let { ms ->
                            onIsoDateSelected(DateDisplayFormat.utcMillisToIso(ms))
                        }
                        showPicker = false
                    },
                    modifier = Modifier.testTag("${testTag}_confirm"),
                ) {
                    Text(confirmLabel)
                }
            },
            dismissButton = {
                TextButton(onClick = { showPicker = false }) {
                    Text(cancelLabel)
                }
            },
        ) {
            DatePicker(state = pickerState)
        }
    }
}

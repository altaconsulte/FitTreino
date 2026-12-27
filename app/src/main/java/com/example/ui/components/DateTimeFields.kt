package com.example.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.util.formatDate
import com.example.util.formatTime
import com.example.util.isoToUtcMillis
import com.example.util.nowMinutes
import com.example.util.todayIso
import com.example.util.utcMillisToIso

/** Campo que abre um calendário. Com [onClear], a data é opcional. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DateField(
    label: String,
    value: String?,
    placeholder: String,
    onPick: (String) -> Unit,
    testTag: String,
    modifier: Modifier = Modifier,
    onClear: (() -> Unit)? = null
) {
    var open by rememberSaveable { mutableStateOf(false) }

    PickerField(label, value?.let(::formatDate), placeholder, { open = true }, testTag, modifier, onClear)

    if (open) {
        val state = rememberDatePickerState(initialSelectedDateMillis = isoToUtcMillis(value ?: todayIso()))
        DatePickerDialog(
            onDismissRequest = { open = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        state.selectedDateMillis?.let { onPick(utcMillisToIso(it)) }
                        open = false
                    }
                ) { Text("Ok") }
            },
            dismissButton = {
                TextButton(onClick = { open = false }) { Text("Cancelar") }
            }
        ) {
            // Sem o cabeçalho: em português a data não cabe nele e aparece cortada
            DatePicker(
                state = state,
                title = null,
                headline = null,
                showModeToggle = false,
                modifier = Modifier.verticalScroll(rememberScrollState())
            )
        }
    }
}

/** Campo que abre um relógio, já na hora atual quando está vazio. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TimeField(
    label: String,
    value: Int?,
    placeholder: String,
    onPick: (Int) -> Unit,
    testTag: String,
    modifier: Modifier = Modifier,
    onClear: (() -> Unit)? = null
) {
    var open by rememberSaveable { mutableStateOf(false) }

    PickerField(label, value?.let(::formatTime), placeholder, { open = true }, testTag, modifier, onClear)

    if (open) {
        val initial = value ?: nowMinutes()
        val state = rememberTimePickerState(
            initialHour = initial / 60,
            initialMinute = initial % 60,
            is24Hour = true
        )
        AlertDialog(
            onDismissRequest = { open = false },
            title = { Text(label, style = MaterialTheme.typography.titleLarge) },
            text = {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                ) {
                    TimePicker(state = state)
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onPick(state.hour * 60 + state.minute)
                        open = false
                    }
                ) { Text("Ok") }
            },
            dismissButton = {
                TextButton(onClick = { open = false }) { Text("Cancelar") }
            }
        )
    }
}

@Composable
private fun PickerField(
    label: String,
    value: String?,
    placeholder: String,
    onClick: () -> Unit,
    testTag: String,
    modifier: Modifier,
    onClear: (() -> Unit)?
) {
    Surface(
        onClick = onClick,
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceVariant,
        modifier = modifier.testTag(testTag)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .heightIn(min = 52.dp)
                .padding(start = 14.dp, end = 2.dp)
        ) {
            Column(
                verticalArrangement = Arrangement.spacedBy(0.dp),
                modifier = Modifier
                    .weight(1f)
                    .padding(vertical = 6.dp)
            ) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = value ?: placeholder,
                    style = MaterialTheme.typography.bodyLarge,
                    color = if (value != null) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (value != null && onClear != null) {
                IconButton(onClick = onClear) {
                    Icon(
                        imageVector = Icons.Default.Clear,
                        contentDescription = "Limpar ${label.lowercase()}",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}

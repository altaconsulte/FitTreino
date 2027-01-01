package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.ui.theme.cardBorder
import com.example.util.formatDate
import com.example.util.monthCells
import com.example.util.monthLabel
import com.example.util.monthOf
import com.example.util.plural
import com.example.util.shiftMonth
import com.example.util.todayIso

private val Weekdays = listOf("D", "S", "T", "Q", "Q", "S", "S")

/** Mês com os dias treinados preenchidos. Tocar em um deles o escolhe. */
@Composable
fun TrainingCalendar(
    month: String,
    trainedDays: Set<String>,
    selectedDay: String?,
    onSelectDay: (String) -> Unit,
    onChangeMonth: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val cells = remember(month) { monthCells(month) }
    val today = todayIso()
    val count = cells.count { it in trainedDays }

    Surface(
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surface,
        border = cardBorder(),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = { onChangeMonth(shiftMonth(month, -1)) }, modifier = Modifier.testTag("btn_previous_month")) {
                    Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = "Mês anterior")
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = monthLabel(month),
                        style = MaterialTheme.typography.titleMedium,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Text(
                        text = plural(count, "dia treinado", "dias treinados"),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("calendar_count")
                    )
                }
                IconButton(
                    onClick = { onChangeMonth(shiftMonth(month, 1)) },
                    enabled = month < monthOf(today),
                    modifier = Modifier.testTag("btn_next_month")
                ) {
                    Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = "Próximo mês")
                }
            }
            Row {
                Weekdays.forEach {
                    Text(
                        text = it,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
            cells.chunked(7).forEach { week ->
                Row {
                    week.forEach { day ->
                        if (day == null) {
                            Spacer(modifier = Modifier.weight(1f))
                        } else {
                            DayCell(day, day in trainedDays, day == today, day == selectedDay, { onSelectDay(day) }, Modifier.weight(1f))
                        }
                    }
                    repeat(7 - week.size) { Spacer(modifier = Modifier.weight(1f)) }
                }
            }
            if (count > 0 && selectedDay == null) {
                Text(
                    text = "Toque em um dia treinado para ver o treino.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp)
                )
            }
        }
    }
}

@Composable
private fun DayCell(day: String, trained: Boolean, isToday: Boolean, selected: Boolean, onClick: () -> Unit, modifier: Modifier) {
    val colors = MaterialTheme.colorScheme
    val shape = MaterialTheme.shapes.small
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .clickable(enabled = trained, onClick = onClick)
            .semantics { contentDescription = formatDate(day) + if (trained) ", dia treinado" else "" }
            .testTag("day_$day")
            .heightIn(min = 44.dp)
            .padding(3.dp)
            .background(if (trained) colors.primary else colors.surface, shape)
            .border(
                2.dp,
                // Escolhido e hoje ganham contorno, sem depender só da cor do preenchimento
                if (selected) colors.tertiary else if (isToday) colors.primary else colors.surface.copy(alpha = 0f),
                shape
            )
    ) {
        Text(
            text = day.takeLast(2).trimStart('0'),
            style = MaterialTheme.typography.bodyMedium,
            color = if (trained) colors.onPrimary else colors.onSurface,
            modifier = Modifier.clearAndSetSemantics { }
        )
    }
}

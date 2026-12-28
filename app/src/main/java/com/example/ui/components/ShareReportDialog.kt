package com.example.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.model.WorkoutSession
import com.example.util.ReportPeriod
import com.example.util.plural

/** Período e formato do relatório de [sessions], que não pode estar vazia. */
@Composable
fun ShareReportDialog(
    sessions: List<WorkoutSession>,
    workoutName: String?,
    onShareText: (List<WorkoutSession>) -> Unit,
    onShareImage: (List<WorkoutSession>) -> Unit,
    onDismiss: () -> Unit
) {
    val byPeriod = remember(sessions) { ReportPeriod.entries.associateWith { it.filter(sessions) } }
    var chosen by rememberSaveable { mutableStateOf(ReportPeriod.MES) }
    val period = chosen.takeIf { byPeriod.getValue(it).isNotEmpty() } ?: ReportPeriod.TUDO
    val included = byPeriod.getValue(period)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Compartilhar histórico", style = MaterialTheme.typography.titleLarge) },
        text = {
            Column(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.verticalScroll(rememberScrollState())
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ReportPeriod.entries.forEach { option ->
                        FilterChip(
                            selected = option == period,
                            enabled = byPeriod.getValue(option).isNotEmpty(),
                            onClick = { chosen = option },
                            label = { Text(option.label) },
                            modifier = Modifier.testTag("chip_period_${option.name.lowercase()}")
                        )
                    }
                }
                Text(
                    listOfNotNull(plural(included.size, "treino feito", "treinos feitos"), workoutName).joinToString(" · ")
                )
                FormatOption("Mensagem de texto", "Só texto, para enviar no WhatsApp", "btn_share_report_text") { onShareText(included) }
                FormatOption("Imagem em uma página A4", "Com gráficos, para enviar ou imprimir", "btn_share_report_image") { onShareImage(included) }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Cancelar") } }
    )
}

@Composable
private fun FormatOption(title: String, detail: String, testTag: String, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceVariant,
        modifier = Modifier
            .fillMaxWidth()
            .testTag(testTag)
    ) {
        Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
            Text(detail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

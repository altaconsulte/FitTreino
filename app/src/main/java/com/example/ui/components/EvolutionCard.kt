package com.example.ui.components

import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.ui.theme.cardBorder
import com.example.util.formatCarga
import com.example.util.formatDate
import com.example.util.formatDateWithWeekday
import com.example.util.isoToUtcMillis
import kotlin.math.abs

/** Um valor em um dia; [inicio], em minutos, separa dois do mesmo dia. */
data class DatedValue(val data: String, val inicio: Int, val value: Double)

/** Valor em destaque com o gráfico ao longo do tempo. [points] vai do mais antigo ao mais recente e não pode ser vazia. */
@Composable
fun EvolutionCard(
    points: List<DatedValue>,
    name: String,
    unit: String,
    explanation: String,
    format: (Double) -> String,
    modifier: Modifier = Modifier
) {
    // A escolha volta para o mais recente quando os dados mudam
    var selectedIndex by remember(points) { mutableIntStateOf(points.lastIndex) }
    val current = points[selectedIndex]
    val change = current.value - points.first().value
    val changeText = format(abs(change))

    Surface(
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surface,
        border = cardBorder(),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Text(
                text = "${format(current.value)} $unit",
                style = MaterialTheme.typography.headlineMedium,
                modifier = Modifier.testTag("progress_value")
            )
            val day = formatDateWithWeekday(current.data)
            Text(
                text = when {
                    points.size == 1 -> "$day. Com mais um registro, a linha aparece."
                    selectedIndex == 0 -> "$day · primeiro registro"
                    changeText == "0" -> "$day · igual ao primeiro registro"
                    else -> "$day · ${if (change > 0) "+" else "−"}$changeText $unit desde ${formatDate(points.first().data)}"
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            LineChart(
                points = remember(points) {
                    points.map {
                        ChartPoint(
                            x = (isoToUtcMillis(it.data) ?: 0L) + it.inicio * 60_000L,
                            y = it.value,
                            xLabel = formatDate(it.data)
                        )
                    }
                },
                selectedIndex = selectedIndex,
                onSelect = { selectedIndex = it },
                formatY = { it.formatCarga() },
                description = "Gráfico de ${name.lowercase()}, de ${format(points.first().value)} a " +
                    "${format(points.last().value)} $unit. Os valores estão na lista abaixo.",
                modifier = Modifier
                    .fillMaxWidth()
                    .height(200.dp)
                    .padding(top = 8.dp)
                    .testTag("progress_chart")
            )
            if (explanation.isNotEmpty()) {
                Text(
                    text = explanation,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 8.dp)
                )
            }
        }
    }
}

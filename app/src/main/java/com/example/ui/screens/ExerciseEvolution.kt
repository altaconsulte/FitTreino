package com.example.ui.screens

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.model.Exercise
import com.example.model.ExerciseLog
import com.example.model.WorkoutSession
import com.example.ui.components.DatedValue
import com.example.ui.components.EvolutionCard
import com.example.ui.components.SelectField
import com.example.util.ProgressMetric
import com.example.util.ProgressPoint
import com.example.util.formatCarga
import com.example.util.formatDateWithWeekday
import com.example.util.label
import com.example.util.progressOf
import java.util.Locale

private fun ProgressMetric.format(value: Double): String =
    if (this == ProgressMetric.VOLUME || this == ProgressMetric.UM_RM) String.format(Locale.US, "%.0f", value) else value.formatCarga()

private val ProgressMetric.explanation: String
    get() = when (this) {
        ProgressMetric.CARGA -> "O maior peso usado em cada treino."
        ProgressMetric.UNIDADES -> "O maior número de unidades da máquina usado em cada treino."
        ProgressMetric.UM_RM -> "Peso máximo estimado para uma única repetição, a partir de séries de até 12. É só uma estimativa."
        ProgressMetric.VOLUME -> "Soma de repetições × peso de todas as séries do treino."
        ProgressMetric.REPETICOES -> "O maior número de repetições em uma série."
        ProgressMetric.MINUTOS -> "Soma dos minutos de todas as séries do treino."
        ProgressMetric.DISTANCIA -> "Soma dos quilômetros de todas as séries do treino."
    }

/** Exercício e medida escolhidos entre os que têm anotações. */
class ExerciseEvolutionState(
    val options: List<Pair<String, String>>,
    val selected: Pair<String, String>?,
    val series: Map<ProgressMetric, List<ProgressPoint>>,
    val metric: ProgressMetric?,
    val choose: (exerciseId: String) -> Unit,
    val chooseMetric: (ProgressMetric) -> Unit
)

@Composable
fun rememberExerciseEvolution(sessions: List<WorkoutSession>, exercises: List<Exercise>): ExerciseEvolutionState {
    // O nome atual da biblioteca prevalece sobre o guardado
    val options = remember(sessions, exercises) {
        val names = exercises.associate { it.id to it.nome }
        sessions.flatMap(WorkoutSession::exercicios)
            .distinctBy(ExerciseLog::exercicioId)
            .map { it.exercicioId to (names[it.exercicioId] ?: it.nome) }
            .sortedBy { it.second.lowercase() }
    }
    var chosenId by rememberSaveable { mutableStateOf<String?>(null) }
    var chosenMetric by rememberSaveable { mutableStateOf(ProgressMetric.CARGA) }
    val selected = options.find { it.first == chosenId } ?: options.firstOrNull()
    val series = remember(sessions, selected) {
        ProgressMetric.entries
            .associateWith { metric -> selected?.let { progressOf(sessions, it.first, metric) }.orEmpty() }
            .filterValues { it.isNotEmpty() }
    }
    return ExerciseEvolutionState(
        options = options,
        selected = selected,
        series = series,
        // Exercício sem peso não tem carga nem volume: cai na primeira medida disponível
        metric = chosenMetric.takeIf { it in series } ?: series.keys.firstOrNull(),
        choose = { chosenId = it },
        chooseMetric = { chosenMetric = it }
    )
}

/** Escolha do exercício, gráfico e os valores de cada dia. */
fun LazyListScope.exerciseEvolutionItems(state: ExerciseEvolutionState, trailing: @Composable (ProgressPoint) -> Unit = {}) {
    val selected = state.selected ?: return
    val metric = state.metric ?: return
    val points = state.series.getValue(metric)
    item(key = "exercicio") {
        SelectField(
            label = "Exercício",
            selectedText = selected.second,
            options = state.options,
            optionText = { it.second },
            onSelect = { state.choose(it.first) },
            testTag = "dropdown_progress_exercise"
        )
    }
    item(key = "medidas") {
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.horizontalScroll(rememberScrollState())
        ) {
            state.series.keys.forEach { option ->
                FilterChip(
                    selected = option == metric,
                    onClick = { state.chooseMetric(option) },
                    label = { Text(option.label) },
                    modifier = Modifier.testTag("chip_metric_${option.name.lowercase()}")
                )
            }
        }
    }
    item(key = "grafico") {
        val estimated = metric.unit == "kg" && points.any { it.log.unidade.emUnidades }
        EvolutionCard(
            points = remember(points) { points.map { DatedValue(it.session.data, it.session.inicio, it.value) } },
            name = metric.label,
            unit = metric.unit,
            explanation = metric.explanation + if (estimated) " Inclui quilos estimados a partir das unidades da máquina." else "",
            format = metric::format
        )
    }
    itemsIndexed(points.asReversed(), key = { index, _ -> "ponto-$index" }) { _, point ->
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 2.dp)
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(text = formatDateWithWeekday(point.session.data), style = MaterialTheme.typography.titleSmall)
                Text(
                    text = point.log.label(),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Text(text = "${metric.format(point.value)} ${metric.unit}", style = MaterialTheme.typography.titleSmall)
            trailing(point)
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
    }
}

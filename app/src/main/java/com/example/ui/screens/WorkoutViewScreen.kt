package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.model.ComboPosition
import com.example.model.Exercise
import com.example.model.Workout
import com.example.model.WorkoutExerciseRef
import com.example.model.comboPositions
import com.example.ui.components.ComboLabel
import com.example.ui.components.ExerciseFigure
import com.example.ui.components.KeepScreenOn
import com.example.ui.components.Metric
import com.example.ui.theme.isNarrow
import com.example.util.cargaLabel
import com.example.util.estimatedKgLabel
import com.example.util.intervalLabel
import com.example.util.repsLabel

/** Consulta do treino montado, para acompanhar no próprio ritmo. Nada aqui é editável. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WorkoutViewScreen(
    workout: Workout,
    exercises: List<Exercise>,
    onClose: () -> Unit
) {
    val exerciseMap = remember(exercises) { exercises.associateBy { it.id } }

    BackHandler(onBack = onClose)

    KeepScreenOn()

    val combos = remember(workout) { workout.exercicios.comboPositions() }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = workout.nome,
                        style = MaterialTheme.typography.titleLarge,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onClose, modifier = Modifier.testTag("btn_close_workout_view")) {
                        Icon(imageVector = Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Voltar")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                ),
                expandedHeight = 52.dp
            )
        },
        modifier = Modifier.fillMaxSize()
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            HorizontalDivider(thickness = 1.5.dp, color = MaterialTheme.colorScheme.primary)
            LazyColumn(
                contentPadding = PaddingValues(bottom = 16.dp),
                modifier = Modifier
                    .fillMaxSize()
                    .testTag("workout_view_list")
            ) {
                if (workout.descricao.isNotBlank()) {
                    item(key = "descricao") {
                        Text(
                            text = workout.descricao,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 5.dp)
                        )
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    }
                }
                itemsIndexed(workout.exercicios, key = { index, _ -> index }) { index, ref ->
                    val combo = combos[index]
                    if (combo?.isFirst == true) ComboLabel(combo, Modifier.padding(start = 14.dp, end = 14.dp, top = 6.dp))
                    WorkoutViewItem(number = index + 1, ref = ref, exercise = exerciseMap[ref.exercicioId], combo = combo)
                    if (combo == null || combo.isLast) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                }
            }
        }
    }
}

@Composable
private fun WorkoutViewItem(number: Int, ref: WorkoutExerciseRef, exercise: Exercise?, combo: ComboPosition?) {
    val narrow = isNarrow()
    Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (exercise != null) {
                ExerciseFigure(
                    exercise,
                    modifier = Modifier
                        .width(144.dp)
                        .padding(end = 12.dp)
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "$number. ${exercise?.nome ?: "Exercício indisponível"}",
                    style = MaterialTheme.typography.titleMedium
                )
                if (exercise != null) {
                    Text(
                        text = exercise.shortSummary(),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (!narrow) PlannedValues(ref, combo)
            }
        }
        if (narrow) PlannedValues(ref, combo)
        listOfNotNull(exercise?.observacoes, ref.observacoes).filter { it.isNotBlank() }.forEach { text ->
            Text(
                text = text,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 3.dp)
            )
        }
    }
}

@Composable
private fun PlannedValues(ref: WorkoutExerciseRef, combo: ComboPosition?) {
    HorizontalDivider(
        color = MaterialTheme.colorScheme.outlineVariant,
        modifier = Modifier.padding(vertical = 3.dp)
    )
    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        Metric("Séries", "${ref.series}", Modifier.weight(0.9f))
        Metric(if (ref.unidade.cardio) "Tempo" else "Rep.", ref.repsLabel(), Modifier.weight(1f))
        Metric(if (ref.unidade.cardio) "Dist." else "Peso", cargaLabel(ref.carga, ref.unidade), Modifier.weight(1f))
        Metric("Interv.", ref.intervalLabel(combo), Modifier.weight(0.9f))
    }
    estimatedKgLabel(ref.carga, ref.unidade)?.let {
        Text(
            text = "Peso $it",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

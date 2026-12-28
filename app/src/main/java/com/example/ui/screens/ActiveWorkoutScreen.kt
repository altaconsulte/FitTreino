package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.model.ActiveExercise
import com.example.model.ActiveWorkout
import com.example.model.Exercise
import com.example.model.SetDraft
import com.example.model.Workout
import com.example.model.WorkoutExerciseRef
import com.example.ui.FitTreinoViewModel
import com.example.ui.components.BottomActionBar
import com.example.ui.components.CompactField
import com.example.ui.components.ConfirmDialog
import com.example.ui.components.ExerciseThumbnail
import com.example.ui.components.PrimaryButton
import com.example.util.Limits
import com.example.util.formatCarga

private val SetNumberWidth = 40.dp

/** Treino em andamento: tudo vem preenchido com o planejado e a pessoa corrige o que fez diferente. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ActiveWorkoutScreen(viewModel: FitTreinoViewModel, active: ActiveWorkout) {
    val workouts by viewModel.repository.workouts.collectAsState()
    val exercises by viewModel.repository.exercises.collectAsState()
    val workout = workouts.find { it.id == active.treinoId }
    val refs = remember(workout) { workout?.exercicios.orEmpty().associateBy { it.exercicioId } }
    val exerciseMap = remember(exercises) { exercises.associateBy { it.id } }

    var confirmFinish by rememberSaveable { mutableStateOf(false) }
    var confirmDiscard by rememberSaveable { mutableStateOf(false) }

    BackHandler { viewModel.leaveActiveWorkout() }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = active.treinoNome,
                        style = MaterialTheme.typography.titleLarge,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                },
                navigationIcon = {
                    IconButton(onClick = { viewModel.leaveActiveWorkout() }, modifier = Modifier.testTag("btn_leave_active")) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Voltar e deixar o treino em andamento"
                        )
                    }
                },
                actions = {
                    TextButton(onClick = { confirmDiscard = true }, modifier = Modifier.testTag("btn_discard_active")) {
                        Text("Descartar")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
                expandedHeight = 52.dp
            )
        },
        bottomBar = {
            BottomActionBar {
                PrimaryButton(
                    text = "Concluir treino",
                    onClick = { confirmFinish = true },
                    enabled = active.logs().isNotEmpty(),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("btn_finish_active")
                )
            }
        },
        modifier = Modifier
            .fillMaxSize()
            .imePadding()
    ) { innerPadding ->
        LazyColumn(
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .testTag("active_workout_list")
        ) {
            item(key = "ajuda") {
                Text(
                    text = "Ajuste o que fizer diferente do planejado. A última série de cada exercício vira o " +
                        "ponto de partida do próximo treino.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            itemsIndexed(active.exercicios, key = { index, item -> "${item.exercicioId}-$index" }) { index, item ->
                ActiveExerciseCard(
                    index = index,
                    item = item,
                    exercise = exerciseMap[item.exercicioId],
                    ref = refs[item.exercicioId],
                    onChange = { change -> viewModel.updateActiveExercise(index, change) }
                )
            }
        }
    }

    if (confirmFinish) {
        val changes = workout?.let { planChanges(it, active) }.orEmpty()
        ConfirmDialog(
            title = "Concluir treino?",
            message = if (changes.isEmpty()) {
                "O treino continua com as repetições e os pesos planejados."
            } else {
                changes.joinToString(prefix = "No próximo treino:\n", separator = "\n")
            },
            confirmLabel = "Concluir",
            confirmTestTag = "btn_confirm_finish",
            onConfirm = {
                confirmFinish = false
                viewModel.finishActiveWorkout()
            },
            onDismiss = { confirmFinish = false }
        )
    }
    if (confirmDiscard) {
        ConfirmDialog(
            title = "Descartar treino?",
            message = "O que você anotou agora será perdido e o treino planejado não muda.",
            confirmLabel = "Descartar",
            confirmTestTag = "btn_confirm_discard",
            onConfirm = {
                confirmDiscard = false
                viewModel.discardActiveWorkout()
            },
            onDismiss = { confirmDiscard = false }
        )
    }
}

/** O que muda no treino ao concluir, um exercício por linha. */
private fun planChanges(workout: Workout, active: ActiveWorkout): List<String> {
    val names = active.exercicios.associate { it.exercicioId to it.nome }
    return workout.exercicios.zip(active.nextPlan(workout).exercicios)
        .filter { (before, after) -> before != after }
        .map { (_, after) ->
            val load = after.carga?.let { " × ${it.formatCarga()} kg" }.orEmpty()
            "• ${names[after.exercicioId]}: ${after.repeticoes}$load"
        }
}

@Composable
private fun ActiveExerciseCard(
    index: Int,
    item: ActiveExercise,
    exercise: Exercise?,
    ref: WorkoutExerciseRef?,
    onChange: ((ActiveExercise) -> ActiveExercise) -> Unit
) {
    Surface(
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surface,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.padding(start = 14.dp, end = 6.dp, top = 4.dp, bottom = 4.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (exercise != null) {
                    ExerciseThumbnail(exercise, modifier = Modifier.padding(top = 4.dp, end = 10.dp))
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(text = "${index + 1}. ${item.nome}", style = MaterialTheme.typography.titleSmall)
                    val details = listOfNotNull(
                        exercise?.maquina?.ifBlank { null },
                        ref?.descansoSegundos?.takeIf { it > 0 }?.let { "intervalo ${it}s" }
                    ).joinToString(" · ")
                    if (details.isNotEmpty()) {
                        Text(
                            text = details,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                TextButton(
                    onClick = { onChange { it.copy(skipped = !it.skipped) } },
                    modifier = Modifier.testTag("btn_skip_$index")
                ) { Text(if (item.skipped) "Vou fazer" else "Não fiz") }
            }
            if (!item.skipped) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.padding(end = 8.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ColumnLabel("Série", Modifier.width(SetNumberWidth))
                        ColumnLabel("Repetições", Modifier.weight(1f))
                        ColumnLabel("Peso (kg)", Modifier.weight(1f))
                    }
                    item.sets.forEachIndexed { setIndex, set ->
                        SetRow(index, setIndex, set) { changed ->
                            onChange { current ->
                                current.copy(sets = current.sets.mapIndexed { i, old -> if (i == setIndex) changed else old })
                            }
                        }
                    }
                }
                TextButton(
                    enabled = item.sets.size < Limits.SERIES.last,
                    onClick = { onChange { it.copy(sets = it.sets + (it.sets.lastOrNull() ?: it.planned)) } },
                    modifier = Modifier.testTag("btn_add_set_$index")
                ) { Text("Mais uma série") }
            }
        }
    }
}

@Composable
private fun SetRow(index: Int, setIndex: Int, set: SetDraft, onChange: (SetDraft) -> Unit) {
    // Texto local: esperar o valor voltar do armazenamento faria o cursor pular ao digitar rápido
    var reps by remember { mutableStateOf(set.reps) }
    var carga by remember { mutableStateOf(set.carga) }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(
            text = "${setIndex + 1}",
            style = MaterialTheme.typography.titleSmall,
            textAlign = TextAlign.Center,
            modifier = Modifier.width(SetNumberWidth)
        )
        CompactField(
            label = "Repetições da série ${setIndex + 1}",
            value = reps,
            placeholder = "–",
            onValueChange = { text ->
                reps = text.filter { it.isDigit() }.take(4)
                onChange(SetDraft(reps, carga))
            },
            keyboardType = KeyboardType.Number,
            testTag = "input_log_reps_$index-$setIndex",
            modifier = Modifier.weight(1f),
            showLabel = false
        )
        CompactField(
            label = "Peso da série ${setIndex + 1}, em quilos",
            value = carga,
            placeholder = "–",
            onValueChange = { text ->
                carga = text.filter { it.isDigit() || it == ',' || it == '.' }.take(6)
                onChange(SetDraft(reps, carga))
            },
            keyboardType = KeyboardType.Decimal,
            testTag = "input_log_carga_$index-$setIndex",
            modifier = Modifier.weight(1f),
            showLabel = false
        )
    }
}

@Composable
private fun ColumnLabel(text: String, modifier: Modifier) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.Center,
        maxLines = 1,
        modifier = modifier
    )
}

package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.model.Exercise
import com.example.model.WorkoutExerciseRef
import com.example.ui.FitTreinoViewModel
import com.example.ui.components.CompactField
import com.example.ui.components.EditorScaffold
import com.example.ui.components.LoadUnitPanel
import com.example.ui.components.PrimaryButton
import com.example.ui.icons.AppIcons
import com.example.ui.theme.cardBorder
import com.example.util.Limits
import com.example.util.formatCarga
import com.example.util.parseCarga

@Composable
fun WorkoutEditorScreen(
    viewModel: FitTreinoViewModel,
    snackbarHostState: SnackbarHostState
) {
    val editingWorkout by viewModel.editingWorkout.collectAsState()
    val name by viewModel.editorWorkoutName.collectAsState()
    val desc by viewModel.editorWorkoutDesc.collectAsState()
    val refs by viewModel.editorWorkoutRefs.collectAsState()
    val allExercises by viewModel.repository.exercises.collectAsState()
    val showExercisePicker by viewModel.showExercisePickerForWorkout.collectAsState()

    val exerciseMap = remember(allExercises) { allExercises.associateBy { it.id } }

    if (showExercisePicker) {
        ExercisePickerScreen(
            allExercises = allExercises,
            initialSelection = refs.map { it.exercicioId }.toSet(),
            snackbarHostState = snackbarHostState,
            onConfirm = { viewModel.setWorkoutExercises(it) },
            onDismiss = { viewModel.dismissExercisePickerForWorkout() }
        )
        return
    }

    BackHandler { viewModel.dismissWorkoutEditor() }

    EditorScaffold(
        title = if (editingWorkout == null) "Novo treino" else "Editar treino",
        onClose = { viewModel.dismissWorkoutEditor() },
        closeTestTag = "btn_cancel_workout",
        snackbarHostState = snackbarHostState,
        bottomBar = {
            PrimaryButton(
                text = "Salvar treino",
                onClick = { viewModel.saveWorkoutFromEditor() },
                modifier = Modifier
                    .weight(1f)
                    .testTag("btn_save_workout")
            )
        }
    ) { contentModifier ->
        LazyColumn(
            modifier = contentModifier,
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            item(key = "nome") {
                OutlinedTextField(
                    value = name,
                    onValueChange = { viewModel.updateEditorName(it) },
                    label = { Text("Nome") },
                    singleLine = true,
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("input_workout_name")
                )
            }
            item(key = "descricao") {
                OutlinedTextField(
                    value = desc,
                    onValueChange = { viewModel.updateEditorDesc(it) },
                    label = { Text("Descrição (opcional)") },
                    maxLines = 3,
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("input_workout_desc")
                )
            }
            item(key = "titulo_exercicios") {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                ) {
                    Text(
                        text = "Exercícios",
                        style = MaterialTheme.typography.titleMedium,
                        modifier = Modifier.weight(1f)
                    )
                    TextButton(
                        onClick = { viewModel.openExercisePickerForWorkout() },
                        modifier = Modifier.testTag("btn_open_exercise_picker")
                    ) {
                        Icon(imageVector = Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Escolher")
                    }
                }
            }
            if (refs.isEmpty()) {
                item(key = "vazio") {
                    Text(
                        text = "Nenhum exercício escolhido.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            itemsIndexed(refs, key = { index, ref -> "${ref.exercicioId}-$index" }) { index, ref ->
                WorkoutRefEditorItem(
                    index = index,
                    totalCount = refs.size,
                    ref = ref,
                    exercise = exerciseMap[ref.exercicioId],
                    onMoveUp = { viewModel.moveExerciseInWorkoutEditor(index, index - 1) },
                    onMoveDown = { viewModel.moveExerciseInWorkoutEditor(index, index + 1) },
                    onRemove = { viewModel.removeExerciseFromWorkoutEditor(index) },
                    onUpdateRef = { viewModel.updateWorkoutRefOverride(index, it) }
                )
            }
        }
    }
}

@Composable
fun WorkoutRefEditorItem(
    index: Int,
    totalCount: Int,
    ref: WorkoutExerciseRef,
    exercise: Exercise?,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit,
    onRemove: () -> Unit,
    onUpdateRef: (WorkoutExerciseRef) -> Unit,
    modifier: Modifier = Modifier
) {
    // O texto digitado fica separado do valor salvo, para o campo poder ficar vazio durante a edição
    var series by remember(totalCount) { mutableStateOf(ref.series.toString()) }
    var reps by remember(totalCount) { mutableStateOf(ref.repeticoes) }
    var carga by remember(totalCount) { mutableStateOf(ref.carga?.formatCarga().orEmpty()) }
    var descanso by remember(totalCount) { mutableStateOf(ref.descansoSegundos.toString()) }

    Surface(
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surface,
        border = cardBorder(),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(start = 14.dp, end = 14.dp, top = 2.dp, bottom = 10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = exercise?.nome ?: "Exercício indisponível",
                    style = MaterialTheme.typography.titleSmall,
                    modifier = Modifier.weight(1f)
                )
                ItemAction(AppIcons.ArrowUpward, "Mover para cima", enabled = index > 0, onClick = onMoveUp)
                ItemAction(AppIcons.ArrowDownward, "Mover para baixo", enabled = index < totalCount - 1, onClick = onMoveDown)
                ItemAction(Icons.Default.Close, "Remover do treino", onClick = onRemove)
            }
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                CompactField(
                    label = "Séries",
                    value = series,
                    placeholder = WorkoutExerciseRef.DEFAULT_SERIES.toString(),
                    onValueChange = { text ->
                        series = text.filter { it.isDigit() }.trimStart('0').take(2)
                        val value = series.toIntOrNull() ?: WorkoutExerciseRef.DEFAULT_SERIES
                        onUpdateRef(ref.copy(series = value.coerceIn(Limits.SERIES)))
                    },
                    keyboardType = KeyboardType.Number,
                    testTag = "input_ref_series_$index",
                    modifier = Modifier.weight(1f)
                )
                CompactField(
                    label = "Repetições",
                    value = reps,
                    placeholder = WorkoutExerciseRef.DEFAULT_REPETICOES,
                    onValueChange = {
                        reps = it.take(12)
                        onUpdateRef(ref.copy(repeticoes = reps.trim().ifEmpty { WorkoutExerciseRef.DEFAULT_REPETICOES }))
                    },
                    keyboardType = KeyboardType.Text,
                    testTag = "input_ref_reps_$index",
                    modifier = Modifier.weight(1.2f)
                )
                CompactField(
                    label = if (ref.unidade.emUnidades) "Unidades" else "Peso (kg)",
                    value = carga,
                    placeholder = "–",
                    onValueChange = { text ->
                        carga = text.filter { it.isDigit() || it == ',' || it == '.' }.take(6)
                        onUpdateRef(ref.copy(carga = parseCarga(carga)))
                    },
                    keyboardType = KeyboardType.Decimal,
                    testTag = "input_ref_carga_$index",
                    modifier = Modifier.weight(1f)
                )
                CompactField(
                    label = "Intervalo (s)",
                    value = descanso,
                    placeholder = WorkoutExerciseRef.DEFAULT_DESCANSO.toString(),
                    onValueChange = { text ->
                        descanso = text.filter { it.isDigit() }.take(4)
                        val value = descanso.toIntOrNull() ?: WorkoutExerciseRef.DEFAULT_DESCANSO
                        onUpdateRef(ref.copy(descansoSegundos = value.coerceIn(Limits.DESCANSO_SEGUNDOS)))
                    },
                    keyboardType = KeyboardType.Number,
                    testTag = "input_ref_descanso_$index",
                    modifier = Modifier.weight(1.2f)
                )
            }
            LoadUnitPanel(
                unit = ref.unidade,
                carga = ref.carga,
                onChange = { onUpdateRef(ref.copy(unidade = it)) },
                testTag = "ref_unidade_$index",
                modifier = Modifier.padding(top = 4.dp)
            )
        }
    }
}

@Composable
private fun ItemAction(
    icon: ImageVector,
    description: String,
    enabled: Boolean = true,
    onClick: () -> Unit
) {
    IconButton(onClick = onClick, enabled = enabled, modifier = Modifier.size(40.dp)) {
        Icon(
            imageVector = icon,
            contentDescription = description,
            tint = if (enabled) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.outlineVariant,
            modifier = Modifier.size(20.dp)
        )
    }
}

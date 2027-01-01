package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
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
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.example.model.ComboPosition
import com.example.model.Exercise
import com.example.model.MuscleGroup
import com.example.model.WorkoutExerciseRef
import com.example.model.comboPositions
import com.example.ui.FitTreinoViewModel
import com.example.ui.components.ComboLabel
import com.example.ui.components.CompactField
import com.example.ui.components.EditorScaffold
import com.example.ui.components.LoadUnitPanel
import com.example.ui.components.PrimaryButton
import com.example.ui.components.dragHandle
import com.example.ui.components.rememberReorderState
import com.example.ui.icons.AppIcons
import com.example.ui.theme.cardBorder
import com.example.util.Limits
import com.example.util.fieldLabel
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
        val listState = rememberLazyListState()
        val keys = remember(refs) { refs.stableKeys() }
        val combos = remember(refs) { refs.comboPositions() }
        val reorder = rememberReorderState(listState, isMovable = { (it as? String)?.startsWith(REF_KEY) == true }) { from, to ->
            viewModel.moveExerciseInWorkoutEditor(from - FIXED_ITEMS, to - FIXED_ITEMS)
        }
        LazyColumn(
            state = listState,
            modifier = contentModifier.testTag("workout_editor_list"),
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
            itemsIndexed(refs, key = { index, _ -> keys[index] }) { index, ref ->
                val dragging = reorder.draggedKey == keys[index]
                WorkoutRefEditorItem(
                    index = index,
                    totalCount = refs.size,
                    ref = ref,
                    combo = combos[index],
                    exercise = exerciseMap[ref.exercicioId],
                    handle = Modifier.dragHandle(reorder, keys[index]),
                    onMoveUp = { viewModel.moveExerciseInWorkoutEditor(index, index - 1) },
                    onMoveDown = { viewModel.moveExerciseInWorkoutEditor(index, index + 1) },
                    onToggleCombo = { viewModel.toggleComboInWorkoutEditor(index) },
                    onRemove = { viewModel.removeExerciseFromWorkoutEditor(index) },
                    onUpdateRef = { viewModel.updateWorkoutRefOverride(index, it) },
                    modifier = if (dragging) {
                        Modifier
                            .zIndex(1f)
                            .graphicsLayer {
                                translationY = reorder.offset
                                shadowElevation = 8.dp.toPx()
                            }
                    } else {
                        Modifier.animateItem()
                    }
                )
            }
        }
    }
}

private const val REF_KEY = "ref-"

/** Nome, descrição e título, que vêm antes dos exercícios na lista. */
private const val FIXED_ITEMS = 3

/** Seguem o exercício quando ele muda de lugar; a contagem separa um exercício repetido. */
private fun List<WorkoutExerciseRef>.stableKeys(): List<String> {
    val seen = mutableMapOf<String, Int>()
    return map { ref ->
        val count = seen.merge(ref.exercicioId, 1, Int::plus)
        "$REF_KEY${ref.exercicioId}-$count"
    }
}

@Composable
fun WorkoutRefEditorItem(
    index: Int,
    totalCount: Int,
    ref: WorkoutExerciseRef,
    combo: ComboPosition?,
    exercise: Exercise?,
    handle: Modifier,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit,
    onToggleCombo: () -> Unit,
    onRemove: () -> Unit,
    onUpdateRef: (WorkoutExerciseRef) -> Unit,
    modifier: Modifier = Modifier
) {
    // O texto digitado fica separado do valor salvo, para o campo poder ficar vazio durante a edição
    var series by remember(totalCount) { mutableStateOf(ref.series.toString()) }
    var reps by remember(totalCount, ref.unidade.cardio) { mutableStateOf(ref.repeticoes) }
    var carga by remember(totalCount, ref.unidade.cardio) { mutableStateOf(ref.carga?.formatCarga().orEmpty()) }
    var descanso by remember(totalCount) { mutableStateOf(ref.descansoSegundos.toString()) }

    val cardio = ref.unidade.cardio
    val defaultReps = if (cardio) WorkoutExerciseRef.DEFAULT_MINUTOS else WorkoutExerciseRef.DEFAULT_REPETICOES
    val name = exercise?.nome ?: "Exercício indisponível"
    val joinedToNext = combo != null && !combo.isLast

    Surface(
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surface,
        border = cardBorder(),
        modifier = modifier
            .fillMaxWidth()
            .testTag("workout_ref_$index")
    ) {
        Column(modifier = Modifier.padding(start = 4.dp, end = 14.dp, top = 0.dp, bottom = 6.dp)) {
            if (combo?.isFirst == true) ComboLabel(combo, Modifier.padding(start = 10.dp, top = 4.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(44.dp)
                        .then(handle)
                        .semantics {
                            contentDescription = "Arrastar $name para mudar a ordem"
                            // Quem usa leitor de tela não consegue arrastar
                            customActions = listOfNotNull(
                                if (index > 0) CustomAccessibilityAction("Mover para cima") { onMoveUp(); true } else null,
                                if (index < totalCount - 1) CustomAccessibilityAction("Mover para baixo") { onMoveDown(); true } else null
                            )
                        }
                        .testTag("drag_ref_$index")
                ) {
                    Icon(AppIcons.DragHandle, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Text(text = name, style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                ItemAction(Icons.Default.Close, "Remover $name do treino", onClick = onRemove)
            }
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.padding(start = 10.dp)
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
                    label = if (cardio) "Minutos" else "Repetições",
                    value = reps,
                    placeholder = defaultReps,
                    onValueChange = { text ->
                        reps = if (cardio) text.filter { it.isDigit() }.take(3) else text.take(12)
                        onUpdateRef(ref.copy(repeticoes = reps.trim().ifEmpty { defaultReps }))
                    },
                    keyboardType = if (cardio) KeyboardType.Number else KeyboardType.Text,
                    testTag = "input_ref_reps_$index",
                    modifier = Modifier.weight(1.2f)
                )
                CompactField(
                    label = ref.unidade.fieldLabel(),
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
                // Combinado com o próximo, o intervalo só existe depois do último do grupo
                if (joinedToNext) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.weight(1.2f)) {
                        Text(
                            text = "Intervalo",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Box(contentAlignment = Alignment.Center, modifier = Modifier.height(42.dp)) {
                            Text("sem", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                } else {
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
            }
            LoadUnitPanel(
                unit = ref.unidade,
                carga = ref.carga,
                onChange = { onUpdateRef(ref.withUnit(it)) },
                testTag = "ref_unidade_$index",
                modifier = Modifier.padding(start = 10.dp, top = 2.dp),
                allowCardio = cardio || exercise?.grupoMuscular == MuscleGroup.CARDIO
            )
            if (index < totalCount - 1) {
                TextButton(
                    onClick = onToggleCombo,
                    contentPadding = PaddingValues(horizontal = 10.dp),
                    modifier = Modifier.testTag("btn_combo_$index")
                ) {
                    Text(if (joinedToNext) "Separar do próximo" else "Fazer junto com o próximo (bi-set)")
                }
            }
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

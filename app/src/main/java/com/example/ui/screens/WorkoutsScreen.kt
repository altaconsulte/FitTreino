package com.example.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FitnessCenter
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.Exercise
import com.example.model.Workout
import com.example.model.WorkoutExerciseRef
import com.example.ui.BottomTab
import com.example.ui.FitTreinoViewModel

@Composable
fun WorkoutsScreen(
    viewModel: FitTreinoViewModel,
    modifier: Modifier = Modifier
) {
    val workouts by viewModel.repository.workouts.collectAsState()
    val allExercises by viewModel.repository.exercises.collectAsState()
    val showEditor by viewModel.showWorkoutEditor.collectAsState()
    val pendingDelete by viewModel.workoutPendingDelete.collectAsState()

    Box(modifier = modifier.fillMaxSize()) {
        if (workouts.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(32.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Surface(
                        shape = RoundedCornerShape(24.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        modifier = Modifier.size(80.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Default.PlayArrow,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(44.dp)
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(16.dp))
                    Text(
                        text = "Nenhum treino criado ainda",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "Crie sua primeira rotina de treino agrupando exercícios da biblioteca para executar com cronômetro.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(20.dp))
                    Button(
                        onClick = { viewModel.openCreateWorkout() },
                        modifier = Modifier.testTag("btn_create_first_workout")
                    ) {
                        Icon(imageVector = Icons.Default.Add, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Criar Meu Primeiro Treino")
                    }
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                items(workouts, key = { it.id }) { workout ->
                    WorkoutCard(
                        workout = workout,
                        allExercises = allExercises,
                        onExecute = { viewModel.startWorkoutSession(workout) },
                        onEdit = { viewModel.openEditWorkout(workout) },
                        onDuplicate = { viewModel.duplicateWorkout(workout) },
                        onDelete = { viewModel.initiateDeleteWorkout(workout) },
                        onShare = {
                            viewModel.prepareShareWorkout(workout)
                            viewModel.setTab(BottomTab.COMPARTILHAR)
                        }
                    )
                }
                item {
                    Spacer(modifier = Modifier.height(80.dp))
                }
            }
        }

        // FAB to add workout
        FloatingActionButton(
            onClick = { viewModel.openCreateWorkout() },
            containerColor = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(24.dp)
                .testTag("fab_add_workout")
        ) {
            Icon(imageVector = Icons.Default.Add, contentDescription = "Criar Treino")
        }
    }

    // Workout Editor Sheet/Dialog
    if (showEditor) {
        WorkoutEditorModal(viewModel = viewModel)
    }

    // Delete Workout Confirmation Dialog
    if (pendingDelete != null) {
        AlertDialog(
            onDismissRequest = { viewModel.dismissDeleteWorkout() },
            title = { Text("Excluir Treino") },
            text = {
                Text("Deseja realmente excluir o treino \"${pendingDelete?.nome}\"? Esta ação não pode ser desfeita.")
            },
            confirmButton = {
                Button(
                    onClick = { viewModel.confirmDeleteWorkout() },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                    modifier = Modifier.testTag("btn_confirm_delete_workout")
                ) {
                    Text("Excluir")
                }
            },
            dismissButton = {
                OutlinedButton(onClick = { viewModel.dismissDeleteWorkout() }) {
                    Text("Cancelar")
                }
            }
        )
    }
}

@Composable
fun WorkoutCard(
    workout: Workout,
    allExercises: List<Exercise>,
    onExecute: () -> Unit,
    onEdit: () -> Unit,
    onDuplicate: () -> Unit,
    onDelete: () -> Unit,
    onShare: () -> Unit,
    modifier: Modifier = Modifier
) {
    val exerciseMap = remember(allExercises) { allExercises.associateBy { it.id } }
    val resolvedExercises = remember(workout, exerciseMap) {
        workout.exercicios.mapNotNull { exerciseMap[it.exercicioId] }
    }
    val muscleGroups = remember(resolvedExercises) {
        resolvedExercises.map { it.grupoMuscular.displayName }.distinct()
    }

    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 3.dp),
        modifier = modifier
            .fillMaxWidth()
            .testTag("workout_card_${workout.id}")
    ) {
        Column(modifier = Modifier.padding(18.dp)) {
            // Header Row: Title & Actions
            Row(
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = workout.nome,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    if (workout.descricao.isNotBlank()) {
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = workout.descricao,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Row {
                    IconButton(
                        onClick = onShare,
                        modifier = Modifier.testTag("btn_share_workout_${workout.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Share,
                            contentDescription = "Compartilhar",
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                    IconButton(
                        onClick = onDuplicate,
                        modifier = Modifier.testTag("btn_duplicate_workout_${workout.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Default.ContentCopy,
                            contentDescription = "Duplicar",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(
                        onClick = onEdit,
                        modifier = Modifier.testTag("btn_edit_workout_${workout.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Edit,
                            contentDescription = "Editar",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(
                        onClick = onDelete,
                        modifier = Modifier.testTag("btn_delete_workout_${workout.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Delete,
                            contentDescription = "Excluir",
                            tint = MaterialTheme.colorScheme.error
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Exercise Badges & Summary
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = MaterialTheme.colorScheme.primaryContainer
                ) {
                    Text(
                        text = "${workout.exercicios.size} exercícios",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                    )
                }

                if (muscleGroups.isNotEmpty()) {
                    Text(
                        text = muscleGroups.take(3).joinToString(" • "),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1
                    )
                }
            }

            // Exercise preview list
            if (resolvedExercises.isNotEmpty()) {
                Spacer(modifier = Modifier.height(10.dp))
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    resolvedExercises.take(4).forEachIndexed { index, ex ->
                        val ref = workout.exercicios.getOrNull(index)
                        val sets = ref?.seriesOverride ?: ex.series
                        val reps = ref?.repeticoesOverride ?: ex.repeticoes
                        Text(
                            text = "${index + 1}. ${ex.nome} (${sets}x $reps)",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    if (resolvedExercises.size > 4) {
                        Text(
                            text = "+ mais ${resolvedExercises.size - 4} exercício(s)...",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Big Action Button: Executar Treino
            Button(
                onClick = onExecute,
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("btn_execute_workout_${workout.id}")
            ) {
                Icon(
                    imageVector = Icons.Default.PlayArrow,
                    contentDescription = null,
                    modifier = Modifier.size(22.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Executar Treino",
                    fontWeight = FontWeight.Bold,
                    fontSize = 16.sp
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WorkoutEditorModal(
    viewModel: FitTreinoViewModel
) {
    val editingWorkout by viewModel.editingWorkout.collectAsState()
    val name by viewModel.editorWorkoutName.collectAsState()
    val desc by viewModel.editorWorkoutDesc.collectAsState()
    val refs by viewModel.editorWorkoutRefs.collectAsState()
    val allExercises by viewModel.repository.exercises.collectAsState()
    val showExercisePicker by viewModel.showExercisePickerForWorkout.collectAsState()

    val exerciseMap = remember(allExercises) { allExercises.associateBy { it.id } }

    AlertDialog(
        onDismissRequest = { viewModel.dismissWorkoutEditor() },
        title = {
            Text(
                text = if (editingWorkout == null) "Novo Treino" else "Editar Treino",
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 4.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { viewModel.updateEditorName(it) },
                    label = { Text("Nome do treino *") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("input_workout_name")
                )

                OutlinedTextField(
                    value = desc,
                    onValueChange = { viewModel.updateEditorDesc(it) },
                    label = { Text("Descrição / Foco (opcional)") },
                    maxLines = 2,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("input_workout_desc")
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Exercícios (${refs.size})",
                        fontWeight = FontWeight.Bold,
                        style = MaterialTheme.typography.titleSmall
                    )

                    Button(
                        onClick = { viewModel.openExercisePickerForWorkout() },
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.testTag("btn_open_exercise_picker")
                    ) {
                        Icon(imageVector = Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Adicionar")
                    }
                }

                if (refs.isEmpty()) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 12.dp)
                    ) {
                        Text(
                            text = "Nenhum exercício selecionado ainda.\nToque em '+ Adicionar' para escolher exercícios da sua biblioteca.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(14.dp)
                        )
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier.height(280.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        itemsIndexed(refs, key = { index, ref -> "${ref.exercicioId}-$index" }) { index, ref ->
                            val ex = exerciseMap[ref.exercicioId]
                            WorkoutRefEditorItem(
                                index = index,
                                totalCount = refs.size,
                                ref = ref,
                                exercise = ex,
                                onMoveUp = { viewModel.moveExerciseInWorkoutEditor(index, index - 1) },
                                onMoveDown = { viewModel.moveExerciseInWorkoutEditor(index, index + 1) },
                                onRemove = { viewModel.removeExerciseFromWorkoutEditor(index) },
                                onUpdateRef = { updated -> viewModel.updateWorkoutRefOverride(index, updated) }
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { viewModel.saveWorkoutFromEditor() },
                modifier = Modifier.testTag("btn_save_workout")
            ) {
                Text("Salvar Treino")
            }
        },
        dismissButton = {
            OutlinedButton(
                onClick = { viewModel.dismissWorkoutEditor() },
                modifier = Modifier.testTag("btn_cancel_workout")
            ) {
                Text("Cancelar")
            }
        }
    )

    // Library Exercise Selector Dialog
    if (showExercisePicker) {
        var pickerSearch by remember { mutableStateOf("") }
        val currentIds = remember(refs) { refs.map { it.exercicioId }.toSet() }
        var selectedInPicker by remember { mutableStateOf(currentIds.toSet()) }

        val filteredLibrary = allExercises.filter {
            pickerSearch.isBlank() ||
                it.nome.contains(pickerSearch, ignoreCase = true) ||
                it.grupoMuscular.displayName.contains(pickerSearch, ignoreCase = true)
        }

        AlertDialog(
            onDismissRequest = { viewModel.dismissExercisePickerForWorkout() },
            title = { Text("Escolher Exercícios da Biblioteca") },
            text = {
                Column(modifier = Modifier.fillMaxWidth()) {
                    OutlinedTextField(
                        value = pickerSearch,
                        onValueChange = { pickerSearch = it },
                        placeholder = { Text("Filtrar exercícios...") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    Spacer(modifier = Modifier.height(10.dp))

                    LazyColumn(modifier = Modifier.height(300.dp)) {
                        items(filteredLibrary, key = { it.id }) { exercise ->
                            val isChecked = selectedInPicker.contains(exercise.id)
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        val next = selectedInPicker.toMutableSet()
                                        if (isChecked) next.remove(exercise.id) else next.add(exercise.id)
                                        selectedInPicker = next
                                    }
                                    .padding(vertical = 4.dp)
                            ) {
                                Checkbox(
                                    checked = isChecked,
                                    onCheckedChange = { checked ->
                                        val next = selectedInPicker.toMutableSet()
                                        if (checked) next.add(exercise.id) else next.remove(exercise.id)
                                        selectedInPicker = next
                                    },
                                    colors = CheckboxDefaults.colors(
                                        checkedColor = MaterialTheme.colorScheme.primary
                                    )
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = exercise.nome,
                                        fontWeight = FontWeight.Bold,
                                        style = MaterialTheme.typography.bodyMedium
                                    )
                                    Text(
                                        text = "${exercise.grupoMuscular.displayName} • ${exercise.series}x ${exercise.repeticoes}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.addExercisesToWorkout(selectedInPicker.toList())
                    },
                    modifier = Modifier.testTag("btn_confirm_exercise_picker")
                ) {
                    Text("Adicionar (${selectedInPicker.size})")
                }
            },
            dismissButton = {
                OutlinedButton(onClick = { viewModel.dismissExercisePickerForWorkout() }) {
                    Text("Cancelar")
                }
            }
        )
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
    var expandedOverride by remember { mutableStateOf(false) }

    Surface(
        shape = RoundedCornerShape(10.dp),
        color = MaterialTheme.colorScheme.surfaceVariant,
        modifier = modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(10.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "${index + 1}. ${exercise?.nome ?: "Exercício desconhecido"}",
                        fontWeight = FontWeight.Bold,
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Text(
                        text = "${ref.seriesOverride ?: exercise?.series ?: 3} séries • ${ref.repeticoesOverride ?: exercise?.repeticoes ?: "10"} reps" +
                            (if (ref.cargaOverride != null) " • ${ref.cargaOverride}kg" else if (exercise?.carga != null) " • ${exercise.carga}kg" else ""),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = { expandedOverride = !expandedOverride },
                        modifier = Modifier.size(32.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Tune,
                            contentDescription = "Personalizar séries/reps",
                            tint = if (expandedOverride) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp)
                        )
                    }

                    IconButton(
                        onClick = onMoveUp,
                        enabled = index > 0,
                        modifier = Modifier.size(32.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.ArrowUpward,
                            contentDescription = "Subir",
                            modifier = Modifier.size(18.dp)
                        )
                    }

                    IconButton(
                        onClick = onMoveDown,
                        enabled = index < totalCount - 1,
                        modifier = Modifier.size(32.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.ArrowDownward,
                            contentDescription = "Descer",
                            modifier = Modifier.size(18.dp)
                        )
                    }

                    IconButton(
                        onClick = onRemove,
                        modifier = Modifier.size(32.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Delete,
                            contentDescription = "Remover",
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }

            // Expandable Overrides section
            if (expandedOverride) {
                Spacer(modifier = Modifier.height(8.dp))
                HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.3f))
                Spacer(modifier = Modifier.height(8.dp))

                var customSeries by remember { mutableStateOf(ref.seriesOverride?.toString() ?: (exercise?.series ?: 3).toString()) }
                var customReps by remember { mutableStateOf(ref.repeticoesOverride ?: (exercise?.repeticoes ?: "10-12")) }
                var customCarga by remember { mutableStateOf(ref.cargaOverride?.toString() ?: (exercise?.carga?.toString() ?: "")) }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = customSeries,
                        onValueChange = {
                            customSeries = it
                            onUpdateRef(ref.copy(seriesOverride = it.toIntOrNull()))
                        },
                        label = { Text("Séries") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )

                    OutlinedTextField(
                        value = customReps,
                        onValueChange = {
                            customReps = it
                            onUpdateRef(ref.copy(repeticoesOverride = it.ifBlank { null }))
                        },
                        label = { Text("Reps") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )

                    OutlinedTextField(
                        value = customCarga,
                        onValueChange = {
                            customCarga = it
                            onUpdateRef(ref.copy(cargaOverride = it.replace(',', '.').toDoubleOrNull()))
                        },
                        label = { Text("Kg") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }
}

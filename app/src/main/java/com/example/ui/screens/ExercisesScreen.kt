package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FitnessCenter
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.Exercise
import com.example.model.MuscleGroup
import com.example.ui.FitTreinoViewModel
import java.util.UUID

@Composable
fun ExercisesScreen(
    viewModel: FitTreinoViewModel,
    modifier: Modifier = Modifier
) {
    val exercises by viewModel.filteredExercises.collectAsState()
    val allExercises by viewModel.repository.exercises.collectAsState()
    val searchQuery by viewModel.searchQuery.collectAsState()
    val selectedFilter by viewModel.selectedMuscleFilter.collectAsState()

    val showEditor by viewModel.showExerciseEditor.collectAsState()
    val exerciseEditing by viewModel.exerciseEditing.collectAsState()

    val pendingDelete by viewModel.exercisePendingDelete.collectAsState()
    val conflictWorkouts by viewModel.deletionConflictWorkouts.collectAsState()
    val showReplacePicker by viewModel.showReplaceExercisePicker.collectAsState()

    Box(modifier = modifier.fillMaxSize()) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Search Input
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { viewModel.setSearchQuery(it) },
                placeholder = { Text("Buscar exercícios ou notas...") },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Default.Search,
                        contentDescription = "Buscar"
                    )
                },
                trailingIcon = {
                    if (searchQuery.isNotEmpty()) {
                        IconButton(onClick = { viewModel.setSearchQuery("") }) {
                            Icon(
                                imageVector = Icons.Default.Clear,
                                contentDescription = "Limpar busca"
                            )
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp)
                    .testTag("input_search_exercise")
            )

            // Muscle Group Filter Chips
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterChip(
                    selected = selectedFilter == null,
                    onClick = { viewModel.setMuscleFilter(null) },
                    label = { Text("Todos (${allExercises.size})") },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                        selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                    ),
                    modifier = Modifier.testTag("filter_chip_all")
                )

                MuscleGroup.entries.forEach { group ->
                    val count = allExercises.count { it.grupoMuscular == group }
                    FilterChip(
                        selected = selectedFilter == group,
                        onClick = { viewModel.setMuscleFilter(group) },
                        label = { Text("${group.displayName} ($count)") },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                            selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                        ),
                        modifier = Modifier.testTag("filter_chip_${group.name}")
                    )
                }
            }

            Spacer(modifier = Modifier.height(4.dp))

            // Exercise List or Empty State
            if (exercises.isEmpty()) {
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
                                    imageVector = Icons.Default.FitnessCenter,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(40.dp)
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(16.dp))
                        Text(
                            text = if (searchQuery.isNotBlank() || selectedFilter != null)
                                "Nenhum exercício encontrado para os filtros."
                            else
                                "Sua biblioteca de exercícios está vazia.",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "Toque no botão '+' abaixo para cadastrar seu primeiro exercício com séries, repetições e descanso.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(exercises, key = { it.id }) { exercise ->
                        ExerciseCard(
                            exercise = exercise,
                            onEdit = { viewModel.openEditExercise(exercise) },
                            onDelete = { viewModel.initiateDeleteExercise(exercise) }
                        )
                    }
                    item {
                        Spacer(modifier = Modifier.height(80.dp)) // Padding for FAB
                    }
                }
            }
        }

        // FAB to add exercise
        FloatingActionButton(
            onClick = { viewModel.openCreateExercise() },
            containerColor = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(24.dp)
                .testTag("fab_add_exercise")
        ) {
            Icon(imageVector = Icons.Default.Add, contentDescription = "Criar Exercício")
        }
    }

    // Add / Edit Dialog
    if (showEditor) {
        ExerciseEditorDialog(
            initialExercise = exerciseEditing,
            onDismiss = { viewModel.dismissExerciseEditor() },
            onSave = { viewModel.saveExercise(it) },
            isNameDuplicate = { name, id -> viewModel.repository.isExerciseNameDuplicate(name, id) }
        )
    }

    // Delete confirmation (when unused)
    if (pendingDelete != null && conflictWorkouts.isEmpty() && !showReplacePicker) {
        AlertDialog(
            onDismissRequest = { viewModel.cancelDeleteExercise() },
            title = { Text("Excluir Exercício") },
            text = {
                Text("Deseja realmente excluir \"${pendingDelete?.nome}\"? Esta ação não pode ser desfeita.")
            },
            confirmButton = {
                Button(
                    onClick = { viewModel.confirmDeleteUnusedExercise() },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                    modifier = Modifier.testTag("btn_confirm_delete_exercise")
                ) {
                    Text("Excluir")
                }
            },
            dismissButton = {
                OutlinedButton(onClick = { viewModel.cancelDeleteExercise() }) {
                    Text("Cancelar")
                }
            }
        )
    }

    // CRITICAL: Exercise Deletion Conflict Dialog (Used in workouts)
    if (pendingDelete != null && conflictWorkouts.isNotEmpty() && !showReplacePicker) {
        AlertDialog(
            onDismissRequest = { viewModel.cancelDeleteExercise() },
            icon = {
                Icon(
                    imageVector = Icons.Default.Warning,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.error,
                    modifier = Modifier.size(36.dp)
                )
            },
            title = {
                Text("Exercício em uso em Treinos", fontWeight = FontWeight.Bold)
            },
            text = {
                Column {
                    Text(
                        text = "O exercício \"${pendingDelete?.nome}\" está presente em ${conflictWorkouts.size} treino(s):",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(10.dp)) {
                            conflictWorkouts.forEach { workout ->
                                Text(
                                    text = "• ${workout.nome}",
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = "Escolha como deseja proceder:",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            },
            confirmButton = {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    // Option 1: Substituir por outro
                    Button(
                        onClick = { viewModel.openReplaceExercisePicker() },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("btn_conflict_replace")
                    ) {
                        Icon(imageVector = Icons.Default.SwapHoriz, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("1) Substituir por outro exercício")
                    }

                    // Option 2: Remover dos treinos e excluir
                    OutlinedButton(
                        onClick = { viewModel.removeExerciseFromWorkoutsAndProceedDelete() },
                        colors = ButtonDefaults.outlinedButtonColors(
                            contentColor = MaterialTheme.colorScheme.error
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("btn_conflict_remove_all")
                    ) {
                        Icon(imageVector = Icons.Default.Delete, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("2) Remover dos treinos e excluir")
                    }

                    // Option 3: Cancelar
                    TextButton(
                        onClick = { viewModel.cancelDeleteExercise() },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("btn_conflict_cancel")
                    ) {
                        Text("3) Cancelar")
                    }
                }
            },
            dismissButton = null
        )
    }

    // Replacement Exercise Picker Dialog
    if (showReplacePicker && pendingDelete != null) {
        val candidateExercises = allExercises.filter { it.id != pendingDelete?.id }
        var replaceSearch by remember { mutableStateOf("") }
        val filteredCandidates = candidateExercises.filter {
            replaceSearch.isBlank() ||
                it.nome.contains(replaceSearch, ignoreCase = true) ||
                it.grupoMuscular.displayName.contains(replaceSearch, ignoreCase = true)
        }

        AlertDialog(
            onDismissRequest = { viewModel.cancelDeleteExercise() },
            title = {
                Text("Substituir \"${pendingDelete?.nome}\"")
            },
            text = {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = "Selecione o exercício que entrará no lugar de \"${pendingDelete?.nome}\" em todos os treinos afetados:",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Spacer(modifier = Modifier.height(10.dp))

                    OutlinedTextField(
                        value = replaceSearch,
                        onValueChange = { replaceSearch = it },
                        placeholder = { Text("Filtrar substitutos...") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    Spacer(modifier = Modifier.height(10.dp))

                    if (filteredCandidates.isEmpty()) {
                        Text(
                            text = "Nenhum outro exercício disponível para substituição.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error
                        )
                    } else {
                        LazyColumn(modifier = Modifier.height(260.dp)) {
                            items(filteredCandidates, key = { it.id }) { candidate ->
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = MaterialTheme.colorScheme.surfaceVariant,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 4.dp)
                                        .clickable {
                                            viewModel.confirmReplaceAndProceedDelete(candidate.id)
                                        }
                                ) {
                                    Row(
                                        modifier = Modifier.padding(12.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = candidate.nome,
                                                fontWeight = FontWeight.Bold,
                                                style = MaterialTheme.typography.bodyMedium
                                            )
                                            Text(
                                                text = "${candidate.grupoMuscular.displayName} • ${candidate.series}x ${candidate.repeticoes}",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        Icon(
                                            imageVector = Icons.Default.SwapHoriz,
                                            contentDescription = "Selecionar",
                                            tint = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {},
            dismissButton = {
                TextButton(onClick = { viewModel.cancelDeleteExercise() }) {
                    Text("Cancelar")
                }
            }
        )
    }
}

@Composable
fun ExerciseCard(
    exercise: Exercise,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        modifier = modifier
            .fillMaxWidth()
            .clickable { onEdit() }
            .testTag("exercise_card_${exercise.id}")
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = exercise.nome,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = MaterialTheme.colorScheme.primaryContainer,
                        modifier = Modifier.padding(top = 2.dp)
                    ) {
                        Text(
                            text = exercise.grupoMuscular.displayName,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                        )
                    }
                }

                Row {
                    IconButton(
                        onClick = onEdit,
                        modifier = Modifier.testTag("btn_edit_exercise_${exercise.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Edit,
                            contentDescription = "Editar Exercício",
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                    IconButton(
                        onClick = onDelete,
                        modifier = Modifier.testTag("btn_delete_exercise_${exercise.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Delete,
                            contentDescription = "Excluir Exercício",
                            tint = MaterialTheme.colorScheme.error
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Badges row: Series, Reps, Weight, Rest
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                MetricChip(label = "Séries", value = "${exercise.series}")
                MetricChip(label = "Reps", value = exercise.repeticoes)
                MetricChip(
                    label = "Carga",
                    value = if (exercise.carga != null && exercise.carga > 0) "${exercise.carga} kg" else "Livre"
                )
                MetricChip(
                    label = "Descanso",
                    value = "${exercise.descansoSegundos}s",
                    isTimer = true
                )
            }

            if (exercise.observacoes.isNotBlank()) {
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = exercise.observacoes,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2
                )
            }
        }
    }
}

@Composable
fun MetricChip(
    label: String,
    value: String,
    isTimer: Boolean = false,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = MaterialTheme.colorScheme.surfaceVariant,
        modifier = modifier
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (isTimer) {
                Icon(
                    imageVector = Icons.Default.Timer,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.secondary,
                    modifier = Modifier.size(12.dp)
                )
                Spacer(modifier = Modifier.width(3.dp))
            }
            Text(
                text = "$label: ",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = value,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = if (isTimer) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExerciseEditorDialog(
    initialExercise: Exercise?,
    onDismiss: () -> Unit,
    onSave: (Exercise) -> Unit,
    isNameDuplicate: (name: String, excludeId: String?) -> Boolean
) {
    var nome by remember { mutableStateOf(initialExercise?.nome ?: "") }
    var grupoMuscular by remember { mutableStateOf(initialExercise?.grupoMuscular ?: MuscleGroup.PEITO) }
    var seriesText by remember { mutableStateOf((initialExercise?.series ?: 3).toString()) }
    var repsText by remember { mutableStateOf(initialExercise?.repeticoes ?: "10-12") }
    var cargaText by remember { mutableStateOf(initialExercise?.carga?.toString() ?: "") }
    var descansoText by remember { mutableStateOf((initialExercise?.descansoSegundos ?: 60).toString()) }
    var observacoes by remember { mutableStateOf(initialExercise?.observacoes ?: "") }

    var groupExpanded by remember { mutableStateOf(false) }
    var validationError by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = if (initialExercise == null) "Novo Exercício" else "Editar Exercício",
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
                // Nome
                OutlinedTextField(
                    value = nome,
                    onValueChange = {
                        nome = it
                        validationError = null
                    },
                    label = { Text("Nome do exercício *") },
                    singleLine = true,
                    isError = validationError != null,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("input_exercise_name")
                )

                // Muscle Group Dropdown
                ExposedDropdownMenuBox(
                    expanded = groupExpanded,
                    onExpandedChange = { groupExpanded = !groupExpanded },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    OutlinedTextField(
                        value = grupoMuscular.displayName,
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("Grupo Muscular") },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = groupExpanded) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                            .testTag("dropdown_muscle_group")
                    )

                    ExposedDropdownMenu(
                        expanded = groupExpanded,
                        onDismissRequest = { groupExpanded = false }
                    ) {
                        MuscleGroup.entries.forEach { group ->
                            DropdownMenuItem(
                                text = { Text(group.displayName) },
                                onClick = {
                                    grupoMuscular = group
                                    groupExpanded = false
                                }
                            )
                        }
                    }
                }

                // Row: Series and Reps
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = seriesText,
                        onValueChange = { seriesText = it },
                        label = { Text("Séries") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("input_exercise_sets")
                    )

                    OutlinedTextField(
                        value = repsText,
                        onValueChange = { repsText = it },
                        label = { Text("Reps (ex: 12)") },
                        singleLine = true,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("input_exercise_reps")
                    )
                }

                // Row: Weight (kg) and Rest (seconds)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = cargaText,
                        onValueChange = { cargaText = it },
                        label = { Text("Carga (kg)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("input_exercise_weight")
                    )

                    OutlinedTextField(
                        value = descansoText,
                        onValueChange = { descansoText = it },
                        label = { Text("Descanso (s)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("input_exercise_rest")
                    )
                }

                // Observations
                OutlinedTextField(
                    value = observacoes,
                    onValueChange = { observacoes = it },
                    label = { Text("Observações (opcional)") },
                    maxLines = 3,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("input_exercise_notes")
                )

                if (validationError != null) {
                    Text(
                        text = validationError ?: "",
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val cleanName = nome.trim()
                    if (cleanName.isEmpty()) {
                        validationError = "O nome do exercício é obrigatório."
                        return@Button
                    }
                    if (isNameDuplicate(cleanName, initialExercise?.id)) {
                        validationError = "Já existe um exercício com este nome."
                        return@Button
                    }

                    val series = seriesText.toIntOrNull() ?: 3
                    val descanso = descansoText.toIntOrNull() ?: 60
                    val carga = cargaText.replace(',', '.').toDoubleOrNull()

                    val toSave = Exercise(
                        id = initialExercise?.id ?: UUID.randomUUID().toString(),
                        nome = cleanName,
                        grupoMuscular = grupoMuscular,
                        series = series,
                        repeticoes = repsText.ifBlank { "10" },
                        carga = carga,
                        descansoSegundos = descanso,
                        observacoes = observacoes.trim()
                    )
                    onSave(toSave)
                },
                modifier = Modifier.testTag("btn_save_exercise")
            ) {
                Text("Salvar")
            }
        },
        dismissButton = {
            OutlinedButton(
                onClick = onDismiss,
                modifier = Modifier.testTag("btn_cancel_exercise")
            ) {
                Text("Cancelar")
            }
        }
    )
}

package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.model.Exercise
import com.example.model.MuscleGroup
import com.example.model.Workout
import com.example.ui.FitTreinoViewModel
import com.example.ui.components.ConfirmDialog
import com.example.ui.components.EmptyState
import com.example.ui.components.ExerciseThumbnail
import com.example.ui.components.MenuAction
import com.example.ui.components.OverflowMenu
import com.example.ui.components.PrimaryButton
import com.example.ui.components.SearchField
import com.example.ui.components.SecondaryButton
import com.example.ui.icons.AppIcons
import com.example.ui.theme.cardBorder
import com.example.util.plural

fun Exercise.shortSummary(): String = 
    listOf(grupoMuscular.displayName, maquina).filter { it.isNotBlank() }.joinToString(" · ")

@Composable
fun ExercisesScreen(
    viewModel: FitTreinoViewModel,
    modifier: Modifier = Modifier
) {
    val exercises by viewModel.filteredExercises.collectAsState()
    val searchQuery by viewModel.searchQuery.collectAsState()
    val selectedFilter by viewModel.selectedMuscleFilter.collectAsState()

    val pendingDelete by viewModel.exercisePendingDelete.collectAsState()
    val conflictWorkouts by viewModel.deletionConflictWorkouts.collectAsState()

    Box(modifier = modifier.fillMaxSize()) {
        Column(modifier = Modifier.fillMaxSize()) {
            SearchField(
                value = searchQuery,
                onValueChange = { viewModel.setSearchQuery(it) },
                placeholder = "Buscar exercício",
                modifier = Modifier
                    .padding(horizontal = 16.dp, vertical = 4.dp)
                    .testTag("input_search_exercise")
            )

            MuscleFilterRow(selected = selectedFilter, onSelect = { viewModel.setMuscleFilter(it) })

            if (exercises.isEmpty()) {
                val isFiltering = searchQuery.isNotBlank() || selectedFilter != null
                EmptyState(
                    icon = AppIcons.FitnessCenter,
                    title = if (isFiltering) "Nada encontrado" else "Biblioteca vazia",
                    message = if (isFiltering) {
                        "Tente outro nome ou grupo muscular."
                    } else {
                        "Toque em Criar exercício para cadastrar seu primeiro exercício."
                    }
                )
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    items(exercises, key = { it.id }) { exercise ->
                        ExerciseCard(
                            exercise = exercise,
                            onEdit = { viewModel.openEditExercise(exercise) },
                            onReplace = { viewModel.openReplaceExercise(exercise) },
                            onDelete = { viewModel.initiateDeleteExercise(exercise) }
                        )
                    }
                }
            }
        }
    }

    pendingDelete?.let { exercise ->
        when {
            conflictWorkouts.isNotEmpty() -> ExerciseInUseDialog(
                exercise = exercise,
                workouts = conflictWorkouts,
                onReplace = { viewModel.openReplaceExercise(exercise) },
                onRemoveAll = { viewModel.removeExerciseFromWorkoutsAndProceedDelete() },
                onDismiss = { viewModel.cancelDeleteExercise() }
            )

            else -> ConfirmDialog(
                title = "Excluir exercício?",
                message = "\"${exercise.nome}\" será excluído. Esta ação não pode ser desfeita.",
                confirmLabel = "Excluir",
                confirmTestTag = "btn_confirm_delete_exercise",
                onConfirm = { viewModel.confirmDeleteUnusedExercise() },
                onDismiss = { viewModel.cancelDeleteExercise() }
            )
        }
    }
}

@Composable
fun MuscleFilterRow(selected: MuscleGroup?, onSelect: (MuscleGroup?) -> Unit) {
    LazyRow(
        contentPadding = PaddingValues(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        item(key = "all") {
            MuscleFilterChip(
                label = "Todos",
                selected = selected == null,
                onClick = { onSelect(null) },
                modifier = Modifier.testTag("filter_chip_all")
            )
        }
        items(MuscleGroup.entries, key = { it.name }) { group ->
            MuscleFilterChip(
                label = group.displayName,
                selected = selected == group,
                onClick = { onSelect(group) },
                modifier = Modifier.testTag("filter_chip_${group.name}")
            )
        }
    }
}

@Composable
private fun MuscleFilterChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    FilterChip(
        selected = selected,
        onClick = onClick,
        label = { Text(label) },
        shape = CircleShape,
        border = null,
        colors = FilterChipDefaults.filterChipColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant,
            labelColor = MaterialTheme.colorScheme.onSurfaceVariant,
            selectedContainerColor = MaterialTheme.colorScheme.onBackground,
            selectedLabelColor = MaterialTheme.colorScheme.background
        ),
        modifier = modifier
    )
}

@Composable
private fun ExerciseInUseDialog(
    exercise: Exercise,
    workouts: List<Workout>,
    onReplace: () -> Unit,
    onRemoveAll: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Exercício em uso", style = MaterialTheme.typography.titleLarge) },
        text = {
            LazyColumn(modifier = Modifier.heightIn(max = 240.dp)) {
                item {
                    Text(
                        "\"${exercise.nome}\" faz parte de ${plural(workouts.size, "treino", "treinos")}:",
                        modifier = Modifier.padding(bottom = 8.dp)
                    )
                }
                items(workouts, key = { it.id }) { workout ->
                    Text(
                        text = workout.nome,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.padding(vertical = 4.dp)
                    )
                }
            }
        },
        confirmButton = {
            Column(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                PrimaryButton(
                    text = "Substituir por outro",
                    onClick = onReplace,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("btn_conflict_replace")
                )
                SecondaryButton(
                    text = "Cancelar",
                    onClick = onDismiss,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("btn_conflict_cancel")
                )
                TextButton(
                    onClick = onRemoveAll,
                    colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("btn_conflict_remove_all")
                ) {
                    Text("Tirar dos treinos e excluir")
                }
            }
        }
    )
}

@Composable
fun ExerciseCard(
    exercise: Exercise,
    onEdit: () -> Unit,
    onReplace: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onEdit,
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surface,
        border = cardBorder(),
        modifier = modifier
            .fillMaxWidth()
            .testTag("exercise_card_${exercise.id}")
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(start = 10.dp, end = 2.dp, top = 3.dp, bottom = 3.dp)
        ) {
            ExerciseThumbnail(exercise)
            Column(
                verticalArrangement = Arrangement.spacedBy(0.dp),
                modifier = Modifier
                    .weight(1f)
                    .padding(start = 10.dp)
            ) {
                Text(text = exercise.nome, style = MaterialTheme.typography.titleMedium)
                Text(
                    text = exercise.shortSummary(),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (exercise.observacoes.isNotBlank()) {
                    Text(
                        text = exercise.observacoes,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            OverflowMenu(
                contentDescription = "Opções de ${exercise.nome}",
                actions = listOf(
                    MenuAction("Editar", Icons.Outlined.Edit, "btn_edit_exercise_${exercise.id}", onClick = onEdit),
                    MenuAction("Substituir por outro", AppIcons.Swap, "btn_replace_exercise_${exercise.id}", onClick = onReplace),
                    MenuAction("Excluir", Icons.Outlined.Delete, "btn_delete_exercise_${exercise.id}", destructive = true, onClick = onDelete)
                ),
                modifier = Modifier.testTag("btn_menu_exercise_${exercise.id}")
            )
        }
    }
}

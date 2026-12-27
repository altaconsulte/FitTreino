package com.example.ui.screens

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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.model.Exercise
import com.example.model.Workout
import com.example.ui.BottomTab
import com.example.ui.FitTreinoViewModel
import com.example.ui.components.ConfirmDialog
import com.example.ui.components.EmptyState
import com.example.ui.components.MenuAction
import com.example.ui.components.OverflowMenu
import com.example.ui.components.PrimaryButton
import com.example.ui.components.SecondaryButton
import com.example.ui.icons.AppIcons
import com.example.util.plural

private const val PREVIEW_COUNT = 3

@Composable
fun WorkoutsScreen(
    viewModel: FitTreinoViewModel,
    modifier: Modifier = Modifier
) {
    val workouts by viewModel.repository.workouts.collectAsState()
    val allExercises by viewModel.repository.exercises.collectAsState()
    val pendingDelete by viewModel.workoutPendingDelete.collectAsState()
    val exerciseMap = remember(allExercises) { allExercises.associateBy { it.id } }
    val active by viewModel.repository.activeWorkout.collectAsState()
    var pendingStart by remember { mutableStateOf<Workout?>(null) }

    Box(modifier = modifier.fillMaxSize()) {
        if (workouts.isEmpty()) {
            EmptyState(
                icon = AppIcons.ListAlt,
                title = "Nenhum treino ainda",
                message = "Monte uma rotina com exercícios da sua biblioteca.",
                action = {
                    PrimaryButton(
                        text = "Criar treino",
                        icon = Icons.Default.Add,
                        onClick = { viewModel.openCreateWorkout() },
                        modifier = Modifier.testTag("btn_create_first_workout")
                    )
                }
            )
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 84.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                item(key = "evolucao") {
                    SecondaryButton(
                        text = "Evolução das cargas",
                        icon = AppIcons.ShowChart,
                        onClick = { viewModel.openProgress() },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("btn_open_progress")
                    )
                }
                items(workouts, key = { it.id }) { workout ->
                    WorkoutCard(
                        workout = workout,
                        exerciseMap = exerciseMap,
                        inProgress = active?.treinoId == workout.id,
                        onStart = {
                            when (active?.treinoId) {
                                null -> viewModel.startWorkout(workout)
                                workout.id -> viewModel.resumeWorkout()
                                else -> pendingStart = workout
                            }
                        },
                        onView = { viewModel.openWorkoutView(workout) },
                        onEdit = { viewModel.openEditWorkout(workout) },
                        onDuplicate = { viewModel.duplicateWorkout(workout) },
                        onDelete = { viewModel.initiateDeleteWorkout(workout) },
                        onShare = {
                            viewModel.prepareShareWorkout(workout)
                            viewModel.setTab(BottomTab.COMPARTILHAR)
                        }
                    )
                }
            }
        }
    }

    pendingStart?.let { workout ->
        ConfirmDialog(
            title = "Há um treino em andamento",
            message = "Para iniciar \"${workout.nome}\", o que foi anotado em \"${active?.treinoNome.orEmpty()}\" será descartado.",
            confirmLabel = "Descartar e iniciar",
            confirmTestTag = "btn_confirm_restart",
            onConfirm = {
                pendingStart = null
                viewModel.startWorkout(workout)
            },
            onDismiss = { pendingStart = null }
        )
    }

    pendingDelete?.let { workout ->
        ConfirmDialog(
            title = "Excluir treino?",
            message = "\"${workout.nome}\" será excluído. Os exercícios continuam na biblioteca.",
            confirmLabel = "Excluir",
            confirmTestTag = "btn_confirm_delete_workout",
            onConfirm = { viewModel.confirmDeleteWorkout() },
            onDismiss = { viewModel.dismissDeleteWorkout() }
        )
    }
}

@Composable
fun WorkoutCard(
    workout: Workout,
    exerciseMap: Map<String, Exercise>,
    inProgress: Boolean,
    onStart: () -> Unit,
    onView: () -> Unit,
    onEdit: () -> Unit,
    onDuplicate: () -> Unit,
    onDelete: () -> Unit,
    onShare: () -> Unit,
    modifier: Modifier = Modifier
) {
    // Mantém cada referência junto do seu exercício: um item ausente não desloca séries e repetições dos demais
    val items = remember(workout, exerciseMap) {
        workout.exercicios.map { it to exerciseMap[it.exercicioId] }
    }
    val summary = remember(items) {
        val groups = items.mapNotNull { it.second?.grupoMuscular?.displayName }.distinct()
        val totalSets = items.sumOf { it.first.series }
        listOfNotNull(
            plural(items.size, "exercício", "exercícios"),
            plural(totalSets, "série", "séries"),
            groups.take(3).joinToString(", ").ifEmpty { null }
        ).joinToString(" · ")
    }

    Surface(
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surface,
        modifier = modifier
            .fillMaxWidth()
            .testTag("workout_card_${workout.id}")
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.Top) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(text = workout.nome, style = MaterialTheme.typography.titleLarge)
                    if (workout.descricao.isNotBlank()) {
                        Text(
                            text = workout.descricao,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = summary,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                OverflowMenu(
                    contentDescription = "Opções de ${workout.nome}",
                    actions = listOf(
                        MenuAction("Editar", Icons.Outlined.Edit, "btn_edit_workout_${workout.id}", onClick = onEdit),
                        MenuAction("Duplicar", AppIcons.ContentCopy, "btn_duplicate_workout_${workout.id}", onClick = onDuplicate),
                        MenuAction("Compartilhar", Icons.Outlined.Share, "btn_share_workout_${workout.id}", onClick = onShare),
                        MenuAction("Excluir", Icons.Outlined.Delete, "btn_delete_workout_${workout.id}", destructive = true, onClick = onDelete)
                    ),
                    modifier = Modifier.testTag("btn_menu_workout_${workout.id}")
                )
            }

            if (items.isNotEmpty()) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(3.dp),
                    modifier = Modifier.padding(top = 8.dp)
                ) {
                    items.take(PREVIEW_COUNT).forEach { (ref, exercise) ->
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                text = exercise?.nome ?: "Exercício indisponível",
                                style = MaterialTheme.typography.bodyMedium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            Text(
                                text = "${ref.series} × ${ref.repeticoes}",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    if (items.size > PREVIEW_COUNT) {
                        Text(
                            text = "e mais ${items.size - PREVIEW_COUNT}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.padding(top = 10.dp)
            ) {
                SecondaryButton(
                    text = "Ver",
                    icon = AppIcons.Visibility,
                    enabled = items.isNotEmpty(),
                    onClick = onView,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("btn_view_workout_${workout.id}")
                )
                PrimaryButton(
                    text = if (inProgress) "Continuar" else "Iniciar",
                    icon = Icons.Default.PlayArrow,
                    enabled = items.any { it.second != null },
                    onClick = onStart,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("btn_start_workout_${workout.id}")
                )
            }
        }
    }
}

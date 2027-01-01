package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.model.Exercise
import com.example.model.Workout
import com.example.model.comboPositions
import com.example.ui.BottomTab
import com.example.ui.FitTreinoViewModel
import com.example.ui.components.BACKUP_FILE_NAME
import com.example.ui.components.ConfirmDialog
import com.example.ui.components.EmptyState
import com.example.ui.components.MenuAction
import com.example.ui.components.OverflowMenu
import com.example.ui.components.PrimaryButton
import com.example.ui.components.SecondaryButton
import com.example.ui.components.TopActions
import com.example.ui.icons.AppIcons
import com.example.util.cargaLabel
import com.example.util.formatDate
import com.example.util.plural
import com.example.util.repsLabel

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
    val showBackupReminder by viewModel.showBackupReminder.collectAsState()
    val lastBackup by viewModel.lastBackup.collectAsState()
    val backupLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) viewModel.exportBackupFile(uri)
    }
    var replacingIn by remember { mutableStateOf<Workout?>(null) }

    Column(modifier = modifier.fillMaxSize()) {
        TopActions(
            primary = {
                PrimaryButton(
                    text = "Criar treino",
                    icon = Icons.Default.Add,
                    onClick = { viewModel.openCreateWorkout() },
                    modifier = it.testTag("fab_add_workout")
                )
            },
            secondary = {
                SecondaryButton(
                    text = "Histórico",
                    icon = AppIcons.ShowChart,
                    onClick = { viewModel.openProgress() },
                    modifier = it.testTag("btn_open_progress")
                )
            }
        )
        if (showBackupReminder) {
            BackupReminder(
                lastBackup = lastBackup,
                onSave = { backupLauncher.launch(BACKUP_FILE_NAME) },
                onLater = { viewModel.snoozeBackupReminder() }
            )
        }
        if (workouts.isEmpty()) {
            EmptyState(
                icon = AppIcons.ListAlt,
                title = "Nenhum treino ainda",
                message = "Toque em Criar treino e monte uma rotina com exercícios da sua biblioteca."
            )
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 4.dp, bottom = 16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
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
                        onReplace = { replacingIn = workout },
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

    replacingIn?.let { workout ->
        ChooseExerciseDialog(
            exercises = workout.exercicios.mapNotNull { exerciseMap[it.exercicioId] }.distinctBy { it.id },
            onSelect = {
                replacingIn = null
                viewModel.openReplaceExercise(it)
            },
            onDismiss = { replacingIn = null }
        )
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
private fun BackupReminder(lastBackup: String?, onSave: () -> Unit, onLater: () -> Unit) {
    Surface(
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceVariant,
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 14.dp, end = 14.dp, bottom = 6.dp)
            .testTag("backup_reminder")
    ) {
        Column(modifier = Modifier.padding(start = 12.dp, end = 12.dp, top = 8.dp)) {
            Text(
                text = "Salve uma cópia dos seus registros, para não perder tudo se trocar de celular. " +
                    (lastBackup?.let { "Último backup: ${formatDate(it)}." } ?: "Ainda não há backup neste celular."),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            Row(horizontalArrangement = Arrangement.End, modifier = Modifier.fillMaxWidth()) {
                TextButton(onClick = onLater, modifier = Modifier.testTag("btn_backup_later")) { Text("Depois") }
                TextButton(onClick = onSave, modifier = Modifier.testTag("btn_backup_now")) { Text("Salvar agora") }
            }
        }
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
    onReplace: () -> Unit,
    onDuplicate: () -> Unit,
    onDelete: () -> Unit,
    onShare: () -> Unit,
    modifier: Modifier = Modifier
) {
    // Mantém cada referência junto do seu exercício: um item ausente não desloca séries e repetições dos demais
    val combos = remember(workout) { workout.exercicios.comboPositions() }
    val items = remember(workout, exerciseMap) {
        workout.exercicios.map { it to exerciseMap[it.exercicioId] }
    }
    val summary = remember(items) {
        listOf(
            plural(items.size, "exercício", "exercícios"),
            plural(items.sumOf { it.first.series }, "série", "séries")
        ).joinToString(" · ")
    }
    val ink = MaterialTheme.colorScheme.primary

    Surface(
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.5.dp, ink),
        modifier = modifier
            .fillMaxWidth()
            .testTag("workout_card_${workout.id}")
    ) {
        Column {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(start = 12.dp, top = 1.dp, bottom = 1.dp)) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(text = workout.nome, style = MaterialTheme.typography.titleLarge)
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
                        MenuAction("Substituir exercício", AppIcons.Swap, "btn_replace_in_${workout.id}", onClick = onReplace),
                        MenuAction("Duplicar", AppIcons.ContentCopy, "btn_duplicate_workout_${workout.id}", onClick = onDuplicate),
                        MenuAction("Compartilhar", Icons.Outlined.Share, "btn_share_workout_${workout.id}", onClick = onShare),
                        MenuAction("Excluir", Icons.Outlined.Delete, "btn_delete_workout_${workout.id}", destructive = true, onClick = onDelete)
                    ),
                    modifier = Modifier.testTag("btn_menu_workout_${workout.id}")
                )
            }
            HorizontalDivider(thickness = 1.5.dp, color = ink)

            items.forEachIndexed { index, (ref, exercise) ->
                val combo = combos[index]
                if (combo?.isFirst == true) {
                    Text(
                        text = combo.name,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.tertiary,
                        modifier = Modifier.padding(start = 12.dp, top = 3.dp)
                    )
                }
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 3.dp)
                ) {
                    Text(
                        text = exercise?.nome ?: "Exercício indisponível",
                        style = MaterialTheme.typography.bodyMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Text(text = "${ref.series} × ${ref.repsLabel()}", style = MaterialTheme.typography.bodyMedium)
                    Text(
                        text = cargaLabel(ref.carga, ref.unidade),
                        style = MaterialTheme.typography.bodyMedium,
                        textAlign = TextAlign.End,
                        modifier = Modifier.widthIn(min = 50.dp)
                    )
                }
                if (combo == null || combo.isLast) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
            ) {
                PrimaryButton(
                    text = if (inProgress) "Continuar" else "Iniciar",
                    enabled = items.any { it.second != null },
                    onClick = onStart,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("btn_start_workout_${workout.id}")
                )
                SecondaryButton(
                    text = "Ver",
                    enabled = items.isNotEmpty(),
                    onClick = onView,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("btn_view_workout_${workout.id}")
                )
            }
        }
    }
}

@Composable
private fun ChooseExerciseDialog(exercises: List<Exercise>, onSelect: (Exercise) -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Qual exercício substituir?", style = MaterialTheme.typography.titleLarge) },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                exercises.forEach { exercise ->
                    Text(
                        text = exercise.nome,
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onSelect(exercise) }
                            .padding(vertical = 12.dp)
                            .testTag("choose_replace_${exercise.id}")
                    )
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Cancelar") } }
    )
}

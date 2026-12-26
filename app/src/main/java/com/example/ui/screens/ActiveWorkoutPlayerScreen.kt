package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.outlined.Timer
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.ui.ActiveWorkoutSession
import com.example.ui.FitTreinoViewModel
import com.example.ui.components.BottomActionBar
import com.example.ui.components.ConfirmDialog
import com.example.ui.components.PrimaryButton
import com.example.ui.components.SecondaryButton
import com.example.util.cargaFor
import com.example.util.cargaLabel
import com.example.util.descansoFor
import com.example.util.formatClock
import com.example.util.repeticoesFor
import com.example.util.seriesFor

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ActiveWorkoutPlayerScreen(
    session: ActiveWorkoutSession,
    viewModel: FitTreinoViewModel,
    snackbarHostState: SnackbarHostState,
    modifier: Modifier = Modifier
) {
    var showExitConfirm by remember { mutableStateOf(false) }

    // Evita perder o progresso com um toque acidental em voltar
    BackHandler { showExitConfirm = true }

    // Mantém a tela ligada para o descanso ser visto (e vibrar) sem desbloquear o celular
    val view = LocalView.current
    DisposableEffect(view) {
        view.keepScreenOn = true
        onDispose { view.keepScreenOn = false }
    }

    val allExercises by viewModel.repository.exercises.collectAsState()
    val exerciseMap = remember(allExercises) { allExercises.associateBy { it.id } }

    val restTotal by viewModel.restSecondsTotal.collectAsState()
    val restRemaining by viewModel.restSecondsRemaining.collectAsState()
    val isTimerActive by viewModel.isRestTimerActive.collectAsState()
    val finishedSummary by viewModel.workoutFinishedSummary.collectAsState()

    val refs = session.workout.exercicios
    val currentIndex = session.currentExerciseIndex
    val ref = refs[currentIndex]
    val exercise = exerciseMap[ref.exercicioId]
    val setsCount = ref.seriesFor(exercise)
    val reps = ref.repeticoesFor(exercise)
    val carga = ref.cargaFor(exercise)
    val restTime = ref.descansoFor(exercise)
    val notes = ref.observacoesOverride ?: exercise?.observacoes.orEmpty()

    val totalSets = remember(refs, exerciseMap) { refs.sumOf { it.seriesFor(exerciseMap[it.exercicioId]) } }
    val doneSets = session.completedSets.values.count { it }
    val progress by animateFloatAsState(
        targetValue = if (totalSets > 0) (doneSets.toFloat() / totalSets).coerceIn(0f, 1f) else 0f,
        label = "progresso"
    )

    val listState = rememberLazyListState()
    LaunchedEffect(currentIndex) { listState.scrollToItem(0) }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            Column {
                TopAppBar(
                    title = {
                        Text(
                            text = session.workout.nome,
                            style = MaterialTheme.typography.titleMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    },
                    navigationIcon = {
                        IconButton(
                            onClick = { showExitConfirm = true },
                            modifier = Modifier.testTag("btn_exit_workout")
                        ) {
                            Icon(imageVector = Icons.Default.Close, contentDescription = "Sair do treino")
                        }
                    },
                    actions = {
                        TextButton(
                            onClick = { viewModel.finishWorkout() },
                            modifier = Modifier.testTag("btn_finish_workout_early")
                        ) {
                            Text("Finalizar")
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.background
                    )
                )
                LinearProgressIndicator(
                    progress = { progress },
                    trackColor = MaterialTheme.colorScheme.surfaceVariant,
                    drawStopIndicator = {},
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp)
                        .height(4.dp)
                )
            }
        },
        bottomBar = {
            Column {
                if (restRemaining > 0) {
                    RestTimerBar(
                        remainingSeconds = restRemaining,
                        totalSeconds = restTotal,
                        isActive = isTimerActive,
                        onPause = { viewModel.pauseRestTimer() },
                        onResume = { viewModel.resumeRestTimer() },
                        onAdjust = { viewModel.addRestTime(it) },
                        onSkip = { viewModel.skipRestTimer() },
                        modifier = Modifier.padding(horizontal = 20.dp)
                    )
                }
                BottomActionBar {
                    SecondaryButton(
                        text = "Anterior",
                        onClick = { viewModel.prevExercise() },
                        enabled = currentIndex > 0,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("btn_prev_exercise")
                    )
                    if (currentIndex < refs.lastIndex) {
                        PrimaryButton(
                            text = "Próximo",
                            onClick = { viewModel.nextExercise() },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("btn_next_exercise")
                        )
                    } else {
                        PrimaryButton(
                            text = "Concluir",
                            icon = Icons.Default.Check,
                            onClick = { viewModel.finishWorkout() },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("btn_finish_workout")
                        )
                    }
                }
            }
        },
        snackbarHost = { SnackbarHost(snackbarHostState) },
        modifier = modifier.fillMaxSize()
    ) { innerPadding ->
        LazyColumn(
            state = listState,
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 24.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            item(key = "cabecalho") {
                Column(modifier = Modifier.padding(bottom = 16.dp)) {
                    Text(
                        text = listOfNotNull(
                            "Exercício ${currentIndex + 1} de ${refs.size}",
                            exercise?.grupoMuscular?.displayName
                        ).joinToString(" · "),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = exercise?.nome ?: "Exercício indisponível",
                        style = MaterialTheme.typography.headlineMedium
                    )
                    Row(modifier = Modifier.padding(top = 20.dp)) {
                        Metric("Meta", "$setsCount × $reps", Modifier.weight(1f))
                        Metric("Carga", cargaLabel(carga), Modifier.weight(1f))
                        Metric("Descanso", "${restTime}s", Modifier.weight(1f))
                    }
                    if (notes.isNotBlank()) {
                        Text(
                            text = notes,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(top = 16.dp)
                        )
                    }
                }
            }

            items(setsCount, key = { "serie-$currentIndex-$it" }) { setIndex ->
                InteractiveSetRow(
                    setNumber = setIndex + 1,
                    detail = reps + if (carga != null && carga > 0) " · ${cargaLabel(carga)}" else "",
                    isCompleted = session.completedSets["$currentIndex-$setIndex"] == true,
                    onToggle = { viewModel.toggleSetCompleted(currentIndex, setIndex, restTime) }
                )
            }

            if (restRemaining == 0 && restTime > 0) {
                item(key = "iniciar_descanso") {
                    TextButton(
                        onClick = { viewModel.startRestTimer(restTime) },
                        modifier = Modifier.testTag("btn_start_rest")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Timer,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Iniciar descanso de ${restTime}s")
                    }
                }
            }
        }
    }

    if (showExitConfirm) {
        ConfirmDialog(
            title = "Sair do treino?",
            message = "O progresso desta sessão será descartado.",
            confirmLabel = "Sair",
            dismissLabel = "Continuar treinando",
            onConfirm = {
                showExitConfirm = false
                viewModel.endWorkoutSession()
            },
            onDismiss = { showExitConfirm = false }
        )
    }

    finishedSummary?.let { summary ->
        val isComplete = summary.completedSetsCount >= summary.totalSetsCount
        AlertDialog(
            // Tocar fora não encerra uma sessão incompleta por engano
            onDismissRequest = {
                if (isComplete) viewModel.dismissWorkoutFinished() else viewModel.resumeWorkoutSession()
            },
            title = {
                Text(
                    text = if (isComplete) "Treino concluído" else "Finalizar agora?",
                    style = MaterialTheme.typography.headlineSmall
                )
            },
            text = {
                Column {
                    Text(summary.workoutName)
                    Row(modifier = Modifier.padding(top = 20.dp)) {
                        Metric("Duração", "${summary.durationMinutes} min", Modifier.weight(1f))
                        Metric("Séries", "${summary.completedSetsCount} de ${summary.totalSetsCount}", Modifier.weight(1f))
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = { viewModel.dismissWorkoutFinished() },
                    modifier = Modifier.testTag("btn_close_finished_summary")
                ) {
                    Text(if (isComplete) "Voltar aos treinos" else "Finalizar")
                }
            },
            dismissButton = if (isComplete) null else {
                {
                    TextButton(onClick = { viewModel.resumeWorkoutSession() }) {
                        Text("Continuar treinando")
                    }
                }
            }
        )
    }
}

@Composable
private fun Metric(label: String, value: String, modifier: Modifier = Modifier) {
    Column(modifier = modifier) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value,
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}

@Composable
fun InteractiveSetRow(
    setNumber: Int,
    detail: String,
    isCompleted: Boolean,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier
) {
    val containerColor by animateColorAsState(
        targetValue = if (isCompleted) {
            MaterialTheme.colorScheme.primaryContainer
        } else {
            MaterialTheme.colorScheme.surface
        },
        label = "corDaSerie"
    )
    val contentColor = if (isCompleted) {
        MaterialTheme.colorScheme.onPrimaryContainer
    } else {
        MaterialTheme.colorScheme.onSurface
    }

    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.medium)
            .background(containerColor)
            .toggleable(value = isCompleted, role = Role.Checkbox) { onToggle() }
            .testTag("set_row_$setNumber")
            .heightIn(min = 60.dp)
            .padding(horizontal = 16.dp)
    ) {
        Text(
            text = "Série $setNumber",
            style = MaterialTheme.typography.titleMedium,
            color = contentColor,
            modifier = Modifier.weight(1f)
        )
        Text(
            text = detail,
            style = MaterialTheme.typography.bodyMedium,
            color = if (isCompleted) contentColor else MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(modifier = Modifier.width(16.dp))
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(28.dp)
                .clip(CircleShape)
                .then(
                    if (isCompleted) {
                        Modifier.background(MaterialTheme.colorScheme.primary)
                    } else {
                        Modifier.border(1.5.dp, MaterialTheme.colorScheme.outline, CircleShape)
                    }
                )
        ) {
            if (isCompleted) {
                Icon(
                    imageVector = Icons.Default.Check,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

/** Cronômetro fixo no rodapé: continua visível enquanto a lista de séries rola. */
@Composable
fun RestTimerBar(
    remainingSeconds: Int,
    totalSeconds: Int,
    isActive: Boolean,
    onPause: () -> Unit,
    onResume: () -> Unit,
    onAdjust: (Int) -> Unit,
    onSkip: () -> Unit,
    modifier: Modifier = Modifier
) {
    val progress by animateFloatAsState(
        targetValue = if (totalSeconds > 0) (remainingSeconds.toFloat() / totalSeconds).coerceIn(0f, 1f) else 0f,
        label = "descanso"
    )

    Surface(
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surface,
        modifier = modifier
            .fillMaxWidth()
            .testTag("rest_timer")
    ) {
        Column(modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (isActive) "Descanso" else "Descanso pausado",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = formatClock(remainingSeconds),
                        style = MaterialTheme.typography.displayMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
                FilledIconButton(
                    onClick = if (isActive) onPause else onResume,
                    modifier = Modifier.size(52.dp)
                ) {
                    Icon(
                        imageVector = if (isActive) Icons.Default.Pause else Icons.Default.PlayArrow,
                        contentDescription = if (isActive) "Pausar descanso" else "Continuar descanso"
                    )
                }
            }
            LinearProgressIndicator(
                progress = { progress },
                trackColor = MaterialTheme.colorScheme.surfaceVariant,
                drawStopIndicator = {},
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp)
                    .height(4.dp)
            )
            Row(
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                TextButton(onClick = { onAdjust(-15) }) { Text("−15s") }
                TextButton(onClick = { onAdjust(15) }) { Text("+15s") }
                TextButton(onClick = onSkip) { Text("Pular") }
            }
        }
    }
}

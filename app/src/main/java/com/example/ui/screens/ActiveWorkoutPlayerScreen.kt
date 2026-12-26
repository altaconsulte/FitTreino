package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.FitnessCenter
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.Exercise
import com.example.ui.ActiveWorkoutSession
import com.example.ui.FitTreinoViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ActiveWorkoutPlayerScreen(
    session: ActiveWorkoutSession,
    viewModel: FitTreinoViewModel,
    modifier: Modifier = Modifier
) {
    var showExitConfirm by remember { mutableStateOf(false) }

    // Intercept back button to avoid losing progress accidentally
    BackHandler {
        showExitConfirm = true
    }

    val allExercises by viewModel.repository.exercises.collectAsState()
    val exerciseMap = remember(allExercises) { allExercises.associateBy { it.id } }

    val currentRef = session.workout.exercicios.getOrNull(session.currentExerciseIndex)
    val currentExercise = currentRef?.let { exerciseMap[it.exercicioId] }

    val totalExercises = session.workout.exercicios.size
    val currentIndex = session.currentExerciseIndex

    val restTotal by viewModel.restSecondsTotal.collectAsState()
    val restRemaining by viewModel.restSecondsRemaining.collectAsState()
    val isTimerActive by viewModel.isRestTimerActive.collectAsState()

    val finishedSummary by viewModel.workoutFinishedSummary.collectAsState()

    val progress = if (totalExercises > 0) (currentIndex + 1).toFloat() / totalExercises.toFloat() else 0f

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = session.workout.nome,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1
                        )
                        Text(
                            text = "Exercício ${currentIndex + 1} de $totalExercises",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                navigationIcon = {
                    IconButton(
                        onClick = { showExitConfirm = true },
                        modifier = Modifier.testTag("btn_exit_workout")
                    ) {
                        Icon(imageVector = Icons.Default.Close, contentDescription = "Encerrar Sessão")
                    }
                },
                actions = {
                    FilledTonalButton(
                        onClick = { viewModel.finishWorkout() },
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier
                            .padding(end = 8.dp)
                            .testTag("btn_finish_workout_early")
                    ) {
                        Text("Finalizar")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface
                )
            )
        },
        modifier = modifier.fillMaxSize()
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            LinearProgressIndicator(
                progress = { progress },
                modifier = Modifier.fillMaxWidth(),
                color = MaterialTheme.colorScheme.primary,
                trackColor = MaterialTheme.colorScheme.surfaceVariant
            )

            LazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                item {
                    Spacer(modifier = Modifier.height(8.dp))

                    if (currentExercise != null && currentRef != null) {
                        ExerciseHeaderSection(
                            exercise = currentExercise,
                            series = currentRef.seriesOverride ?: currentExercise.series,
                            reps = currentRef.repeticoesOverride ?: currentExercise.repeticoes,
                            carga = currentRef.cargaOverride ?: currentExercise.carga,
                            descanso = currentRef.descansoOverride ?: currentExercise.descansoSegundos,
                            notes = currentRef.observacoesOverride ?: currentExercise.observacoes
                        )
                    } else {
                        Text(
                            text = "Exercício não encontrado na biblioteca.",
                            color = MaterialTheme.colorScheme.error,
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                }

                // Interactive Series Tracker
                item {
                    val setsCount = currentRef?.seriesOverride ?: currentExercise?.series ?: 3
                    val restTime = currentRef?.descansoOverride ?: currentExercise?.descansoSegundos ?: 60

                    Text(
                        text = "Séries Programadas",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(modifier = Modifier.height(8.dp))

                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        for (setIdx in 0 until setsCount) {
                            val setKey = "$currentIndex-$setIdx"
                            val isCompleted = session.completedSets[setKey] == true

                            InteractiveSetRow(
                                setNumber = setIdx + 1,
                                reps = currentRef?.repeticoesOverride ?: currentExercise?.repeticoes ?: "10",
                                carga = currentRef?.cargaOverride ?: currentExercise?.carga,
                                isCompleted = isCompleted,
                                onToggle = {
                                    viewModel.toggleSetCompleted(currentIndex, setIdx, restTime)
                                }
                            )
                        }
                    }
                }

                // Rest Timer Section
                item {
                    RestTimerSection(
                        remainingSeconds = restRemaining,
                        totalSeconds = restTotal,
                        isActive = isTimerActive,
                        onPause = { viewModel.pauseRestTimer() },
                        onResume = { viewModel.resumeRestTimer() },
                        onAdd15 = { viewModel.addRestTime(15) },
                        onSub15 = { viewModel.addRestTime(-15) },
                        onSkip = { viewModel.skipRestTimer() },
                        onStartTimer = {
                            val defaultRest = currentRef?.descansoOverride ?: currentExercise?.descansoSegundos ?: 60
                            viewModel.startRestTimer(defaultRest)
                        }
                    )
                }

                item {
                    Spacer(modifier = Modifier.height(16.dp))
                }
            }

            // Bottom Navigation Stepper (Anterior / Próximo)
            Surface(
                tonalElevation = 8.dp,
                color = MaterialTheme.colorScheme.surface,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    OutlinedButton(
                        onClick = { viewModel.prevExercise() },
                        enabled = currentIndex > 0,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("btn_prev_exercise")
                    ) {
                        Icon(imageVector = Icons.AutoMirrored.Filled.ArrowBack, contentDescription = null)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Anterior")
                    }

                    if (currentIndex < totalExercises - 1) {
                        Button(
                            onClick = { viewModel.nextExercise() },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("btn_next_exercise")
                        ) {
                            Text("Próximo")
                            Spacer(modifier = Modifier.width(6.dp))
                            Icon(imageVector = Icons.AutoMirrored.Filled.ArrowForward, contentDescription = null)
                        }
                    } else {
                        Button(
                            onClick = { viewModel.finishWorkout() },
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.secondary
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("btn_finish_workout")
                        ) {
                            Icon(imageVector = Icons.Default.DoneAll, contentDescription = null)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Concluir Treino", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }

    // Exit Confirmation Dialog
    if (showExitConfirm) {
        AlertDialog(
            onDismissRequest = { showExitConfirm = false },
            title = { Text("Encerrar Sessão de Treino?") },
            text = { Text("Você tem um treino em andamento. Deseja sair e descartar o progresso restante?") },
            confirmButton = {
                Button(
                    onClick = {
                        showExitConfirm = false
                        viewModel.endWorkoutSession()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) {
                    Text("Sair do Treino")
                }
            },
            dismissButton = {
                OutlinedButton(onClick = { showExitConfirm = false }) {
                    Text("Continuar Treinando")
                }
            }
        )
    }

    // Workout Finished Celebration Dialog
    if (finishedSummary != null) {
        AlertDialog(
            onDismissRequest = { viewModel.dismissWorkoutFinished() },
            icon = {
                Icon(
                    imageVector = Icons.Default.EmojiEvents,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(48.dp)
                )
            },
            title = {
                Text(
                    text = "Treino Concluído!",
                    fontWeight = FontWeight.Bold,
                    fontSize = 22.sp
                )
            },
            text = {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = "Parabéns pelo esforço e dedicação!",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(16.dp))

                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text("Treino:", style = MaterialTheme.typography.bodyMedium)
                                Text(
                                    text = finishedSummary?.workoutName ?: "",
                                    fontWeight = FontWeight.Bold,
                                    style = MaterialTheme.typography.bodyMedium
                                )
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text("Tempo Estimado:", style = MaterialTheme.typography.bodyMedium)
                                Text(
                                    text = "${finishedSummary?.durationMinutes ?: 0} min",
                                    fontWeight = FontWeight.Bold,
                                    style = MaterialTheme.typography.bodyMedium
                                )
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text("Séries Realizadas:", style = MaterialTheme.typography.bodyMedium)
                                Text(
                                    text = "${finishedSummary?.completedSetsCount} de ${finishedSummary?.totalSetsCount}",
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary,
                                    style = MaterialTheme.typography.bodyMedium
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = { viewModel.dismissWorkoutFinished() },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("btn_close_finished_summary")
                ) {
                    Text("Voltar aos Treinos")
                }
            },
            dismissButton = null
        )
    }
}

@Composable
fun ExerciseHeaderSection(
    exercise: Exercise,
    series: Int,
    reps: String,
    carga: Double?,
    descanso: Int,
    notes: String,
    modifier: Modifier = Modifier
) {
    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = exercise.nome,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f)
                )

                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = MaterialTheme.colorScheme.primaryContainer
                ) {
                    Text(
                        text = exercise.grupoMuscular.displayName,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                MetricChip(label = "Meta", value = "${series}x $reps")
                MetricChip(
                    label = "Carga",
                    value = if (carga != null && carga > 0) "${carga} kg" else "Livre"
                )
                MetricChip(label = "Descanso", value = "${descanso}s", isTimer = true)
            }

            if (notes.isNotBlank()) {
                Spacer(modifier = Modifier.height(10.dp))
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(10.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        Icon(
                            imageVector = Icons.Default.Info,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = notes,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun InteractiveSetRow(
    setNumber: Int,
    reps: String,
    carga: Double?,
    isCompleted: Boolean,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = if (isCompleted) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.4f) else MaterialTheme.colorScheme.surface,
        tonalElevation = if (isCompleted) 0.dp else 1.dp,
        modifier = modifier
            .fillMaxWidth()
            .clickable { onToggle() }
            .testTag("set_row_$setNumber")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(
                            if (isCompleted) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    if (isCompleted) {
                        Icon(
                            imageVector = Icons.Default.Check,
                            contentDescription = "Concluído",
                            tint = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier.size(20.dp)
                        )
                    } else {
                        Text(
                            text = "$setNumber",
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Spacer(modifier = Modifier.width(12.dp))

                Column {
                    Text(
                        text = "Série $setNumber",
                        fontWeight = FontWeight.SemiBold,
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "$reps repetições" + if (carga != null && carga > 0) " • ${carga} kg" else "",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Surface(
                shape = RoundedCornerShape(6.dp),
                color = if (isCompleted) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant
            ) {
                Text(
                    text = if (isCompleted) "CONCLUÍDO" else "MARCAR FEITO",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = if (isCompleted) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                )
            }
        }
    }
}

@Composable
fun RestTimerSection(
    remainingSeconds: Int,
    totalSeconds: Int,
    isActive: Boolean,
    onPause: () -> Unit,
    onResume: () -> Unit,
    onAdd15: () -> Unit,
    onSub15: () -> Unit,
    onSkip: () -> Unit,
    onStartTimer: () -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (remainingSeconds > 0)
                MaterialTheme.colorScheme.surfaceVariant
            else
                MaterialTheme.colorScheme.surface
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.Timer,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.secondary
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Cronômetro de Descanso",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                }

                if (remainingSeconds == 0) {
                    TextButton(onClick = onStartTimer) {
                        Text("Iniciar (${totalSeconds}s)")
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            if (remainingSeconds > 0) {
                val mins = remainingSeconds / 60
                val secs = remainingSeconds % 60
                val timeFormatted = String.format("%02d:%02d", mins, secs)
                val animatedProgress by animateFloatAsState(
                    targetValue = if (totalSeconds > 0) remainingSeconds.toFloat() / totalSeconds.toFloat() else 0f,
                    label = "timerProgress"
                )

                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier.size(130.dp)
                ) {
                    CircularProgressIndicator(
                        progress = { animatedProgress },
                        strokeWidth = 8.dp,
                        color = MaterialTheme.colorScheme.secondary,
                        trackColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                        modifier = Modifier.fillMaxSize()
                    )

                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = timeFormatted,
                            style = MaterialTheme.typography.headlineMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = if (isActive) "Descansando..." else "Pausado",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                // Adjustment and Control Buttons
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedButton(
                        onClick = onSub15,
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Text("-15s")
                    }

                    if (isActive) {
                        Button(
                            onClick = onPause,
                            shape = RoundedCornerShape(8.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.secondary
                            )
                        ) {
                            Icon(imageVector = Icons.Default.Pause, contentDescription = "Pausar")
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Pausar")
                        }
                    } else {
                        Button(
                            onClick = onResume,
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Icon(imageVector = Icons.Default.PlayArrow, contentDescription = "Continuar")
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Continuar")
                        }
                    }

                    OutlinedButton(
                        onClick = onAdd15,
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Text("+15s")
                    }

                    OutlinedButton(
                        onClick = onSkip,
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Icon(imageVector = Icons.Default.SkipNext, contentDescription = "Pular")
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Pular")
                    }
                }
            } else {
                Text(
                    text = "O cronômetro iniciará automaticamente ao marcar uma série como concluída.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

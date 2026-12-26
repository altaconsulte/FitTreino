package com.example.ui.screens

import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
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
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.model.Exercise
import com.example.model.WorkoutExerciseRef
import com.example.ui.ActiveWorkoutSession
import com.example.ui.FitTreinoViewModel
import com.example.ui.SetEntry
import com.example.ui.components.BottomActionBar
import com.example.ui.components.ConfirmDialog
import com.example.ui.components.PrimaryButton
import com.example.util.cargaFor
import com.example.util.descansoFor
import com.example.util.formatCarga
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

    // Mantém a tela ligada para registrar as séries sem desbloquear o celular
    val view = LocalView.current
    DisposableEffect(view) {
        view.keepScreenOn = true
        onDispose { view.keepScreenOn = false }
    }

    val allExercises by viewModel.repository.exercises.collectAsState()
    val exerciseMap = remember(allExercises) { allExercises.associateBy { it.id } }

    val restNotice by viewModel.restNotice.collectAsState()
    val finishedSummary by viewModel.workoutFinishedSummary.collectAsState()

    val refs = session.workout.exercicios
    val totalSets = remember(refs, exerciseMap) { refs.sumOf { it.seriesFor(exerciseMap[it.exercicioId]) } }
    val doneSets = session.completedSets.values.count { it }
    val progress by animateFloatAsState(
        targetValue = if (totalSets > 0) (doneSets.toFloat() / totalSets).coerceIn(0f, 1f) else 0f,
        label = "progresso"
    )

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
                restNotice?.let { seconds ->
                    RestNotice(
                        seconds = seconds,
                        onDismiss = { viewModel.dismissRestNotice() },
                        modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 8.dp)
                    )
                }
                BottomActionBar {
                    PrimaryButton(
                        text = "Concluir treino",
                        icon = Icons.Default.Check,
                        onClick = { viewModel.finishWorkout() },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("btn_finish_workout")
                    )
                }
            }
        },
        snackbarHost = { SnackbarHost(snackbarHostState) },
        modifier = modifier
            .fillMaxSize()
            .imePadding()
    ) { innerPadding ->
        LazyColumn(
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .testTag("workout_exercise_list")
        ) {
            itemsIndexed(refs, key = { index, _ -> index }) { index, ref ->
                WorkoutExerciseCard(
                    exerciseIndex = index,
                    ref = ref,
                    exercise = exerciseMap[ref.exercicioId],
                    session = session,
                    onEntryChange = { setIndex, entry -> viewModel.updateSetEntry(index, setIndex, entry) },
                    onToggleSet = { setIndex, rest -> viewModel.toggleSetCompleted(index, setIndex, rest) }
                )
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

/** Um exercício do treino com todas as suas séries. */
@Composable
private fun WorkoutExerciseCard(
    exerciseIndex: Int,
    ref: WorkoutExerciseRef,
    exercise: Exercise?,
    session: ActiveWorkoutSession,
    onEntryChange: (setIndex: Int, entry: SetEntry) -> Unit,
    onToggleSet: (setIndex: Int, restSeconds: Int) -> Unit
) {
    val setsCount = ref.seriesFor(exercise)
    val rest = ref.descansoFor(exercise)
    val notes = ref.observacoesOverride ?: exercise?.observacoes.orEmpty()

    Surface(
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surface,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("workout_exercise_$exerciseIndex")
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = exercise?.nome ?: "Exercício indisponível",
                style = MaterialTheme.typography.titleLarge
            )
            Text(
                text = listOfNotNull(
                    exercise?.grupoMuscular?.displayName,
                    "$setsCount × ${ref.repeticoesFor(exercise)}",
                    if (rest > 0) "intervalo de ${rest}s" else null
                ).joinToString(" · "),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (notes.isNotBlank()) {
                Text(
                    text = notes,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 4.dp)
                )
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.padding(top = 16.dp, bottom = 4.dp)
            ) {
                ColumnLabel("Série", Modifier.width(SetNumberWidth))
                ColumnLabel("Repetições", Modifier.weight(1f))
                ColumnLabel("Peso (kg)", Modifier.weight(1f))
                Spacer(modifier = Modifier.width(48.dp))
            }
            repeat(setsCount) { setIndex ->
                val key = "$exerciseIndex-$setIndex"
                SetRow(
                    tag = key,
                    setNumber = setIndex + 1,
                    plannedReps = ref.repeticoesFor(exercise),
                    plannedCarga = ref.cargaFor(exercise)?.formatCarga() ?: "0",
                    entry = session.setEntries[key] ?: SetEntry(),
                    isCompleted = session.completedSets[key] == true,
                    onEntryChange = { onEntryChange(setIndex, it) },
                    onToggle = { onToggleSet(setIndex, rest) }
                )
            }
        }
    }
}

private val SetNumberWidth = 36.dp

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

@Composable
private fun SetRow(
    tag: String,
    setNumber: Int,
    plannedReps: String,
    plannedCarga: String,
    entry: SetEntry,
    isCompleted: Boolean,
    onEntryChange: (SetEntry) -> Unit,
    onToggle: () -> Unit
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.padding(vertical = 4.dp)
    ) {
        Text(
            text = "$setNumber",
            style = MaterialTheme.typography.titleMedium,
            textAlign = TextAlign.Center,
            modifier = Modifier.width(SetNumberWidth)
        )
        SetValueField(
            value = entry.reps,
            planned = plannedReps,
            description = "Repetições da série $setNumber",
            keyboardType = KeyboardType.Number,
            isCompleted = isCompleted,
            onValueChange = { text -> onEntryChange(entry.copy(reps = text.filter { it.isDigit() }.take(4))) },
            modifier = Modifier
                .weight(1f)
                .testTag("input_reps_$tag")
        )
        SetValueField(
            value = entry.carga,
            planned = plannedCarga,
            description = "Peso da série $setNumber, em quilos",
            keyboardType = KeyboardType.Decimal,
            isCompleted = isCompleted,
            onValueChange = { text ->
                onEntryChange(entry.copy(carga = text.filter { it.isDigit() || it == ',' || it == '.' }.take(6)))
            },
            modifier = Modifier
                .weight(1f)
                .testTag("input_carga_$tag")
        )
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(48.dp)
                .clip(CircleShape)
                .toggleable(value = isCompleted, role = Role.Checkbox) { onToggle() }
                .semantics { contentDescription = "Série $setNumber feita" }
                .testTag("set_check_$tag")
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(32.dp)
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
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }
    }
}

/** Campo compacto. O valor planejado aparece esmaecido até a pessoa digitar o dela. */
@Composable
private fun SetValueField(
    value: String,
    planned: String,
    description: String,
    keyboardType: KeyboardType,
    isCompleted: Boolean,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val containerColor = if (isCompleted) {
        MaterialTheme.colorScheme.primaryContainer
    } else {
        MaterialTheme.colorScheme.surfaceVariant
    }
    val contentColor = if (isCompleted) {
        MaterialTheme.colorScheme.onPrimaryContainer
    } else {
        MaterialTheme.colorScheme.onSurface
    }
    val textStyle = MaterialTheme.typography.titleMedium.copy(color = contentColor, textAlign = TextAlign.Center)

    BasicTextField(
        value = value,
        onValueChange = onValueChange,
        singleLine = true,
        textStyle = textStyle,
        cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
        keyboardOptions = KeyboardOptions(keyboardType = keyboardType, imeAction = ImeAction.Next),
        modifier = modifier.semantics { contentDescription = "$description. Planejado: $planned" },
        decorationBox = { field ->
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .clip(MaterialTheme.shapes.small)
                    .background(containerColor)
                    .padding(horizontal = 8.dp)
            ) {
                if (value.isEmpty()) {
                    Text(
                        text = planned,
                        style = textStyle,
                        fontWeight = FontWeight.Normal,
                        color = if (isCompleted) contentColor else MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                field()
            }
        }
    )
}

/** Só avisa que é hora do intervalo; a pessoa segue quando quiser. */
@Composable
private fun RestNotice(seconds: Int, onDismiss: () -> Unit, modifier: Modifier = Modifier) {
    Surface(
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.primaryContainer,
        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
        modifier = modifier
            .fillMaxWidth()
            .testTag("rest_notice")
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(start = 16.dp, end = 4.dp, top = 8.dp, bottom = 8.dp)
        ) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .semantics { liveRegion = LiveRegionMode.Polite }
            ) {
                Text("Hora do intervalo", style = MaterialTheme.typography.titleSmall)
                Text(
                    text = "Sugestão: ${seconds}s. Siga quando quiser.",
                    style = MaterialTheme.typography.bodySmall
                )
            }
            TextButton(onClick = onDismiss) { Text("Ok") }
        }
    }
}

package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.model.WorkoutSession
import com.example.ui.FitTreinoViewModel
import com.example.ui.components.ConfirmDialog
import com.example.ui.components.SelectField
import com.example.ui.components.ShareReportDialog
import com.example.ui.components.TrainingCalendar
import com.example.ui.theme.cardBorder
import com.example.util.formatDate
import com.example.util.formatDateWithWeekday
import com.example.util.formatTime
import com.example.util.label
import com.example.util.monthOf
import com.example.util.sessionMessage
import com.example.util.shareImage
import com.example.util.shareText
import com.example.util.toMessage
import com.example.util.todayIso
import com.example.util.trainingReport
import com.example.util.weightSummary
import com.example.util.writeImage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private const val ALL_WORKOUTS = "Todos"

private enum class ProgressView(val label: String) {
    HISTORICO("Treinos"),
    EXERCICIO("Exercícios"),
    CALENDARIO("Calendário"),
    CORPO("Corpo")
}

/** Treinos concluídos, a evolução de cada exercício, os dias treinados e as medidas do corpo. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProgressScreen(viewModel: FitTreinoViewModel, snackbarHostState: SnackbarHostState) {
    val sessions by viewModel.repository.sessions.collectAsState()
    val exercises by viewModel.repository.exercises.collectAsState()
    val workouts by viewModel.repository.workouts.collectAsState()

    // O mesmo exercício pode estar em treinos de pessoas diferentes; o filtro separa as evoluções
    val workoutOptions = remember(sessions, workouts) {
        val names = workouts.associate { it.id to it.nome }
        listOf<Pair<String?, String>>(null to ALL_WORKOUTS) + sessions
            .sortedByDescending { it.data }
            .distinctBy { it.treinoId }
            .map { it.treinoId to (names[it.treinoId] ?: it.treinoNome) }
    }
    var chosenWorkoutId by rememberSaveable { mutableStateOf<String?>(null) }
    val selectedWorkout = workoutOptions.find { it.first == chosenWorkoutId } ?: workoutOptions.first()
    val filtered = remember(sessions, selectedWorkout) {
        sessions.filter { selectedWorkout.first == null || it.treinoId == selectedWorkout.first }
    }
    var view by rememberSaveable { mutableStateOf(ProgressView.HISTORICO) }
    var month by rememberSaveable { mutableStateOf(monthOf(todayIso())) }
    var chosenDay by rememberSaveable { mutableStateOf<String?>(null) }
    val body = rememberBodyEvolution(viewModel)
    var pendingDelete by remember { mutableStateOf<WorkoutSession?>(null) }

    val evolution = rememberExerciseEvolution(filtered, exercises)

    var sharing by rememberSaveable { mutableStateOf(false) }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    fun reportOf(included: List<WorkoutSession>) = trainingReport(
        sessions = included,
        exerciseNames = exercises.associate { it.id to it.nome },
        treino = selectedWorkout.second.takeIf { selectedWorkout.first != null }
    )

    BackHandler { viewModel.closeProgress() }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = { Text("Histórico e evolução", style = MaterialTheme.typography.titleLarge) },
                navigationIcon = {
                    IconButton(onClick = { viewModel.closeProgress() }, modifier = Modifier.testTag("btn_close_progress")) {
                        Icon(imageVector = Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Voltar")
                    }
                },
                actions = {
                    if (filtered.isNotEmpty() && view != ProgressView.CORPO) {
                        IconButton(onClick = { sharing = true }, modifier = Modifier.testTag("btn_share_progress")) {
                            Icon(imageVector = Icons.Default.Share, contentDescription = "Compartilhar histórico")
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
                expandedHeight = 52.dp
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) },
        modifier = Modifier.fillMaxSize()
    ) { innerPadding ->
        LazyColumn(
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .testTag("progress_list")
        ) {
            item(key = "visao") {
                ScrollableTabRow(
                    selectedTabIndex = view.ordinal,
                    containerColor = MaterialTheme.colorScheme.background,
                    edgePadding = 0.dp
                ) {
                    ProgressView.entries.forEach { option ->
                        Tab(
                            selected = option == view,
                            onClick = { view = option },
                            text = { Text(option.label, maxLines = 1) },
                            modifier = Modifier.testTag("tab_progress_${option.name.lowercase()}")
                        )
                    }
                }
            }
            if (view == ProgressView.CORPO) {
                bodyItems(
                    state = body,
                    onAdd = { viewModel.openBodyEditor() },
                    onEdit = { viewModel.openBodyEditor(it) },
                    onDelete = { viewModel.deleteBodyRecord(it) }
                )
                return@LazyColumn
            }
            if (evolution.selected == null || evolution.metric == null) {
                item(key = "vazio") {
                    Text(
                        text = "Ainda não há treinos concluídos. Toque em Iniciar em um treino, ajuste o que fez e " +
                            "conclua: ele aparece aqui.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 32.dp)
                    )
                }
                return@LazyColumn
            }
            // Com um único treino não há o que filtrar
            if (workoutOptions.size > 2) {
                item(key = "treino") {
                    SelectField(
                        label = "Treino",
                        selectedText = selectedWorkout.second,
                        options = workoutOptions,
                        optionText = { it.second },
                        onSelect = { chosenWorkoutId = it.first },
                        testTag = "dropdown_progress_workout"
                    )
                }
            }
            if (view == ProgressView.CALENDARIO) {
                item(key = "calendario") {
                    TrainingCalendar(
                        month = month,
                        trainedDays = remember(filtered) { filtered.map { it.data }.toSet() },
                        selectedDay = chosenDay,
                        onSelectDay = { chosenDay = it },
                        onChangeMonth = {
                            month = it
                            chosenDay = null
                        }
                    )
                }
            }
            if (view == ProgressView.HISTORICO || view == ProgressView.CALENDARIO) {
                val shown = if (view == ProgressView.HISTORICO) filtered else filtered.filter { it.data == chosenDay }
                val history = shown.sortedWith(
                    compareByDescending<WorkoutSession> { it.data }.thenByDescending { it.inicio }
                )
                items(history, key = { it.id }) { session ->
                    SessionCard(
                        session = session,
                        onOpenExercise = { exerciseId ->
                            evolution.choose(exerciseId)
                            view = ProgressView.EXERCICIO
                        },
                        onSend = { context.shareText(sessionMessage(session), "Enviar ao personal") },
                        onEdit = { viewModel.openEditSession(session) },
                        onDelete = { pendingDelete = session }
                    )
                }
                return@LazyColumn
            }
            exerciseEvolutionItems(evolution) { point ->
                DeleteSessionButton(point.session, "btn_delete_session_${point.session.id}") { pendingDelete = point.session }
            }
        }
    }

    if (sharing && filtered.isNotEmpty()) {
        ShareReportDialog(
            sessions = filtered,
            workoutName = selectedWorkout.second.takeIf { selectedWorkout.first != null },
            onShareText = { included ->
                sharing = false
                reportOf(included)?.let { context.shareText(it.toMessage(), "Compartilhar histórico") }
            },
            onShareImage = { included ->
                sharing = false
                val report = reportOf(included)
                scope.launch {
                    val uri = withContext(Dispatchers.IO) { runCatching { report?.writeImage(context) }.getOrNull() }
                    if (uri != null) {
                        context.shareImage(uri, "Compartilhar relatório")
                    } else {
                        viewModel.postFeedback("Não foi possível criar a imagem. Verifique o espaço livre no celular.")
                    }
                }
            },
            onDismiss = { sharing = false }
        )
    }

    pendingDelete?.let { session ->
        ConfirmDialog(
            title = "Excluir registro?",
            message = "O registro de \"${session.treinoNome}\" em ${formatDate(session.data)} será excluído, com todos os exercícios desse dia.",
            confirmLabel = "Excluir",
            confirmTestTag = "btn_confirm_delete_session",
            onConfirm = {
                pendingDelete = null
                viewModel.deleteSession(session.id)
            },
            onDismiss = { pendingDelete = null }
        )
    }
}

@Composable
private fun SessionCard(
    session: WorkoutSession,
    onOpenExercise: (exerciseId: String) -> Unit,
    onSend: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    Surface(
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surface,
        border = cardBorder(),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("session_card_${session.id}")
    ) {
        Column(modifier = Modifier.padding(top = 2.dp, bottom = 4.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(start = 14.dp, end = 4.dp)
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(text = session.treinoNome, style = MaterialTheme.typography.titleMedium)
                    Text(
                        text = "${formatDateWithWeekday(session.data)} · ${formatTime(session.inicio)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(onClick = onEdit, modifier = Modifier.testTag("btn_edit_session_${session.id}")) {
                    Icon(
                        imageVector = Icons.Outlined.Edit,
                        contentDescription = "Corrigir registro de ${formatDate(session.data)}",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                DeleteSessionButton(session, "btn_delete_history_${session.id}", onDelete)
            }
            session.weightSummary()?.let {
                Text(
                    text = it,
                    style = MaterialTheme.typography.labelLarge,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 2.dp)
                )
            }
            SessionNote("Observação", session.observacao)
            SessionNote("Avaliação do personal", session.avaliacao)
            TextButton(
                onClick = onSend,
                contentPadding = PaddingValues(horizontal = 14.dp),
                modifier = Modifier.testTag("btn_send_session_${session.id}")
            ) {
                Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                Text("Enviar ao personal", modifier = Modifier.padding(start = 8.dp))
            }
            session.exercicios.forEach { log ->
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(onClickLabel = "Ver evolução") { onOpenExercise(log.exercicioId) }
                        .padding(horizontal = 14.dp, vertical = 3.dp)
                ) {
                    Text(text = log.nome, style = MaterialTheme.typography.bodyMedium)
                    Text(
                        text = log.label(),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
private fun SessionNote(label: String, text: String) {
    if (text.isBlank()) return
    Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 3.dp)) {
        Text(text = label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.tertiary)
        Text(text = text, style = MaterialTheme.typography.bodyMedium)
    }
}

@Composable
private fun DeleteSessionButton(session: WorkoutSession, testTag: String, onClick: () -> Unit) {
    IconButton(onClick = onClick, modifier = Modifier.testTag(testTag)) {
        Icon(
            imageVector = Icons.Outlined.Delete,
            contentDescription = "Excluir registro de ${formatDate(session.data)}",
            tint = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import com.example.model.ExerciseLog
import com.example.model.WorkoutSession
import com.example.ui.FitTreinoViewModel
import com.example.ui.components.ChartPoint
import com.example.ui.components.ConfirmDialog
import com.example.ui.components.LineChart
import com.example.ui.components.SelectField
import com.example.ui.components.ShareReportDialog
import com.example.ui.theme.cardBorder
import com.example.util.ProgressMetric
import com.example.util.ProgressPoint
import com.example.util.formatCarga
import com.example.util.formatDate
import com.example.util.formatDateWithWeekday
import com.example.util.formatTime
import com.example.util.isoToUtcMillis
import com.example.util.label
import com.example.util.plural
import com.example.util.progressOf
import com.example.util.sessionMessage
import com.example.util.setsWithoutKg
import com.example.util.shareImage
import com.example.util.shareText
import com.example.util.toMessage
import com.example.util.trainingReport
import com.example.util.valueOf
import com.example.util.volume
import com.example.util.weightSummary
import com.example.util.wholeNumber
import com.example.util.writeImage
import java.util.Locale
import kotlin.math.abs
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private const val ALL_WORKOUTS = "Todos"

private fun ProgressMetric.format(value: Double): String =
    if (this == ProgressMetric.VOLUME || this == ProgressMetric.UM_RM) String.format(Locale.US, "%.0f", value) else value.formatCarga()

private val ProgressMetric.explanation: String
    get() = when (this) {
        ProgressMetric.CARGA -> "O maior peso usado em cada treino."
        ProgressMetric.UNIDADES -> "O maior número de unidades da máquina usado em cada treino."
        ProgressMetric.UM_RM -> "Peso máximo estimado para uma única repetição, a partir de séries de até 12. É só uma estimativa."
        ProgressMetric.VOLUME -> "Soma de repetições × peso de todas as séries do treino."
        ProgressMetric.REPETICOES -> "O maior número de repetições em uma série."
    }

private enum class ProgressView(val label: String) {
    HISTORICO("Treinos feitos"),
    EXERCICIO("Por exercício")
}

/** Treinos concluídos, um a um, e a evolução de cada exercício ao longo deles. */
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
    var pendingDelete by remember { mutableStateOf<WorkoutSession?>(null) }

    // Só exercícios com anotações; o nome atual da biblioteca prevalece sobre o guardado
    val options = remember(filtered, exercises) {
        val names = exercises.associate { it.id to it.nome }
        filtered.flatMap(WorkoutSession::exercicios)
            .distinctBy(ExerciseLog::exercicioId)
            .map { it.exercicioId to (names[it.exercicioId] ?: it.nome) }
            .sortedBy { it.second.lowercase() }
    }
    var chosenId by rememberSaveable { mutableStateOf<String?>(null) }
    var chosenMetric by rememberSaveable { mutableStateOf(ProgressMetric.CARGA) }

    val selected = options.find { it.first == chosenId } ?: options.firstOrNull()
    val series = remember(filtered, selected) {
        ProgressMetric.entries
            .associateWith { metric -> selected?.let { progressOf(filtered, it.first, metric) }.orEmpty() }
            .filterValues { it.isNotEmpty() }
    }
    // Exercício sem peso não tem carga nem volume: cai na primeira medida disponível
    val metric = chosenMetric.takeIf { it in series } ?: series.keys.firstOrNull()
    val points = metric?.let { series[it] }.orEmpty()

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
                    if (filtered.isNotEmpty()) {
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
            if (selected == null || metric == null) {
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
            item(key = "visao") {
                TabRow(
                    selectedTabIndex = view.ordinal,
                    containerColor = MaterialTheme.colorScheme.background
                ) {
                    ProgressView.entries.forEach { option ->
                        Tab(
                            selected = option == view,
                            onClick = { view = option },
                            text = { Text(option.label) },
                            modifier = Modifier.testTag("tab_progress_${option.name.lowercase()}")
                        )
                    }
                }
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
            if (view == ProgressView.HISTORICO) {
                val history = filtered.sortedWith(
                    compareByDescending<WorkoutSession> { it.data }.thenByDescending { it.inicio }
                )
                items(history, key = { it.id }) { session ->
                    SessionCard(
                        session = session,
                        onOpenExercise = { exerciseId ->
                            chosenId = exerciseId
                            view = ProgressView.EXERCICIO
                        },
                        onSend = { context.shareText(sessionMessage(session), "Enviar ao personal") },
                        onDelete = { pendingDelete = session }
                    )
                }
                return@LazyColumn
            }
            item(key = "exercicio") {
                SelectField(
                    label = "Exercício",
                    selectedText = selected.second,
                    options = options,
                    optionText = { it.second },
                    onSelect = { chosenId = it.first },
                    testTag = "dropdown_progress_exercise"
                )
            }
            item(key = "medidas") {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.horizontalScroll(rememberScrollState())
                ) {
                    series.keys.forEach { option ->
                        FilterChip(
                            selected = option == metric,
                            onClick = { chosenMetric = option },
                            label = { Text(option.label) },
                            modifier = Modifier.testTag("chip_metric_${option.name.lowercase()}")
                        )
                    }
                }
            }
            item(key = "grafico") { ProgressCard(points, metric) }
            itemsIndexed(points.asReversed(), key = { index, _ -> "ponto-$index" }) { _, point ->
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = formatDateWithWeekday(point.session.data),
                            style = MaterialTheme.typography.titleSmall
                        )
                        Text(
                            text = point.log.label(),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Text(
                        text = "${metric.format(point.value)} ${metric.unit}",
                        style = MaterialTheme.typography.titleSmall
                    )
                    DeleteSessionButton(point.session, "btn_delete_session_${point.session.id}") { pendingDelete = point.session }
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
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
                DeleteSessionButton(session, "btn_delete_history_${session.id}", onDelete)
            }
            session.weightSummary()?.let {
                Text(
                    text = it,
                    style = MaterialTheme.typography.labelLarge,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 2.dp)
                )
            }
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
private fun DeleteSessionButton(session: WorkoutSession, testTag: String, onClick: () -> Unit) {
    IconButton(onClick = onClick, modifier = Modifier.testTag(testTag)) {
        Icon(
            imageVector = Icons.Outlined.Delete,
            contentDescription = "Excluir registro de ${formatDate(session.data)}",
            tint = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun ProgressCard(points: List<ProgressPoint>, metric: ProgressMetric) {
    // A escolha volta para o treino mais recente quando os dados mudam
    var selectedIndex by remember(points) { mutableIntStateOf(points.lastIndex) }
    val current = points[selectedIndex]
    val change = current.value - points.first().value
    val changeText = metric.format(abs(change))

    Surface(
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surface,
        border = cardBorder(),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Text(
                text = "${metric.format(current.value)} ${metric.unit}",
                style = MaterialTheme.typography.headlineMedium,
                modifier = Modifier.testTag("progress_value")
            )
            Text(
                text = when {
                    points.size == 1 -> "${formatDateWithWeekday(current.session.data)}. Com mais um treino, a linha aparece."
                    selectedIndex == 0 -> "${formatDateWithWeekday(current.session.data)} · primeiro registro"
                    changeText == "0" -> "${formatDateWithWeekday(current.session.data)} · igual ao primeiro registro"
                    else -> "${formatDateWithWeekday(current.session.data)} · ${if (change > 0) "+" else "−"}$changeText " +
                        "${metric.unit} desde ${formatDate(points.first().session.data)}"
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            LineChart(
                points = remember(points) {
                    points.map {
                        ChartPoint(
                            x = (isoToUtcMillis(it.session.data) ?: 0L) + it.session.inicio * 60_000L,
                            y = it.value,
                            xLabel = formatDate(it.session.data)
                        )
                    }
                },
                selectedIndex = selectedIndex,
                onSelect = { selectedIndex = it },
                formatY = { it.formatCarga() },
                description = "Gráfico de ${metric.label.lowercase()}, de " +
                    "${metric.format(points.first().value)} a ${metric.format(points.last().value)} ${metric.unit}. " +
                    "Os valores estão na lista abaixo.",
                modifier = Modifier
                    .fillMaxWidth()
                    .height(200.dp)
                    .padding(top = 8.dp)
                    .testTag("progress_chart")
            )
            Text(
                text = metric.explanation + if (metric.unit == "kg" && points.any { it.log.unidade.emUnidades }) {
                    " Inclui quilos estimados a partir das unidades da máquina."
                } else {
                    ""
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 8.dp)
            )
        }
    }
}

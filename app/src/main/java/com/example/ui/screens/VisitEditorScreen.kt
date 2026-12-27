package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.model.Visit
import com.example.model.Workout
import com.example.ui.FitTreinoViewModel
import com.example.ui.components.DateField
import com.example.ui.components.EditorScaffold
import com.example.ui.components.PrimaryButton
import com.example.ui.components.SelectField
import com.example.ui.components.TimeField
import com.example.util.Limits
import com.example.util.nowMinutes
import com.example.util.suggestLoads
import com.example.util.todayIso
import java.util.UUID

private const val NO_WORKOUT = "Nenhum"

@Composable
fun VisitEditorScreen(
    viewModel: FitTreinoViewModel,
    snackbarHostState: SnackbarHostState
) {
    // Fixa a visita original: o ViewModel a limpa ao fechar a tela
    val editing by viewModel.visitEditing.collectAsState()
    val initial = remember { editing }

    var data by rememberSaveable { mutableStateOf(initial?.data ?: todayIso()) }
    var inicio by rememberSaveable { mutableIntStateOf(initial?.inicio ?: nowMinutes()) }
    var fim by rememberSaveable { mutableStateOf(initial?.fim) }
    var referencia by rememberSaveable { mutableStateOf(initial?.referencia.orEmpty()) }
    var observacao by rememberSaveable { mutableStateOf(initial?.observacao.orEmpty()) }

    val logDraft by viewModel.visitLogDraft.collectAsState()
    val workouts by viewModel.repository.workouts.collectAsState()
    val visits by viewModel.repository.visits.collectAsState()

    // Sem treino escolhido, a primeira opção limpa a escolha
    val workoutOptions = remember(workouts) { listOf<Workout?>(null) + workouts }

    val endsBeforeStart = fim?.let { it <= inicio } == true

    BackHandler { viewModel.dismissVisitEditor() }

    EditorScaffold(
        title = if (initial == null) "Registrar visita" else "Editar visita",
        onClose = { viewModel.dismissVisitEditor() },
        closeTestTag = "btn_cancel_visit",
        snackbarHostState = snackbarHostState,
        bottomBar = {
            PrimaryButton(
                text = "Salvar visita",
                enabled = !endsBeforeStart,
                onClick = {
                    viewModel.saveVisit(
                        Visit(
                            id = initial?.id ?: UUID.randomUUID().toString(),
                            data = data,
                            inicio = inicio,
                            fim = fim,
                            referencia = referencia.trim(),
                            observacao = observacao.trim()
                        )
                    )
                },
                modifier = Modifier
                    .weight(1f)
                    .testTag("btn_save_visit")
            )
        }
    ) { contentModifier ->
        Column(
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = contentModifier
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp)
        ) {
            DateField(
                label = "Data",
                value = data,
                placeholder = "",
                onPick = { data = it },
                testTag = "input_visit_date",
                modifier = Modifier.fillMaxWidth()
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TimeField(
                    label = "Início",
                    value = inicio,
                    placeholder = "",
                    onPick = { inicio = it },
                    testTag = "input_visit_start",
                    modifier = Modifier.weight(1f)
                )
                TimeField(
                    label = "Fim",
                    value = fim,
                    placeholder = "Opcional",
                    onPick = { fim = it },
                    onClear = { fim = null },
                    testTag = "input_visit_end",
                    modifier = Modifier.weight(1f)
                )
            }
            if (endsBeforeStart) {
                Text(
                    text = "O fim precisa ser depois do início.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error
                )
            }
            OutlinedTextField(
                value = referencia,
                onValueChange = { referencia = it.take(Limits.REFERENCIA_CHARS) },
                label = { Text("Referência") },
                supportingText = { Text("Nome do aluno ou uma palavra-chave do dia. Serve para filtrar depois.") },
                singleLine = true,
                shape = MaterialTheme.shapes.medium,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("input_visit_reference")
            )
            OutlinedTextField(
                value = observacao,
                onValueChange = { observacao = it.take(Limits.OBSERVACAO_CHARS) },
                label = { Text("Observação") },
                minLines = 2,
                maxLines = 10,
                shape = MaterialTheme.shapes.medium,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("input_visit_notes")
            )
            SelectField(
                label = "Treino feito",
                selectedText = logDraft.treinoNome.ifBlank { NO_WORKOUT },
                options = workoutOptions,
                optionText = { it?.nome ?: NO_WORKOUT },
                onSelect = { viewModel.setVisitWorkout(it) },
                testTag = "dropdown_visit_workout"
            )
            Text(
                text = if (logDraft.exercicios.isEmpty()) {
                    "Opcional. Escolha um treino para anotar as cargas e acompanhar sua evolução."
                } else {
                    "Anote só o que quiser. Séries em branco não são salvas."
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            logDraft.exercicios.forEachIndexed { index, draft ->
                val suggestion = remember(draft.exercicioId, draft.ref, visits, referencia, data) {
                    suggestLoads(
                        exerciseId = draft.exercicioId,
                        ref = draft.ref,
                        visits = visits,
                        current = Visit(id = initial?.id.orEmpty(), data = data, inicio = inicio, referencia = referencia)
                    )
                }
                VisitExerciseCard(
                    index = index,
                    draft = draft,
                    suggestion = suggestion,
                    onSetChange = { setIndex, set -> viewModel.updateVisitSet(index, setIndex, set) },
                    onFill = { viewModel.fillVisitExercise(index, it) },
                    onAddSet = { viewModel.addVisitSet(index) }
                )
            }
        }
    }
}

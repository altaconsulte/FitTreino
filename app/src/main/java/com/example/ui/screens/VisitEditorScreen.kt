package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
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
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import com.example.model.Visit
import com.example.model.WorkoutSession
import com.example.ui.FitTreinoViewModel
import com.example.ui.components.DateField
import com.example.ui.components.EditorScaffold
import com.example.ui.components.PrimaryButton
import com.example.ui.components.SecondaryButton
import com.example.ui.components.TimeField
import com.example.ui.theme.cardBorder
import com.example.util.Limits
import com.example.util.completeReference
import com.example.util.evaluationMessage
import com.example.util.knownReferences
import com.example.util.label
import com.example.util.nowMinutes
import com.example.util.plural
import com.example.util.referenceSuggestions
import com.example.util.setCount
import com.example.util.shareText
import com.example.util.splitReferences
import com.example.util.todayIso
import com.example.util.weightSummary
import java.util.UUID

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
    var referencia by rememberSaveable(stateSaver = TextFieldValue.Saver) {
        mutableStateOf(TextFieldValue(initial?.referencia.orEmpty()))
    }
    var referenceFocused by remember { mutableStateOf(false) }
    val visits by viewModel.repository.visits.collectAsState()
    val known = remember(visits) { knownReferences(visits) }
    var observacao by rememberSaveable { mutableStateOf(initial?.observacao.orEmpty()) }

    val endsBeforeStart = fim?.let { it <= inicio } == true
    val context = LocalContext.current
    fun save() = viewModel.saveVisit(
        Visit(
            id = initial?.id ?: UUID.randomUUID().toString(),
            data = data,
            inicio = inicio,
            fim = fim,
            referencia = splitReferences(referencia.text).joinToString(", "),
            observacao = observacao.trim(),
            treino = initial?.treino
        )
    )

    BackHandler { viewModel.dismissVisitEditor() }

    EditorScaffold(
        title = when {
            initial == null -> "Registrar visita"
            initial.treino != null -> "Avaliar treino realizado"
            else -> "Editar visita"
        },
        onClose = { viewModel.dismissVisitEditor() },
        closeTestTag = "btn_cancel_visit",
        snackbarHostState = snackbarHostState,
        bottomBar = {
            PrimaryButton(
                text = "Salvar visita",
                enabled = !endsBeforeStart,
                onClick = { save() },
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
                onValueChange = { if (it.text.length <= Limits.REFERENCIA_CHARS) referencia = it },
                label = { Text("Referência") },
                supportingText = { Text("Nome do aluno ou palavra-chave. Separe mais de uma com vírgula.") },
                singleLine = true,
                shape = MaterialTheme.shapes.medium,
                modifier = Modifier
                    .fillMaxWidth()
                    .onFocusChanged { referenceFocused = it.isFocused }
                    .testTag("input_visit_reference")
            )
            if (referenceFocused) {
                ReferenceOptions(referenceSuggestions(known, referencia.text)) { option ->
                    val text = completeReference(referencia.text, option)
                    if (text.length <= Limits.REFERENCIA_CHARS) referencia = TextFieldValue(text, TextRange(text.length))
                }
            }
            OutlinedTextField(
                value = observacao,
                onValueChange = { observacao = it.take(Limits.OBSERVACAO_CHARS) },
                label = { Text(if (initial?.treino != null) "Avaliação para o aluno" else "Observação") },
                minLines = 4,
                maxLines = 10,
                shape = MaterialTheme.shapes.medium,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("input_visit_notes")
            )
            initial?.treino?.let { session ->
                SecondaryButton(
                    text = "Salvar e enviar ao aluno",
                    icon = Icons.Default.Share,
                    enabled = observacao.isNotBlank() && !endsBeforeStart,
                    onClick = {
                        save()
                        context.shareText(evaluationMessage(session, observacao), "Enviar avaliação")
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("btn_send_evaluation")
                )
                PerformedWorkout(session)
            }
        }
    }
}

/** O que o aluno fez, só para leitura. */
@Composable
private fun PerformedWorkout(session: WorkoutSession) {
    Surface(
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surface,
        border = cardBorder(),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("performed_workout")
    ) {
        Column(modifier = Modifier.padding(vertical = 8.dp)) {
            Text(
                text = session.treinoNome,
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.padding(horizontal = 14.dp)
            )
            Text(
                text = listOfNotNull(
                    plural(session.setCount(), "série", "séries"),
                    session.weightSummary()
                ).joinToString(" · "),
                style = MaterialTheme.typography.labelLarge,
                modifier = Modifier.padding(start = 14.dp, end = 14.dp, bottom = 4.dp)
            )
            if (session.observacao.isNotBlank()) {
                Text(
                    text = "Observação do aluno: ${session.observacao}",
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.padding(start = 14.dp, end = 14.dp, bottom = 4.dp)
                )
            }
            session.exercicios.forEach { log ->
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 4.dp)) {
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

/** Referências já registradas; tocar em uma completa o campo. */
@Composable
private fun ReferenceOptions(options: List<String>, onSelect: (String) -> Unit) {
    if (options.isEmpty()) return
    Surface(
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surface,
        border = cardBorder(),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("reference_options")
    ) {
        Column(
            modifier = Modifier
                .heightIn(max = 220.dp)
                .verticalScroll(rememberScrollState())
        ) {
            options.take(MAX_OPTIONS).forEachIndexed { index, option ->
                if (index > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Text(
                    text = option,
                    style = MaterialTheme.typography.bodyLarge,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onSelect(option) }
                        .padding(horizontal = 14.dp, vertical = 12.dp)
                )
            }
        }
    }
}

private const val MAX_OPTIONS = 50

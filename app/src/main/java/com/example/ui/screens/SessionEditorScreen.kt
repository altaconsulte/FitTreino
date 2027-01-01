package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.ui.FitTreinoViewModel
import com.example.ui.SessionDraft
import com.example.ui.components.DateField
import com.example.ui.components.EditorScaffold
import com.example.ui.components.PrimaryButton
import com.example.ui.components.TimeField
import com.example.util.Limits

/** Correção de um treino já concluído. O treino planejado não muda. */
@Composable
fun SessionEditorScreen(viewModel: FitTreinoViewModel, draft: SessionDraft, snackbarHostState: SnackbarHostState) {
    val exercises by viewModel.repository.exercises.collectAsState()
    val exerciseMap = remember(exercises) { exercises.associateBy { it.id } }
    // Texto local: esperar o valor voltar do ViewModel faria o cursor pular ao digitar rápido
    var note by remember { mutableStateOf(draft.observacao) }

    BackHandler { viewModel.dismissSessionEditor() }

    EditorScaffold(
        title = "Corrigir treino feito",
        onClose = { viewModel.dismissSessionEditor() },
        closeTestTag = "btn_cancel_session_edit",
        snackbarHostState = snackbarHostState,
        bottomBar = {
            PrimaryButton(
                text = "Salvar correção",
                enabled = draft.toSession() != null,
                onClick = { viewModel.saveSessionDraft() },
                modifier = Modifier
                    .weight(1f)
                    .testTag("btn_save_session_edit")
            )
        }
    ) { contentModifier ->
        LazyColumn(
            contentPadding = PaddingValues(bottom = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = contentModifier.testTag("session_edit_list")
        ) {
            item(key = "dados") {
                Column(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.padding(horizontal = 14.dp)
                ) {
                    Text(text = draft.original.treinoNome, style = MaterialTheme.typography.titleMedium)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        DateField(
                            label = "Data",
                            value = draft.data,
                            placeholder = "",
                            onPick = { date -> viewModel.updateSessionDraft { it.copy(data = date) } },
                            testTag = "input_session_date",
                            modifier = Modifier.weight(1.3f)
                        )
                        TimeField(
                            label = "Início",
                            value = draft.inicio,
                            placeholder = "",
                            onPick = { time -> viewModel.updateSessionDraft { it.copy(inicio = time) } },
                            testTag = "input_session_start",
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Text(
                        text = "Para tirar uma série, apague os dois valores dela. O treino planejado não muda.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            itemsIndexed(draft.exercicios, key = { index, item -> "${item.exercicioId}-$index" }) { index, item ->
                val exercise = exerciseMap[item.exercicioId]
                ActiveExerciseTable(
                    index = index,
                    item = item,
                    exercise = exercise,
                    details = if (item.skipped) "Sai do registro ao salvar" else exercise?.maquina.orEmpty(),
                    onChange = { change ->
                        viewModel.updateSessionDraft { current ->
                            current.copy(exercicios = current.exercicios.mapIndexed { i, old -> if (i == index) change(old) else old })
                        }
                    },
                    skipLabel = "Remover",
                    unskipLabel = "Manter",
                    markChanges = false
                )
            }
            item(key = "observacao") {
                OutlinedTextField(
                    value = note,
                    onValueChange = { text ->
                        note = text.take(Limits.OBSERVACAO_CHARS)
                        viewModel.updateSessionDraft { it.copy(observacao = note) }
                    },
                    label = { Text("Observação do treino (opcional)") },
                    minLines = 2,
                    maxLines = 6,
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp)
                        .testTag("input_session_note")
                )
            }
        }
    }
}

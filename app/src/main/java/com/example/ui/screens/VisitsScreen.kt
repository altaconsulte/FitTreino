package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.model.Visit
import com.example.model.VisitFilter
import com.example.ui.FitTreinoViewModel
import com.example.ui.components.ConfirmDialog
import com.example.ui.components.DateField
import com.example.ui.components.EmptyState
import com.example.ui.components.MenuAction
import com.example.ui.components.OverflowMenu
import com.example.ui.components.PrimaryButton
import com.example.ui.components.SearchField
import com.example.ui.components.SecondaryButton
import com.example.ui.components.TopActions
import com.example.ui.icons.AppIcons
import com.example.ui.theme.cardBorder
import com.example.util.Limits
import com.example.util.evaluationMessage
import com.example.util.formatDateWithWeekday
import com.example.util.formatDuration
import com.example.util.shareText
import com.example.util.timeLabel
import com.example.util.visitsMessage
import com.example.util.visitsSummary
import com.example.util.weightSummary

@Composable
fun VisitsScreen(
    viewModel: FitTreinoViewModel,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val visits by viewModel.repository.visits.collectAsState()
    val filter by viewModel.visitFilter.collectAsState()
    val filtered = remember(visits, filter) { visits.filter(filter::matches) }

    var showShare by rememberSaveable { mutableStateOf(false) }

    Column(modifier = modifier.fillMaxSize()) {
        TopActions(
            primary = {
                PrimaryButton(
                    text = "Registrar visita",
                    icon = Icons.Default.Add,
                    onClick = { viewModel.openCreateVisit() },
                    modifier = it.testTag("fab_add_visit")
                )
            },
            secondary = {
                SecondaryButton(
                    text = "Alunos",
                    icon = AppIcons.Group,
                    onClick = { viewModel.openStudents() },
                    modifier = it.testTag("btn_open_students")
                )
            }
        )
        if (visits.isEmpty()) {
            EmptyState(
                icon = AppIcons.EventAvailable,
                title = "Nenhuma visita registrada",
                message = "Anote suas idas à academia, ou as dos seus alunos. Para avaliar o treino que um " +
                    "aluno enviou, use Compartilhar > Receber."
            )
        } else {
            LazyColumn(
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 16.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier
                    .fillMaxSize()
                    .testTag("visits_list")
            ) {
                item(key = "filtros") {
                    VisitFilters(filter = filter, onChange = { viewModel.setVisitFilter(it) })
                }
                item(key = "resumo") {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = visitsSummary(filtered),
                            style = MaterialTheme.typography.titleSmall,
                            modifier = Modifier.weight(1f)
                        )
                        TextButton(
                            onClick = { showShare = true },
                            enabled = filtered.isNotEmpty(),
                            modifier = Modifier.testTag("btn_share_visits")
                        ) {
                            Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Compartilhar")
                        }
                    }
                }
                if (filtered.isEmpty()) {
                    item(key = "vazio") {
                        Text(
                            text = "Nenhuma visita com esse filtro.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 32.dp)
                        )
                    }
                }
                items(filtered, key = { "visita-${it.id}" }) { visit -> VisitItem(viewModel, visit) }
            }
        }
    }

    if (showShare && filtered.isNotEmpty()) {
        ShareVisitsDialog(
            visits = filtered,
            isFiltered = filter.isActive,
            onShare = { includeNotes ->
                showShare = false
                val message = visitsMessage(filtered, filter, includeNotes)
                if (message.length > Limits.MENSAGEM_CHARS) {
                    viewModel.postFeedback("São visitas demais para uma mensagem. Escolha um período menor.")
                } else {
                    context.shareText(message, "Compartilhar visitas")
                }
            },
            onDismiss = { showShare = false }
        )
    }
}

@Composable
private fun VisitFilters(filter: VisitFilter, onChange: (VisitFilter) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        SearchField(
            value = filter.referencia,
            onValueChange = { onChange(filter.copy(referencia = it)) },
            placeholder = "Filtrar por referência",
            modifier = Modifier.testTag("input_filter_reference")
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            DateField(
                label = "De",
                value = filter.de,
                placeholder = "Qualquer",
                onPick = { onChange(filter.copy(de = it)) },
                onClear = { onChange(filter.copy(de = null)) },
                testTag = "input_filter_from",
                modifier = Modifier.weight(1f)
            )
            DateField(
                label = "Até",
                value = filter.ate,
                placeholder = "Qualquer",
                onPick = { onChange(filter.copy(ate = it)) },
                onClear = { onChange(filter.copy(ate = null)) },
                testTag = "input_filter_to",
                modifier = Modifier.weight(1f)
            )
        }
    }
}

/** Cartão da visita com as suas ações, usado em Visitas e na página do aluno. */
@Composable
internal fun VisitItem(viewModel: FitTreinoViewModel, visit: Visit) {
    val context = LocalContext.current
    var confirmDelete by remember { mutableStateOf(false) }
    val session = visit.treino
    VisitCard(
        visit = visit,
        onEdit = { viewModel.openEditVisit(visit) },
        onSendEvaluation = if (session != null && visit.observacao.isNotBlank()) {
            { context.shareText(evaluationMessage(session, visit.observacao), "Enviar avaliação") }
        } else {
            null
        },
        onDelete = { confirmDelete = true }
    )
    if (confirmDelete) {
        ConfirmDialog(
            title = "Excluir visita?",
            message = "A visita de ${formatDateWithWeekday(visit.data)} será apagada.",
            confirmLabel = "Excluir",
            onConfirm = {
                confirmDelete = false
                viewModel.deleteVisit(visit)
            },
            onDismiss = { confirmDelete = false }
        )
    }
}

@Composable
private fun VisitCard(visit: Visit, onEdit: () -> Unit, onSendEvaluation: (() -> Unit)?, onDelete: () -> Unit) {
    val title = visit.referencia.ifBlank { "Visita" }
    Surface(
        onClick = onEdit,
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surface,
        border = cardBorder(),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("visit_card_${visit.id}")
    ) {
        Row(modifier = Modifier.padding(start = 14.dp, top = 3.dp, bottom = 3.dp, end = 2.dp)) {
            Column(
                verticalArrangement = Arrangement.spacedBy(0.dp),
                modifier = Modifier
                    .weight(1f)
                    .padding(vertical = 3.dp)
            ) {
                Text(text = title, style = MaterialTheme.typography.titleMedium)
                Text(
                    text = listOfNotNull(
                        formatDateWithWeekday(visit.data),
                        visit.timeLabel(),
                        visit.duracao?.let(::formatDuration)
                    ).joinToString(" · "),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                visit.treino?.let { session ->
                    Text(
                        text = listOfNotNull("Treino realizado: ${session.treinoNome}", session.weightSummary()).joinToString(" · "),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                if (visit.observacao.isNotBlank()) {
                    Text(
                        text = visit.observacao,
                        style = MaterialTheme.typography.bodyMedium,
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(top = 1.dp)
                    )
                }
            }
            OverflowMenu(
                contentDescription = "Opções de $title, ${formatDateWithWeekday(visit.data)}",
                actions = listOfNotNull(
                    MenuAction("Editar", Icons.Outlined.Edit, "btn_edit_visit_${visit.id}", onClick = onEdit),
                    onSendEvaluation?.let {
                        MenuAction("Enviar avaliação", Icons.Default.Share, "btn_send_evaluation_${visit.id}", onClick = it)
                    },
                    MenuAction("Excluir", Icons.Outlined.Delete, "btn_delete_visit_${visit.id}", destructive = true, onClick = onDelete)
                )
            )
        }
    }
}

/** As observações podem ser pessoais, então a pessoa decide se elas vão junto. */
@Composable
private fun ShareVisitsDialog(
    visits: List<Visit>,
    isFiltered: Boolean,
    onShare: (includeNotes: Boolean) -> Unit,
    onDismiss: () -> Unit
) {
    var includeNotes by rememberSaveable { mutableStateOf(true) }
    val hasNotes = visits.any { it.observacao.isNotBlank() }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Compartilhar visitas", style = MaterialTheme.typography.titleLarge) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    if (isFiltered) {
                        "${visitsSummary(visits)}, conforme o filtro da tela."
                    } else {
                        "${visitsSummary(visits)}. Vão todas; para enviar só algumas, filtre antes por data ou referência."
                    }
                )
                if (hasNotes) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .toggleable(value = includeNotes, role = Role.Checkbox) { includeNotes = it }
                            .testTag("check_include_notes")
                    ) {
                        Checkbox(checked = includeNotes, onCheckedChange = null)
                        Spacer(modifier = Modifier.width(12.dp))
                        Text("Incluir observações")
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { onShare(includeNotes) }, modifier = Modifier.testTag("btn_confirm_share_visits")) {
                Text("Compartilhar")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancelar") }
        }
    )
}

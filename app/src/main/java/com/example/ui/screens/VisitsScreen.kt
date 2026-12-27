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
import com.example.ui.icons.AppIcons
import com.example.util.Limits
import com.example.util.formatDateWithWeekday
import com.example.util.formatDuration
import com.example.util.shareText
import com.example.util.timeLabel
import com.example.util.visitsMessage
import com.example.util.visitsSummary

@Composable
fun VisitsScreen(
    viewModel: FitTreinoViewModel,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val visits by viewModel.repository.visits.collectAsState()
    val filter by viewModel.visitFilter.collectAsState()
    val filtered = remember(visits, filter) { visits.filter(filter::matches) }

    var pendingDelete by remember { mutableStateOf<Visit?>(null) }
    var showShare by rememberSaveable { mutableStateOf(false) }

    if (visits.isEmpty()) {
        EmptyState(
            icon = AppIcons.EventAvailable,
            title = "Nenhuma visita registrada",
            message = "Anote suas idas à academia, ou as dos seus alunos, com data, horário e observações.",
            modifier = modifier,
            action = {
                PrimaryButton(
                    text = "Registrar visita",
                    icon = Icons.Default.Add,
                    onClick = { viewModel.openCreateVisit() },
                    modifier = Modifier.testTag("btn_empty_add_visit")
                )
            }
        )
        return
    }

    LazyColumn(
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 84.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = modifier
            .fillMaxSize()
            .testTag("visits_list")
    ) {
        item(key = "filtros") {
            VisitFilters(filter = filter, onChange = { viewModel.setVisitFilter(it) })
        }
        item(key = "resumo") {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    SecondaryButton(
                        text = "Evolução",
                        icon = AppIcons.ShowChart,
                        onClick = { viewModel.openProgress() },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("btn_open_progress")
                    )
                    SecondaryButton(
                        text = "Compartilhar",
                        icon = Icons.Default.Share,
                        onClick = { showShare = true },
                        enabled = filtered.isNotEmpty(),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("btn_share_visits")
                    )
                }
                Text(text = visitsSummary(filtered), style = MaterialTheme.typography.titleSmall)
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
        items(filtered, key = { "visita-${it.id}" }) { visit ->
            VisitCard(
                visit = visit,
                onEdit = { viewModel.openEditVisit(visit) },
                onDelete = { pendingDelete = visit }
            )
        }
    }

    pendingDelete?.let { visit ->
        ConfirmDialog(
            title = "Excluir visita?",
            message = "A visita de ${formatDateWithWeekday(visit.data)} será apagada.",
            confirmLabel = "Excluir",
            onConfirm = {
                viewModel.deleteVisit(visit)
                pendingDelete = null
            },
            onDismiss = { pendingDelete = null }
        )
    }

    if (showShare && filtered.isNotEmpty()) {
        ShareVisitsDialog(
            visits = filtered,
            isFiltered = filter.isActive,
            onShare = { includeNotes, includeLoads ->
                showShare = false
                val message = visitsMessage(filtered, filter, includeNotes, includeLoads)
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
fun VisitFilters(filter: VisitFilter, onChange: (VisitFilter) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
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

@Composable
private fun VisitCard(visit: Visit, onEdit: () -> Unit, onDelete: () -> Unit) {
    val title = visit.referencia.ifBlank { "Visita" }
    Surface(
        onClick = onEdit,
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surface,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("visit_card_${visit.id}")
    ) {
        Row(modifier = Modifier.padding(start = 14.dp, top = 6.dp, bottom = 6.dp, end = 2.dp)) {
            Column(
                verticalArrangement = Arrangement.spacedBy(1.dp),
                modifier = Modifier
                    .weight(1f)
                    .padding(vertical = 4.dp)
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
                if (visit.treinoNome.isNotBlank() || visit.cargas.isNotEmpty()) {
                    Text(
                        text = listOfNotNull(
                            visit.treinoNome.ifBlank { null },
                            "com cargas".takeIf { visit.cargas.isNotEmpty() }
                        ).joinToString(" · "),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (visit.observacao.isNotBlank()) {
                    Text(
                        text = visit.observacao,
                        style = MaterialTheme.typography.bodyMedium,
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(top = 3.dp)
                    )
                }
            }
            OverflowMenu(
                contentDescription = "Opções de $title, ${formatDateWithWeekday(visit.data)}",
                actions = listOf(
                    MenuAction("Editar", Icons.Outlined.Edit, "btn_edit_visit_${visit.id}", onClick = onEdit),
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
    onShare: (includeNotes: Boolean, includeLoads: Boolean) -> Unit,
    onDismiss: () -> Unit
) {
    var includeNotes by rememberSaveable { mutableStateOf(true) }
    var includeLoads by rememberSaveable { mutableStateOf(true) }
    val hasLoads = visits.any { it.cargas.isNotEmpty() }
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
                if (hasLoads) {
                    CheckRow("Incluir cargas", includeLoads, "check_include_loads") { includeLoads = it }
                }
                if (hasNotes) {
                    CheckRow("Incluir observações", includeNotes, "check_include_notes") { includeNotes = it }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { onShare(includeNotes, includeLoads) }, modifier = Modifier.testTag("btn_confirm_share_visits")) {
                Text("Compartilhar")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancelar") }
        }
    )
}

@Composable
private fun CheckRow(label: String, checked: Boolean, testTag: String, onChange: (Boolean) -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .toggleable(value = checked, role = Role.Checkbox, onValueChange = onChange)
            .testTag(testTag)
    ) {
        Checkbox(checked = checked, onCheckedChange = null)
        Spacer(modifier = Modifier.width(12.dp))
        Text(label)
    }
}

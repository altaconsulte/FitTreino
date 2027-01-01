package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.model.BodyMeasure
import com.example.model.BodyRecord
import com.example.ui.FitTreinoViewModel
import com.example.ui.components.CompactField
import com.example.ui.components.DateField
import com.example.ui.components.DatedValue
import com.example.ui.components.EditorScaffold
import com.example.ui.components.EvolutionCard
import com.example.ui.components.PrimaryButton
import com.example.util.formatCarga
import com.example.util.formatDate
import com.example.util.formatDateWithWeekday
import com.example.util.label
import com.example.util.parseCarga
import com.example.util.todayIso
import java.util.UUID

class BodyEvolutionState(
    /** Do mais recente para o mais antigo. */
    val records: List<BodyRecord>,
    val measures: List<BodyMeasure>,
    val measure: BodyMeasure?,
    val choose: (BodyMeasure) -> Unit
)

@Composable
fun rememberBodyEvolution(viewModel: FitTreinoViewModel): BodyEvolutionState {
    val records by viewModel.repository.bodyRecords.collectAsState()
    var chosen by rememberSaveable { mutableStateOf(BodyMeasure.PESO) }
    val measures = remember(records) { BodyMeasure.entries.filter { measure -> records.any { measure in it.valores } } }
    return BodyEvolutionState(records, measures, chosen.takeIf { it in measures } ?: measures.firstOrNull()) { chosen = it }
}

/** Peso e medidas do corpo: registrar, gráfico e a lista dos dias. */
fun LazyListScope.bodyItems(
    state: BodyEvolutionState,
    onAdd: () -> Unit,
    onEdit: (BodyRecord) -> Unit,
    onDelete: (BodyRecord) -> Unit
) {
    item(key = "registrar") {
        PrimaryButton(
            text = "Registrar peso e medidas",
            icon = Icons.Default.Add,
            onClick = onAdd,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("btn_add_body")
        )
    }
    val measure = state.measure
    if (measure == null) {
        item(key = "vazio") {
            Text(
                text = "Anote seu peso e suas medidas de tempos em tempos para ver a evolução aqui. Preencha só o que quiser.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 32.dp)
            )
        }
        return
    }
    item(key = "medidas") {
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.horizontalScroll(rememberScrollState())
        ) {
            state.measures.forEach { option ->
                FilterChip(
                    selected = option == measure,
                    onClick = { state.choose(option) },
                    label = { Text(option.label) },
                    modifier = Modifier.testTag("chip_body_${option.name.lowercase()}")
                )
            }
        }
    }
    item(key = "grafico") {
        EvolutionCard(
            points = remember(state.records, measure) {
                state.records.asReversed().mapNotNull { record -> record.valores[measure]?.let { DatedValue(record.data, 0, it) } }
            },
            name = measure.label,
            unit = measure.unit,
            explanation = "",
            format = { it.formatCarga() }
        )
    }
    items(state.records, key = { "corpo-${it.id}" }) { record ->
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.weight(1f)) {
                Text(text = formatDateWithWeekday(record.data), style = MaterialTheme.typography.titleSmall)
                Text(
                    text = record.valores.entries.joinToString(" · ") { (measure, value) ->
                        "${measure.label} ${value.formatCarga()} ${measure.unit}"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            IconButton(onClick = { onEdit(record) }, modifier = Modifier.testTag("btn_edit_body_${record.id}")) {
                Icon(
                    Icons.Outlined.Edit,
                    contentDescription = "Corrigir medidas de ${formatDate(record.data)}",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            IconButton(onClick = { onDelete(record) }, modifier = Modifier.testTag("btn_delete_body_${record.id}")) {
                Icon(
                    Icons.Outlined.Delete,
                    contentDescription = "Excluir medidas de ${formatDate(record.data)}",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
    }
}

@Composable
fun BodyEditorScreen(viewModel: FitTreinoViewModel, snackbarHostState: SnackbarHostState) {
    // Fixa o registro original: o ViewModel o limpa ao fechar a tela
    val editing by viewModel.bodyEditing.collectAsState()
    val initial = remember { editing }
    var data by rememberSaveable { mutableStateOf(initial?.data ?: todayIso()) }
    var texts by rememberSaveable {
        mutableStateOf(BodyMeasure.entries.map { initial?.valores?.get(it)?.formatCarga().orEmpty() })
    }
    val values = BodyMeasure.entries.mapIndexedNotNull { i, measure ->
        parseCarga(texts[i])?.takeIf { it > 0 }?.let { measure to it }
    }.toMap()

    BackHandler { viewModel.dismissBodyEditor() }

    EditorScaffold(
        title = if (initial == null) "Registrar medidas" else "Corrigir medidas",
        onClose = { viewModel.dismissBodyEditor() },
        closeTestTag = "btn_cancel_body",
        snackbarHostState = snackbarHostState,
        bottomBar = {
            PrimaryButton(
                text = "Salvar medidas",
                enabled = values.isNotEmpty(),
                onClick = { viewModel.saveBodyRecord(BodyRecord(initial?.id ?: UUID.randomUUID().toString(), data, values)) },
                modifier = Modifier
                    .weight(1f)
                    .testTag("btn_save_body")
            )
        }
    ) { contentModifier ->
        Column(
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = contentModifier
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp)
        ) {
            DateField(
                label = "Data",
                value = data,
                placeholder = "",
                onPick = { data = it },
                testTag = "input_body_date",
                modifier = Modifier.fillMaxWidth()
            )
            Text(
                text = "Preencha só o que mediu.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            BodyMeasure.entries.chunked(2).forEach { pair ->
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    pair.forEach { measure ->
                        CompactField(
                            label = "${measure.label} (${measure.unit})",
                            value = texts[measure.ordinal],
                            placeholder = "–",
                            onValueChange = { text ->
                                val clean = text.filter { it.isDigit() || it == ',' || it == '.' }.take(6)
                                texts = texts.mapIndexed { i, old -> if (i == measure.ordinal) clean else old }
                            },
                            keyboardType = KeyboardType.Decimal,
                            testTag = "input_body_${measure.name.lowercase()}",
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }
    }
}

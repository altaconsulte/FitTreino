package com.example.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.width
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.model.LoadUnit
import com.example.util.estimatedKgLabel
import com.example.util.formatCarga
import com.example.util.parseCarga

/** Escolha entre kg e unidades da máquina, com a estimativa de quanto vale cada unidade. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun LoadUnitPanel(
    unit: LoadUnit,
    carga: Double?,
    onChange: (LoadUnit) -> Unit,
    testTag: String,
    modifier: Modifier = Modifier,
    /** Oferece também minutos e distância, para exercícios de cardio. */
    allowCardio: Boolean = false
) {
    var estimate by remember { mutableStateOf(unit.kgPorUnidade?.formatCarga().orEmpty()) }
    fun choose(inUnits: Boolean) = onChange(LoadUnit(inUnits, if (inUnits) parseCarga(estimate)?.takeIf { it > 0 } else null))

    Column(modifier = modifier) {
        // Com letra grande as opções não cabem em uma linha só
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                text = if (allowCardio) "Anotar em" else "Peso em",
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.align(Alignment.CenterVertically)
            )
            FilterChip(
                selected = !unit.emUnidades && !unit.cardio,
                onClick = { choose(false) },
                label = { Text("kg") },
                modifier = Modifier.testTag("${testTag}_kg")
            )
            FilterChip(
                selected = unit.emUnidades,
                onClick = { choose(true) },
                label = { Text("Unidades") },
                modifier = Modifier.testTag("${testTag}_unidades")
            )
            if (allowCardio) {
                FilterChip(
                    selected = unit.cardio,
                    onClick = { onChange(LoadUnit.CARDIO) },
                    label = { Text("Min e km") },
                    modifier = Modifier.testTag("${testTag}_cardio")
                )
            }
        }
        if (unit.emUnidades) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "1 unidade vale cerca de",
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.weight(1f, fill = false)
                )
                CompactField(
                    label = "Quilos por unidade, opcional",
                    value = estimate,
                    placeholder = "?",
                    onValueChange = { text ->
                        estimate = text.filter { it.isDigit() || it == ',' || it == '.' }.take(6)
                        choose(true)
                    },
                    keyboardType = KeyboardType.Decimal,
                    testTag = "${testTag}_estimativa",
                    modifier = Modifier.width(72.dp),
                    showLabel = false
                )
                Text("kg", style = MaterialTheme.typography.bodyMedium)
            }
            Text(
                text = when {
                    unit.kgPorUnidade == null ->
                        "Opcional. Sem esse valor, o exercício conta em unidades e fica fora do total em kg."
                    carga != null && carga > 0 -> "${carga.formatCarga()} un. ${estimatedKgLabel(carga, unit)}"
                    else -> "O total em kg será uma estimativa."
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.ui.ExerciseDraft
import com.example.ui.SetDraft
import com.example.ui.components.CompactField
import com.example.util.LoadSuggestion

private val SetNumberWidth = 40.dp

/** Repetições e peso feitos em cada série de um exercício. */
@Composable
fun VisitExerciseCard(
    index: Int,
    draft: ExerciseDraft,
    suggestion: LoadSuggestion?,
    onSetChange: (setIndex: Int, set: SetDraft) -> Unit,
    onFill: (LoadSuggestion) -> Unit,
    onAddSet: () -> Unit
) {
    Surface(
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surface,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.padding(start = 14.dp, end = 14.dp, top = 10.dp, bottom = 2.dp)
        ) {
            Column {
                Text(text = draft.nome, style = MaterialTheme.typography.titleSmall)
                if (suggestion != null) {
                    Text(
                        text = "Em cinza: ${suggestion.source}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ColumnLabel("Série", Modifier.width(SetNumberWidth))
                ColumnLabel("Repetições", Modifier.weight(1f))
                ColumnLabel("Peso (kg)", Modifier.weight(1f))
            }
            draft.sets.forEachIndexed { setIndex, set ->
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "${setIndex + 1}",
                        style = MaterialTheme.typography.titleSmall,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.width(SetNumberWidth)
                    )
                    CompactField(
                        label = "Repetições da série ${setIndex + 1}",
                        value = set.reps,
                        placeholder = suggestion?.repsText(setIndex) ?: "–",
                        onValueChange = { text -> onSetChange(setIndex, set.copy(reps = text.filter { it.isDigit() }.take(4))) },
                        keyboardType = KeyboardType.Number,
                        testTag = "input_log_reps_$index-$setIndex",
                        modifier = Modifier.weight(1f),
                        showLabel = false
                    )
                    CompactField(
                        label = "Peso da série ${setIndex + 1}, em quilos",
                        value = set.carga,
                        placeholder = suggestion?.cargaText(setIndex) ?: "–",
                        onValueChange = { text ->
                            onSetChange(setIndex, set.copy(carga = text.filter { it.isDigit() || it == ',' || it == '.' }.take(6)))
                        },
                        keyboardType = KeyboardType.Decimal,
                        testTag = "input_log_carga_$index-$setIndex",
                        modifier = Modifier.weight(1f),
                        showLabel = false
                    )
                }
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                TextButton(onClick = onAddSet, modifier = Modifier.testTag("btn_add_set_$index")) { Text("Mais uma série") }
                if (suggestion != null) {
                    TextButton(
                        onClick = { onFill(suggestion) },
                        modifier = Modifier.testTag("btn_fill_$index")
                    ) { Text("Usar valores em cinza") }
                }
            }
        }
    }
}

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

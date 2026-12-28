package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.example.model.Exercise
import com.example.model.MuscleGroup
import com.example.ui.components.EditorScaffold
import com.example.ui.components.ExerciseThumbnail
import com.example.ui.components.PrimaryButton
import com.example.ui.components.SearchField
import com.example.ui.components.SecondaryButton
import com.example.util.alphabetical
import com.example.util.matching
import com.example.util.plural

/** Escolha dos exercícios que compõem um treino. */
@Composable
fun ExercisePickerScreen(
    allExercises: List<Exercise>,
    initialSelection: Set<String>,
    snackbarHostState: SnackbarHostState,
    onConfirm: (Set<String>) -> Unit,
    onDismiss: () -> Unit
) {
    var selected by remember { mutableStateOf(initialSelection) }

    ExerciseSearchList(
        title = "Escolher exercícios",
        // O que já está no treino vem primeiro, para não se perder na lista
        exercises = remember(allExercises) { allExercises.alphabetical().sortedByDescending { it.id in initialSelection } },
        snackbarHostState = snackbarHostState,
        onDismiss = onDismiss,
        bottomBar = {
            PrimaryButton(
                text = "Usar ${plural(selected.size, "selecionado", "selecionados")}",
                onClick = { onConfirm(selected) },
                modifier = Modifier
                    .weight(1f)
                    .testTag("btn_confirm_exercise_picker")
            )
        }
    ) { exercise ->
        val isChecked = exercise.id in selected
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .toggleable(value = isChecked, role = Role.Checkbox) { checked ->
                    selected = if (checked) selected + exercise.id else selected - exercise.id
                }
                .padding(horizontal = 16.dp, vertical = 8.dp)
        ) {
            Checkbox(checked = isChecked, onCheckedChange = null)
            Spacer(modifier = Modifier.width(12.dp))
            ExerciseThumbnail(exercise, modifier = Modifier.padding(end = 12.dp), size = 48.dp, openOnClick = false)
            ExerciseSummary(exercise)
        }
    }
}

/** Escolha do substituto antes de excluir um exercício usado em treinos. */
@Composable
fun ReplaceExerciseScreen(
    exercise: Exercise,
    candidates: List<Exercise>,
    snackbarHostState: SnackbarHostState,
    onSelect: (Exercise) -> Unit,
    onDismiss: () -> Unit
) {
    ExerciseSearchList(
        title = "Escolher substituto",
        subtitle = "Ele entra no lugar de \"${exercise.nome}\" em todos os treinos, e o original é excluído.",
        exercises = remember(candidates) { candidates.alphabetical() },
        snackbarHostState = snackbarHostState,
        onDismiss = onDismiss,
        bottomBar = {
            SecondaryButton(text = "Cancelar", onClick = onDismiss, modifier = Modifier.weight(1f))
        }
    ) { candidate ->
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .clickable { onSelect(candidate) }
                .padding(horizontal = 16.dp, vertical = 8.dp)
        ) {
            ExerciseThumbnail(candidate, modifier = Modifier.padding(end = 12.dp), size = 48.dp, openOnClick = false)
            ExerciseSummary(candidate)
        }
    }
}

@Composable
private fun ExerciseSearchList(
    title: String,
    exercises: List<Exercise>,
    snackbarHostState: SnackbarHostState,
    onDismiss: () -> Unit,
    bottomBar: @Composable RowScope.() -> Unit,
    subtitle: String? = null,
    row: @Composable (Exercise) -> Unit
) {
    var search by rememberSaveable { mutableStateOf("") }
    var group by rememberSaveable { mutableStateOf<MuscleGroup?>(null) }
    val filtered = remember(exercises, search, group) { exercises.matching(search, group) }

    BackHandler(onBack = onDismiss)

    EditorScaffold(
        title = title,
        onClose = onDismiss,
        closeTestTag = "btn_close_picker",
        snackbarHostState = snackbarHostState,
        bottomBar = bottomBar
    ) { contentModifier ->
        Column(modifier = contentModifier) {
            if (subtitle != null) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 16.dp)
                )
            }
            SearchField(
                value = search,
                onValueChange = { search = it },
                placeholder = "Buscar exercício",
                modifier = Modifier
                    .padding(horizontal = 16.dp, vertical = 8.dp)
                    .testTag("input_search_picker")
            )
            MuscleFilterRow(selected = group, onSelect = { group = it })
            LazyColumn(contentPadding = PaddingValues(vertical = 8.dp)) {
                if (filtered.isEmpty()) {
                    item {
                        Text(
                            text = "Nenhum exercício encontrado.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)
                        )
                    }
                }
                items(filtered, key = { it.id }) { row(it) }
            }
        }
    }
}

@Composable
private fun ExerciseSummary(exercise: Exercise) {
    Column {
        Text(text = exercise.nome, style = MaterialTheme.typography.bodyLarge)
        Text(
            text = exercise.shortSummary(),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

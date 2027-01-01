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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.collectAsState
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
import com.example.data.ExerciseCatalog
import com.example.data.FitTreinoRepository
import com.example.model.Exercise
import com.example.model.MuscleGroup
import com.example.ui.FitTreinoViewModel
import com.example.ui.components.EditorScaffold
import com.example.ui.components.ExerciseThumbnail
import com.example.ui.components.PrimaryButton
import com.example.ui.components.SearchField
import com.example.ui.components.SecondaryButton
import com.example.util.alphabetical
import com.example.util.matching
import com.example.util.mostSimilarTo
import com.example.util.namesLookAlike
import com.example.util.normalizedForSearch
import com.example.util.plural

/** Escolha dos exercícios que compõem um treino. */
@Composable
fun ExercisePickerScreen(viewModel: FitTreinoViewModel, snackbarHostState: SnackbarHostState) {
    val allExercises by viewModel.repository.exercises.collectAsState()
    val refs by viewModel.editorWorkoutRefs.collectAsState()
    val selected by viewModel.pickerSelection.collectAsState()
    val created by viewModel.createdInPicker.collectAsState()
    val isCreating by viewModel.showExerciseEditor.collectAsState()

    // Ficam aqui para sobreviver à criação de um exercício; depois dela a busca recomeça limpa
    val search = rememberSaveable(created.size) { mutableStateOf("") }
    val group = rememberSaveable(created.size) { mutableStateOf<MuscleGroup?>(null) }

    if (isCreating) {
        ExerciseEditorScreen(viewModel = viewModel, snackbarHostState = snackbarHostState)
        return
    }

    ExerciseSearchList(
        title = "Escolher exercícios",
        // O recém-criado e o que já está no treino vêm primeiro, para não se perderem na lista
        exercises = remember(allExercises, refs, created) {
            val inWorkout = refs.map { it.exercicioId }.toSet()
            allExercises.alphabetical().sortedBy {
                when (it.id) {
                    in created -> 0
                    in inWorkout -> 1
                    else -> 2
                }
            }
        },
        snackbarHostState = snackbarHostState,
        onDismiss = { viewModel.dismissExercisePickerForWorkout() },
        search = search,
        group = group,
        aboveList = {
            val newName = search.value.trim().replaceFirstChar(Char::uppercase)
                .takeUnless { it.isEmpty() || viewModel.repository.isExerciseNameDuplicate(it) }
            SecondaryButton(
                text = if (newName == null) "Criar exercício" else "Criar \"$newName\"",
                icon = Icons.Default.Add,
                onClick = { viewModel.openCreateExercise(newName.orEmpty(), group.value) },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp)
                    .testTag("btn_create_in_picker")
            )
        },
        bottomBar = {
            PrimaryButton(
                text = "Usar ${plural(selected.size, "selecionado", "selecionados")}",
                onClick = { viewModel.setWorkoutExercises(selected) },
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
                .toggleable(value = isChecked, role = Role.Checkbox) { viewModel.setPickerSelected(exercise.id, it) }
                .testTag("pick_${exercise.id}")
                .padding(horizontal = 16.dp, vertical = 8.dp)
        ) {
            Checkbox(checked = isChecked, onCheckedChange = null)
            Spacer(modifier = Modifier.width(12.dp))
            ExerciseThumbnail(exercise, modifier = Modifier.padding(end = 12.dp), size = 48.dp, openOnClick = false)
            ExerciseSummary(exercise)
        }
    }
}

/** Escolha de um exercício para entrar no lugar de outro em todo o app. */
@Composable
fun ReplaceExerciseScreen(viewModel: FitTreinoViewModel, exercise: Exercise, snackbarHostState: SnackbarHostState) {
    val candidates = remember(exercise) { viewModel.repository.replacementsFor(exercise).mostSimilarTo(exercise) }
    val mustDelete = viewModel.exercisePendingDelete.collectAsState().value != null
    var chosen by remember { mutableStateOf<Exercise?>(null) }

    ExerciseSearchList(
        title = "Escolher substituto",
        subtitle = "Ele entra no lugar de \"${exercise.nome}\". Os de nome parecido vêm primeiro.",
        exercises = candidates,
        snackbarHostState = snackbarHostState,
        onDismiss = { viewModel.dismissReplaceExercise() },
        bottomBar = {
            SecondaryButton(text = "Cancelar", onClick = { viewModel.dismissReplaceExercise() }, modifier = Modifier.weight(1f))
        }
    ) { candidate ->
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .clickable { chosen = candidate }
                .padding(horizontal = 16.dp, vertical = 6.dp)
                .testTag("replacement_${candidate.id}")
        ) {
            ExerciseThumbnail(candidate, modifier = Modifier.padding(end = 12.dp), size = 48.dp, openOnClick = false)
            ExerciseSummary(candidate)
        }
    }

    chosen?.let { new ->
        ConfirmReplaceDialog(
            old = exercise,
            new = new,
            usage = remember(exercise) { viewModel.repository.usageOf(exercise) },
            // Dois exercícios com o mesmo nome confundiriam, então o antigo sai
            mustDelete = mustDelete || new.nome.normalizedForSearch() == exercise.nome.normalizedForSearch(),
            onConfirm = { same, delete -> viewModel.confirmReplaceExercise(new, same, delete) },
            onDismiss = { chosen = null }
        )
    }
}

@Composable
private fun ConfirmReplaceDialog(
    old: Exercise,
    new: Exercise,
    usage: FitTreinoRepository.ExerciseUsage,
    mustDelete: Boolean,
    onConfirm: (sameMovement: Boolean, deleteOld: Boolean) -> Unit,
    onDismiss: () -> Unit
) {
    // Juntar históricos de movimentos diferentes não tem volta, então na dúvida fica desmarcado
    val alike = remember(old, new) { namesLookAlike(old.nome, new.nome) }
    var sameMovement by rememberSaveable { mutableStateOf(alike) }
    // Um exercício criado pela pessoa fica sem uso depois da troca; os da biblioteca podem servir de novo
    var deleteOld by rememberSaveable { mutableStateOf(mustDelete || !ExerciseCatalog.isLibraryId(old.id)) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Substituir exercício?", style = MaterialTheme.typography.titleLarge) },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                Text("Sai \"${old.nome}\" e entra \"${new.nome}\", com as mesmas séries, repetições e intervalo.")
                Text(
                    text = "Usado em ${plural(usage.workouts, "treino", "treinos")}, " +
                        "${plural(usage.sessions, "registro do histórico", "registros do histórico")} e " +
                        "${plural(usage.visits, "visita", "visitas")}.",
                    modifier = Modifier.padding(top = 6.dp)
                )
                CheckRow(
                    checked = sameMovement,
                    onChange = { sameMovement = it },
                    title = "É o mesmo exercício",
                    detail = "Leva junto o peso, o histórico, a evolução e as visitas. " +
                        if (alike) "Desmarque se for um exercício diferente." else "Os nomes são diferentes: marque só se for o mesmo movimento.",
                    modifier = Modifier.testTag("check_same_movement")
                )
                if (!mustDelete) {
                    CheckRow(
                        checked = deleteOld,
                        onChange = { deleteOld = it },
                        title = "Excluir o antigo da biblioteca",
                        modifier = Modifier.testTag("check_delete_old")
                    )
                } else {
                    Text("O antigo será excluído da biblioteca.", modifier = Modifier.padding(top = 6.dp))
                }
                Text("Não pode ser desfeito.", modifier = Modifier.padding(top = 6.dp))
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onConfirm(sameMovement, mustDelete || deleteOld) },
                modifier = Modifier.testTag("btn_confirm_replace")
            ) { Text("Substituir") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancelar") } }
    )
}

@Composable
private fun CheckRow(
    checked: Boolean,
    onChange: (Boolean) -> Unit,
    title: String,
    modifier: Modifier = Modifier,
    detail: String? = null
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .fillMaxWidth()
            .toggleable(value = checked, role = Role.Checkbox, onValueChange = onChange)
            .padding(vertical = 8.dp)
    ) {
        Checkbox(checked = checked, onCheckedChange = null)
        Column(modifier = Modifier.padding(start = 12.dp)) {
            Text(title, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurface)
            if (detail != null) Text(detail, style = MaterialTheme.typography.bodySmall)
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
    search: MutableState<String> = rememberSaveable { mutableStateOf("") },
    group: MutableState<MuscleGroup?> = rememberSaveable { mutableStateOf(null) },
    aboveList: @Composable () -> Unit = {},
    row: @Composable (Exercise) -> Unit
) {
    val filtered = remember(exercises, search.value, group.value) { exercises.matching(search.value, group.value) }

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
                value = search.value,
                onValueChange = { search.value = it },
                placeholder = "Buscar exercício",
                modifier = Modifier
                    .padding(horizontal = 16.dp, vertical = 8.dp)
                    .testTag("input_search_picker")
            )
            MuscleFilterRow(selected = group.value, onSelect = { group.value = it })
            aboveList()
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

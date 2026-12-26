package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.model.Exercise
import com.example.model.MuscleGroup
import com.example.ui.FitTreinoViewModel
import com.example.ui.components.EditorScaffold
import com.example.ui.components.PrimaryButton
import com.example.util.Limits
import com.example.util.formatCarga
import com.example.util.parseCarga
import java.util.UUID

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExerciseEditorScreen(
    viewModel: FitTreinoViewModel,
    snackbarHostState: SnackbarHostState
) {
    // Fixa o exercício original: o ViewModel o limpa ao fechar a tela
    val editing by viewModel.exerciseEditing.collectAsState()
    val initial = remember { editing }

    var nome by rememberSaveable { mutableStateOf(initial?.nome.orEmpty()) }
    var grupo by rememberSaveable { mutableStateOf(initial?.grupoMuscular ?: MuscleGroup.PEITO) }
    var series by rememberSaveable { mutableStateOf((initial?.series ?: 3).toString()) }
    var reps by rememberSaveable { mutableStateOf(initial?.repeticoes ?: "10-12") }
    var carga by rememberSaveable { mutableStateOf(initial?.carga?.formatCarga().orEmpty()) }
    var descanso by rememberSaveable { mutableStateOf((initial?.descansoSegundos ?: 60).toString()) }
    var observacoes by rememberSaveable { mutableStateOf(initial?.observacoes.orEmpty()) }

    var groupExpanded by remember { mutableStateOf(false) }
    var nameError by rememberSaveable { mutableStateOf<String?>(null) }

    fun save() {
        val cleanName = nome.trim()
        nameError = when {
            cleanName.isEmpty() -> "Digite um nome."
            viewModel.repository.isExerciseNameDuplicate(cleanName, initial?.id) -> "Já existe um exercício com este nome."
            else -> null
        }
        if (nameError != null) return

        viewModel.saveExercise(
            Exercise(
                id = initial?.id ?: UUID.randomUUID().toString(),
                nome = cleanName,
                grupoMuscular = grupo,
                series = (series.toIntOrNull() ?: 3).coerceIn(Limits.SERIES),
                repeticoes = reps.trim().ifEmpty { "10" },
                carga = parseCarga(carga),
                descansoSegundos = (descanso.toIntOrNull() ?: 60).coerceIn(Limits.DESCANSO_SEGUNDOS),
                observacoes = observacoes.trim()
            )
        )
    }

    BackHandler { viewModel.dismissExerciseEditor() }

    EditorScaffold(
        title = if (initial == null) "Novo exercício" else "Editar exercício",
        onClose = { viewModel.dismissExerciseEditor() },
        closeTestTag = "btn_cancel_exercise",
        snackbarHostState = snackbarHostState,
        bottomBar = {
            PrimaryButton(
                text = "Salvar exercício",
                onClick = { save() },
                modifier = Modifier
                    .weight(1f)
                    .testTag("btn_save_exercise")
            )
        }
    ) { contentModifier ->
        Column(
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = contentModifier
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 8.dp)
        ) {
            OutlinedTextField(
                value = nome,
                onValueChange = {
                    nome = it
                    nameError = null
                },
                label = { Text("Nome") },
                singleLine = true,
                isError = nameError != null,
                supportingText = nameError?.let { message -> { Text(message) } },
                shape = MaterialTheme.shapes.medium,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("input_exercise_name")
            )

            ExposedDropdownMenuBox(
                expanded = groupExpanded,
                onExpandedChange = { groupExpanded = it }
            ) {
                OutlinedTextField(
                    value = grupo.displayName,
                    onValueChange = {},
                    readOnly = true,
                    label = { Text("Grupo muscular") },
                    trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = groupExpanded) },
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier
                        .fillMaxWidth()
                        .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                        .testTag("dropdown_muscle_group")
                )
                ExposedDropdownMenu(
                    expanded = groupExpanded,
                    onDismissRequest = { groupExpanded = false }
                ) {
                    MuscleGroup.entries.forEach { group ->
                        DropdownMenuItem(
                            text = { Text(group.displayName) },
                            onClick = {
                                grupo = group
                                groupExpanded = false
                            }
                        )
                    }
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                ShortField(series, { text -> series = text.filter { it.isDigit() }.take(2) }, "Séries", KeyboardType.Number, "input_exercise_sets", Modifier.weight(1f))
                ShortField(reps, { reps = it }, "Repetições", KeyboardType.Text, "input_exercise_reps", Modifier.weight(1f))
            }
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                ShortField(carga, { carga = it }, "Carga (kg)", KeyboardType.Decimal, "input_exercise_weight", Modifier.weight(1f))
                ShortField(descanso, { text -> descanso = text.filter { it.isDigit() }.take(4) }, "Descanso (s)", KeyboardType.Number, "input_exercise_rest", Modifier.weight(1f))
            }

            OutlinedTextField(
                value = observacoes,
                onValueChange = { observacoes = it },
                label = { Text("Observações (opcional)") },
                minLines = 3,
                maxLines = 6,
                shape = MaterialTheme.shapes.medium,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("input_exercise_notes")
            )
        }
    }
}

@Composable
private fun ShortField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    keyboardType: KeyboardType,
    testTag: String,
    modifier: Modifier = Modifier
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label) },
        keyboardOptions = KeyboardOptions(keyboardType = keyboardType),
        singleLine = true,
        shape = MaterialTheme.shapes.medium,
        modifier = modifier.testTag(testTag)
    )
}

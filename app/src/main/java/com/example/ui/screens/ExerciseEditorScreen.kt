package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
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
import androidx.compose.ui.unit.dp
import com.example.model.Exercise
import com.example.model.MuscleGroup
import com.example.ui.FitTreinoViewModel
import com.example.ui.components.EditorScaffold
import com.example.ui.components.ExerciseFigure
import com.example.ui.components.PrimaryButton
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
    val start by viewModel.newExerciseStart.collectAsState()

    var nome by rememberSaveable { mutableStateOf(initial?.nome ?: start.first) }
    var grupo by rememberSaveable { mutableStateOf(initial?.grupoMuscular ?: start.second ?: MuscleGroup.PEITO) }
    var maquina by rememberSaveable { mutableStateOf(initial?.maquina.orEmpty()) }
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
                maquina = maquina.trim(),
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
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = contentModifier
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp)
        ) {
            // Só os exercícios da biblioteca têm desenho
            if (initial != null) ExerciseFigure(initial, background = MaterialTheme.colorScheme.background)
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
                    label = { Text("Grupo") },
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

            OutlinedTextField(
                value = maquina,
                onValueChange = { maquina = it },
                label = { Text("Máquina ou equipamento") },
                singleLine = true,
                shape = MaterialTheme.shapes.medium,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("input_exercise_machine")
            )

            OutlinedTextField(
                value = observacoes,
                onValueChange = { observacoes = it },
                label = { Text("Como fazer") },
                minLines = 4,
                maxLines = 10,
                shape = MaterialTheme.shapes.medium,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("input_exercise_notes")
            )
            Text(
                text = "Séries, repetições, peso e intervalo são definidos ao montar cada treino.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

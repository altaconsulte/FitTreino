package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.model.Visit
import com.example.ui.FitTreinoViewModel
import com.example.ui.components.Metric
import com.example.ui.theme.cardBorder
import com.example.util.formatDate
import com.example.util.knownReferences
import com.example.util.label
import com.example.util.normalizedForSearch
import com.example.util.visitsSummary

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun StudentsScaffold(
    title: String,
    onBack: () -> Unit,
    snackbarHostState: SnackbarHostState,
    content: LazyListScope.() -> Unit
) {
    BackHandler(onBack = onBack)
    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = { Text(title, style = MaterialTheme.typography.titleLarge, maxLines = 1) },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("btn_close_students")) {
                        Icon(imageVector = Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Voltar")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
                expandedHeight = 52.dp
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) },
        modifier = Modifier.fillMaxSize()
    ) { innerPadding ->
        LazyColumn(
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .testTag("students_list"),
            content = content
        )
    }
}

private fun List<Visit>.of(reference: String): List<Visit> {
    val key = reference.normalizedForSearch()
    return filter { visit -> visit.referencias.any { it.normalizedForSearch() == key } }
}

/** Todas as referências usadas nas visitas, que para o personal são os alunos. */
@Composable
fun StudentsScreen(viewModel: FitTreinoViewModel, snackbarHostState: SnackbarHostState) {
    val visits by viewModel.repository.visits.collectAsState()
    val groups = remember(visits) { knownReferences(visits).map { it to visits.of(it) } }

    StudentsScaffold("Alunos", { viewModel.closeStudents() }, snackbarHostState) {
        item(key = "ajuda") {
            Text(
                text = if (groups.isEmpty()) {
                    "Os alunos aparecem aqui quando você informa a referência de uma visita. Para receber o treino que um " +
                        "aluno fez, use Compartilhar > Receber."
                } else {
                    "Cada referência das visitas tem uma página com as visitas, os treinos recebidos e a evolução."
                },
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(vertical = 4.dp)
            )
        }
        items(groups, key = { "aluno-${it.first}" }) { (reference, own) ->
            Surface(
                onClick = { viewModel.openStudent(reference) },
                shape = MaterialTheme.shapes.large,
                color = MaterialTheme.colorScheme.surface,
                border = cardBorder(),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("student_$reference")
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(text = reference, style = MaterialTheme.typography.titleMedium)
                        Text(
                            text = "${visitsSummary(own)} · última em ${formatDate(own.first().data)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Icon(
                        Icons.AutoMirrored.Filled.KeyboardArrowRight,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

private enum class StudentView(val label: String) {
    VISITAS("Visitas"),
    EVOLUCAO("Evolução")
}

@Composable
fun StudentScreen(viewModel: FitTreinoViewModel, reference: String, snackbarHostState: SnackbarHostState) {
    val visits by viewModel.repository.visits.collectAsState()
    val exercises by viewModel.repository.exercises.collectAsState()
    val own = remember(visits, reference) { visits.of(reference) }
    val received = remember(own) { own.mapNotNull { it.treino } }
    val evolution = rememberExerciseEvolution(received, exercises)
    var view by rememberSaveable { mutableStateOf(StudentView.VISITAS) }

    StudentsScaffold(reference, { viewModel.closeStudents() }, snackbarHostState) {
        item(key = "resumo") {
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.padding(vertical = 4.dp)
            ) {
                Metric("Visitas", "${own.size}", Modifier.weight(1f))
                Metric("Treinos", "${received.size}", Modifier.weight(1f))
                Metric("Última visita", own.firstOrNull()?.let { formatDate(it.data) } ?: "–", Modifier.weight(1.5f))
            }
        }
        item(key = "visao") {
            TabRow(selectedTabIndex = view.ordinal, containerColor = MaterialTheme.colorScheme.background) {
                StudentView.entries.forEach { option ->
                    Tab(
                        selected = option == view,
                        onClick = { view = option },
                        text = { Text(option.label) },
                        modifier = Modifier.testTag("tab_student_${option.name.lowercase()}")
                    )
                }
            }
        }
        if (view == StudentView.EVOLUCAO) {
            if (received.isEmpty()) {
                item(key = "vazio") {
                    Text(
                        text = "A evolução aparece quando você recebe os treinos deste aluno. Peça que ele abra Histórico, " +
                            "toque em Enviar ao personal e cole a mensagem em Compartilhar > Receber.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 32.dp)
                    )
                }
            } else {
                exerciseEvolutionItems(evolution)
            }
            return@StudentsScaffold
        }
        items(own, key = { "visita-${it.id}" }) { visit -> VisitItem(viewModel, visit) }
    }
}

package com.example

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.ui.BottomTab
import com.example.ui.FitTreinoViewModel
import com.example.ui.components.FitBottomBar
import com.example.ui.components.FitTopAppBar
import com.example.ui.components.SettingsBackupDialog
import com.example.ui.icons.AppIcons
import com.example.ui.screens.ActiveWorkoutScreen
import com.example.ui.screens.ExerciseEditorScreen
import com.example.ui.screens.ExercisesScreen
import com.example.ui.screens.ProgressScreen
import com.example.ui.screens.ReplaceExerciseScreen
import com.example.ui.screens.ShareScreen
import com.example.ui.screens.VisitEditorScreen
import com.example.ui.screens.VisitsScreen
import com.example.ui.screens.WorkoutEditorScreen
import com.example.ui.screens.WorkoutViewScreen
import com.example.ui.screens.WorkoutsScreen
import com.example.ui.theme.FitTreinoTheme
import com.example.ui.theme.isDark
import com.example.ui.theme.isNarrow
import kotlinx.coroutines.flow.collectLatest

class MainActivity : ComponentActivity() {

    private val viewModel: FitTreinoViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val themeMode by viewModel.themeMode.collectAsState()
            val darkTheme = themeMode.isDark()

            // Os ícones da barra de status seguem o tema do app, que pode diferir do sistema
            DisposableEffect(darkTheme) {
                val style = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT) { darkTheme }
                enableEdgeToEdge(statusBarStyle = style, navigationBarStyle = style)
                onDispose {}
            }

            FitTreinoTheme(darkTheme = darkTheme) {
                FitTreinoApp(viewModel = viewModel)
            }
        }
    }
}

@Composable
fun FitTreinoApp(viewModel: FitTreinoViewModel) {
    val currentTab by viewModel.currentTab.collectAsState()
    val viewingWorkout by viewModel.viewingWorkout.collectAsState()
    val showSettings by viewModel.showSettingsDialog.collectAsState()
    val showWorkoutEditor by viewModel.showWorkoutEditor.collectAsState()
    val showExerciseEditor by viewModel.showExerciseEditor.collectAsState()

    val showVisitEditor by viewModel.showVisitEditor.collectAsState()
    val showActiveWorkout by viewModel.showActiveWorkout.collectAsState()
    val activeWorkout by viewModel.repository.activeWorkout.collectAsState()
    val showProgress by viewModel.showProgress.collectAsState()
    val showReplacePicker by viewModel.showReplaceExercisePicker.collectAsState()
    val pendingDelete by viewModel.exercisePendingDelete.collectAsState()
    val exercises by viewModel.repository.exercises.collectAsState()

    val snackbarHostState = remember { SnackbarHostState() }
    val tabStateHolder = rememberSaveableStateHolder()

    // collectLatest: um aviso novo substitui o anterior em vez de entrar na fila
    LaunchedEffect(viewModel) {
        viewModel.userFeedback.collectLatest { message ->
            snackbarHostState.showSnackbar(message)
        }
    }

    val workoutInView = viewingWorkout
    val exerciseToReplace = pendingDelete.takeIf { showReplacePicker }
    when {
        workoutInView != null -> WorkoutViewScreen(
            workout = workoutInView,
            exercises = exercises,
            onClose = { viewModel.closeWorkoutView() }
        )

        showActiveWorkout && activeWorkout != null -> activeWorkout?.let { ActiveWorkoutScreen(viewModel, it) }

        showWorkoutEditor -> WorkoutEditorScreen(
            viewModel = viewModel,
            snackbarHostState = snackbarHostState
        )

        showExerciseEditor -> ExerciseEditorScreen(
            viewModel = viewModel,
            snackbarHostState = snackbarHostState
        )

        showVisitEditor -> VisitEditorScreen(
            viewModel = viewModel,
            snackbarHostState = snackbarHostState
        )

        showProgress -> ProgressScreen(viewModel = viewModel, snackbarHostState = snackbarHostState)

        exerciseToReplace != null -> ReplaceExerciseScreen(
            exercise = exerciseToReplace,
            candidates = exercises.filter { it.id != exerciseToReplace.id },
            snackbarHostState = snackbarHostState,
            onSelect = { viewModel.confirmReplaceAndProceedDelete(it.id) },
            onDismiss = { viewModel.cancelDeleteExercise() }
        )

        else -> Scaffold(
            containerColor = MaterialTheme.colorScheme.background,
            topBar = {
                FitTopAppBar(
                    currentTitle = currentTab.title,
                    onOpenSettings = { viewModel.openSettings() },
                    screenActions = {
                        when (currentTab) {
                            BottomTab.EXERCICIOS -> AddAction("Criar exercício", "fab_add_exercise") { viewModel.openCreateExercise() }
                            BottomTab.TREINOS -> {
                                AddAction("Criar treino", "fab_add_workout") { viewModel.openCreateWorkout() }
                                TextButton(onClick = { viewModel.openProgress() }, modifier = Modifier.testTag("btn_open_progress")) {
                                    if (!isNarrow()) {
                                        Icon(
                                            AppIcons.ShowChart,
                                            contentDescription = null,
                                            modifier = Modifier.padding(end = 6.dp).size(20.dp)
                                        )
                                    }
                                    Text("Histórico", maxLines = 1, softWrap = false)
                                }
                            }
                            BottomTab.VISITAS -> AddAction("Registrar visita", "fab_add_visit") { viewModel.openCreateVisit() }
                            BottomTab.COMPARTILHAR -> Unit
                        }
                    }
                )
            },
            bottomBar = {
                FitBottomBar(
                    currentTab = currentTab,
                    onTabSelected = { viewModel.setTab(it) }
                )
            },
            snackbarHost = { SnackbarHost(snackbarHostState) },
            modifier = Modifier.fillMaxSize()
        ) { innerPadding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                // Preserva a rolagem de cada aba ao trocar de tela
                tabStateHolder.SaveableStateProvider(currentTab.name) {
                    when (currentTab) {
                        BottomTab.EXERCICIOS -> ExercisesScreen(viewModel = viewModel)
                        BottomTab.TREINOS -> WorkoutsScreen(viewModel = viewModel)
                        BottomTab.VISITAS -> VisitsScreen(viewModel = viewModel)
                        BottomTab.COMPARTILHAR -> ShareScreen(viewModel = viewModel)
                    }
                }
            }
        }
    }

    if (showSettings) {
        SettingsBackupDialog(
            viewModel = viewModel,
            onDismiss = { viewModel.dismissSettings() }
        )
    }
}

@Composable
private fun AddAction(description: String, testTag: String, onClick: () -> Unit) {
    IconButton(onClick = onClick, modifier = Modifier.testTag(testTag)) {
        Icon(Icons.Default.Add, contentDescription = description)
    }
}

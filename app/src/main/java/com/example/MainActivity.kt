package com.example

import android.content.Intent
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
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
import com.example.ui.components.PrimaryButton
import com.example.ui.components.SettingsBackupDialog
import com.example.ui.screens.ActiveWorkoutScreen
import com.example.ui.screens.ExerciseEditorScreen
import com.example.ui.screens.ExercisesScreen
import com.example.ui.screens.ProgressScreen
import com.example.ui.screens.ReplaceExerciseScreen
import com.example.ui.screens.BodyEditorScreen
import com.example.ui.screens.SessionEditorScreen
import com.example.ui.screens.StudentScreen
import com.example.ui.screens.StudentsScreen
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

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        openLink(intent)
    }

    /** Link do QR Code, aberto pela câmera do celular. */
    private fun openLink(intent: Intent) {
        val fromHistory = intent.flags and Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY != 0
        if (intent.action == Intent.ACTION_VIEW && !fromHistory) intent.dataString?.let(viewModel::openReceivedLink)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        // Na rotação o mesmo link voltaria a abrir
        if (savedInstanceState == null) openLink(intent)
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

private const val PROGRESS_STATE = "progress"
private const val STUDENTS_STATE = "students"
private const val STUDENT_STATE = "student"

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
    val showStudents by viewModel.showStudents.collectAsState()
    val studentInView by viewModel.studentInView.collectAsState()
    val sessionDraft by viewModel.sessionDraft.collectAsState()
    val showBodyEditor by viewModel.showBodyEditor.collectAsState()
    val exerciseToReplace by viewModel.exerciseToReplace.collectAsState()
    val exercises by viewModel.repository.exercises.collectAsState()

    val snackbarHostState = remember { SnackbarHostState() }
    val tabStateHolder = rememberSaveableStateHolder()

    // collectLatest: um aviso novo substitui o anterior em vez de entrar na fila
    LaunchedEffect(viewModel) {
        viewModel.userFeedback.collectLatest { feedback ->
            val result = snackbarHostState.showSnackbar(
                message = feedback.message,
                actionLabel = if (feedback.onUndo != null) "Desfazer" else null,
                duration = if (feedback.onUndo != null) SnackbarDuration.Long else SnackbarDuration.Short
            )
            if (result == SnackbarResult.ActionPerformed) feedback.onUndo?.invoke()
        }
    }

    // Ao voltar de uma edição, a tela continua na mesma aba e posição; só ao fechá-la recomeça do início
    LaunchedEffect(showProgress) { if (!showProgress) tabStateHolder.removeState(PROGRESS_STATE) }
    LaunchedEffect(showStudents) { if (!showStudents) tabStateHolder.removeState(STUDENTS_STATE) }
    LaunchedEffect(studentInView) { if (studentInView == null) tabStateHolder.removeState(STUDENT_STATE) }

    val student = studentInView
    val workoutInView = viewingWorkout
    val replacing = exerciseToReplace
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

        sessionDraft != null -> sessionDraft?.let { SessionEditorScreen(viewModel, it, snackbarHostState) }

        showBodyEditor -> BodyEditorScreen(viewModel = viewModel, snackbarHostState = snackbarHostState)

        showProgress -> tabStateHolder.SaveableStateProvider(PROGRESS_STATE) {
            ProgressScreen(viewModel = viewModel, snackbarHostState = snackbarHostState)
        }

        replacing != null -> ReplaceExerciseScreen(viewModel = viewModel, exercise = replacing, snackbarHostState = snackbarHostState)

        showStudents -> tabStateHolder.SaveableStateProvider(student?.let { STUDENT_STATE } ?: STUDENTS_STATE) {
            if (student != null) {
                StudentScreen(viewModel, student, snackbarHostState)
            } else {
                StudentsScreen(viewModel, snackbarHostState)
            }
        }

        else -> Scaffold(
            containerColor = MaterialTheme.colorScheme.background,
            topBar = {
                FitTopAppBar(
                    currentTitle = currentTab.title,
                    onOpenSettings = { viewModel.openSettings() },
                    screenActions = {
                        if (currentTab == BottomTab.EXERCICIOS) {
                            PrimaryButton(
                                text = if (isNarrow()) "Criar" else "Criar exercício",
                                icon = Icons.Default.Add,
                                onClick = { viewModel.openCreateExercise() },
                                modifier = Modifier.padding(vertical = 4.dp).testTag("fab_add_exercise")
                            )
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

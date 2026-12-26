package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import com.example.ui.ActiveWorkoutSession
import com.example.ui.BottomTab
import com.example.ui.FitTreinoViewModel
import com.example.ui.components.FitBottomBar
import com.example.ui.components.FitTopAppBar
import com.example.ui.components.SettingsBackupDialog
import com.example.ui.screens.ActiveWorkoutPlayerScreen
import com.example.ui.screens.ExercisesScreen
import com.example.ui.screens.ShareScreen
import com.example.ui.screens.WorkoutsScreen
import com.example.ui.theme.FitTreinoTheme

class MainActivity : ComponentActivity() {

    private val viewModel: FitTreinoViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val themeMode by viewModel.themeMode.collectAsState()
            FitTreinoTheme(themeMode = themeMode) {
                FitTreinoApp(viewModel = viewModel)
            }
        }
    }
}

@Composable
fun FitTreinoApp(viewModel: FitTreinoViewModel) {
    val currentTab by viewModel.currentTab.collectAsState()
    val activeSession by viewModel.activeSession.collectAsState()
    val showSettings by viewModel.showSettingsDialog.collectAsState()

    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(viewModel) {
        viewModel.userFeedback.collect { message ->
            snackbarHostState.showSnackbar(message)
        }
    }

    if (activeSession != null) {
        // Active Workout Player Mode ("Executar Treino")
        ActiveWorkoutPlayerScreen(
            session = activeSession!!,
            viewModel = viewModel
        )
    } else {
        // Standard Tabbed Navigation Shell
        Scaffold(
            topBar = {
                FitTopAppBar(
                    currentTitle = currentTab.title,
                    onOpenSettings = { viewModel.openSettings() }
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
                when (currentTab) {
                    BottomTab.EXERCICIOS -> ExercisesScreen(viewModel = viewModel)
                    BottomTab.TREINOS -> WorkoutsScreen(viewModel = viewModel)
                    BottomTab.COMPARTILHAR -> ShareScreen(viewModel = viewModel)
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

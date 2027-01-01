package com.example.ui.components

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.ui.FitTreinoViewModel
import com.example.ui.theme.ThemeMode
import com.example.util.formatDate

private val ThemeMode.label: String
    get() = when (this) {
        ThemeMode.SYSTEM -> "Igual ao sistema"
        ThemeMode.LIGHT -> "Claro"
        ThemeMode.DARK -> "Escuro"
    }

const val BACKUP_FILE_NAME = "fittreino-backup.json"

@Composable
fun SettingsBackupDialog(
    viewModel: FitTreinoViewModel,
    onDismiss: () -> Unit
) {
    val currentThemeMode by viewModel.themeMode.collectAsState()
    val lastBackup by viewModel.lastBackup.collectAsState()
    var showResetConfirm by remember { mutableStateOf(false) }

    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) viewModel.importBackupFile(uri)
    }
    val exportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) viewModel.exportBackupFile(uri)
    }

    if (showResetConfirm) {
        ConfirmDialog(
            title = "Restaurar o padrão?",
            message = "Todos os seus exercícios e treinos serão apagados e substituídos pela lista inicial. " +
                "As visitas e os treinos concluídos são mantidos. " +
                "Exporte um backup antes se quiser guardá-los.",
            confirmLabel = "Apagar e restaurar",
            onConfirm = { viewModel.resetToDefaults() },
            onDismiss = { showResetConfirm = false }
        )
        return
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Configurações", style = MaterialTheme.typography.titleLarge) },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
            ) {
                SectionTitle("Aparência")
                ThemeMode.entries.forEach { mode ->
                    RadioRow(
                        label = mode.label,
                        selected = currentThemeMode == mode,
                        onSelect = { viewModel.setThemeMode(mode) }
                    )
                }

                SectionTitle("Backup", modifier = Modifier.padding(top = 16.dp))
                Text(
                    text = "Um arquivo com todos os seus exercícios, treinos, cargas, visitas e medidas. Último backup: " +
                        (lastBackup?.let(::formatDate) ?: "nenhum neste celular") + ".",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 12.dp)
                ) {
                    SecondaryButton(
                        text = "Exportar",
                        onClick = { exportLauncher.launch(BACKUP_FILE_NAME) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("btn_export_backup")
                    )
                    SecondaryButton(
                        text = "Importar",
                        onClick = { importLauncher.launch("*/*") },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("btn_import_backup")
                    )
                }

                TextButton(
                    onClick = { showResetConfirm = true },
                    colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("btn_reset_defaults")
                ) {
                    Text("Restaurar lista padrão")
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Fechar") }
        }
    )
}

@Composable
private fun SectionTitle(text: String, modifier: Modifier = Modifier) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.onSurface,
        modifier = modifier
    )
}

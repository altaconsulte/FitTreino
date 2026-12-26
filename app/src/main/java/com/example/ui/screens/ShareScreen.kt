package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.FitnessCenter
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.QrCode
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.SecondaryTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.example.data.ConflictAction
import com.example.data.JsonSerialization
import com.example.model.Exercise
import com.example.model.Workout
import com.example.model.WorkoutSharePackage
import com.example.ui.FitTreinoViewModel
import java.io.BufferedReader
import java.io.InputStreamReader

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ShareScreen(
    viewModel: FitTreinoViewModel,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var selectedSubTab by remember { mutableIntStateOf(0) } // 0: Compartilhar, 1: Receber

    val workouts by viewModel.repository.workouts.collectAsState()
    val activeShareWorkout by viewModel.workoutToShare.collectAsState()
    val sharePackage by viewModel.sharePackage.collectAsState()
    val qrBitmap by viewModel.qrCodeBitmap.collectAsState()
    val showQrDialog by viewModel.showQrDialog.collectAsState()

    // Import states
    val candidatePackage by viewModel.importCandidate.collectAsState()
    val conflicts by viewModel.importConflicts.collectAsState()
    val resolutions by viewModel.conflictResolutions.collectAsState()
    val showImportPreview by viewModel.showImportPreview.collectAsState()
    val showConflictDialog by viewModel.showConflictResolutionDialog.collectAsState()

    Column(modifier = modifier.fillMaxSize()) {
        SecondaryTabRow(
            selectedTabIndex = selectedSubTab,
            containerColor = MaterialTheme.colorScheme.surface
        ) {
            Tab(
                selected = selectedSubTab == 0,
                onClick = { selectedSubTab = 0 },
                text = { Text("Compartilhar Treino", fontWeight = FontWeight.Bold) },
                icon = { Icon(imageVector = Icons.Default.Share, contentDescription = null) },
                modifier = Modifier.testTag("subtab_export")
            )
            Tab(
                selected = selectedSubTab == 1,
                onClick = { selectedSubTab = 1 },
                text = { Text("Receber Treino", fontWeight = FontWeight.Bold) },
                icon = { Icon(imageVector = Icons.Default.Download, contentDescription = null) },
                modifier = Modifier.testTag("subtab_import")
            )
        }

        if (selectedSubTab == 0) {
            ShareWorkoutTab(
                workouts = workouts,
                selectedWorkout = activeShareWorkout,
                sharePackage = sharePackage,
                qrBitmap = qrBitmap,
                onSelectWorkout = { viewModel.prepareShareWorkout(it) },
                onShowQr = { viewModel.openQrCodeDialog() },
                onCopyCode = { pkg ->
                    val base64 = JsonSerialization.sharePackageToBase64(pkg)
                    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                    clipboard.setPrimaryClip(ClipData.newPlainText("FitTreino Workout", base64))
                    viewModel.postFeedback("Código Base64 copiado para a área de transferência!")
                },
                onShareIntent = { pkg ->
                    val base64 = JsonSerialization.sharePackageToBase64(pkg)
                    val shareText = "🏋️ Treino FitTreino: *${pkg.treino.nome}*\n" +
                        (if (pkg.treino.descricao.isNotBlank()) "${pkg.treino.descricao}\n" else "") +
                        "Exercícios inclusos: ${pkg.exercicios.size}\n\n" +
                        "Copie o código abaixo e importe no seu app FitTreino:\n\n" +
                        base64

                    val sendIntent = Intent().apply {
                        action = Intent.ACTION_SEND
                        putExtra(Intent.EXTRA_TEXT, shareText)
                        type = "text/plain"
                    }
                    val shareIntent = Intent.createChooser(sendIntent, "Compartilhar treino via:")
                    context.startActivity(shareIntent)
                },
                onExportJson = { pkg ->
                    val json = JsonSerialization.sharePackageToJson(pkg)
                    val sendIntent = Intent().apply {
                        action = Intent.ACTION_SEND
                        putExtra(Intent.EXTRA_TEXT, json)
                        type = "application/json"
                    }
                    val shareIntent = Intent.createChooser(sendIntent, "Salvar/Enviar arquivo JSON:")
                    context.startActivity(shareIntent)
                }
            )
        } else {
            ReceiveWorkoutTab(
                onAnalyzeCode = { viewModel.analyzeImportPayload(it) }
            )
        }
    }

    // QR Code Viewer Dialog
    if (showQrDialog && qrBitmap != null) {
        Dialog(onDismissRequest = { viewModel.dismissQrCodeDialog() }) {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surface,
                modifier = Modifier.padding(16.dp)
            ) {
                Column(
                    modifier = Modifier.padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = "QR Code do Treino",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = activeShareWorkout?.nome ?: "",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(16.dp))

                    Image(
                        bitmap = qrBitmap!!.asImageBitmap(),
                        contentDescription = "QR Code do Treino",
                        modifier = Modifier
                            .size(240.dp)
                            .background(androidx.compose.ui.graphics.Color.White, RoundedCornerShape(12.dp))
                            .padding(8.dp)
                    )

                    Spacer(modifier = Modifier.height(16.dp))
                    Text(
                        text = "Outro usuário pode apontar a câmera ou escanear este QR Code para importar o treino com todos os exercícios.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(16.dp))
                    Button(
                        onClick = { viewModel.dismissQrCodeDialog() },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Fechar")
                    }
                }
            }
        }
    }

    // Import Preview Dialog
    if (showImportPreview && candidatePackage != null) {
        val pkg = candidatePackage!!
        AlertDialog(
            onDismissRequest = { viewModel.dismissImportPreview() },
            title = {
                Text("Prévia da Importação", fontWeight = FontWeight.Bold)
            },
            text = {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = "Treino: \"${pkg.treino.nome}\"",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    if (pkg.treino.descricao.isNotBlank()) {
                        Text(
                            text = pkg.treino.descricao,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = "Exercícios inclusos no pacote (${pkg.exercicios.size}):",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.height(6.dp))

                    LazyColumn(modifier = Modifier.height(160.dp)) {
                        items(pkg.exercicios, key = { it.id }) { ex ->
                            val hasConflict = conflicts.any { it.incoming.nome.equals(ex.nome, ignoreCase = true) }
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = if (hasConflict)
                                    MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.4f)
                                else
                                    MaterialTheme.colorScheme.surfaceVariant,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 3.dp)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = ex.nome,
                                            fontWeight = FontWeight.SemiBold,
                                            style = MaterialTheme.typography.bodySmall
                                        )
                                        Text(
                                            text = "${ex.grupoMuscular.displayName} • ${ex.series}x ${ex.repeticoes}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    if (hasConflict) {
                                        Text(
                                            text = "Nome já existe",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.error
                                        )
                                    }
                                }
                            }
                        }
                    }

                    if (conflicts.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(10.dp))
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.3f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Warning,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.error,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "${conflicts.size} exercício(s) com mesmo nome na sua biblioteca. Você pode escolher como tratá-los.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onErrorContainer
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (conflicts.isNotEmpty()) {
                        OutlinedButton(
                            onClick = { viewModel.openConflictResolutionDialog() },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("btn_configure_conflicts")
                        ) {
                            Text("Ajustar Conflitos (${conflicts.size})")
                        }
                    }
                    Button(
                        onClick = { viewModel.confirmImport() },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("btn_confirm_import_workout")
                    ) {
                        Text("Confirmar e Importar")
                    }
                }
            },
            dismissButton = {
                TextButton(onClick = { viewModel.dismissImportPreview() }) {
                    Text("Cancelar")
                }
            }
        )
    }

    // Conflict Resolution Dialog
    if (showConflictDialog && candidatePackage != null && conflicts.isNotEmpty()) {
        AlertDialog(
            onDismissRequest = { viewModel.dismissConflictResolutionDialog() },
            title = {
                Text("Resolver Conflitos de Nomes", fontWeight = FontWeight.Bold)
            },
            text = {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = "Para cada exercício importado que já existe na sua biblioteca, escolha uma ação:",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(12.dp))

                    LazyColumn(
                        modifier = Modifier.height(280.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        items(conflicts, key = { it.incoming.id }) { conflict ->
                            val currentChoice = resolutions[conflict.incoming.id] ?: ConflictAction.USE_EXISTING
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(10.dp)) {
                                    Text(
                                        text = conflict.incoming.nome,
                                        fontWeight = FontWeight.Bold,
                                        style = MaterialTheme.typography.bodyMedium
                                    )
                                    Spacer(modifier = Modifier.height(4.dp))

                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable {
                                                viewModel.setConflictResolution(conflict.incoming.id, ConflictAction.USE_EXISTING)
                                            }
                                    ) {
                                        RadioButton(
                                            selected = currentChoice == ConflictAction.USE_EXISTING,
                                            onClick = {
                                                viewModel.setConflictResolution(conflict.incoming.id, ConflictAction.USE_EXISTING)
                                            }
                                        )
                                        Text(
                                            text = "Usar o existente",
                                            style = MaterialTheme.typography.bodySmall
                                        )
                                    }

                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable {
                                                viewModel.setConflictResolution(conflict.incoming.id, ConflictAction.CREATE_COPY)
                                            }
                                    ) {
                                        RadioButton(
                                            selected = currentChoice == ConflictAction.CREATE_COPY,
                                            onClick = {
                                                viewModel.setConflictResolution(conflict.incoming.id, ConflictAction.CREATE_COPY)
                                            }
                                        )
                                        Text(
                                            text = "Criar cópia (\"${conflict.incoming.nome} (Importado)\")",
                                            style = MaterialTheme.typography.bodySmall
                                        )
                                    }

                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable {
                                                viewModel.setConflictResolution(conflict.incoming.id, ConflictAction.REPLACE_EXISTING)
                                            }
                                    ) {
                                        RadioButton(
                                            selected = currentChoice == ConflictAction.REPLACE_EXISTING,
                                            onClick = {
                                                viewModel.setConflictResolution(conflict.incoming.id, ConflictAction.REPLACE_EXISTING)
                                            }
                                        )
                                        Text(
                                            text = "Substituir (atualiza exercício atual)",
                                            style = MaterialTheme.typography.bodySmall
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                Button(onClick = { viewModel.dismissConflictResolutionDialog() }) {
                    Text("Concluir Ajustes")
                }
            },
            dismissButton = null
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ShareWorkoutTab(
    workouts: List<Workout>,
    selectedWorkout: Workout?,
    sharePackage: WorkoutSharePackage?,
    qrBitmap: Bitmap?,
    onSelectWorkout: (Workout) -> Unit,
    onShowQr: () -> Unit,
    onCopyCode: (WorkoutSharePackage) -> Unit,
    onShareIntent: (WorkoutSharePackage) -> Unit,
    onExportJson: (WorkoutSharePackage) -> Unit,
    modifier: Modifier = Modifier
) {
    var expandedDropdown by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Text(
                text = "Escolha um Treino para Compartilhar",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "O FitTreino empacota o treino junto com a definição completa de todos os seus exercícios para que funcione em qualquer celular sem precisar de login.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Spacer(modifier = Modifier.height(12.dp))

            // Workout Dropdown Selector
            ExposedDropdownMenuBox(
                expanded = expandedDropdown,
                onExpandedChange = { expandedDropdown = !expandedDropdown },
                modifier = Modifier.fillMaxWidth()
            ) {
                OutlinedTextField(
                    value = selectedWorkout?.nome ?: "Selecione um treino...",
                    onValueChange = {},
                    readOnly = true,
                    label = { Text("Treino a exportar") },
                    trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expandedDropdown) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                        .testTag("dropdown_select_share_workout")
                )

                ExposedDropdownMenu(
                    expanded = expandedDropdown,
                    onDismissRequest = { expandedDropdown = false }
                ) {
                    workouts.forEach { w ->
                        DropdownMenuItem(
                            text = { Text("${w.nome} (${w.exercicios.size} ex)") },
                            onClick = {
                                onSelectWorkout(w)
                                expandedDropdown = false
                            }
                        )
                    }
                }
            }
        }

        if (sharePackage != null) {
            item {
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surface
                    ),
                    elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = sharePackage.treino.nome,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "${sharePackage.exercicios.size} exercícios empacotados",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }

                            if (qrBitmap != null) {
                                Image(
                                    bitmap = qrBitmap.asImageBitmap(),
                                    contentDescription = "QR Code Preview",
                                    modifier = Modifier
                                        .size(60.dp)
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(androidx.compose.ui.graphics.Color.White)
                                        .clickable { onShowQr() }
                                        .padding(4.dp)
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(16.dp))
                        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.2f))
                        Spacer(modifier = Modifier.height(16.dp))

                        // Action Buttons: Share Intent, Copy Code, Show QR, Download JSON
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Button(
                                onClick = { onShareIntent(sharePackage) },
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("btn_share_intent")
                            ) {
                                Icon(imageVector = Icons.Default.Share, contentDescription = null)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Compartilhar (WhatsApp, Telegram...)")
                            }

                            OutlinedButton(
                                onClick = { onCopyCode(sharePackage) },
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("btn_copy_base64_code")
                            ) {
                                Icon(imageVector = Icons.Default.ContentCopy, contentDescription = null)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Copiar Código de Texto (Base64)")
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedButton(
                                    onClick = onShowQr,
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(46.dp)
                                        .testTag("btn_open_qr_dialog")
                                ) {
                                    Icon(imageVector = Icons.Default.QrCode, contentDescription = null)
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Ver QR Code")
                                }

                                OutlinedButton(
                                    onClick = { onExportJson(sharePackage) },
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(46.dp)
                                        .testTag("btn_download_json")
                                ) {
                                    Icon(imageVector = Icons.Default.Download, contentDescription = null)
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Baixar JSON")
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun ReceiveWorkoutTab(
    onAnalyzeCode: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var codeInput by remember { mutableStateOf("") }

    // File picker launcher for .json files
    val filePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        if (uri != null) {
            try {
                context.contentResolver.openInputStream(uri)?.use { inputStream ->
                    val reader = BufferedReader(InputStreamReader(inputStream))
                    val content = reader.readText()
                    codeInput = content
                    onAnalyzeCode(content)
                }
            } catch (e: Exception) {
                // Will be handled by validator
            }
        }
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Text(
                text = "Importar um Treino Recebido",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "Cole o código em Base64, importe um arquivo .json ou cole o conteúdo lido de um QR Code.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Spacer(modifier = Modifier.height(14.dp))

            // Quick Actions Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = {
                        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                        val item = clipboard.primaryClip?.getItemAt(0)?.text?.toString()
                        if (!item.isNullOrBlank()) {
                            codeInput = item
                        }
                    },
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("btn_paste_clipboard")
                ) {
                    Icon(imageVector = Icons.Default.ContentPaste, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Colar Código")
                }

                OutlinedButton(
                    onClick = {
                        filePickerLauncher.launch("*/*")
                    },
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("btn_import_file_picker")
                ) {
                    Icon(imageVector = Icons.Default.UploadFile, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Importar Arquivo")
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            OutlinedTextField(
                value = codeInput,
                onValueChange = { codeInput = it },
                label = { Text("Código Base64 ou JSON do treino") },
                placeholder = { Text("Cole aqui o código recebido ou o texto do QR Code...") },
                minLines = 5,
                maxLines = 8,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("input_import_code")
            )

            Spacer(modifier = Modifier.height(16.dp))

            Button(
                onClick = { onAnalyzeCode(codeInput) },
                enabled = codeInput.isNotBlank(),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("btn_analyze_import")
            ) {
                Icon(imageVector = Icons.Default.Check, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text("Processar e Visualizar Prévia", fontWeight = FontWeight.Bold)
            }
        }
    }
}

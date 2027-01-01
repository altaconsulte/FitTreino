package com.example.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.model.WorkoutSharePackage
import com.example.util.REPORT_WIDTH
import com.example.util.SheetSize
import com.example.util.sheetPageCount
import com.example.util.workoutSheetPage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Prévia da ficha em imagem, no tamanho sugerido para o treino ou no que a pessoa preferir. */
@Composable
fun ShareSheetDialog(pkg: WorkoutSharePackage, onShare: (SheetSize) -> Unit, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val suggested = SheetSize.suggestedFor(pkg.treino.exercicios.size)
    var size by rememberSaveable { mutableStateOf(suggested) }
    val pages = sheetPageCount(pkg, size)
    val preview by produceState<ImageBitmap?>(null, pkg, size) {
        value = null
        value = withContext(Dispatchers.Default) { workoutSheetPage(context, pkg, size, 0).asImageBitmap() }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Ficha em imagem", style = MaterialTheme.typography.titleLarge) },
        text = {
            Column(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.verticalScroll(rememberScrollState())
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    SheetSize.entries.forEach { option ->
                        FilterChip(
                            selected = option == size,
                            onClick = { size = option },
                            label = { Text(option.label) },
                            modifier = Modifier.testTag("chip_sheet_${option.name.lowercase()}")
                        )
                    }
                }
                Text(
                    text = when {
                        pages > 1 -> "O treino ocupa $pages folhas neste tamanho. Serão enviadas $pages imagens."
                        size == suggested -> "Tamanho sugerido para este treino."
                        else -> "Cabe em uma folha."
                    },
                    style = MaterialTheme.typography.bodySmall
                )
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(REPORT_WIDTH.toFloat() / size.height)
                        .border(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    preview?.let {
                        Image(
                            bitmap = it,
                            contentDescription = "Prévia da ficha",
                            filterQuality = FilterQuality.High,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("sheet_preview")
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { onShare(size) }, modifier = Modifier.testTag("btn_confirm_share_sheet")) { Text("Compartilhar") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancelar") } }
    )
}

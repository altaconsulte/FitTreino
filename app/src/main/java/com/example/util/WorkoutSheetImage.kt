package com.example.util

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.net.Uri
import androidx.core.content.FileProvider
import com.example.model.WorkoutSharePackage
import com.example.model.comboPositions
import com.example.ui.components.drawExerciseFigure
import java.io.File

private const val LEFT = 40f
private const val RIGHT_EDGE = REPORT_WIDTH - LEFT
private const val HEADER = 236f
private const val TABLE_HEAD = 42f
private const val FOOTER = 52f
private const val MIN_ROW = 62f
private const val MAX_ROW = 138f
private const val NOTE_LINE = 52f

private const val NAME_X = 176f
private const val NAME_RIGHT = 692f
private val Tint = Color.rgb(0xEE, 0xF2, 0xFA)

/** Meia folha A4 deitada, que é a A4 cortada ao meio, ou a folha inteira em pé. */
enum class SheetSize(val label: String, val height: Int) {
    MEIA("Meia A4", REPORT_HEIGHT / 2),
    INTEIRA("A4 inteira", REPORT_HEIGHT);

    private val rowsHeight get() = height - LEFT - FOOTER - HEADER - TABLE_HEAD
    val rowsPerPage: Int get() = (rowsHeight / MIN_ROW).toInt()
    fun rowHeight(rows: Int): Float = (rowsHeight / rows.coerceAtLeast(1)).coerceIn(MIN_ROW, MAX_ROW)

    companion object {
        /** O menor tamanho em que o treino cabe em uma página. */
        fun suggestedFor(exercises: Int): SheetSize = if (exercises <= MEIA.rowsPerPage) MEIA else INTEIRA
    }
}

private class Column(val title: String, val left: Float, val right: Float)

private val Columns = listOf(
    Column("Séries", NAME_RIGHT, 802f),
    Column("Repetições", 802f, 954f),
    Column("Peso", 954f, 1088f),
    Column("Intervalo", 1088f, RIGHT_EDGE)
)

fun sheetPageCount(pkg: WorkoutSharePackage, size: SheetSize): Int =
    ((pkg.treino.exercicios.size + size.rowsPerPage - 1) / size.rowsPerPage).coerceAtLeast(1)

/** Uma página da ficha do treino, como a de papel da academia. Sempre clara, para imprimir. */
fun workoutSheetPage(context: Context, pkg: WorkoutSharePackage, size: SheetSize, pageIndex: Int): Bitmap {
    val workout = pkg.treino
    val exercises = pkg.exercicios.associateBy { it.id }
    val combos = workout.exercicios.comboPositions()
    val pages = sheetPageCount(pkg, size)
    val first = pageIndex * size.rowsPerPage
    val rows = workout.exercicios.drop(first).take(size.rowsPerPage)
    val bottom = size.height - LEFT

    val bitmap = Bitmap.createBitmap(REPORT_WIDTH, size.height, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bitmap)
    canvas.drawColor(Color.WHITE)
    val page = ReportPage(canvas)
    fun centered(text: String, column: Column, y: Float, textSize: Float, color: Int = Ink, bold: Boolean = false) =
        page.textCentered(text, (column.left + column.right) / 2, y, textSize, color, bold, column.right - column.left - 12f)

    // Cabeçalho
    page.text(workout.nome, 64f, 104f, 44f, title = true, maxWidth = 1110f)
    val summary = listOfNotNull(
        plural(workout.exercicios.size, "exercício", "exercícios"),
        plural(workout.exercicios.sumOf { it.series }, "série", "séries"),
        if (pages > 1) "folha ${pageIndex + 1} de $pages" else null,
        workout.descricao.ifBlank { null }
    ).joinToString(" · ")
    page.text(summary, 64f, 144f, 24f, color = Muted, maxWidth = 1110f)
    page.text("Nome:", 64f, 206f, 24f, bold = true)
    page.box(142f, 210f, 800f, 212f, Hairline)
    page.text("Início:", 830f, 206f, 24f, bold = true)
    page.box(908f, 210f, 1176f, 212f, Hairline)

    // Tabela
    page.box(LEFT, HEADER, RIGHT_EDGE, HEADER + TABLE_HEAD, Tint)
    page.box(LEFT, HEADER, RIGHT_EDGE, HEADER + 3f, Ink)
    page.text("Exercício", 64f, HEADER + 29f, 22f, color = Muted, bold = true)
    Columns.forEach { centered(it.title, it, HEADER + 29f, 22f, Muted, bold = true) }

    val rowHeight = size.rowHeight(rows.size)
    var y = HEADER + TABLE_HEAD
    rows.forEachIndexed { i, ref ->
        val exercise = exercises[ref.exercicioId]
        page.box(LEFT, y, RIGHT_EDGE, y + 2f, Hairline)
        val side = (rowHeight - 8f).coerceAtMost(100f)
        drawExerciseFigure(context, ref.exercicioId, canvas, 112f - side / 2, y + (rowHeight - side) / 2 + 1f, side)

        val nameWidth = NAME_RIGHT - NAME_X - 12f
        val instructions = ref.observacoes?.ifBlank { null } ?: exercise?.observacoes.orEmpty()
        val detailLines = ((rowHeight - MIN_ROW) / 24f).toInt().coerceAtMost(2)
        val details = if (detailLines > 0) page.wrap(instructions, 20f, nameWidth, detailLines) else emptyList()
        val blockHeight = 50f + details.size * 24f
        var base = y + (rowHeight - blockHeight) / 2 + 23f
        page.text("${first + i + 1}. ${exercise?.nome ?: "Exercício indisponível"}", NAME_X, base, 26f, title = true, maxWidth = nameWidth)
        base += 25f
        val combo = combos[first + i]
        val machine = listOfNotNull(combo?.name, exercise?.maquina?.ifBlank { null }).joinToString(" · ")
        page.text(machine, NAME_X, base, 20f, color = Muted, maxWidth = nameWidth)
        details.forEach {
            base += 24f
            page.text(it, NAME_X, base, 20f, color = Muted, maxWidth = nameWidth)
        }

        val middle = y + rowHeight / 2 + 10f
        val estimate = estimatedKgLabel(ref.carga, ref.unidade)
        centered("${ref.series}", Columns[0], middle, 28f, bold = true)
        centered(ref.repsLabel(), Columns[1], middle, 28f, bold = true)
        centered(cargaLabel(ref.carga, ref.unidade), Columns[2], if (estimate == null) middle else middle - 10f, 28f, bold = true)
        if (estimate != null) centered(estimate, Columns[2], middle + 16f, 19f, Muted)
        centered(ref.intervalLabel(combo), Columns[3], middle, 28f, bold = true)
        y += rowHeight
    }
    Columns.forEach { page.box(it.left, HEADER + 3f, it.left + 2f, y, Hairline) }
    page.box(LEFT, y, RIGHT_EDGE, y + 3f, Ink)

    // O que sobra da folha vira espaço pautado para escrever à mão
    val footerTop = bottom - FOOTER
    if (footerTop - y > 2 * NOTE_LINE) {
        page.text("Anotações", 64f, y + 38f, 24f, color = Accent, bold = true)
        var ruled = y + 2 * NOTE_LINE
        while (ruled < footerTop - 8f) {
            page.box(64f, ruled, 1176f, ruled + 2f, Hairline)
            ruled += NOTE_LINE
        }
    }
    page.text("FitTreino", 64f, bottom - 18f, 22f, color = Accent, title = true)
    page.text("Imagens ilustrativas", 1176f, bottom - 18f, 18f, color = Muted, alignRight = true)

    // Moldura por cima das linhas
    page.box(LEFT, LEFT, RIGHT_EDGE, LEFT + 4f, Ink)
    page.box(LEFT, bottom - 4f, RIGHT_EDGE, bottom, Ink)
    page.box(LEFT, LEFT, LEFT + 4f, bottom, Ink)
    page.box(RIGHT_EDGE - 4f, LEFT, RIGHT_EDGE, bottom, Ink)
    return bitmap
}

/** Grava a ficha em JPEG na área temporária do app, uma imagem por folha. */
fun writeWorkoutSheet(context: Context, pkg: WorkoutSharePackage, size: SheetSize): List<Uri> {
    val folder = File(context.cacheDir, "relatorios").apply { mkdirs() }
    return (0 until sheetPageCount(pkg, size)).map { index ->
        val file = File(folder, "ficha-treino-${index + 1}.jpg")
        val bitmap = workoutSheetPage(context, pkg, size, index)
        try {
            file.outputStream().use { check(bitmap.compress(Bitmap.CompressFormat.JPEG, 92, it)) }
        } finally {
            bitmap.recycle()
        }
        FileProvider.getUriForFile(context, "${context.packageName}.arquivos", file)
    }
}

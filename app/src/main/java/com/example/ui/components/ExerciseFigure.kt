package com.example.ui.components

import android.content.Context
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.example.model.Exercise
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min

/** Uma forma do desenho: L membro ou barra, C círculo, R retângulo. */
class FigureShape(val kind: Char, val color: Char, val v: FloatArray)

/**
 * Desenhos dos exercícios da biblioteca, guardados como medidas em vez de imagens: ocupam pouco,
 * ficam nítidos em qualquer tamanho e seguem o tema. Exercícios criados pela pessoa não têm desenho.
 *
 * Cada linha do arquivo é "id;quadro;quadro" e cada quadro, uma lista de formas em meios de unidade.
 */
object ExerciseFigures {
    private const val FILE = "exercise_figures.txt"

    @Volatile
    private var lines: Map<String, String>? = null

    private fun load(context: Context): Map<String, String> = lines ?: context.assets.open(FILE)
        .bufferedReader()
        .useLines { all -> all.filter { it.isNotBlank() }.associate { it.substringBefore(';') to it.substringAfter(';') } }
        .also { lines = it }

    /** Posição inicial e final, um só quadro se a posição é parada, ou null se não há desenho. */
    fun find(context: Context, exerciseId: String): List<List<FigureShape>>? =
        load(context)[exerciseId]?.split(';')?.map { frame -> frame.split(',').map(::parse) }

    private fun parse(text: String) = FigureShape(
        kind = text[0],
        color = text[1],
        v = text.substring(2).split(' ').map { it.toInt() / 2f }.toFloatArray()
    )
}

@Composable
private fun rememberFigure(exerciseId: String): List<List<FigureShape>>? {
    val context = LocalContext.current
    return remember(exerciseId) { ExerciseFigures.find(context, exerciseId) }
}

private val FrameArea = Rect(8f, 0f, 192f, 164f)

private class FigurePalette(val body: Color, val far: Color, val gear: Color, val gearDark: Color, val accent: Color, val gap: Color) {
    fun of(code: Char): Color = when (code) {
        'I' -> body
        'F' -> far
        'E' -> gear
        'D' -> gearDark
        'A' -> accent
        else -> gap
    }
}

private fun lightPalette(background: Color) =
    FigurePalette(Color(0xFF1E2B4F), Color(0xFF94A0BD), Color(0xFFC6CEDF), Color(0xFF7F8CAC), Color(0xFFD2342C), background)

/** Posição final do exercício em uma imagem de papel branco. Não desenha nada se ele não tem figura. */
fun drawExerciseFigure(context: Context, exerciseId: String, canvas: android.graphics.Canvas, left: Float, top: Float, side: Float) {
    val shapes = ExerciseFigures.find(context, exerciseId)?.last() ?: return
    canvas.save()
    canvas.translate(left, top)
    CanvasDrawScope().draw(Density(1f), LayoutDirection.Ltr, androidx.compose.ui.graphics.Canvas(canvas), Size(side, side)) {
        drawFigure(shapes, personArea(shapes), lightPalette(Color.White))
    }
    canvas.restore()
}

@Composable
private fun figurePalette(background: Color): FigurePalette =
    if (MaterialTheme.colorScheme.background.luminance() > 0.5f) {
        lightPalette(background)
    } else {
        FigurePalette(Color(0xFFE6ECFA), Color(0xFF8391B8), Color(0xFF45537A), Color(0xFF7685AB), Color(0xFFFF6B5E), background)
    }

private fun DrawScope.drawFigure(shapes: List<FigureShape>, area: Rect, palette: FigurePalette) {
    val scale = min(size.width / area.width, size.height / area.height)
    withTransform({
        clipRect()
        translate(
            left = size.width / 2 - area.center.x * scale,
            top = size.height / 2 - area.center.y * scale
        )
        scale(scale, scale, Offset.Zero)
    }) {
        val path = Path()
        shapes.forEach { shape ->
            val v = shape.v
            val color = palette.of(shape.color)
            when (shape.kind) {
                'C' -> drawCircle(color, v[2], Offset(v[0], v[1]))
                'R' -> drawRoundRect(color, Offset(v[0], v[1]), Size(v[2], v[3]), CornerRadius(v[4]))
                else -> drawLimb(path, color, Offset(v[0], v[1]), Offset(v[2], v[3]), v[4] / 2, v.getOrElse(5) { v[4] } / 2)
            }
        }
    }
}

/** Traço com pontas redondas que afina de [r1] para [r2]. */
private fun DrawScope.drawLimb(path: Path, color: Color, a: Offset, b: Offset, r1: Float, r2: Float) {
    val length = hypot(b.x - a.x, b.y - a.y)
    if (length > 0f) {
        val n = Offset(-(b.y - a.y) / length, (b.x - a.x) / length)
        path.reset()
        path.moveTo(a.x + n.x * r1, a.y + n.y * r1)
        path.lineTo(b.x + n.x * r2, b.y + n.y * r2)
        path.lineTo(b.x - n.x * r2, b.y - n.y * r2)
        path.lineTo(a.x - n.x * r1, a.y - n.y * r1)
        path.close()
        drawPath(path, color)
    }
    drawCircle(color, r1, a)
    drawCircle(color, r2, b)
}

/** Recorte em volta da pessoa: na miniatura, o aparelho inteiro deixaria a figura pequena demais. */
private fun personArea(shapes: List<FigureShape>): Rect {
    var left = Float.MAX_VALUE
    var top = Float.MAX_VALUE
    var right = 0f
    var bottom = 0f
    fun include(x: Float, y: Float, r: Float) {
        left = min(left, x - r)
        top = min(top, y - r)
        right = max(right, x + r)
        bottom = max(bottom, y + r)
    }
    shapes.filter { it.color == 'I' || it.color == 'A' }.forEach { shape ->
        val v = shape.v
        include(v[0], v[1], if (shape.kind == 'C') v[2] else v[4] / 2)
        if (shape.kind == 'L') include(v[2], v[3], v[4] / 2)
    }
    val side = max(max(right - left, bottom - top) + 12f, 100f)
    return Rect(Offset((left + right) / 2, (top + bottom) / 2), side / 2)
}

/** Miniatura da posição final. Não ocupa espaço se o exercício não tem desenho. */
@Composable
fun ExerciseThumbnail(
    exercise: Exercise,
    modifier: Modifier = Modifier,
    size: Dp = 56.dp,
    openOnClick: Boolean = true
) {
    val figure = rememberFigure(exercise.id) ?: return
    val background = MaterialTheme.colorScheme.surface
    val palette = figurePalette(background)
    val shapes = figure.last()
    val area = remember(shapes) { personArea(shapes) }
    var expanded by remember { mutableStateOf(false) }

    Canvas(
        modifier = modifier
            .size(size)
            .clip(MaterialTheme.shapes.small)
            .background(background)
            .then(
                if (openOnClick) {
                    Modifier
                        .semantics { contentDescription = "Desenho de ${exercise.nome}" }
                        .clickable(onClickLabel = "Ampliar") { expanded = true }
                } else {
                    Modifier
                }
            )
            .testTag("thumb_${exercise.id}")
    ) {
        drawFigure(shapes, area, palette)
    }

    if (expanded) {
        AlertDialog(
            onDismissRequest = { expanded = false },
            title = { Text(exercise.nome, style = MaterialTheme.typography.titleLarge) },
            text = {
                Column(
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.verticalScroll(rememberScrollState())
                ) {
                    ExerciseFigure(exercise, background = MaterialTheme.colorScheme.surfaceContainerHigh)
                    listOf(exercise.maquina, exercise.observacoes).filter { it.isNotBlank() }.forEach { Text(it) }
                }
            },
            confirmButton = {
                TextButton(onClick = { expanded = false }, modifier = Modifier.testTag("btn_close_figure")) { Text("Fechar") }
            }
        )
    }
}

/** Posição inicial e final, lado a lado, com o aviso de imagem ilustrativa. Não ocupa espaço se o exercício não tem desenho. */
@Composable
fun ExerciseFigure(
    exercise: Exercise,
    modifier: Modifier = Modifier,
    background: Color = MaterialTheme.colorScheme.surface
) {
    val figure = rememberFigure(exercise.id) ?: return
    val palette = figurePalette(background)
    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterHorizontally),
            modifier = Modifier
                .fillMaxWidth()
                .semantics {
                    contentDescription = "Desenho de ${exercise.nome}" + if (figure.size > 1) ": posição inicial e final" else ""
                }
                .testTag("figure_${exercise.id}")
        ) {
            figure.forEach { shapes ->
                Canvas(
                    modifier = Modifier
                        // Quadro único fica com o mesmo tamanho, no centro
                        .weight(1f, fill = figure.size > 1)
                        .fillMaxWidth(if (figure.size > 1) 1f else 0.5f)
                        .aspectRatio(FrameArea.width / FrameArea.height)
                ) {
                    drawFigure(shapes, FrameArea, palette)
                }
            }
        }
        Text(
            text = "Imagem ilustrativa",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 4.dp)
        )
    }
}

package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.log10
import kotlin.math.pow

/** [x] é o tempo: pontos distantes no calendário ficam distantes no gráfico. */
data class ChartPoint(val x: Long, val y: Double, val xLabel: String)

private val AxisWidth = 44.dp
private val EdgePadding = 10.dp
private val LabelsHeight = 22.dp

/** Linha de uma única série. Tocar ou arrastar escolhe o ponto mais próximo. */
@Composable
fun LineChart(
    points: List<ChartPoint>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    formatY: (Double) -> String,
    description: String,
    modifier: Modifier = Modifier
) {
    val measurer = rememberTextMeasurer()
    val labelStyle = MaterialTheme.typography.labelSmall.copy(color = MaterialTheme.colorScheme.onSurfaceVariant)
    val lineColor = MaterialTheme.colorScheme.primary
    val gridColor = MaterialTheme.colorScheme.outlineVariant
    val guideColor = MaterialTheme.colorScheme.outline
    val surfaceColor = MaterialTheme.colorScheme.surface
    val select by rememberUpdatedState(onSelect)

    Canvas(
        modifier = modifier
            .semantics { contentDescription = description }
            .pointerInput(points) {
                detectTapGestures { select(nearestPoint(points, it.x, size.width.toFloat(), this)) }
            }
            .pointerInput(points) {
                detectHorizontalDragGestures { change, _ ->
                    select(nearestPoint(points, change.position.x, size.width.toFloat(), this))
                }
            }
    ) {
        if (points.isEmpty()) return@Canvas
        val ticks = niceTicks(points.minOf { it.y }, points.maxOf { it.y })
        val top = EdgePadding.toPx()
        val bottom = size.height - LabelsHeight.toPx()
        fun yOf(value: Double) =
            (bottom - (value - ticks.first()) / (ticks.last() - ticks.first()) * (bottom - top)).toFloat()

        ticks.forEach { tick ->
            val y = yOf(tick)
            drawLine(gridColor, Offset(AxisWidth.toPx(), y), Offset(size.width, y), 1.dp.toPx())
            val label = measurer.measure(formatY(tick), labelStyle, maxLines = 1)
            drawText(label, topLeft = Offset(AxisWidth.toPx() - 8.dp.toPx() - label.size.width, y - label.size.height / 2f))
        }

        val offsets = points.map { Offset(xOf(points, it.x, size.width, this), yOf(it.y)) }
        offsets.getOrNull(selectedIndex)?.let {
            drawLine(guideColor, Offset(it.x, top), Offset(it.x, bottom), 1.dp.toPx())
        }
        val path = Path().apply {
            offsets.forEachIndexed { i, offset -> if (i == 0) moveTo(offset.x, offset.y) else lineTo(offset.x, offset.y) }
        }
        drawPath(path, lineColor, style = Stroke(2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
        offsets.forEachIndexed { i, offset ->
            val radius = if (i == selectedIndex) 6.dp else 4.dp
            drawCircle(surfaceColor, (radius + 2.dp).toPx(), offset)
            drawCircle(lineColor, radius.toPx(), offset)
        }

        // Só as pontas: as demais datas aparecem ao tocar
        val first = measurer.measure(points.first().xLabel, labelStyle, maxLines = 1)
        val last = measurer.measure(points.last().xLabel, labelStyle, maxLines = 1)
        val labelY = size.height - first.size.height
        if (points.first().x == points.last().x) {
            drawText(first, topLeft = Offset(offsets.first().x - first.size.width / 2f, labelY))
        } else {
            drawText(first, topLeft = Offset(AxisWidth.toPx(), labelY))
            drawText(last, topLeft = Offset(size.width - last.size.width, labelY))
        }
    }
}

private fun xOf(points: List<ChartPoint>, x: Long, width: Float, density: Density): Float = with(density) {
    val left = (AxisWidth + EdgePadding).toPx()
    val right = width - EdgePadding.toPx()
    val span = points.last().x - points.first().x
    if (span == 0L) (left + right) / 2 else left + (x - points.first().x).toFloat() / span * (right - left)
}

private fun nearestPoint(points: List<ChartPoint>, touchX: Float, width: Float, density: Density): Int =
    points.indices.minByOrNull { abs(xOf(points, points[it].x, width, density) - touchX) } ?: 0

/** De três a seis marcas em números redondos que cobrem todos os valores. */
fun niceTicks(min: Double, max: Double): List<Double> {
    val spread = if (max > min) max - min else maxOf(abs(max) * 0.2, 1.0)
    val low = if (max > min) min else maxOf(0.0, min - spread / 2)
    val high = if (max > min) max else max + spread / 2
    val raw = spread / 3
    val magnitude = 10.0.pow(floor(log10(raw)))
    val step = listOf(1.0, 2.0, 2.5, 5.0, 10.0).first { it * magnitude >= raw * 0.999 } * magnitude
    val start = floor(low / step + 1e-9)
    val end = maxOf(ceil(high / step - 1e-9), start + 1)
    return (0..(end - start).toInt()).map { (start + it) * step }
}

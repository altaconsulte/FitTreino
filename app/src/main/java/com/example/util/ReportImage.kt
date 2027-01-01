package com.example.util

import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Typeface
import android.net.Uri
import android.text.TextPaint
import android.text.TextUtils
import androidx.core.content.FileProvider
import java.io.File

/** A4 em pé a 150 pontos por polegada: nítido impresso e leve para enviar. */
const val REPORT_WIDTH = 1240
const val REPORT_HEIGHT = 1754

private const val MARGIN = 80f
private const val RIGHT = REPORT_WIDTH - MARGIN
private const val EVOLUTION_ROW = 54f
private const val SESSION_ROW = 42f
private const val SECTION_TITLE = 74f

// Sempre claro, como papel, mesmo com o app no tema escuro
internal val Ink = Color.rgb(0x1E, 0x2B, 0x4F)
internal val Muted = Color.rgb(0x54, 0x61, 0x7F)
internal val Hairline = Color.rgb(0xC9, 0xD3, 0xE8)
internal val Accent = Color.rgb(0xC0, 0x2A, 0x23)

internal class ReportPage(private val canvas: Canvas) {
    private val regular = Typeface.create("sans-serif", Typeface.NORMAL)
    private val medium = Typeface.create("sans-serif-medium", Typeface.NORMAL)
    private val serif = Typeface.create(Typeface.SERIF, Typeface.BOLD)
    private val textPaint = TextPaint(Paint.ANTI_ALIAS_FLAG or Paint.SUBPIXEL_TEXT_FLAG)
    private val shapePaint = Paint(Paint.ANTI_ALIAS_FLAG)

    /** [y] é a linha de base. O que passar de [maxWidth] termina em reticências. */
    fun text(
        value: String, x: Float, y: Float, size: Float,
        color: Int = Ink, bold: Boolean = false, alignRight: Boolean = false, maxWidth: Float = RIGHT - MARGIN, title: Boolean = false
    ) {
        textPaint.typeface = if (title) serif else if (bold) medium else regular
        textPaint.textSize = size
        textPaint.color = color
        val fitted = TextUtils.ellipsize(value, textPaint, maxWidth, TextUtils.TruncateAt.END).toString()
        canvas.drawText(fitted, if (alignRight) x - textPaint.measureText(fitted) else x, y, textPaint)
    }

    fun textCentered(value: String, x: Float, y: Float, size: Float, color: Int, bold: Boolean, maxWidth: Float) {
        textPaint.typeface = if (bold) medium else regular
        textPaint.textSize = size
        text(value, x - textPaint.measureText(value).coerceAtMost(maxWidth) / 2, y, size, color, bold, maxWidth = maxWidth)
    }

    fun line(y: Float) = box(MARGIN, y, RIGHT, y + 2f, Hairline)

    fun box(left: Float, top: Float, right: Float, bottom: Float, color: Int) {
        shapePaint.style = Paint.Style.FILL
        shapePaint.color = color
        canvas.drawRect(left, top, right, bottom, shapePaint)
    }

    /** Quebra [value] em até [maxLines] linhas; a última termina em reticências se faltar espaço. */
    fun wrap(value: String, size: Float, maxWidth: Float, maxLines: Int): List<String> {
        textPaint.typeface = regular
        textPaint.textSize = size
        val lines = mutableListOf<String>()
        var rest = value.replace(Regex("\\s+"), " ").trim()
        while (rest.isNotEmpty() && lines.size < maxLines) {
            val fits = textPaint.breakText(rest, true, maxWidth, null)
            if (fits >= rest.length || lines.size == maxLines - 1) {
                lines += rest
                break
            }
            val cut = rest.lastIndexOf(' ', fits).takeIf { it > 0 } ?: fits.coerceAtLeast(1)
            lines += rest.substring(0, cut).trim()
            rest = rest.substring(cut).trim()
        }
        return lines
    }

    fun sparkline(values: List<Double>, left: Float, top: Float, width: Float, height: Float) {
        val min = values.min()
        val span = values.max() - min
        fun x(i: Int) = if (values.size == 1) left + width else left + width * i / (values.size - 1)
        fun y(v: Double) = if (span == 0.0) top + height / 2 else (top + height - (v - min) / span * height).toFloat()

        shapePaint.color = Accent
        if (values.size > 1) {
            val path = Path()
            values.forEachIndexed { i, v -> if (i == 0) path.moveTo(x(i), y(v)) else path.lineTo(x(i), y(v)) }
            shapePaint.style = Paint.Style.STROKE
            shapePaint.strokeWidth = 4f
            shapePaint.strokeJoin = Paint.Join.ROUND
            shapePaint.strokeCap = Paint.Cap.ROUND
            canvas.drawPath(path, shapePaint)
        }
        shapePaint.style = Paint.Style.FILL
        canvas.drawCircle(x(values.lastIndex), y(values.last()), 7f, shapePaint)
    }
}

/** Relatório em uma única página: o que não couber é contado no fim de cada parte. */
fun TrainingReport.toImage(): Bitmap {
    val bitmap = Bitmap.createBitmap(REPORT_WIDTH, REPORT_HEIGHT, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bitmap)
    canvas.drawColor(Color.WHITE)
    val page = ReportPage(canvas)

    page.text("Relatório de treinos", MARGIN, 134f, 52f, bold = true)
    page.text(treino ?: "Todos os treinos", MARGIN, 186f, 30f, color = Accent, bold = true)
    page.text("Período: $period", MARGIN, 230f, 26f, color = Muted)

    listOf(
        wholeNumber(sessions.size.toDouble()) to if (sessions.size == 1) "treino feito" else "treinos feitos",
        wholeNumber(setCount.toDouble()) to if (setCount == 1) "série" else "séries",
        "${wholeNumber(volume)} kg" to "peso total levantado"
    ).forEachIndexed { i, (value, label) ->
        val x = MARGIN + i * 360f
        page.text(value, x, 326f, 48f, bold = true, maxWidth = 350f)
        page.text(label, x, 364f, 24f, color = Muted, maxWidth = 340f)
    }

    if (setsWithoutKg > 0) {
        val note = plural(setsWithoutKg, "série em unidades, sem estimativa em kg, ficou", "séries em unidades, sem estimativa em kg, ficaram")
        page.text("$note fora do peso total.", MARGIN, 400f, 22f, color = Muted)
    }

    // As duas partes dividem o espaço; a que precisar de menos cede à outra
    val top = 408f
    val bottom = REPORT_HEIGHT - 110f
    val rowsSpace = bottom - top - 2 * SECTION_TITLE - 2 * SESSION_ROW
    val sessionsNeed = sessions.size * SESSION_ROW
    val evolutionSpace = maxOf(rowsSpace * 0.65f, rowsSpace - sessionsNeed)
    val shownEvolution = evolution.take((evolutionSpace / EVOLUTION_ROW).toInt())
    val shownSessions = sessions.takeLast(((rowsSpace - shownEvolution.size * EVOLUTION_ROW) / SESSION_ROW).toInt()).asReversed()

    var y = top + 50f
    page.text("Evolução por exercício", MARGIN, y, 32f, bold = true)
    page.text("primeiro → último treino", RIGHT, y, 22f, color = Muted, alignRight = true)
    y = top + SECTION_TITLE
    shownEvolution.forEach { item ->
        page.line(y)
        val base = y + 36f
        page.text(item.nome, MARGIN, base, 26f, maxWidth = 450f)
        page.sparkline(item.values, 560f, y + 15f, 170f, 24f)
        page.text(item.valueLabel, 980f, base, 26f, bold = true, alignRight = true, maxWidth = 230f)
        page.text(item.changeLabel, RIGHT, base, 24f, color = Muted, alignRight = true, maxWidth = 165f)
        y += EVOLUTION_ROW
    }
    y += note(page, evolution.size - shownEvolution.size, "exercício não coube", "exercícios não couberam", y)

    page.text("Treinos feitos", MARGIN, y + 50f, 32f, bold = true)
    y += SECTION_TITLE
    shownSessions.forEach { session ->
        page.line(y)
        val base = y + 30f
        page.text("${formatDate(session.data)} · ${formatTime(session.inicio)}", MARGIN, base, 24f, maxWidth = 260f)
        page.text(session.treinoNome, 350f, base, 24f, maxWidth = 400f)
        page.text(plural(session.setCount(), "série", "séries"), 910f, base, 24f, color = Muted, alignRight = true, maxWidth = 150f)
        val volume = session.volume()
        if (volume > 0) page.text("${wholeNumber(volume)} kg", RIGHT, base, 24f, color = Muted, alignRight = true, maxWidth = 230f)
        y += SESSION_ROW
    }
    note(page, sessions.size - shownSessions.size, "treino mais antigo não coube", "treinos mais antigos não couberam", y)

    page.line(REPORT_HEIGHT - 96f)
    page.text("FitTreino", MARGIN, REPORT_HEIGHT - 54f, 24f, color = Accent, bold = true)
    page.text("Gerado em ${formatDate(todayIso())}", RIGHT, REPORT_HEIGHT - 54f, 22f, color = Muted, alignRight = true)
    return bitmap
}

private fun note(page: ReportPage, omitted: Int, singular: String, plural: String, y: Float): Float {
    if (omitted <= 0) return 0f
    page.line(y)
    page.text("${plural(omitted, singular, plural)} nesta página.", MARGIN, y + 30f, 22f, color = Muted)
    return SESSION_ROW
}

/** Grava a página na área temporária do app; cada relatório substitui o anterior. */
fun TrainingReport.writeImage(context: Context): Uri {
    val file = File(File(context.cacheDir, "relatorios").apply { mkdirs() }, "relatorio-treinos.png")
    val bitmap = toImage()
    try {
        file.outputStream().use { check(bitmap.compress(Bitmap.CompressFormat.PNG, 100, it)) }
    } finally {
        bitmap.recycle()
    }
    return FileProvider.getUriForFile(context, "${context.packageName}.arquivos", file)
}

/** Onde o app de câmera grava a foto do QR Code; cada foto substitui a anterior. */
fun Context.temporaryPhotoUri(): Uri {
    val folder = File(cacheDir, "relatorios").apply { mkdirs() }
    return FileProvider.getUriForFile(this, "$packageName.arquivos", File(folder, "qr-code.jpg"))
}

fun Context.shareImage(uri: Uri, chooserTitle: String) = shareImages(listOf(uri), "image/png", chooserTitle)

fun Context.shareImages(uris: List<Uri>, type: String, chooserTitle: String) {
    val sendIntent = if (uris.size == 1) {
        Intent(Intent.ACTION_SEND).putExtra(Intent.EXTRA_STREAM, uris.first())
    } else {
        Intent(Intent.ACTION_SEND_MULTIPLE).putParcelableArrayListExtra(Intent.EXTRA_STREAM, ArrayList(uris))
    }
    sendIntent.setType(type).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    // Necessário para a prévia da imagem na tela de compartilhamento
    sendIntent.clipData = ClipData.newRawUri(null, uris.first()).apply { uris.drop(1).forEach { addItem(ClipData.Item(it)) } }
    startActivity(Intent.createChooser(sendIntent, chooserTitle))
}

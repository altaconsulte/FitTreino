package com.example.util

import android.content.Context
import android.content.Intent
import com.example.model.Visit
import com.example.model.VisitFilter
import com.example.model.WorkoutSharePackage

fun Context.shareText(text: String, chooserTitle: String) {
    val sendIntent = Intent(Intent.ACTION_SEND)
        .setType("text/plain")
        .putExtra(Intent.EXTRA_TEXT, text)
    startActivity(Intent.createChooser(sendIntent, chooserTitle))
}

/** Primeira mensagem do treino. O código vai sozinho na segunda, para ser copiado inteiro com um toque. */
fun workoutInstructions(pkg: WorkoutSharePackage): String = buildString {
    appendLine("Treino FitTreino: ${pkg.treino.nome}")
    if (pkg.treino.descricao.isNotBlank()) appendLine(pkg.treino.descricao)
    appendLine(plural(pkg.exercicios.size, "exercício", "exercícios"))
    appendLine()
    append("Para receber: copie a próxima mensagem inteira e cole em Compartilhar > Receber no app FitTreino.")
}

fun Visit.timeLabel(): String = when (fim) {
    null -> "início ${formatTime(inicio)}"
    else -> "${formatTime(inicio)} às ${formatTime(fim)}"
}

fun visitsSummary(visits: List<Visit>): String {
    val total = visits.sumOf { it.duracao ?: 0 }
    val count = plural(visits.size, "visita", "visitas")
    return if (total > 0) "$count · ${formatDuration(total)}" else count
}

/** Relatório das visitas em texto, da mais antiga para a mais recente. */
fun visitsMessage(
    visits: List<Visit>,
    filter: VisitFilter,
    includeNotes: Boolean,
    includeLoads: Boolean = true
): String = buildString {
    appendLine("Visitas à academia")
    when {
        filter.de != null && filter.ate != null -> appendLine("Período: ${formatDate(filter.de)} a ${formatDate(filter.ate)}")
        filter.de != null -> appendLine("Período: a partir de ${formatDate(filter.de)}")
        filter.ate != null -> appendLine("Período: até ${formatDate(filter.ate)}")
    }
    if (filter.referencia.isNotBlank()) appendLine("Referência: ${filter.referencia.trim()}")
    appendLine(visitsSummary(visits))

    visits.sortedWith(compareBy({ it.data }, { it.inicio })).forEach { visit ->
        appendLine()
        appendLine("${formatDateWithWeekday(visit.data)} · ${visit.timeLabel()}")
        if (visit.referencia.isNotBlank()) appendLine(visit.referencia)
        if (visit.treinoNome.isNotBlank()) appendLine("Treino: ${visit.treinoNome}")
        if (includeLoads) visit.cargas.forEach { appendLine("- ${it.nome}: ${it.label()}") }
        if (includeNotes && visit.observacao.isNotBlank()) appendLine("Obs.: ${visit.observacao}")
    }
}.trimEnd()

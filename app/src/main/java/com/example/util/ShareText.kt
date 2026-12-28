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
fun visitsMessage(visits: List<Visit>, filter: VisitFilter, includeNotes: Boolean): String = buildString {
    val references = visits.map { it.referencia.trim() }.distinctBy { it.normalizedForSearch() }
    val reference = references.singleOrNull() ?: filter.referencia.trim()

    appendLine("Treino com ${plural(visits.size, "visita", "visitas")}")
    if (reference.isNotEmpty()) appendLine("Referência: $reference")
    visits.sortedWith(compareBy({ it.data }, { it.inicio })).forEach { visit ->
        append("Data ${formatDate(visit.data)}, início ${formatTime(visit.inicio)}")
        // Com referências diferentes na mesma mensagem, cada visita diz a sua
        if (references.size > 1 && visit.referencia.isNotBlank()) append(" (${visit.referencia.trim()})")
        appendLine()
        if (includeNotes && visit.observacao.isNotBlank()) appendLine(visit.observacao.trim())
    }
}.trimEnd()

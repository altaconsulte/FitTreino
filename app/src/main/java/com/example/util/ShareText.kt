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

/**
 * Relatório das visitas em texto, da mais antiga para a mais recente. Sem filtro por referência, as
 * visitas vêm agrupadas pela referência; a que tem mais de uma aparece em cada grupo.
 */
fun visitsMessage(visits: List<Visit>, filter: VisitFilter, includeNotes: Boolean): String {
    val sorted = visits.sortedWith(compareBy({ it.data }, { it.inicio }))
    val terms = splitReferences(filter.referencia)
    return if (terms.isEmpty()) groupedByReference(sorted, includeNotes) else filteredByReference(sorted, terms, includeNotes)
}

private fun groupedByReference(visits: List<Visit>, includeNotes: Boolean): String {
    fun lines(group: List<Visit>) = group.map { visit ->
        // A observação fica na mesma linha, então as quebras de linha dela viram espaço
        val note = visit.observacao.trim().replace(Regex("\\s*\\n\\s*"), " ").takeIf { includeNotes && it.isNotEmpty() }
        listOfNotNull(formatDate(visit.data), formatTime(visit.inicio), note).joinToString(", ")
    }
    val named = knownReferences(visits).flatMap { reference ->
        val key = reference.normalizedForSearch()
        listOf(reference) + lines(visits.filter { visit -> visit.referencias.any { it.normalizedForSearch() == key } })
    }
    val unnamed = visits.filter { it.referencias.isEmpty() }
    return (named + if (unnamed.isEmpty()) emptyList() else listOf("Sem referência") + lines(unnamed)).joinToString("\n")
}

private fun filteredByReference(visits: List<Visit>, terms: List<String>, includeNotes: Boolean): String = buildString {
    val matched = knownReferences(visits).filter { reference -> terms.any(reference::matchesTerm) }
    appendLine("Treino com ${plural(visits.size, "visita", "visitas")}")
    appendLine("Referência: ${if (matched.size == terms.size) matched.joinToString(", ") else terms.joinToString(", ")}")
    visits.forEach { visit ->
        append("Data ${formatDate(visit.data)}, início ${formatTime(visit.inicio)}")
        // Quando o filtro encontra pessoas diferentes, cada visita diz a sua
        if (matched.size > terms.size) append(" (${visit.referencias.joinToString(", ")})")
        appendLine()
        if (includeNotes && visit.observacao.isNotBlank()) appendLine(visit.observacao.trim())
    }
}.trimEnd()

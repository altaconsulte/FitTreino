package com.example.util

import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import com.example.data.JsonSerialization
import com.example.model.Visit
import com.example.model.VisitFilter
import com.example.model.WorkoutEvaluation
import com.example.model.WorkoutSession
import com.example.model.WorkoutSharePackage

fun Context.shareText(text: String, chooserTitle: String) {
    val sendIntent = Intent(Intent.ACTION_SEND)
        .setType("text/plain")
        .putExtra(Intent.EXTRA_TEXT, text)
    startActivity(Intent.createChooser(sendIntent, chooserTitle))
}

/** Texto na área de transferência, ou null se não há. */
fun Context.copiedText(): String? = (getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager)
    .primaryClip
    ?.takeIf { it.itemCount > 0 }
    ?.getItemAt(0)?.text?.toString()
    ?.ifBlank { null }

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
 * visitas vêm em um bloco por referência; a que tem mais de uma aparece em cada bloco.
 */
fun visitsMessage(visits: List<Visit>, filter: VisitFilter, includeNotes: Boolean): String {
    val sorted = visits.sortedWith(compareBy({ it.data }, { it.inicio }))
    val terms = splitReferences(filter.referencia)
    return if (terms.isEmpty()) groupedByReference(sorted, includeNotes) else filteredByReference(sorted, terms, includeNotes)
}

private fun groupedByReference(visits: List<Visit>, includeNotes: Boolean): String {
    fun block(reference: String, group: List<Visit>) = buildString {
        appendLine("Referência: $reference")
        append("Número de visitas: ${group.size}")
        group.forEach { visit ->
            // A observação fica na mesma linha, então as quebras de linha dela viram espaço
            val note = visit.observacao.trim().replace(Regex("\\s*\\n\\s*"), " ").takeIf { includeNotes && it.isNotEmpty() }
            append("\n")
            append(listOfNotNull(formatDate(visit.data), "início em ${formatTime(visit.inicio)}", note).joinToString(", "))
        }
    }
    val named = knownReferences(visits).map { reference ->
        val key = reference.normalizedForSearch()
        block(reference, visits.filter { visit -> visit.referencias.any { it.normalizedForSearch() == key } })
    }
    val unnamed = visits.filter { it.referencias.isEmpty() }
    return (named + if (unnamed.isEmpty()) emptyList() else listOf(block("não informada", unnamed))).joinToString("\n\n")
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

/** Treino realizado em uma só mensagem: dá para ler sem o app, e o código no fim permite importar. */
fun sessionMessage(session: WorkoutSession): String = buildString {
    appendLine("Treino realizado: ${session.treinoNome}")
    appendLine("${formatDate(session.data)}, início em ${formatTime(session.inicio)}")
    session.weightSummary()?.let(::appendLine)
    appendLine()
    session.exercicios.forEach { appendLine("${it.nome}: ${it.label()}") }
    if (session.observacao.isNotBlank()) {
        appendLine()
        appendLine("Observação: ${session.observacao}")
    }
    appendLine()
    appendLine("Para importar: copie esta mensagem inteira e cole em Compartilhar > Receber, no app FitTreino.")
    append(JsonSerialization.sessionToBase64(session))
}

/** Resposta do personal ao aluno: dá para ler sem o app, e o código a guarda no histórico dele. */
fun evaluationMessage(session: WorkoutSession, text: String): String = buildString {
    appendLine("Avaliação do treino: ${session.treinoNome}")
    appendLine("${formatDate(session.data)}, início em ${formatTime(session.inicio)}")
    appendLine()
    appendLine(text.trim())
    appendLine()
    appendLine("Para guardar no seu histórico: copie esta mensagem inteira e cole em Compartilhar > Receber, no app FitTreino.")
    append(JsonSerialization.evaluationToBase64(WorkoutEvaluation(session.id, text.trim())))
}

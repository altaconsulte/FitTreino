package com.example.model

import com.example.util.matchesTerm
import com.example.util.splitReferences
import java.util.UUID

/** Uma ida à academia. */
data class Visit(
    val id: String = UUID.randomUUID().toString(),
    val data: String, // aaaa-mm-dd, que também ordena corretamente como texto
    val inicio: Int, // minutos desde a meia-noite
    val fim: Int? = null, // em branco enquanto a pessoa não saiu
    val referencia: String = "",
    val observacao: String = "",
    /** Treino que um aluno realizou e enviou para avaliação. */
    val treino: WorkoutSession? = null
) {
    /** Uma visita pode ter várias referências, separadas por vírgula. */
    val referencias: List<String> get() = splitReferences(referencia)

    val duracao: Int? get() = fim?.let { it - inicio }
}

/** Datas inclusivas; null significa sem limite. */
data class VisitFilter(
    val referencia: String = "",
    val de: String? = null,
    val ate: String? = null
) {
    val isActive: Boolean get() = referencia.isNotBlank() || de != null || ate != null

    fun matches(visit: Visit): Boolean =
        (de == null || visit.data >= de) &&
            (ate == null || visit.data <= ate) &&
            splitReferences(referencia).all { term -> visit.referencias.any { it.matchesTerm(term) } }
}

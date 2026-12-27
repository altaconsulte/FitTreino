package com.example.model

import com.example.util.normalizedForSearch
import java.util.UUID

/** Uma ida à academia. */
data class Visit(
    val id: String = UUID.randomUUID().toString(),
    val data: String, // aaaa-mm-dd, que também ordena corretamente como texto
    val inicio: Int, // minutos desde a meia-noite
    val fim: Int? = null, // em branco enquanto a pessoa não saiu
    val referencia: String = "",
    val observacao: String = ""
) {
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
            visit.referencia.normalizedForSearch().contains(referencia.normalizedForSearch())
}

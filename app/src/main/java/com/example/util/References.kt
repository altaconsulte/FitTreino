package com.example.util

import com.example.model.Visit

/** "João , perna,joao" -> ["João", "perna"] */
fun splitReferences(text: String): List<String> =
    text.split(',').map { it.trim() }.filter { it.isNotEmpty() }.distinctBy { it.normalizedForSearch() }

fun String.matchesTerm(term: String): Boolean = normalizedForSearch().contains(term.normalizedForSearch())

/** Referências já usadas, em ordem alfabética, sem repetir as que só mudam em acento ou maiúscula. */
fun knownReferences(visits: List<Visit>): List<String> =
    visits.flatMap { it.referencias }.distinctBy { it.normalizedForSearch() }.sortedBy { it.normalizedForSearch() }

/**
 * Opções para a referência que está sendo escrita, a que vem depois da última vírgula. As que começam
 * com o texto vêm antes das que só o contêm, e as já escolhidas ficam de fora.
 */
fun referenceSuggestions(known: List<String>, text: String): List<String> {
    val chosen = splitReferences(text.substringBeforeLast(',', "")).map { it.normalizedForSearch() }
    val term = text.substringAfterLast(',').normalizedForSearch()
    return known
        .filter { option -> option.normalizedForSearch().let { it !in chosen && it != term && term in it } }
        .sortedBy { !it.normalizedForSearch().startsWith(term) }
}

/** Troca o que estava sendo escrito pela opção e deixa pronto para a próxima referência. */
fun completeReference(text: String, option: String): String =
    (splitReferences(text.substringBeforeLast(',', "")) + option).joinToString(", ", postfix = ", ")

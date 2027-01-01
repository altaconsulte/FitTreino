package com.example.util

import com.example.model.Exercise
import com.example.model.MuscleGroup

/** Busca sem depender de acentos, também na explicação: "bíceps" ou "glúteos" encontram o exercício. */
fun List<Exercise>.matching(query: String, group: MuscleGroup? = null): List<Exercise> {
    val term = query.normalizedForSearch()
    return filter { exercise ->
        (group == null || exercise.grupoMuscular == group) && (
            term.isEmpty() ||
                listOf(exercise.nome, exercise.grupoMuscular.displayName, exercise.maquina, exercise.observacoes)
                    .any { it.normalizedForSearch().contains(term) }
            )
    }
}

fun List<Exercise>.alphabetical(): List<Exercise> =
    map { it.nome.normalizedForSearch() to it }.sortedBy { it.first }.map { it.second }

/** Os de nome parecido com [exercise] primeiro, e entre eles os do mesmo grupo muscular. */
fun List<Exercise>.mostSimilarTo(exercise: Exercise): List<Exercise> {
    fun words(name: String) = name.normalizedForSearch().split(Regex("[^a-z0-9]+")).filter { it.length > 3 }.toSet()
    val wanted = words(exercise.nome)
    return alphabetical().map { candidate ->
        val name = words(candidate.nome)
        val shared = name.count { it in wanted }
        val sameGroup = if (candidate.grupoMuscular == exercise.grupoMuscular) 1 else 0
        // Cada palavra em comum vale mais que o grupo; palavras sobrando desempatam
        candidate to if (shared == 0) 0 else shared * 100 + sameGroup * 50 - (name.size - shared)
    }.sortedByDescending { it.second }.map { it.first }
}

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

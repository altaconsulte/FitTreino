package com.example.model

import java.util.UUID

data class Exercise(
    val id: String = UUID.randomUUID().toString(),
    val nome: String,
    val grupoMuscular: MuscleGroup,
    val series: Int = 3,
    val repeticoes: String = "10-12",
    val carga: Double? = null,
    val descansoSegundos: Int = 60,
    val observacoes: String = ""
)

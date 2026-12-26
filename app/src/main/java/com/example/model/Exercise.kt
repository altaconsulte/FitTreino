package com.example.model

import java.util.UUID

/** Cadastro da biblioteca. Carga, séries e intervalo pertencem ao treino ([WorkoutExerciseRef]). */
data class Exercise(
    val id: String = UUID.randomUUID().toString(),
    val nome: String,
    val grupoMuscular: MuscleGroup,
    val maquina: String = "",
    val observacoes: String = ""
)

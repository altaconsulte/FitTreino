package com.example.model

import java.util.UUID

/** Uma série feita. Um dos dois valores pode ficar em branco. */
data class SetLog(val repeticoes: Int? = null, val carga: Double? = null) {
    val isEmpty: Boolean get() = repeticoes == null && carga == null
}

/** O que foi feito de um exercício. Guarda o nome para continuar legível se ele for excluído. */
data class ExerciseLog(
    val exercicioId: String,
    val nome: String,
    val series: List<SetLog>,
    val unidade: LoadUnit = LoadUnit()
)

/** Um treino concluído. */
data class WorkoutSession(
    val id: String = UUID.randomUUID().toString(),
    val treinoId: String,
    val treinoNome: String,
    /** aaaa-mm-dd */
    val data: String,
    /** Minutos desde a meia-noite. */
    val inicio: Int,
    val exercicios: List<ExerciseLog>,
    val observacao: String = "",
    /** O que o personal respondeu sobre este treino. */
    val avaliacao: String = ""
)

/** Resposta do personal a um treino recebido. */
data class WorkoutEvaluation(val registroId: String, val texto: String)

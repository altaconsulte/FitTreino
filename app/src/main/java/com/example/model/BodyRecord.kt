package com.example.model

import java.util.UUID

enum class BodyMeasure(val label: String, val unit: String) {
    PESO("Peso", "kg"),
    GORDURA("Gordura", "%"),
    PEITO("Peito", "cm"),
    CINTURA("Cintura", "cm"),
    QUADRIL("Quadril", "cm"),
    BRACO("Braço", "cm"),
    COXA("Coxa", "cm"),
    PANTURRILHA("Panturrilha", "cm")
}

/** Medidas do corpo em um dia. Só entram as que a pessoa anotou. */
data class BodyRecord(
    val id: String = UUID.randomUUID().toString(),
    /** aaaa-mm-dd */
    val data: String,
    val valores: Map<BodyMeasure, Double>
)

package com.example.model

enum class MuscleGroup(val displayName: String) {
    PEITO("Peito"),
    COSTAS("Costas"),
    PERNAS("Pernas"),
    OMBROS("Ombros"),
    BRACOS("Braços"),
    ABDOMEN("Abdômen"),
    CARDIO("Cardio"),
    CALISTENIA("Calistenia"),
    FUNCIONAL("Funcional"),
    ALONGAMENTO("Alongamento"),
    OUTRO("Outro");

    companion object {
        fun fromString(value: String): MuscleGroup {
            return entries.find { 
                it.name.equals(value, ignoreCase = true) || 
                it.displayName.equals(value, ignoreCase = true) 
            } ?: OUTRO
        }
    }
}

package com.example.data

import com.example.model.Exercise
import com.example.model.MuscleGroup
import com.example.model.Workout
import com.example.model.WorkoutExerciseRef
import java.util.UUID

object InitialData {

    fun getDefaultExercises(): List<Exercise> {
        return listOf(
            Exercise(
                id = "ex-supino-reto",
                nome = "Supino Reto com Barra",
                grupoMuscular = MuscleGroup.PEITO,
                maquina = "Banco reto e barra",
                observacoes = "Pegada firme, pés plantados no chão, descer até quase tocar o peito."
            ),
            Exercise(
                id = "ex-supino-inc-halteres",
                nome = "Supino Inclinado com Halteres",
                grupoMuscular = MuscleGroup.PEITO,
                maquina = "Banco inclinado e halteres",
                observacoes = "Banco inclinado a 30°, controlar a descida."
            ),
            Exercise(
                id = "ex-crucifixo-cabo",
                nome = "Crucifixo no Crossover",
                grupoMuscular = MuscleGroup.PEITO,
                maquina = "Crossover",
                observacoes = "Focar no aperto no pico da contração peitoral."
            ),
            Exercise(
                id = "ex-puxada-alta",
                nome = "Puxada Alta na Barra",
                grupoMuscular = MuscleGroup.COSTAS,
                maquina = "Puxador alto",
                observacoes = "Trazer a barra até a altura do queixo, escapulas retraídas."
            ),
            Exercise(
                id = "ex-remada-curvada",
                nome = "Remada Curvada com Barra",
                grupoMuscular = MuscleGroup.COSTAS,
                maquina = "Barra livre",
                observacoes = "Manter a coluna neutra e puxar na linha do umbigo."
            ),
            Exercise(
                id = "ex-remada-baixa",
                nome = "Remada Baixa no Triângulo",
                grupoMuscular = MuscleGroup.COSTAS,
                maquina = "Remada baixa com triângulo",
                observacoes = "Alongar a dorsal no retorno sem projetar excessivamente a lombar."
            ),
            Exercise(
                id = "ex-agachamento-livre",
                nome = "Agachamento Livre com Barra",
                grupoMuscular = MuscleGroup.PERNAS,
                maquina = "Barra livre e suporte",
                observacoes = "Pés na largura dos ombros, joelhos alinhados com a ponta dos pés."
            ),
            Exercise(
                id = "ex-leg-press-45",
                nome = "Leg Press 45°",
                grupoMuscular = MuscleGroup.PERNAS,
                maquina = "Leg press 45°",
                observacoes = "Não travar completamente os joelhos no topo."
            ),
            Exercise(
                id = "ex-cadeira-extensora",
                nome = "Cadeira Extensora",
                grupoMuscular = MuscleGroup.PERNAS,
                maquina = "Cadeira extensora",
                observacoes = "Segurar 1 segundo na contração máxima de quadríceps."
            ),
            Exercise(
                id = "ex-mesa-flexora",
                nome = "Mesa Flexora",
                grupoMuscular = MuscleGroup.PERNAS,
                maquina = "Mesa flexora",
                observacoes = "Quadril fixo no banco durante a flexão."
            ),
            Exercise(
                id = "ex-desenvolvimento-halteres",
                nome = "Desenvolvimento com Halteres",
                grupoMuscular = MuscleGroup.OMBROS,
                maquina = "Banco e halteres",
                observacoes = "Cotovelos levemente apontados para a frente."
            ),
            Exercise(
                id = "ex-elevacao-lateral",
                nome = "Elevação Lateral com Halteres",
                grupoMuscular = MuscleGroup.OMBROS,
                maquina = "Halteres",
                observacoes = "Movimento suave até a linha do ombro sem dar impulso com o tronco."
            ),
            Exercise(
                id = "ex-rosca-direta",
                nome = "Rosca Direta com Barra W",
                grupoMuscular = MuscleGroup.BRACOS,
                maquina = "Barra W",
                observacoes = "Cotovelos colados ao tronco."
            ),
            Exercise(
                id = "ex-triceps-corda",
                nome = "Tríceps Corda no Pulley",
                grupoMuscular = MuscleGroup.BRACOS,
                maquina = "Polia alta com corda",
                observacoes = "Abrir a corda no final do movimento de extensão."
            ),
            Exercise(
                id = "ex-prancha-abdominal",
                nome = "Prancha Abdominal Isométrica",
                grupoMuscular = MuscleGroup.ABDOMEN,
                maquina = "Colchonete",
                observacoes = "Contrair glúteos e abdômen, alinhando cabeça, tronco e pernas."
            ),
            Exercise(
                id = "ex-esteira-cardio",
                nome = "Corrida na Esteira",
                grupoMuscular = MuscleGroup.CARDIO,
                maquina = "Esteira",
                observacoes = "Aquecimento 3 min caminhada, 15 min corrida moderada, 2 min desaquecimento."
            )
        ) + ExerciseCatalog.exercises
    }

    fun getDefaultWorkouts(): List<Workout> {
        return listOf(
            Workout(
                id = "treino-a-peito-triceps",
                nome = "Treino A: Peito, Ombros e Tríceps",
                descricao = "Foco em membros superiores e empurrar. Hipertrofia e força.",
                exercicios = listOf(
                    WorkoutExerciseRef("ex-supino-reto", series = 4, repeticoes = "8-10", carga = 50.0, descansoSegundos = 90),
                    WorkoutExerciseRef("ex-supino-inc-halteres", series = 3, repeticoes = "10-12", carga = 20.0, descansoSegundos = 60),
                    WorkoutExerciseRef("ex-crucifixo-cabo", series = 3, repeticoes = "12-15", carga = 15.0, descansoSegundos = 45),
                    WorkoutExerciseRef("ex-desenvolvimento-halteres", series = 3, repeticoes = "10", carga = 16.0, descansoSegundos = 60),
                    WorkoutExerciseRef("ex-elevacao-lateral", series = 3, repeticoes = "15", carga = 10.0, descansoSegundos = 45),
                    WorkoutExerciseRef("ex-triceps-corda", series = 3, repeticoes = "12", carga = 25.0, descansoSegundos = 45)
                )
            ),
            Workout(
                id = "treino-b-costas-biceps-pernas",
                nome = "Treino B: Costas, Pernas e Bíceps",
                descricao = "Treino completo de puxar e pernas com alto gasto calórico.",
                exercicios = listOf(
                    WorkoutExerciseRef("ex-puxada-alta", series = 4, repeticoes = "10-12", carga = 45.0, descansoSegundos = 60),
                    WorkoutExerciseRef("ex-remada-curvada", series = 3, repeticoes = "8-10", carga = 40.0, descansoSegundos = 90),
                    WorkoutExerciseRef("ex-agachamento-livre", series = 4, repeticoes = "8-10", carga = 60.0, descansoSegundos = 120),
                    WorkoutExerciseRef("ex-leg-press-45", series = 3, repeticoes = "12", carga = 140.0, descansoSegundos = 90),
                    WorkoutExerciseRef("ex-rosca-direta", series = 3, repeticoes = "10", carga = 24.0, descansoSegundos = 60),
                    WorkoutExerciseRef("ex-prancha-abdominal", series = 3, repeticoes = "45s", descansoSegundos = 45)
                )
            )
        )
    }
}

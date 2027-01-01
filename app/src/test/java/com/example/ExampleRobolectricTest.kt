package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.data.FitTreinoRepository
import com.example.data.JsonSerialization
import com.example.model.Exercise
import com.example.model.MuscleGroup
import com.example.model.Workout
import com.example.model.WorkoutExerciseRef
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.UUID

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ExampleRobolectricTest {

    private lateinit var context: Context
    private lateinit var repository: FitTreinoRepository

    @Before
    fun setup() {
        context = ApplicationProvider.getApplicationContext<Context>()
        repository = FitTreinoRepository(context)
    }

    @Test
    fun testAppNameString() {
        val appName = context.getString(R.string.app_name)
        assertEquals("FitTreino", appName)
    }

    @Test
    fun testExerciseDuplicateValidation() {
        val ex1 = Exercise(nome = "Exercício Teste", grupoMuscular = MuscleGroup.PEITO)
        val result1 = repository.addExercise(ex1)
        assertTrue(result1.isSuccess)

        // Duplicate name should fail
        val exDuplicate = Exercise(nome = "exercício teste", grupoMuscular = MuscleGroup.PERNAS)
        val resultDuplicate = repository.addExercise(exDuplicate)
        assertFalse(resultDuplicate.isSuccess)
    }

    @Test
    fun testDeleteExerciseInWorkoutRule() {
        val ex = Exercise(nome = "Exercício Vinculado", grupoMuscular = MuscleGroup.COSTAS)
        repository.addExercise(ex)

        val workout = Workout(
            nome = "Treino com Ex",
            exercicios = listOf(WorkoutExerciseRef(exercicioId = ex.id))
        )
        repository.addWorkout(workout)

        // Attempt direct delete should fail because it's referenced in a workout
        val deleteResult = repository.deleteExercise(ex.id)
        assertFalse(deleteResult.isSuccess)

        // Replacing exercise in workout
        val substitute = Exercise(nome = "Exercício Substituto", grupoMuscular = MuscleGroup.COSTAS)
        repository.addExercise(substitute)

        repository.replaceExercise(repository.exercises.value.first { it.id == ex.id }, repository.exercises.value.first { it.id == substitute.id }, sameMovement = true, deleteOld = true)

        // Verify the original exercise is removed and workout now references the new one
        val updatedWorkout = repository.workouts.value.find { it.id == workout.id }
        assertNotNull(updatedWorkout)
        assertTrue(updatedWorkout!!.exercicios.any { it.exercicioId == substitute.id })
        assertFalse(updatedWorkout.exercicios.any { it.exercicioId == ex.id })
    }

    @Test
    fun testWorkoutSharePackageSerialization() {
        val ex = Exercise(nome = "Supino Reto", grupoMuscular = MuscleGroup.PEITO)
        val workout = Workout(
            nome = "Treino Peito",
            exercicios = listOf(WorkoutExerciseRef(exercicioId = ex.id))
        )
        repository.addExercise(ex)
        repository.addWorkout(workout)

        val pkg = repository.createSharePackage(workout.id)
        assertNotNull(pkg)
        assertEquals(1, pkg!!.exercicios.size)

        val base64 = JsonSerialization.sharePackageToBase64(pkg)
        assertTrue(base64.isNotEmpty())

        val parsed = JsonSerialization.parseSharePackage(base64)
        assertTrue(parsed.isSuccess)
        assertEquals("Treino Peito", parsed.getOrThrow().treino.nome)
        assertEquals("Supino Reto", parsed.getOrThrow().exercicios.first().nome)
    }
}

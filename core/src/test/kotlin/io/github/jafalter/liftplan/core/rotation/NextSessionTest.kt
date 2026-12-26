package io.github.jafalter.liftplan.core.rotation

import io.github.jafalter.liftplan.core.plan.ExerciseSet
import io.github.jafalter.liftplan.core.plan.FixedSets
import io.github.jafalter.liftplan.core.plan.PlannedExercise
import io.github.jafalter.liftplan.core.plan.RepsInReserve
import io.github.jafalter.liftplan.core.plan.Session
import io.github.jafalter.liftplan.core.plan.TotalReps
import io.github.jafalter.liftplan.core.plan.Week
import io.github.jafalter.liftplan.core.plan.WorkoutPlan
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class NextSessionTest {
    private fun plan(vararg sets: ExerciseSet, oneRepMax: Double? = 100.0, deload: Boolean = false): WorkoutPlan {
        val squat = PlannedExercise("barbell-squat", sets.toList(), optional = true, note = "Hi", perSide = true)
        return WorkoutPlan(
            name = "Test",
            weeks = listOf(Week("Week A", listOf(Session("Lift I", listOf(squat))), deload)),
            oneRepMaxKg = oneRepMax?.let { mapOf("barbell-squat" to it) }.orEmpty()
        )
    }

    private fun session(plan: WorkoutPlan, deload: Deload? = null, settings: LoadSettings = LoadSettings()) =
        nextSession(plan, Progress(PlanState(deload = deload)), settings)

    private fun sets(plan: WorkoutPlan, deload: Deload? = null, settings: LoadSettings = LoadSettings()) =
        session(plan, deload, settings).exercises.single().sets

    @Test
    fun `gives the planned sets with weights`() {
        val session = session(plan(FixedSets(4, 5, percent = 82.0), FixedSets(3, 8, rir = RepsInReserve(1, 2))))

        val expected = NextSession(
            weekName = "Week A",
            sessionName = "Lift I",
            isPlannedDeload = false,
            deload = null,
            weightPercent = 100.0,
            exercises = listOf(
                NextExercise(
                    exercise = "barbell-squat",
                    optional = true,
                    note = "Hi",
                    perSide = true,
                    sets = listOf(
                        NextSet(FixedSets(4, 5, percent = 82.0), weightKg = 82.5),
                        NextSet(FixedSets(3, 8, rir = RepsInReserve(1, 2)), weightKg = null)
                    )
                )
            )
        )
        assertEquals(expected, session)
    }

    @Test
    fun `a comeback deload only lowers the weight`() {
        val plan = plan(FixedSets(3, 10, percent = 70.0), TotalReps(100, percent = 60.0))
        assertEquals(
            listOf(
                NextSet(FixedSets(3, 10, percent = 56.0), weightKg = 55.0),
                NextSet(TotalReps(100, percent = 48.0), weightKg = 47.5)
            ),
            sets(plan, Deload.COMEBACK)
        )
    }

    @Test
    fun `a deload week also halves the sets, rounded up`() {
        val plan = plan(
            FixedSets(4, 5, percent = 75.0),
            FixedSets(3, 5, percent = 75.0),
            FixedSets(1, 5, percent = 75.0),
            TotalReps(100, percent = 75.0)
        )
        assertEquals(
            listOf(
                NextSet(FixedSets(2, 5, percent = 45.0), weightKg = 45.0),
                NextSet(FixedSets(2, 5, percent = 45.0), weightKg = 45.0),
                NextSet(FixedSets(1, 5, percent = 45.0), weightKg = 45.0),
                NextSet(TotalReps(50, percent = 45.0), weightKg = 45.0)
            ),
            sets(plan, Deload.WEEK)
        )
    }

    @Test
    fun `a deload leaves out reps in reserve and gives the share of the usual weight`() {
        val session = session(plan(FixedSets(3, 8, rir = RepsInReserve(1, 2))), Deload.COMEBACK)

        assertEquals(80.0, session.weightPercent)
        assertEquals(NextSet(FixedSets(3, 8), weightKg = null), session.exercises.single().sets.single())
    }

    @Test
    fun `a planned deload week is used as written`() {
        val session = session(plan(FixedSets(2, 3, percent = 80.0), deload = true), Deload.WEEK)

        assertTrue(session.isPlannedDeload)
        assertEquals(null, session.deload)
        assertEquals(NextSet(FixedSets(2, 3, percent = 80.0), 80.0), session.exercises.single().sets.single())
    }

    @Test
    fun `gives no weight without a one-rep max`() {
        val plan = plan(FixedSets(3, 5, percent = 80.0), oneRepMax = null)
        assertEquals(NextSet(FixedSets(3, 5, percent = 80.0), weightKg = null), sets(plan).single())
    }

    @Test
    fun `uses the settings and never goes below one step`() {
        val settings = LoadSettings(comebackPercent = 50.0, deloadWeekPercent = 90.0, weightIncrementKg = 1.0)
        val plan = plan(FixedSets(1, 5, percent = 82.0))

        assertEquals(41.0, sets(plan, Deload.COMEBACK, settings).single().weightKg)
        assertEquals(74.0, sets(plan, Deload.WEEK, settings).single().weightKg)
        assertEquals(2.5, sets(plan(FixedSets(1, 5, percent = 50.0), oneRepMax = 1.0)).single().weightKg)
        assertThrows(IllegalArgumentException::class.java) { LoadSettings(weightIncrementKg = 0.0) }
    }
}

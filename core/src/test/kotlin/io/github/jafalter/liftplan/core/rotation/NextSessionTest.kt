package io.github.jafalter.liftplan.core.rotation

import io.github.jafalter.liftplan.core.plan.Band
import io.github.jafalter.liftplan.core.plan.BandStrength
import io.github.jafalter.liftplan.core.plan.ChooseOne
import io.github.jafalter.liftplan.core.plan.ExerciseGroup
import io.github.jafalter.liftplan.core.plan.ExerciseSet
import io.github.jafalter.liftplan.core.plan.GroupType
import io.github.jafalter.liftplan.core.plan.Interval
import io.github.jafalter.liftplan.core.plan.Kilograms
import io.github.jafalter.liftplan.core.plan.Ladder
import io.github.jafalter.liftplan.core.plan.Percent
import io.github.jafalter.liftplan.core.plan.PlannedExercise
import io.github.jafalter.liftplan.core.plan.RepMax
import io.github.jafalter.liftplan.core.plan.Reps
import io.github.jafalter.liftplan.core.plan.RepsInReserve
import io.github.jafalter.liftplan.core.plan.RoutineContent
import io.github.jafalter.liftplan.core.plan.RoutineReference
import io.github.jafalter.liftplan.core.plan.Seconds
import io.github.jafalter.liftplan.core.plan.Session
import io.github.jafalter.liftplan.core.plan.SessionItem
import io.github.jafalter.liftplan.core.plan.Sets
import io.github.jafalter.liftplan.core.plan.TotalReps
import io.github.jafalter.liftplan.core.plan.Week
import io.github.jafalter.liftplan.core.plan.Work
import io.github.jafalter.liftplan.core.plan.WorkoutPlan
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class NextSessionTest {
    private fun next(
        item: SessionItem,
        deload: Deload? = null,
        settings: LoadSettings = LoadSettings(),
        plannedDeload: Boolean = false,
        routines: Map<String, RoutineContent> = emptyMap()
    ): NextSession {
        val plan = WorkoutPlan(
            name = "Test",
            weeks = listOf(Week("Week A", listOf(Session("Lift I", listOf(item))), plannedDeload)),
            oneRepMaxKg = mapOf("barbell-squat" to 100.0),
            routines = routines
        )
        return nextSession(plan, Progress(PlanState(deload = deload)), settings)
    }

    private fun item(item: SessionItem, deload: Deload? = null, routines: Map<String, RoutineContent> = emptyMap()) =
        next(item, deload, routines = routines).session.exercises.single()

    private fun squat(work: Work) = PlannedExercise("barbell-squat", work)

    private fun squat(vararg sets: ExerciseSet) = squat(Sets(sets.toList()))

    private fun reps(count: Int, reps: Int, percent: Double) =
        ExerciseSet(Reps(reps), count = count, load = Percent(percent))

    @Test
    fun `gives the session as planned`() {
        val exercise = squat(reps(4, 5, percent = 82.0), ExerciseSet(Reps(8), count = 3, rir = RepsInReserve(1, 2)))
            .copy(optional = true, note = "Hi", perSide = true)
        val next = next(exercise)

        assertEquals("Week A", next.weekName)
        assertEquals(Session("Lift I", listOf(exercise)), next.session)
        assertEquals(100.0, next.weightPercent)
        assertNull(next.deload)
    }

    @Test
    fun `works out the weight`() {
        val next = next(squat(reps(1, 5, percent = 82.0)))

        assertEquals(82.5, next.weightKg("barbell-squat", Percent(82.0)))
        assertNull(next.weightKg("barbell-row", Percent(82.0)))
        assertEquals(17.0, next.weightKg("barbell-row", Kilograms(17.0)))
        assertNull(next.weightKg("barbell-squat", RepMax(15)))
        assertNull(next.weightKg("barbell-squat", null))
    }

    @Test
    fun `a comeback deload only lowers the weight`() {
        val planned = squat(
            reps(3, 10, percent = 70.0),
            ExerciseSet(TotalReps(100), load = Percent(60.0)),
            ExerciseSet(Reps(5), count = 3, load = Kilograms(24.0))
        )
        val lighter = squat(
            reps(3, 10, percent = 56.0),
            ExerciseSet(TotalReps(100), load = Percent(48.0)),
            ExerciseSet(Reps(5), count = 3, load = Kilograms(20.0))
        )
        assertEquals(lighter, item(planned, Deload.COMEBACK))
    }

    @Test
    fun `a deload week also halves the sets, rounded up`() {
        val planned = squat(
            reps(4, 5, percent = 75.0),
            reps(3, 5, percent = 75.0),
            reps(1, 5, percent = 75.0),
            ExerciseSet(TotalReps(100), load = Percent(75.0)),
            ExerciseSet(Seconds(30), count = 3, load = Band(BandStrength.LIGHT), perSide = true, restSeconds = 20)
        )
        val lighter = squat(
            reps(2, 5, percent = 45.0),
            reps(2, 5, percent = 45.0),
            reps(1, 5, percent = 45.0),
            ExerciseSet(TotalReps(50), load = Percent(45.0)),
            ExerciseSet(Seconds(30), count = 2, load = Band(BandStrength.LIGHT), perSide = true, restSeconds = 20)
        )
        assertEquals(lighter, item(planned, Deload.WEEK))
    }

    @Test
    fun `a deload week halves intervals but keeps the steps of a ladder`() {
        assertEquals(squat(Interval(30, 30, 5)), item(squat(Interval(30, 30, 10)), Deload.WEEK))
        assertEquals(squat(Interval(30, 30, 10)), item(squat(Interval(30, 30, 10)), Deload.COMEBACK))
        val ladder = Ladder(listOf(15, 10, 5), Percent(60.0), RepsInReserve(1), listOf(60, 30))
        assertEquals(squat(ladder.copy(load = Percent(36.0), rir = null)), item(squat(ladder), Deload.WEEK))
    }

    @Test
    fun `a deload week halves the rounds of a group or else its sets`() {
        fun group(rounds: Int, sets: Int, percent: Double) =
            ExerciseGroup(GroupType.CIRCUIT, rounds, listOf(squat(reps(sets, 5, percent))))

        assertEquals(group(2, 4, percent = 30.0), item(group(3, 4, percent = 50.0), Deload.WEEK))
        assertEquals(group(1, 2, percent = 30.0), item(group(1, 4, percent = 50.0), Deload.WEEK))
        assertEquals(group(3, 4, percent = 40.0), item(group(3, 4, percent = 50.0), Deload.COMEBACK))
    }

    @Test
    fun `fills in routines, also inside a choice`() {
        val sled = PlannedExercise("sled", Interval(20, 40, 8), note = "Heavy")
        val flow = ExerciseGroup(GroupType.FLOW, 1, listOf(squat(reps(1, 5, percent = 50.0))))
        val routines = mapOf("sled" to sled, "mobility-flow" to flow, "arms" to flow.copy(name = "Arm day"))

        assertEquals(sled, item(RoutineReference("sled"), routines = routines))
        assertEquals(
            sled.copy(optional = true, note = "Easy"),
            item(RoutineReference("sled", optional = true, note = "Easy"), routines = routines)
        )
        val choice = ChooseOne(
            listOf(
                ChooseOne.Option(RoutineReference("mobility-flow"), hint = "Pick when tired"),
                ChooseOne.Option(RoutineReference("arms"))
            )
        )
        val lighterFlow = flow.copy(exercises = listOf(squat(reps(1, 5, percent = 40.0))))
        assertEquals(
            ChooseOne(
                listOf(
                    ChooseOne.Option(lighterFlow.copy(name = "Mobility flow"), hint = "Pick when tired"),
                    ChooseOne.Option(lighterFlow.copy(name = "Arm day"))
                )
            ),
            item(choice, Deload.COMEBACK, routines)
        )
    }

    @Test
    fun `a deload leaves out reps in reserve and gives the share of the usual weight`() {
        val next = next(squat(ExerciseSet(Reps(8), count = 3, rir = RepsInReserve(1, 2))), Deload.COMEBACK)

        assertEquals(80.0, next.weightPercent)
        assertEquals(squat(ExerciseSet(Reps(8), count = 3)), next.session.exercises.single())
    }

    @Test
    fun `a planned deload week is used as written`() {
        val planned = squat(reps(2, 3, percent = 80.0))
        val next = next(planned, Deload.WEEK, plannedDeload = true)

        assertTrue(next.isPlannedDeload)
        assertNull(next.deload)
        assertEquals(planned, next.session.exercises.single())
    }

    @Test
    fun `uses the settings and never goes below one step`() {
        val settings = LoadSettings(comebackPercent = 50.0, deloadWeekPercent = 90.0, weightIncrementKg = 1.0)
        val planned = squat(ExerciseSet(Reps(5), load = Kilograms(82.0)))

        fun kg(deload: Deload, item: SessionItem = planned, with: LoadSettings = settings): Double? {
            val next = next(item, deload, with)
            val sets = (next.session.exercises.single() as PlannedExercise).work as Sets
            return next.weightKg("barbell-squat", sets.sets.single().load)
        }

        assertEquals(41.0, kg(Deload.COMEBACK))
        assertEquals(74.0, kg(Deload.WEEK))
        assertEquals(74.0, kg(Deload.WEEK, squat(reps(1, 5, percent = 82.0))))
        assertEquals(2.5, kg(Deload.WEEK, squat(reps(1, 5, percent = 1.0)), LoadSettings()))
        // A weight below one step must not get heavier.
        assertEquals(2.0, kg(Deload.WEEK, squat(ExerciseSet(Reps(5), load = Kilograms(2.0))), LoadSettings()))
        assertThrows(IllegalArgumentException::class.java) { LoadSettings(weightIncrementKg = 0.0) }
    }
}

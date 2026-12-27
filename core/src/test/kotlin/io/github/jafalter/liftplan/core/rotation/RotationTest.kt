package io.github.jafalter.liftplan.core.rotation

import io.github.jafalter.liftplan.core.plan.ExerciseSet
import io.github.jafalter.liftplan.core.plan.PlanFormat
import io.github.jafalter.liftplan.core.plan.PlanParseResult
import io.github.jafalter.liftplan.core.plan.PlannedExercise
import io.github.jafalter.liftplan.core.plan.Reps
import io.github.jafalter.liftplan.core.plan.Session
import io.github.jafalter.liftplan.core.plan.Sets
import io.github.jafalter.liftplan.core.plan.Week
import io.github.jafalter.liftplan.core.plan.WorkoutPlan
import io.github.jafalter.liftplan.core.plan.parsePlan
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class RotationTest {
    private fun week(sessions: Int, deload: Boolean = false) = Week(
        name = "Week",
        sessions = List(sessions) {
            Session(
                "Lift ${it + 1}",
                listOf(PlannedExercise("barbell-squat", Sets(listOf(ExerciseSet(Reps(5), count = 3)))))
            )
        },
        deload = deload
    )

    private fun rotation(vararg weeks: Week) = Rotation(WorkoutPlan("Test", weeks.toList()))

    private fun at(week: Int, session: Int, deload: Deload? = null) = Progress(PlanState(week, session, deload))

    @Test
    fun `a full cycle of the real plan visits every session in order and starts again`() {
        val text = checkNotNull(javaClass.getResource("/sustain.yaml")).readText()
        val plan = (parsePlan(text, PlanFormat.YAML) as PlanParseResult.Success).plan
        val rotation = Rotation(plan)
        val expected = plan.weeks.flatMap { week -> week.sessions.map { week.name to it.name } }
        assertEquals(24, expected.size)

        val visited = generateSequence(Progress(), rotation::advance).take(25)
            .map { nextSession(plan, it) }
            .map { it.weekName to it.session.name }
            .toList()

        assertEquals(expected + expected.first(), visited)
    }

    @Test
    fun `a comeback deload lasts one session`() {
        val rotation = rotation(week(3))
        val started = rotation.start(Deload.COMEBACK, at(0, 0))

        assertEquals(PlanState(0, 0, Deload.COMEBACK), started.current)
        assertEquals(PlanState(0, 1), rotation.advance(started).current)
    }

    @Test
    fun `a deload week lasts until the end of the week`() {
        val rotation = rotation(week(3), week(3))
        val started = rotation.start(Deload.WEEK, at(0, 1))

        val lastSession = rotation.advance(started)
        assertEquals(PlanState(0, 2, Deload.WEEK), lastSession.current)
        assertEquals(PlanState(1, 0), rotation.advance(lastSession).current)
    }

    @Test
    fun `a deload week also ends in a plan with a single week`() {
        assertEquals(PlanState(0, 0), rotation(week(2)).advance(at(0, 1, Deload.WEEK)).current)
        assertEquals(PlanState(0, 0), rotation(week(1)).advance(at(0, 0, Deload.WEEK)).current)
    }

    @Test
    fun `deloads replace each other and can be stopped`() {
        val rotation = rotation(week(3))
        val comeback = rotation.start(Deload.COMEBACK, at(0, 0, Deload.WEEK))

        assertEquals(Deload.COMEBACK, comeback.current.deload)
        assertEquals(PlanState(0, 0), rotation.stopDeload(comeback).current)
    }

    @Test
    fun `a planned deload week only allows a comeback deload`() {
        val rotation = rotation(week(3, deload = true))

        assertFalse(rotation.canStart(Deload.WEEK, Progress()))
        assertThrows(IllegalArgumentException::class.java) { rotation.start(Deload.WEEK, Progress()) }
        assertTrue(rotation.canStart(Deload.COMEBACK, Progress()))
    }

    @Test
    fun `undo takes back one action, including the deload that ended with it`() {
        val rotation = rotation(week(1), week(3))
        val started = rotation.start(Deload.COMEBACK, Progress())
        val finished = rotation.advance(started)

        val undone = rotation.undo(finished)
        assertEquals(started.current, undone.current)
        assertFalse(undone.canUndo)
        assertEquals(undone, rotation.undo(undone))
        assertEquals(PlanState(), rotation.undo(started).current)
    }

    @Test
    fun `starting the same deload twice keeps the undo step`() {
        val rotation = rotation(week(3))
        val started = rotation.start(Deload.WEEK, Progress())
        assertEquals(started, rotation.start(Deload.WEEK, started))
    }

    @Test
    fun `continues sensibly when the plan was edited`() {
        val rotation = rotation(week(3), week(2), week(3, deload = true))

        assertEquals(PlanState(1, 0), rotation.locate(PlanState(1, 2, Deload.WEEK)))
        assertEquals(PlanState(0, 0), rotation.locate(PlanState(5, 1)))
        assertEquals(PlanState(2, 1), rotation.locate(PlanState(2, 1, Deload.WEEK)))
        assertEquals(PlanState(1, 1), rotation.advance(at(1, 2)).current)
        assertEquals(PlanState(0, 0), rotation.undo(Progress(PlanState(0, 1), PlanState(5, 0))).current)
    }

    @Test
    fun `works through weeks that use a template`() {
        val template = Week(name = "Week", template = "x")
        val plan =
            WorkoutPlan("Test", listOf(template, week(1), template), weekTemplates = mapOf("x" to week(2).sessions))
        val visited = generateSequence(Progress(), Rotation(plan)::advance).take(6).map { it.current }.toList()
        val expected = listOf(0 to 0, 0 to 1, 1 to 0, 2 to 0, 2 to 1, 0 to 0).map { PlanState(it.first, it.second) }
        assertEquals(expected, visited)
    }

    @Test
    fun `rejects a plan without sessions`() {
        assertThrows(IllegalArgumentException::class.java) { rotation() }
        assertThrows(IllegalArgumentException::class.java) { rotation(week(0)) }
    }
}

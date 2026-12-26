package io.github.jafalter.liftplan.core.rotation

import io.github.jafalter.liftplan.core.plan.ExerciseSet
import io.github.jafalter.liftplan.core.plan.FixedSets
import io.github.jafalter.liftplan.core.plan.PlannedExercise
import io.github.jafalter.liftplan.core.plan.TotalReps
import io.github.jafalter.liftplan.core.plan.WorkoutPlan
import io.github.jafalter.liftplan.core.roundToIncrement

/** @property weightIncrementKg the smallest step in which weight can be added. */
data class LoadSettings(
    val comebackPercent: Double = 80.0,
    val deloadWeekPercent: Double = 60.0,
    val weightIncrementKg: Double = 2.5
) {
    init {
        require(comebackPercent > 0 && deloadWeekPercent > 0) { "Deload percentages must be above 0" }
        require(weightIncrementKg > 0) { "The weight increment must be above 0" }
    }
}

/**
 * The session to do next, with any deload already applied.
 *
 * @property isPlannedDeload true if the week is a deload as written in the plan.
 * @property weightPercent percentage of the usual weight, 100 without a deload. Meant for sets without a `percent`.
 */
data class NextSession(
    val weekName: String,
    val sessionName: String,
    val isPlannedDeload: Boolean,
    val deload: Deload?,
    val weightPercent: Double,
    val exercises: List<NextExercise>
)

data class NextExercise(
    val exercise: String,
    val optional: Boolean,
    val note: String?,
    val perSide: Boolean,
    val sets: List<NextSet>
)

/** @property weightKg null if the set has no `percent` or the exercise has no one-rep max. */
data class NextSet(val set: ExerciseSet, val weightKg: Double?)

fun nextSession(plan: WorkoutPlan, progress: Progress, settings: LoadSettings = LoadSettings()): NextSession {
    val state = Rotation(plan).locate(progress.current)
    val week = plan.weeks[state.week]
    val session = week.sessions[state.session]
    val weightPercent = when (state.deload) {
        null -> 100.0
        Deload.COMEBACK -> settings.comebackPercent
        Deload.WEEK -> settings.deloadWeekPercent
    }

    fun nextSet(exercise: PlannedExercise, planned: ExerciseSet): NextSet {
        val set = if (state.deload == null) planned else planned.reduced(state.deload, weightPercent)
        val oneRepMax = plan.oneRepMaxKg[exercise.exercise]
        val weightKg = set.percent?.let { percent ->
            oneRepMax?.let {
                roundToIncrement(it * percent / 100, settings.weightIncrementKg)
                    .coerceAtLeast(settings.weightIncrementKg)
            }
        }
        return NextSet(set, weightKg)
    }

    return NextSession(
        weekName = week.name,
        sessionName = session.name,
        isPlannedDeload = week.deload,
        deload = state.deload,
        weightPercent = weightPercent,
        exercises = session.exercises.map { exercise ->
            NextExercise(
                exercise = exercise.exercise,
                optional = exercise.optional,
                note = exercise.note,
                perSide = exercise.perSide,
                sets = exercise.sets.map { nextSet(exercise, it) }
            )
        }
    )
}

/** Reps in reserve are left out, because a lighter weight leaves more in reserve than planned. */
private fun ExerciseSet.reduced(deload: Deload, weightPercent: Double): ExerciseSet {
    val percent = percent?.let { it * weightPercent / 100 }
    val halve = deload == Deload.WEEK
    return when (this) {
        is FixedSets -> FixedSets(if (halve) halfRoundedUp(count) else count, reps, percent)
        is TotalReps -> TotalReps(if (halve) halfRoundedUp(totalReps) else totalReps, percent)
    }
}

private fun halfRoundedUp(number: Int) = (number + 1) / 2

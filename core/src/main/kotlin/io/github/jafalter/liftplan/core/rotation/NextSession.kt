package io.github.jafalter.liftplan.core.rotation

import io.github.jafalter.liftplan.core.plan.ChooseOne
import io.github.jafalter.liftplan.core.plan.ExerciseGroup
import io.github.jafalter.liftplan.core.plan.ExerciseSet
import io.github.jafalter.liftplan.core.plan.Interval
import io.github.jafalter.liftplan.core.plan.Kilograms
import io.github.jafalter.liftplan.core.plan.Ladder
import io.github.jafalter.liftplan.core.plan.Load
import io.github.jafalter.liftplan.core.plan.Percent
import io.github.jafalter.liftplan.core.plan.PlannedExercise
import io.github.jafalter.liftplan.core.plan.RoutineReference
import io.github.jafalter.liftplan.core.plan.Session
import io.github.jafalter.liftplan.core.plan.SessionItem
import io.github.jafalter.liftplan.core.plan.Sets
import io.github.jafalter.liftplan.core.plan.TotalReps
import io.github.jafalter.liftplan.core.plan.Work
import io.github.jafalter.liftplan.core.plan.WorkoutPlan
import io.github.jafalter.liftplan.core.plan.readableId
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
 * @property session does not contain any [RoutineReference], because routines are filled in.
 * @property isPlannedDeload true if the week is a deload as written in the plan.
 * @property weightPercent percentage of the usual weight, 100 without a deload. Meant for loads that are not in kg.
 */
data class NextSession(
    val weekName: String,
    val session: Session,
    val isPlannedDeload: Boolean,
    val deload: Deload?,
    val weightPercent: Double,
    private val oneRepMaxKg: Map<String, Double>,
    private val weightIncrementKg: Double
) {
    /** Gives null if the load does not say, or if the exercise has no one-rep max. */
    fun weightKg(exercise: String, load: Load?): Double? = when (load) {
        is Kilograms -> load.kg
        is Percent -> oneRepMaxKg[exercise]?.let { loadable(it * load.percent / 100, weightIncrementKg) }
        else -> null
    }
}

fun nextSession(plan: WorkoutPlan, progress: Progress, settings: LoadSettings = LoadSettings()): NextSession {
    val state = Rotation(plan).locate(progress.current)
    val week = plan.weeks[state.week]
    val session = plan.sessionsOf(week)[state.session]
    val weightPercent = when (state.deload) {
        null -> 100.0
        Deload.COMEBACK -> settings.comebackPercent
        Deload.WEEK -> settings.deloadWeekPercent
    }
    val items = session.exercises.map { fillIn(it, plan) }
    val reduction = state.deload?.let {
        Reduction(weightPercent, halveSets = it == Deload.WEEK, weightIncrementKg = settings.weightIncrementKg)
    }

    return NextSession(
        weekName = week.name,
        session = session.copy(exercises = if (reduction == null) items else items.map(reduction::reduce)),
        isPlannedDeload = week.deload,
        deload = state.deload,
        weightPercent = weightPercent,
        oneRepMaxKg = plan.oneRepMaxKg,
        weightIncrementKg = settings.weightIncrementKg
    )
}

/** Replaces a reference with the routine. A note at the reference is more specific than one in the routine. */
private fun fillIn(item: SessionItem, plan: WorkoutPlan): SessionItem = when (item) {
    is PlannedExercise, is ExerciseGroup -> item

    is ChooseOne -> item.copy(options = item.options.map { it.copy(item = fillIn(it.item, plan)) })

    is RoutineReference -> when (val routine = plan.routines.getValue(item.routine)) {
        is PlannedExercise -> routine.copy(
            optional = routine.optional || item.optional,
            note = item.note ?: routine.note
        )

        is ExerciseGroup -> routine.copy(
            name = routine.name ?: readableId(item.routine),
            optional = routine.optional || item.optional,
            note = item.note ?: routine.note
        )
    }
}

/**
 * Makes a session lighter.
 *
 * Only percentages and kg can be lowered. Bands, rep maxes and bodyweight stay as written. Reps in reserve are left out,
 * because a lighter weight leaves more in reserve than planned.
 */
private class Reduction(
    private val weightPercent: Double,
    private val halveSets: Boolean,
    private val weightIncrementKg: Double
) {
    fun reduce(item: SessionItem): SessionItem = when (item) {
        is PlannedExercise -> reduce(item, halveSets)
        is ExerciseGroup -> reduce(item)
        is ChooseOne -> item.copy(options = item.options.map { it.copy(item = reduce(it.item)) })
        is RoutineReference -> item
    }

    /** Halves either the rounds or the sets, because halving both would leave only a quarter of the work. */
    private fun reduce(group: ExerciseGroup): ExerciseGroup {
        val halveRounds = halveSets && group.rounds > 1
        return group.copy(
            rounds = if (halveRounds) halfRoundedUp(group.rounds) else group.rounds,
            exercises = group.exercises.map { reduce(it, halveSets && !halveRounds) }
        )
    }

    private fun reduce(exercise: PlannedExercise, halve: Boolean) = exercise.copy(work = reduce(exercise.work, halve))

    private fun reduce(work: Work, halve: Boolean): Work = when (work) {
        is Sets -> Sets(work.sets.map { reduce(it, halve) })

        is Interval -> if (halve) work.copy(rounds = halfRoundedUp(work.rounds)) else work

        // Every step is a single set, so there is nothing to halve.
        is Ladder -> work.copy(load = reduce(work.load), rir = null)
    }

    private fun reduce(set: ExerciseSet, halve: Boolean): ExerciseSet {
        val lighter = set.copy(load = reduce(set.load), rir = null)
        val target = set.target
        return when {
            !halve -> lighter
            target is TotalReps -> lighter.copy(target = TotalReps(halfRoundedUp(target.reps)))
            else -> lighter.copy(count = halfRoundedUp(set.count))
        }
    }

    private fun reduce(load: Load?): Load? = when (load) {
        is Percent -> Percent(load.percent * weightPercent / 100)
        is Kilograms -> Kilograms(minOf(load.kg, loadable(load.kg * weightPercent / 100, weightIncrementKg)))
        else -> load
    }
}

/** The nearest weight that can be loaded, and at least one step. */
private fun loadable(weightKg: Double, incrementKg: Double) =
    roundToIncrement(weightKg, incrementKg).coerceAtLeast(incrementKg)

private fun halfRoundedUp(number: Int) = (number + 1) / 2

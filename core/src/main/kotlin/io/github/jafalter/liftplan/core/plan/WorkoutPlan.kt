package io.github.jafalter.liftplan.core.plan

/**
 * A workout plan as it is imported and exported. See `docs/plan-format.md`.
 *
 * The weeks repeat in the order listed. Exercises are referred to by id, for example `barbell-squat`.
 */
data class WorkoutPlan(
    val name: String,
    val weeks: List<Week>,
    val tips: Map<String, List<String>> = emptyMap(),
    val oneRepMaxKg: Map<String, Double> = emptyMap()
)

/** @property deload true if the week is already a deload as written, so it must not be reduced again. */
data class Week(val name: String, val sessions: List<Session>, val deload: Boolean = false)

data class Session(val name: String, val exercises: List<PlannedExercise>)

/** @property perSide true if the reps are per arm or leg. */
data class PlannedExercise(
    val exercise: String,
    val sets: List<ExerciseSet>,
    val optional: Boolean = false,
    val note: String? = null,
    val perSide: Boolean = false
)

sealed interface ExerciseSet {
    /** Percentage of the one-rep max. */
    val percent: Double?
    val rir: RepsInReserve?
}

/** [count] sets of [reps] reps each. */
data class FixedSets(
    val count: Int,
    val reps: Int,
    override val percent: Double? = null,
    override val rir: RepsInReserve? = null
) : ExerciseSet

/** [totalReps] reps in as few sets as possible. */
data class TotalReps(
    val totalReps: Int,
    override val percent: Double? = null,
    override val rir: RepsInReserve? = null
) : ExerciseSet

/** How many more reps would have been possible, as a range. A single number has [min] equal to [max]. */
data class RepsInReserve(val min: Int, val max: Int = min)

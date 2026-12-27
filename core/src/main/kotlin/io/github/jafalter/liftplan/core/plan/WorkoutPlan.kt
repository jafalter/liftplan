package io.github.jafalter.liftplan.core.plan

/**
 * A workout plan as it is imported and exported. See `docs/plan-format.md`.
 *
 * The weeks repeat in the order listed. Exercises are referred to by id, for example `barbell-squat`.
 *
 * @property routines parts of a session that are defined once, by id. Used through [RoutineReference].
 * @property weekTemplates sessions of a week that are defined once, by id. Used through [Week.template].
 */
data class WorkoutPlan(
    val name: String,
    val weeks: List<Week>,
    val tips: Map<String, List<String>> = emptyMap(),
    val oneRepMaxKg: Map<String, Double> = emptyMap(),
    val routines: Map<String, RoutineContent> = emptyMap(),
    val weekTemplates: Map<String, List<Session>> = emptyMap()
) {
    /** The sessions of a week, whether they are written in the week or in a template. */
    fun sessionsOf(week: Week): List<Session> =
        if (week.template == null) week.sessions else weekTemplates.getValue(week.template)

    /** Every exercise in the plan, also those in groups, routines and choices. */
    fun allExercises(): List<PlannedExercise> {
        val sessions = weeks.flatMap { it.sessions } + weekTemplates.values.flatten()
        return (sessions.flatMap { it.exercises } + routines.values).flatMap(::exercisesIn)
    }
}

private fun exercisesIn(item: SessionItem): List<PlannedExercise> = when (item) {
    is PlannedExercise -> listOf(item)
    is ExerciseGroup -> item.exercises
    is ChooseOne -> item.options.flatMap { exercisesIn(it.item) }
    is RoutineReference -> emptyList()
}

/**
 * Has either its own [sessions] or a [template].
 *
 * @property deload true if the week is already a deload as written, so it must not be reduced again.
 */
data class Week(
    val name: String,
    val sessions: List<Session> = emptyList(),
    val deload: Boolean = false,
    val template: String? = null
)

/** @property score what to compare with the last time. Only for a challenge. */
data class Session(
    val name: String,
    val exercises: List<SessionItem>,
    val kind: SessionKind? = null,
    val durationMinutes: Int? = null,
    val score: Score? = null
)

enum class SessionKind { LIFT, REGEN, CHALLENGE }

enum class Score { ROUNDS, TIME }

/** One entry in a session. */
sealed interface SessionItem {
    val optional: Boolean
    val note: String?
}

/** What a routine can stand for. */
sealed interface RoutineContent : SessionItem

/** @property perSide true if the work is per arm or leg. */
data class PlannedExercise(
    val exercise: String,
    val work: Work,
    override val optional: Boolean = false,
    override val note: String? = null,
    val perSide: Boolean = false
) : RoutineContent {
    val usesOneRepMax: Boolean
        get() = when (work) {
            is Sets -> work.sets.any { it.load is Percent }
            is Ladder -> work.load is Percent
            is Interval -> false
        }
}

/** Several exercises done as one unit, [rounds] times. */
data class ExerciseGroup(
    val type: GroupType,
    val rounds: Int,
    val exercises: List<PlannedExercise>,
    val restBetweenRoundsSeconds: Int? = null,
    val name: String? = null,
    override val optional: Boolean = false,
    override val note: String? = null
) : RoutineContent

enum class GroupType { CIRCUIT, FLOW, SUPERSET }

data class RoutineReference(
    val routine: String,
    override val optional: Boolean = false,
    override val note: String? = null
) : SessionItem

data class ChooseOne(
    val options: List<Option>,
    override val optional: Boolean = false,
    override val note: String? = null
) : SessionItem {
    /** @property hint when to pick this option. */
    data class Option(val item: SessionItem, val hint: String? = null)
}

/** What to do for an exercise. */
sealed interface Work

data class Sets(val sets: List<ExerciseSet>) : Work

/** [rounds] times [workSeconds] of work, each followed by [restSeconds] of rest. */
data class Interval(val workSeconds: Int, val restSeconds: Int, val rounds: Int) : Work

/**
 * One set for each entry in [steps], which are the reps.
 *
 * @property restSeconds the rests between the steps, so one fewer than there are steps. Empty if not given.
 */
data class Ladder(
    val steps: List<Int>,
    val load: Load? = null,
    val rir: RepsInReserve? = null,
    val restSeconds: List<Int> = emptyList()
) : Work

/**
 * [count] equal sets.
 *
 * @property load null for bodyweight or a weight of your choice.
 * @property restSeconds the rest after each set.
 * @property dropRule what to do when a set gets too short. Only for [TotalReps].
 */
data class ExerciseSet(
    val target: Target,
    val count: Int = 1,
    val load: Load? = null,
    val rir: RepsInReserve? = null,
    val perSide: Boolean = false,
    val restSeconds: Int? = null,
    val dropRule: String? = null
)

sealed interface Target

data class Reps(val reps: Int) : Target

data class Seconds(val seconds: Int) : Target

data class Meters(val meters: Int) : Target

/** This many reps in as few sets as possible. The set has a count of 1. */
data class TotalReps(val reps: Int) : Target

sealed interface Load

/** Percentage of the one-rep max. */
data class Percent(val percent: Double) : Load

data class Kilograms(val kg: Double) : Load

data class Band(val strength: BandStrength) : Load

enum class BandStrength { LIGHT, MEDIUM, HEAVY }

/** The weight that could be lifted for [reps] reps. */
data class RepMax(val reps: Int) : Load

/** How many more reps would have been possible, as a range. A single number has [min] equal to [max]. */
data class RepsInReserve(val min: Int, val max: Int = min)

/** Turns an id such as `mobility-flow` into "Mobility flow". */
fun readableId(id: String): String = id.replace('-', ' ').replaceFirstChar(Char::uppercase)

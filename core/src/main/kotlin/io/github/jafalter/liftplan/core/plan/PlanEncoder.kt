package io.github.jafalter.liftplan.core.plan

internal object Keys {
    const val FORMAT_VERSION = "formatVersion"
    const val NAME = "name"
    const val WEEKS = "weeks"
    const val TIPS = "tips"
    const val ONE_REP_MAX_KG = "oneRepMaxKg"
    const val DELOAD = "deload"
    const val SESSIONS = "sessions"
    const val EXERCISES = "exercises"
    const val EXERCISE = "exercise"
    const val OPTIONAL = "optional"
    const val NOTE = "note"
    const val PER_SIDE = "perSide"
    const val SETS = "sets"
    const val COUNT = "count"
    const val REPS = "reps"
    const val TOTAL_REPS = "totalReps"
    const val PERCENT = "percent"
    const val RIR = "rir"
}

/** Leaves out fields that have their default value. */
internal fun encodePlan(plan: WorkoutPlan): Map<String, Any> = buildMap {
    put(Keys.FORMAT_VERSION, PLAN_FORMAT_VERSION)
    put(Keys.NAME, plan.name)
    put(Keys.WEEKS, plan.weeks.map(::encodeWeek))
    if (plan.tips.isNotEmpty()) put(Keys.TIPS, plan.tips)
    if (plan.oneRepMaxKg.isNotEmpty()) put(Keys.ONE_REP_MAX_KG, plan.oneRepMaxKg.mapValues { plainNumber(it.value) })
}

private fun encodeWeek(week: Week) = buildMap {
    put(Keys.NAME, week.name)
    if (week.deload) put(Keys.DELOAD, true)
    put(Keys.SESSIONS, week.sessions.map(::encodeSession))
}

private fun encodeSession(session: Session) =
    mapOf(Keys.NAME to session.name, Keys.EXERCISES to session.exercises.map(::encodeExercise))

private fun encodeExercise(exercise: PlannedExercise) = buildMap {
    put(Keys.EXERCISE, exercise.exercise)
    if (exercise.optional) put(Keys.OPTIONAL, true)
    exercise.note?.let { put(Keys.NOTE, it) }
    if (exercise.perSide) put(Keys.PER_SIDE, true)
    put(Keys.SETS, exercise.sets.map(::encodeSet))
}

private fun encodeSet(set: ExerciseSet) = buildMap {
    when (set) {
        is FixedSets -> {
            put(Keys.COUNT, set.count)
            put(Keys.REPS, set.reps)
        }

        is TotalReps -> put(Keys.TOTAL_REPS, set.totalReps)
    }
    set.percent?.let { put(Keys.PERCENT, plainNumber(it)) }
    set.rir?.let { put(Keys.RIR, if (it.min == it.max) it.min else "${it.min}-${it.max}") }
}

/** Writes 80 rather than 80.0. */
private fun plainNumber(value: Double): Number = if (value == value.toInt().toDouble()) value.toInt() else value

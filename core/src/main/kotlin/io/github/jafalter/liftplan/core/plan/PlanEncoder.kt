package io.github.jafalter.liftplan.core.plan

import io.github.jafalter.liftplan.core.library.Exercise
import io.github.jafalter.liftplan.core.library.OwnLibrary
import io.github.jafalter.liftplan.core.library.jsonName

internal object Keys {
    const val FORMAT_VERSION = "formatVersion"
    const val NAME = "name"
    const val WEEKS = "weeks"
    const val TIPS = "tips"
    const val ONE_REP_MAX_KG = "oneRepMaxKg"
    const val ROUTINES = "routines"
    const val WEEK_TEMPLATES = "weekTemplates"
    const val LIBRARY = "library"
    const val MUSCLES = "muscles"
    const val EQUIPMENT = "equipment"
    const val DELOAD = "deload"
    const val SESSIONS = "sessions"
    const val TEMPLATE = "template"
    const val KIND = "kind"
    const val DURATION_MINUTES = "durationMinutes"
    const val SCORE = "score"
    const val EXERCISES = "exercises"
    const val EXERCISE = "exercise"
    const val ROUTINE = "routine"
    const val CHOOSE_ONE = "chooseOne"
    const val HINT = "hint"
    const val GROUP = "group"
    const val TYPE = "type"
    const val ROUNDS = "rounds"
    const val REST_BETWEEN_ROUNDS = "restBetweenRounds"
    const val OPTIONAL = "optional"
    const val NOTE = "note"
    const val PER_SIDE = "perSide"
    const val SETS = "sets"
    const val INTERVAL = "interval"
    const val WORK = "work"
    const val REST = "rest"
    const val SCHEME = "scheme"
    const val LADDER = "ladder"
    const val STEPS = "steps"
    const val COUNT = "count"
    const val REPS = "reps"
    const val SECONDS = "seconds"
    const val METERS = "meters"
    const val TOTAL_REPS = "totalReps"
    const val DROP_RULE = "dropRule"
    const val PERCENT = "percent"
    const val KG = "kg"
    const val BAND = "band"
    const val RM = "rm"
    const val RIR = "rir"
    const val REST_SECONDS = "restSeconds"
}

/** Leaves out fields that have their default value. */
internal fun encodePlan(plan: WorkoutPlan, library: OwnLibrary): Map<String, Any> = buildMap {
    put(Keys.FORMAT_VERSION, PLAN_FORMAT_VERSION)
    put(Keys.NAME, plan.name)
    if (plan.routines.isNotEmpty()) put(Keys.ROUTINES, plan.routines.mapValues { encodeRoutine(it.key, it.value) })
    if (plan.weekTemplates.isNotEmpty()) {
        put(Keys.WEEK_TEMPLATES, plan.weekTemplates.mapValues { mapOf(Keys.SESSIONS to it.value.map(::encodeSession)) })
    }
    put(Keys.WEEKS, plan.weeks.map(::encodeWeek))
    if (plan.tips.isNotEmpty()) put(Keys.TIPS, plan.tips)
    if (plan.oneRepMaxKg.isNotEmpty()) put(Keys.ONE_REP_MAX_KG, plan.oneRepMaxKg.mapValues { plainNumber(it.value) })
    val ownLibrary = encodeLibrary(library)
    if (ownLibrary.isNotEmpty()) put(Keys.LIBRARY, ownLibrary)
}

/** Media are left out, because a text file cannot hold them. */
private fun encodeLibrary(library: OwnLibrary) = buildMap {
    if (library.exercises.isNotEmpty()) put(Keys.EXERCISES, library.exercises.associate { it.id to encodeOwn(it) })
    if (library.tips.isNotEmpty()) put(Keys.TIPS, library.tips)
}

private fun encodeOwn(exercise: Exercise) = buildMap {
    put(Keys.NAME, exercise.name)
    if (exercise.muscles.isNotEmpty()) put(Keys.MUSCLES, exercise.muscles.map(::jsonName))
    if (exercise.equipment.isNotEmpty()) put(Keys.EQUIPMENT, exercise.equipment.map(::jsonName))
}

private fun encodeWeek(week: Week) = buildMap {
    put(Keys.NAME, week.name)
    if (week.deload) put(Keys.DELOAD, true)
    if (week.template == null) {
        put(Keys.SESSIONS, week.sessions.map(::encodeSession))
    } else {
        put(Keys.TEMPLATE, week.template)
    }
}

private fun encodeSession(session: Session) = buildMap {
    put(Keys.NAME, session.name)
    session.kind?.let { put(Keys.KIND, jsonName(it)) }
    session.durationMinutes?.let { put(Keys.DURATION_MINUTES, it) }
    session.score?.let { put(Keys.SCORE, jsonName(it)) }
    put(Keys.EXERCISES, session.exercises.map(::encodeItem))
}

/** An exercise with the same id as the routine does not have to be written. */
private fun encodeRoutine(id: String, content: RoutineContent) = if (content is PlannedExercise &&
    content.exercise == id
) {
    encodeItem(content) - Keys.EXERCISE
} else {
    encodeItem(content)
}

private fun encodeItem(item: SessionItem): Map<String, Any> = buildMap {
    when (item) {
        is PlannedExercise -> put(Keys.EXERCISE, item.exercise)

        is RoutineReference -> put(Keys.ROUTINE, item.routine)

        is ChooseOne -> put(Keys.CHOOSE_ONE, item.options.map(::encodeOption))

        is ExerciseGroup -> {
            item.name?.let { put(Keys.NAME, it) }
            put(Keys.GROUP, encodeGroup(item))
        }
    }
    if (item.optional) put(Keys.OPTIONAL, true)
    item.note?.let { put(Keys.NOTE, it) }
    if (item is PlannedExercise) {
        if (item.perSide) put(Keys.PER_SIDE, true)
        putAll(encodeWork(item.work))
    }
    if (item is ExerciseGroup) put(Keys.EXERCISES, item.exercises.map(::encodeItem))
}

private fun encodeOption(option: ChooseOne.Option) = buildMap {
    putAll(encodeItem(option.item))
    option.hint?.let { put(Keys.HINT, it) }
}

private fun encodeGroup(group: ExerciseGroup) = buildMap {
    put(Keys.TYPE, jsonName(group.type))
    put(Keys.ROUNDS, group.rounds)
    group.restBetweenRoundsSeconds?.let { put(Keys.REST_BETWEEN_ROUNDS, it) }
}

private fun encodeWork(work: Work): Map<String, Any> = when (work) {
    is Sets -> mapOf(Keys.SETS to work.sets.map(::encodeSet))

    is Interval -> mapOf(
        Keys.INTERVAL to mapOf(
            Keys.WORK to work.workSeconds,
            Keys.REST to work.restSeconds,
            Keys.ROUNDS to work.rounds
        )
    )

    is Ladder -> buildMap {
        put(Keys.SCHEME, Keys.LADDER)
        put(Keys.STEPS, work.steps)
        putAll(encodeLoad(work.load, work.rir))
        if (work.restSeconds.isNotEmpty()) put(Keys.REST_SECONDS, work.restSeconds)
    }
}

private fun encodeSet(set: ExerciseSet) = buildMap {
    if (set.target !is TotalReps) put(Keys.COUNT, set.count)
    when (val target = set.target) {
        is Reps -> put(Keys.REPS, target.reps)
        is Seconds -> put(Keys.SECONDS, target.seconds)
        is Meters -> put(Keys.METERS, target.meters)
        is TotalReps -> put(Keys.TOTAL_REPS, target.reps)
    }
    putAll(encodeLoad(set.load, set.rir))
    if (set.perSide) put(Keys.PER_SIDE, true)
    set.restSeconds?.let { put(Keys.REST_SECONDS, it) }
    set.dropRule?.let { put(Keys.DROP_RULE, it) }
}

private fun encodeLoad(load: Load?, rir: RepsInReserve?) = buildMap {
    when (load) {
        is Percent -> put(Keys.PERCENT, plainNumber(load.percent))
        is Kilograms -> put(Keys.KG, plainNumber(load.kg))
        is Band -> put(Keys.BAND, jsonName(load.strength))
        is RepMax -> put(Keys.RM, load.reps)
        null -> Unit
    }
    rir?.let { put(Keys.RIR, if (it.min == it.max) it.min else "${it.min}-${it.max}") }
}

/** Writes 80 rather than 80.0. */
private fun plainNumber(value: Double): Number = if (value == value.toInt().toDouble()) value.toInt() else value

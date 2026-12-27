package io.github.jafalter.liftplan.core.plan

import io.github.jafalter.liftplan.core.library.Equipment
import io.github.jafalter.liftplan.core.library.Exercise
import io.github.jafalter.liftplan.core.library.Muscle
import io.github.jafalter.liftplan.core.library.OwnLibrary
import io.github.jafalter.liftplan.core.library.jsonName

private const val MAX_PERCENT = 200.0
private const val MAX_WEIGHT_KG = 1000.0
private const val MAX_REPS_IN_RESERVE = 10
private const val MAX_COUNT = 1000
private const val MAX_SECONDS = 86_400
private const val MAX_METERS = 100_000
private val EXERCISE_ID = Regex("[a-z0-9]+(-[a-z0-9]+)*")
private val REPS_IN_RESERVE = Regex("""(\d{1,2})(?:\s*-\s*(\d{1,2}))?""")

private val ITEM_KEYS = listOf(Keys.EXERCISE, Keys.ROUTINE, Keys.CHOOSE_ONE, Keys.GROUP)
private val WORK_KEYS = listOf(Keys.SETS, Keys.INTERVAL, Keys.SCHEME)
private val TARGET_KEYS = listOf(Keys.REPS, Keys.SECONDS, Keys.METERS, Keys.TOTAL_REPS)
private val LOAD_KEYS = listOf(Keys.PERCENT, Keys.KG, Keys.BAND, Keys.RM)

private val VERSION_2_KEYS = setOf(
    Keys.LIBRARY,
    Keys.ROUTINES,
    Keys.WEEK_TEMPLATES,
    Keys.TEMPLATE,
    Keys.KIND,
    Keys.DURATION_MINUTES,
    Keys.SCORE,
    Keys.ROUTINE,
    Keys.CHOOSE_ONE,
    Keys.GROUP,
    Keys.INTERVAL,
    Keys.SCHEME,
    Keys.SECONDS,
    Keys.METERS,
    Keys.DROP_RULE,
    Keys.KG,
    Keys.BAND,
    Keys.RM,
    Keys.REST_SECONDS
)

/**
 * Turns plain maps and lists into a [WorkoutPlan].
 *
 * Every problem is added to [errors] and decoding goes on with a stand-in value, so one pass finds them all. The
 * stand-ins never leave this class, because a plan is only returned when there are no errors.
 */
internal class PlanDecoder(knownExercises: Set<String>?) {
    /** The exercises in the file itself are added when they are read. */
    private val knownExercises = knownExercises?.toMutableSet()
    private val errors = mutableListOf<PlanIssue>()
    private val warnings = mutableListOf<PlanIssue>()
    private val unknownExercises = mutableSetOf<String>()
    private var version = PLAN_FORMAT_VERSION

    /** Used ids by the path where they are used, to check them once the whole file is read. */
    private val usedRoutines = mutableMapOf<String, String>()
    private val usedTemplates = mutableMapOf<String, String>()

    fun decode(document: Any?): PlanParseResult {
        val root = Fields(document, "")
        if (!root.isObject) return PlanParseResult.Failure(errors)

        val fileVersion = root.required(Keys.FORMAT_VERSION)
        if (fileVersion is Int && fileVersion in 1..PLAN_FORMAT_VERSION) {
            version = fileVersion
        } else if (fileVersion != null) {
            // Another version may have other rules, so any further errors would only mislead.
            val message = "version $fileVersion is not supported, only 1 to $PLAN_FORMAT_VERSION"
            return PlanParseResult.Failure(listOf(PlanIssue(Keys.FORMAT_VERSION, message)))
        }

        val library = root.optional(Keys.LIBRARY)?.let { library(it, Keys.LIBRARY) } ?: OwnLibrary()
        library.exercises.forEach { knownExercises?.add(it.id) }
        val plan = WorkoutPlan(
            name = root.text(Keys.NAME),
            routines = root.byId(Keys.ROUTINES, ::routine),
            weekTemplates = root.byId(Keys.WEEK_TEMPLATES) { _, value, path ->
                decodeObject(value, path) { list(Keys.SESSIONS, ::session) }
            },
            weeks = root.list(Keys.WEEKS, ::week),
            tips = root.byId(Keys.TIPS) { id, value, path ->
                checkIsKnown(id, path)
                list(value, path, ::text)
            },
            oneRepMaxKg = root.byId(Keys.ONE_REP_MAX_KG) { id, value, path ->
                checkIsKnown(id, path)
                positive(value, path, MAX_WEIGHT_KG)
            }
        )
        root.rejectOthers()
        checkIsDefined(usedRoutines, plan.routines.keys, Keys.ROUTINES)
        checkIsDefined(usedTemplates, plan.weekTemplates.keys, Keys.WEEK_TEMPLATES)
        if (errors.isNotEmpty()) return PlanParseResult.Failure(errors)
        return PlanParseResult.Success(plan, warnings, library)
    }

    private fun library(value: Any?, path: String) = decodeObject(value, path) {
        OwnLibrary(
            exercises = byId(Keys.EXERCISES, ::ownExercise).values.toList(),
            tips = byId(Keys.TIPS) { _, tips, tipsPath ->
                // No tips at all is a valid choice here.
                if (tips is List<*> && tips.isEmpty()) emptyList() else list(tips, tipsPath, ::text)
            }
        )
    }

    private fun ownExercise(id: String, value: Any?, path: String) = decodeObject(value, path) {
        Exercise(
            id = id,
            name = text(Keys.NAME),
            aliases = emptyList(),
            muscles = choices<Muscle>(Keys.MUSCLES),
            equipment = choices<Equipment>(Keys.EQUIPMENT)
        )
    }

    private fun week(value: Any?, path: String) = decodeObject(value, path) {
        val template = optional(Keys.TEMPLATE)?.let { id(it, pathOf(Keys.TEMPLATE)) }
        if (template != null) {
            usedTemplates[pathOf(Keys.TEMPLATE)] = template
            if (optional(Keys.SESSIONS) != null) error(path, "use either sessions or template, not both")
        }
        Week(
            name = text(Keys.NAME),
            deload = flag(Keys.DELOAD),
            sessions = if (template == null) list(Keys.SESSIONS, ::session) else emptyList(),
            template = template
        )
    }

    private fun session(value: Any?, path: String) = decodeObject(value, path) {
        val kind = choice<SessionKind>(Keys.KIND)
        val score = choice<Score>(Keys.SCORE)
        if (score != null && kind != SessionKind.CHALLENGE) {
            error(pathOf(Keys.SCORE), "is only possible with kind: challenge")
        }
        Session(
            name = text(Keys.NAME),
            exercises = list(Keys.EXERCISES, ::item),
            kind = kind,
            durationMinutes = optional(Keys.DURATION_MINUTES)?.let { count(it, pathOf(Keys.DURATION_MINUTES)) },
            score = score
        )
    }

    private fun item(value: Any?, path: String) = decodeObject(value, path) { item() }

    private fun Fields.item(): SessionItem {
        val given = onlyOneOf(ITEM_KEYS)
        return when (given) {
            Keys.ROUTINE -> {
                val routine = id(optional(Keys.ROUTINE), pathOf(Keys.ROUTINE)).orEmpty()
                usedRoutines[pathOf(Keys.ROUTINE)] = routine
                RoutineReference(routine, optional = flag(Keys.OPTIONAL), note = note())
            }

            Keys.CHOOSE_ONE -> {
                val options = list(Keys.CHOOSE_ONE, ::option)
                if (options.size == 1) error(pathOf(Keys.CHOOSE_ONE), "must have at least 2 options")
                ChooseOne(options, optional = flag(Keys.OPTIONAL), note = note())
            }

            Keys.GROUP -> group()

            else -> plannedExercise(required(Keys.EXERCISE)?.let { exerciseId(it, pathOf(Keys.EXERCISE)) }.orEmpty())
        }
    }

    private fun option(value: Any?, path: String) = decodeObject(value, path) {
        val item = item()
        if (item is ChooseOne) error(pathOf(Keys.CHOOSE_ONE), "cannot be inside another chooseOne")
        ChooseOne.Option(item, hint = optional(Keys.HINT)?.let { text(it, pathOf(Keys.HINT)) })
    }

    /** Without an `exercise`, the id of the routine is the exercise. */
    private fun routine(id: String, value: Any?, path: String): RoutineContent = decodeObject(value, path) {
        if (has(Keys.GROUP)) {
            group()
        } else {
            val exercise = optional(Keys.EXERCISE)
            plannedExercise(if (exercise == null) exerciseId(id, path) else exerciseId(exercise, pathOf(Keys.EXERCISE)))
        }
    }

    private fun Fields.group(): ExerciseGroup {
        val settings = Fields(optional(Keys.GROUP), pathOf(Keys.GROUP))
        val group = ExerciseGroup(
            type = settings.requiredChoice(Keys.TYPE, GroupType.CIRCUIT),
            rounds = settings.count(Keys.ROUNDS),
            restBetweenRoundsSeconds = settings.optional(Keys.REST_BETWEEN_ROUNDS)
                ?.let { seconds(it, settings.pathOf(Keys.REST_BETWEEN_ROUNDS)) },
            exercises = list(Keys.EXERCISES) { value, path ->
                decodeObject(value, path) {
                    plannedExercise(required(Keys.EXERCISE)?.let { exerciseId(it, pathOf(Keys.EXERCISE)) }.orEmpty())
                }
            },
            name = optional(Keys.NAME)?.let { text(it, pathOf(Keys.NAME)) },
            optional = flag(Keys.OPTIONAL),
            note = note()
        )
        settings.rejectOthers()
        return group
    }

    private fun Fields.plannedExercise(exercise: String) = PlannedExercise(
        exercise = exercise,
        optional = flag(Keys.OPTIONAL),
        note = note(),
        perSide = flag(Keys.PER_SIDE),
        work = work()
    )

    private fun Fields.note() = optional(Keys.NOTE)?.let { text(it, pathOf(Keys.NOTE)) }

    private fun Fields.work(): Work = when (onlyOneOf(WORK_KEYS)) {
        Keys.INTERVAL -> decodeObject(optional(Keys.INTERVAL), pathOf(Keys.INTERVAL)) {
            Interval(
                workSeconds = required(Keys.WORK)?.let { seconds(it, pathOf(Keys.WORK)) } ?: 1,
                restSeconds = required(Keys.REST)?.let { seconds(it, pathOf(Keys.REST), min = 0) } ?: 0,
                rounds = count(Keys.ROUNDS)
            )
        }

        Keys.SCHEME -> ladder()

        else -> Sets(list(Keys.SETS, ::exerciseSet))
    }

    private fun Fields.ladder(): Ladder {
        val scheme = optional(Keys.SCHEME)
        if (scheme != Keys.LADDER) error(pathOf(Keys.SCHEME), "must be ladder, but is ${describe(scheme)}")
        val steps = list(Keys.STEPS, ::count)
        if (steps.size == 1) error(pathOf(Keys.STEPS), "must have at least 2 steps")

        val restPath = pathOf(Keys.REST_SECONDS)
        val pauses = (steps.size - 1).coerceAtLeast(0)
        val rest = when (val value = optional(Keys.REST_SECONDS)) {
            null -> emptyList()
            is List<*> -> list(value, restPath, ::seconds)
            else -> seconds(value, restPath).let { rest -> List(pauses) { rest } }
        }
        if (rest.isNotEmpty() && pauses > 0 && rest.size != pauses) {
            error(restPath, "must have one rest between each two steps, so $pauses, but has ${rest.size}")
        }
        return Ladder(steps, load(), repsInReserve(), rest)
    }

    private fun exerciseSet(value: Any?, path: String) = decodeObject(value, path) {
        if (version < 2 && has(Keys.PER_SIDE)) needsVersion2(pathOf(Keys.PER_SIDE))
        val target = target(path)
        val dropRule = optional(Keys.DROP_RULE)?.let { text(it, pathOf(Keys.DROP_RULE)) }
        if (dropRule != null && target !is TotalReps) {
            error(pathOf(Keys.DROP_RULE), "is only possible with totalReps")
        }
        ExerciseSet(
            target = target,
            count = if (target is TotalReps) 1 else count(Keys.COUNT),
            load = load(),
            rir = repsInReserve(),
            perSide = flag(Keys.PER_SIDE),
            restSeconds = optional(Keys.REST_SECONDS)?.let { seconds(it, pathOf(Keys.REST_SECONDS)) },
            dropRule = dropRule
        )
    }

    private fun Fields.target(path: String): Target {
        if (has(Keys.TOTAL_REPS)) {
            if (listOf(Keys.COUNT, Keys.REPS).mapNotNull(::optional).isNotEmpty()) {
                error(path, "use either count and reps, or totalReps, not both")
                return TotalReps(count(Keys.TOTAL_REPS))
            }
        }
        return when (onlyOneOf(TARGET_KEYS)) {
            Keys.SECONDS -> Seconds(seconds(optional(Keys.SECONDS), pathOf(Keys.SECONDS)))
            Keys.METERS -> Meters(whole(optional(Keys.METERS), pathOf(Keys.METERS), 1..MAX_METERS))
            Keys.TOTAL_REPS -> TotalReps(count(Keys.TOTAL_REPS))
            else -> Reps(count(Keys.REPS))
        }
    }

    private fun Fields.load(): Load? = when (onlyOneOf(LOAD_KEYS)) {
        Keys.PERCENT -> Percent(positive(optional(Keys.PERCENT), pathOf(Keys.PERCENT), MAX_PERCENT))
        Keys.KG -> Kilograms(positive(optional(Keys.KG), pathOf(Keys.KG), MAX_WEIGHT_KG))
        Keys.BAND -> Band(requiredChoice(Keys.BAND, BandStrength.LIGHT))
        Keys.RM -> RepMax(count(Keys.RM))
        else -> null
    }

    private fun Fields.repsInReserve() = optional(Keys.RIR)?.let { repsInReserve(it, pathOf(Keys.RIR)) }

    private fun text(value: Any?, path: String): String {
        if (value is String && value.isNotBlank()) return value
        error(path, if (value is String) "must not be empty" else "must be text, but is ${describe(value)}")
        return ""
    }

    private fun count(value: Any?, path: String) = whole(value, path, 1..MAX_COUNT)

    private fun seconds(value: Any?, path: String) = seconds(value, path, min = 1)

    private fun seconds(value: Any?, path: String, min: Int) = whole(value, path, min..MAX_SECONDS)

    private fun whole(value: Any?, path: String, range: IntRange): Int {
        if (value is Int && value in range) return value
        error(path, "must be a whole number from ${range.first} to ${range.last}, but is ${describe(value)}")
        return range.first
    }

    private fun positive(value: Any?, path: String, max: Double): Double {
        val number = (value as? Number)?.toDouble()
        if (number != null && number > 0 && number <= max) return number
        error(path, "must be a number above 0 and up to ${max.toInt()}, but is ${describe(value)}")
        return 1.0
    }

    private fun repsInReserve(value: Any?, path: String): RepsInReserve {
        val match = if (value is Int || value is String) REPS_IN_RESERVE.matchEntire(value.toString()) else null
        if (match != null) {
            val min = match.groupValues[1].toInt()
            val max = match.groupValues[2].ifEmpty { match.groupValues[1] }.toInt()
            if (min <= max && max <= MAX_REPS_IN_RESERVE) return RepsInReserve(min, max)
        }
        error(
            path,
            "must be a number from 0 to $MAX_REPS_IN_RESERVE or a range such as 1-2, but is ${describe(value)}"
        )
        return RepsInReserve(0)
    }

    private fun exerciseId(value: Any?, path: String): String =
        id(value, path)?.also { checkIsKnown(it, path) }.orEmpty()

    /** Gives null if it is not an id. */
    private fun id(value: Any?, path: String): String? {
        if (value is String && EXERCISE_ID.matches(value)) return value
        error(path, "must be an id such as barbell-squat, but is ${describe(value)}")
        return null
    }

    private fun checkIsKnown(id: String, path: String) {
        if (knownExercises != null && id !in knownExercises && unknownExercises.add(id)) {
            warnings += PlanIssue(path, "\"$id\" is not in the exercise library")
        }
    }

    private fun checkIsDefined(used: Map<String, String>, defined: Set<String>, section: String) {
        for ((path, id) in used) {
            if (id.isNotEmpty() && id !in defined) error(path, "\"$id\" is not defined in $section")
        }
    }

    private fun needsVersion2(path: String) = error(path, "needs formatVersion: 2")

    private fun <E : Enum<E>> choice(value: Any?, path: String, options: Array<E>): E? {
        val choice = options.firstOrNull { jsonName(it) == value }
        if (choice == null) {
            error(path, "must be ${enumerate(options.map(::jsonName), "or")}, but is ${describe(value)}")
        }
        return choice
    }

    private fun <T> list(value: Any?, path: String, item: (Any?, String) -> T): List<T> {
        if (value is List<*> && value.isNotEmpty()) return value.mapIndexed { i, entry -> item(entry, "$path[$i]") }
        error(path, if (value is List<*>) "must not be empty" else "must be a list, but is ${describe(value)}")
        return emptyList()
    }

    private fun <T> decodeObject(value: Any?, path: String, decode: Fields.() -> T): T {
        val fields = Fields(value, path)
        return fields.decode().also { fields.rejectOthers() }
    }

    private fun error(path: String, message: String) {
        errors += PlanIssue(path, message)
    }

    private fun enumerate(words: List<String>, lastWord: String) =
        "${words.dropLast(1).joinToString()} $lastWord ${words.last()}"

    private fun describe(value: Any?) = when (value) {
        null -> "empty"
        is String -> "\"$value\""
        is Map<*, *> -> "a group of fields"
        is List<*> -> "a list"
        else -> value.toString()
    }

    /** The fields of one object in the file. Remembers which were asked for, to find misspelled ones. */
    private inner class Fields(value: Any?, private val path: String) {
        val isObject = value is Map<*, *>
        private val entries = value as? Map<*, *> ?: emptyMap<Any?, Any?>()
        private val expected = mutableSetOf<String>()

        init {
            if (!isObject) error(path, "must be a group of fields, but is ${describe(value)}")
        }

        fun pathOf(key: Any?) = if (path.isEmpty()) "$key" else "$path.$key"

        fun optional(key: String): Any? {
            val isFirstUse = expected.add(key)
            if (isFirstUse && version < 2 && key in VERSION_2_KEYS && has(key)) needsVersion2(pathOf(key))
            return entries[key]
        }

        fun has(key: String) = entries[key] != null

        /** Gives the one of [keys] that is in the file, or null. More than one is an error. */
        fun onlyOneOf(keys: List<String>): String? {
            // Asking for all of them prevents a second error about unknown fields.
            val given = keys.filter { optional(it) != null }
            if (given.size > 1) error(path, "use only one of ${enumerate(keys, "and")}")
            return given.firstOrNull()
        }

        fun required(key: String): Any? {
            val value = optional(key)
            // If this is not an object at all, that has already been reported.
            if (value == null && isObject) error(pathOf(key), "is missing")
            return value
        }

        fun text(key: String) = required(key)?.let { text(it, pathOf(key)) }.orEmpty()

        fun count(key: String) = required(key)?.let { count(it, pathOf(key)) } ?: 1

        fun flag(key: String): Boolean {
            val value = optional(key) ?: return false
            if (value !is Boolean) error(pathOf(key), "must be true or false, but is ${describe(value)}")
            return value == true
        }

        inline fun <reified E : Enum<E>> choice(key: String): E? =
            optional(key)?.let { choice(it, pathOf(key), enumValues<E>()) }

        /** An empty list if the field is missing. */
        inline fun <reified E : Enum<E>> choices(key: String): List<E> = optional(key)?.let { value ->
            list(value, pathOf(key)) { entry, path -> choice(entry, path, enumValues<E>()) }
        }.orEmpty().filterNotNull().distinct()

        inline fun <reified E : Enum<E>> requiredChoice(key: String, standIn: E): E {
            required(key)
            return choice<E>(key) ?: standIn
        }

        fun <T> list(key: String, item: (Any?, String) -> T): List<T> =
            required(key)?.let { list(it, pathOf(key), item) }.orEmpty()

        fun <T> byId(key: String, item: (String, Any?, String) -> T): Map<String, T> {
            val value = optional(key) ?: return emptyMap()
            if (value !is Map<*, *>) {
                error(pathOf(key), "must be a group of fields, but is ${describe(value)}")
                return emptyMap()
            }
            return value.entries.associate { (id, entry) ->
                val entryPath = "${pathOf(key)}.$id"
                val validId = id(id, entryPath).orEmpty()
                validId to item(validId, entry, entryPath)
            }
        }

        fun rejectOthers() {
            (entries.keys - expected).forEach { error(pathOf(it), "is not a known field") }
        }
    }
}

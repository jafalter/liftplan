package io.github.jafalter.liftplan.core.plan

private const val MAX_PERCENT = 200.0
private const val MAX_WEIGHT_KG = 1000.0
private const val MAX_REPS_IN_RESERVE = 10
private const val MAX_COUNT = 1000
private val EXERCISE_ID = Regex("[a-z0-9]+(-[a-z0-9]+)*")
private val REPS_IN_RESERVE = Regex("""(\d{1,2})(?:\s*-\s*(\d{1,2}))?""")

/**
 * Turns plain maps and lists into a [WorkoutPlan].
 *
 * Every problem is added to [errors] and decoding goes on with a stand-in value, so one pass finds them all. The
 * stand-ins never leave this class, because a plan is only returned when there are no errors.
 */
internal class PlanDecoder(private val knownExercises: Set<String>?) {
    private val errors = mutableListOf<PlanIssue>()
    private val warnings = mutableListOf<PlanIssue>()
    private val unknownExercises = mutableSetOf<String>()

    fun decode(document: Any?): PlanParseResult {
        val root = Fields(document, "")
        if (!root.isObject) return PlanParseResult.Failure(errors)

        val version = root.required(Keys.FORMAT_VERSION)
        if (version != null && version != PLAN_FORMAT_VERSION) {
            // Another version may have other rules, so any further errors would only mislead.
            val message = "version $version is not supported, only $PLAN_FORMAT_VERSION"
            return PlanParseResult.Failure(listOf(PlanIssue(Keys.FORMAT_VERSION, message)))
        }

        val plan = WorkoutPlan(
            name = root.text(Keys.NAME),
            weeks = root.list(Keys.WEEKS, ::week),
            tips = root.byExercise(Keys.TIPS) { value, path -> list(value, path, ::text) },
            oneRepMaxKg = root.byExercise(Keys.ONE_REP_MAX_KG) { value, path -> positive(value, path, MAX_WEIGHT_KG) }
        )
        root.rejectOthers()
        return if (errors.isEmpty()) PlanParseResult.Success(plan, warnings) else PlanParseResult.Failure(errors)
    }

    private fun week(value: Any?, path: String) = decodeObject(value, path) {
        Week(
            name = text(Keys.NAME),
            deload = flag(Keys.DELOAD),
            sessions = list(Keys.SESSIONS, ::session)
        )
    }

    private fun session(value: Any?, path: String) = decodeObject(value, path) {
        Session(name = text(Keys.NAME), exercises = list(Keys.EXERCISES, ::plannedExercise))
    }

    private fun plannedExercise(value: Any?, path: String) = decodeObject(value, path) {
        PlannedExercise(
            exercise = required(Keys.EXERCISE)?.let { exerciseId(it, pathOf(Keys.EXERCISE)) }.orEmpty(),
            optional = flag(Keys.OPTIONAL),
            note = optional(Keys.NOTE)?.let { text(it, pathOf(Keys.NOTE)) },
            perSide = flag(Keys.PER_SIDE),
            sets = list(Keys.SETS, ::exerciseSet)
        )
    }

    private fun exerciseSet(value: Any?, path: String) = decodeObject(value, path) {
        val percent = optional(Keys.PERCENT)?.let { positive(it, pathOf(Keys.PERCENT), MAX_PERCENT) }
        val rir = optional(Keys.RIR)?.let { repsInReserve(it, pathOf(Keys.RIR)) }
        val totalReps = optional(Keys.TOTAL_REPS)
        if (totalReps == null) {
            FixedSets(count = count(Keys.COUNT), reps = count(Keys.REPS), percent = percent, rir = rir)
        } else {
            if (listOf(Keys.COUNT, Keys.REPS).mapNotNull(::optional).isNotEmpty()) {
                error(path, "use either count and reps, or totalReps, not both")
            }
            TotalReps(totalReps = count(totalReps, pathOf(Keys.TOTAL_REPS)), percent = percent, rir = rir)
        }
    }

    private fun text(value: Any?, path: String): String {
        if (value is String && value.isNotBlank()) return value
        error(path, if (value is String) "must not be empty" else "must be text, but is ${describe(value)}")
        return ""
    }

    private fun count(value: Any?, path: String): Int {
        if (value is Int && value in 1..MAX_COUNT) return value
        error(path, "must be a whole number from 1 to $MAX_COUNT, but is ${describe(value)}")
        return 1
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

    private fun exerciseId(value: Any?, path: String): String {
        if (value !is String || !EXERCISE_ID.matches(value)) {
            error(path, "must be an exercise id such as barbell-squat, but is ${describe(value)}")
            return ""
        }
        if (knownExercises != null && value !in knownExercises && unknownExercises.add(value)) {
            warnings += PlanIssue(path, "\"$value\" is not in the exercise library")
        }
        return value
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
            expected += key
            return entries[key]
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

        fun <T> list(key: String, item: (Any?, String) -> T): List<T> =
            required(key)?.let { list(it, pathOf(key), item) }.orEmpty()

        fun <T> byExercise(key: String, item: (Any?, String) -> T): Map<String, T> {
            val value = optional(key) ?: return emptyMap()
            if (value !is Map<*, *>) {
                error(pathOf(key), "must be a group of fields, but is ${describe(value)}")
                return emptyMap()
            }
            return value.entries.associate { (id, entry) ->
                val entryPath = "${pathOf(key)}.$id"
                exerciseId(id, entryPath) to item(entry, entryPath)
            }
        }

        fun rejectOthers() {
            (entries.keys - expected).forEach { error(pathOf(it), "is not a known field") }
        }
    }
}

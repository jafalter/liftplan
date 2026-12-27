package io.github.jafalter.liftplan.core.plan

import io.github.jafalter.liftplan.core.library.OwnLibrary
import io.github.jafalter.liftplan.core.library.idFrom

enum class PlanFormat { JSON, YAML }

/** The `formatVersion` this app writes. It reads this one and all earlier ones. */
const val PLAN_FORMAT_VERSION = 2

/** Some Windows programs put this invisible character at the start of a file. */
private const val BYTE_ORDER_MARK = "\uFEFF"

/** @property path where the problem is, for example `weeks[0].sessions[1].name`. Empty for the file as a whole. */
data class PlanIssue(val path: String, val message: String) {
    override fun toString() = if (path.isEmpty()) message else "$path: $message"
}

sealed interface PlanParseResult {
    /** @property library own exercises and tips from a backup. Never has media. */
    data class Success(val plan: WorkoutPlan, val warnings: List<PlanIssue>, val library: OwnLibrary = OwnLibrary()) :
        PlanParseResult

    data class Failure(val errors: List<PlanIssue>) : PlanParseResult
}

/**
 * Reads a plan and checks the whole file, so that all problems are reported at once.
 *
 * @param knownExercises ids in the exercise library. Other ids give a warning. Null skips that check.
 */
fun parsePlan(text: String, format: PlanFormat, knownExercises: Set<String>? = null): PlanParseResult {
    val document = try {
        when (format) {
            PlanFormat.JSON -> readJson(text.removePrefix(BYTE_ORDER_MARK))
            PlanFormat.YAML -> readYaml(text.removePrefix(BYTE_ORDER_MARK))
        }
    } catch (e: PlanSyntaxException) {
        return PlanParseResult.Failure(listOf(PlanIssue("", e.message)))
    }
    return PlanDecoder(knownExercises).decode(document)
}

/** JSON plans start with a brace. The name of a file is no help, because phones often hide or change the ending. */
fun guessFormat(text: String): PlanFormat =
    if (text.removePrefix(BYTE_ORDER_MARK).trimStart().startsWith('{')) PlanFormat.JSON else PlanFormat.YAML

/** A name for an exported file, for example `my-plan.yaml`. */
fun planFileName(plan: WorkoutPlan, format: PlanFormat): String =
    "${idFrom(plan.name).ifEmpty { "plan" }}.${format.name.lowercase()}"

/**
 * Writes a plan so that [parsePlan] gives back an equal one.
 *
 * @param library own exercises and tips to add as a backup. Media are left out.
 */
fun writePlan(plan: WorkoutPlan, format: PlanFormat, library: OwnLibrary = OwnLibrary()): String {
    val document = encodePlan(plan, library)
    return when (format) {
        PlanFormat.JSON -> writeJson(document)
        PlanFormat.YAML -> writeYaml(document)
    }
}

package io.github.jafalter.liftplan.core.plan

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertInstanceOf
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.CsvSource
import org.junit.jupiter.params.provider.ValueSource

class PlanValidationTest {
    private val set = "{ count: 3, reps: 5, percent: 80 }"

    private fun plan(set: String = this.set, exercise: String = "barbell-squat", extra: String = "") = """
        |formatVersion: 1
        |name: Test
        |weeks:
        |  - name: Week A
        |    sessions:
        |      - name: Lift I
        |        exercises:
        |          - exercise: $exercise
        |            sets:
        |              - $set
        |$extra
    """.trimMargin()

    private fun errors(text: String, format: PlanFormat = PlanFormat.YAML): List<String> =
        assertInstanceOf(PlanParseResult.Failure::class.java, parsePlan(text, format)).errors.map { it.toString() }

    @ParameterizedTest
    @CsvSource(
        delimiter = '|',
        textBlock = """
        { count: 3 }                           | .reps: is missing
        { count: 3, reps: five }               | .reps: must be a whole number from 1 to 1000, but is "five"
        { count: 3, reps: '5' }                | .reps: must be a whole number from 1 to 1000, but is "5"
        { count: 0, reps: 5 }                  | .count: must be a whole number from 1 to 1000, but is 0
        { count: 1.5, reps: 5 }                | .count: must be a whole number from 1 to 1000, but is 1.5
        { count: 3, reps: 5, percent: 0 }      | .percent: must be a number above 0 and up to 200, but is 0
        { count: 3, reps: 5, percent: .nan }   | .percent: must be a number above 0 and up to 200, but is NaN
        { count: 3, reps: 5, percnt: 80 }      | .percnt: is not a known field
        { count: 3, reps: 5, rir: 2-1 }        | .rir: must be a number from 0 to 10 or a range such as 1-2, but is "2-1"
        { count: 3, reps: 5, rir: -1 }         | .rir: must be a number from 0 to 10 or a range such as 1-2, but is -1
        { count: 3, reps: 5, totalReps: 100 }  | : use either count and reps, or totalReps, not both
        { reps: 5, totalReps: 100 }            | : use either count and reps, or totalReps, not both
        heavy                                  | : must be a group of fields, but is "heavy"""",
        quoteCharacter = '`'
    )
    fun `reports a wrong set with its location`(set: String, expected: String) {
        assertEquals(listOf("weeks[0].sessions[0].exercises[0].sets[0]$expected"), errors(plan(set)))
    }

    @Test
    fun `reports all errors at once`() {
        val text = """
            formatVersion: 1
            weeks:
              - name: Week A
                deload: maybe
                sessions: []
              - sessions:
                  - name: Lift I
                    exercises: none
            tips:
              Barbell Squat: [Brace]
            oneRepMaxKg:
              barbell-squat: heavy
        """.trimIndent()
        assertEquals(
            listOf(
                "name: is missing",
                "weeks[0].deload: must be true or false, but is \"maybe\"",
                "weeks[0].sessions: must not be empty",
                "weeks[1].name: is missing",
                "weeks[1].sessions[0].exercises: must be a list, but is \"none\"",
                "tips.Barbell Squat: must be an exercise id such as barbell-squat, but is \"Barbell Squat\"",
                "oneRepMaxKg.barbell-squat: must be a number above 0 and up to 1000, but is \"heavy\""
            ),
            errors(text)
        )
    }

    @Test
    fun `rejects another format version without further errors`() {
        assertEquals(
            listOf("formatVersion: version 2 is not supported, only 1"),
            errors("formatVersion: 2\nplans: []")
        )
        assertTrue("formatVersion: is missing" in errors("name: Test"))
    }

    @ParameterizedTest
    @ValueSource(strings = ["", "just text", "- a list"])
    fun `rejects YAML that is not a plan`(text: String) {
        assertEquals(1, errors(text).size)
    }

    @ParameterizedTest
    @ValueSource(strings = ["", "{", "[]", "{\"formatVersion\": 1,}", "{\"name\": nonsense}"])
    fun `rejects JSON that is not a plan`(text: String) {
        assertEquals(1, errors(text, PlanFormat.JSON).size)
    }

    @Test
    fun `gives the line of a YAML syntax error`() {
        val error = errors("formatVersion: 1\nname: Test\nname: Again").single()
        assertTrue("line 3" in error) { error }
    }

    @Test
    fun `warns once about an unknown exercise and still imports`() {
        val text = plan(exercise = "barbel-squat", extra = "tips:\n  barbel-squat: [Brace]")

        val result = parsePlan(text, PlanFormat.YAML, knownExercises = setOf("barbell-squat"))

        val success = assertInstanceOf(PlanParseResult.Success::class.java, result)
        assertEquals("barbel-squat", success.plan.weeks[0].sessions[0].exercises[0].exercise)
        assertEquals(
            listOf("weeks[0].sessions[0].exercises[0].exercise: \"barbel-squat\" is not in the exercise library"),
            success.warnings.map { it.toString() }
        )
    }
}

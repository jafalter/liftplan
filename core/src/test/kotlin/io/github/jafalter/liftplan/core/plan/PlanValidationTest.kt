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

    @ParameterizedTest
    @CsvSource(
        delimiter = '|',
        textBlock = """
        { count: 3, reps: 5, seconds: 30 }        | : use only one of reps, seconds, meters and totalReps
        { count: 3, seconds: 30, meters: 20 }     | : use only one of reps, seconds, meters and totalReps
        { count: 3, reps: 5, kg: 20, band: light } | : use only one of percent, kg, band and rm
        { count: 3, reps: 5, band: strong }       | .band: must be light, medium or heavy, but is "strong"
        { count: 3, reps: 5, kg: 0 }              | .kg: must be a number above 0 and up to 1000, but is 0
        { count: 3, reps: 5, rm: 2.5 }            | .rm: must be a whole number from 1 to 1000, but is 2.5
        { count: 3, seconds: 0 }                  | .seconds: must be a whole number from 1 to 86400, but is 0
        { seconds: 30 }                           | .count: is missing
        { count: 3, reps: 5, dropRule: Stop }     | .dropRule: is only possible with totalReps""",
        quoteCharacter = '`'
    )
    fun `reports a wrong version 2 set`(set: String, expected: String) {
        val text = plan(set).replace("formatVersion: 1", "formatVersion: 2")
        assertEquals(listOf("weeks[0].sessions[0].exercises[0].sets[0]$expected"), errors(text))
    }

    @ParameterizedTest
    @CsvSource(
        delimiter = '|',
        textBlock = """
        { routine: nope }                                 | .routine: "nope" is not defined in routines
        { routine: Bad Id }                               | .routine: must be an id such as barbell-squat, but is "Bad Id"
        { routine: flow, exercise: dip, sets: [{ count: 1, reps: 1 }] } | : use only one of exercise, routine, chooseOne and group
        { chooseOne: [{ routine: flow }] }                | .chooseOne: must have at least 2 options
        { exercise: dip }                                 | .sets: is missing
        { exercise: dip, interval: { work: 5, rest: 5 } } | .interval.rounds: is missing
        { exercise: dip, scheme: pyramid, steps: [2, 1] } | .scheme: must be ladder, but is "pyramid"
        { exercise: dip, scheme: ladder, steps: [2] }     | .steps: must have at least 2 steps
        { exercise: dip, scheme: ladder, steps: [3, 2, 1], restSeconds: [9] } | .restSeconds: must have one rest between each two steps, so 2, but has 1
        { group: { type: big, rounds: 1 }, exercises: [{ exercise: dip, sets: [{ totalReps: 9 }] }] } | .group.type: must be circuit, flow or superset, but is "big"
        { group: { type: flow, rounds: 1 } }              | .exercises: is missing""",
        quoteCharacter = '`'
    )
    fun `reports a wrong version 2 entry`(item: String, expected: String) {
        assertEquals(listOf("weeks[0].sessions[0].exercises[0]$expected"), errors(version2(item)))
    }

    @Test
    fun `reports wrong templates, scores and nested choices`() {
        val nested = "{ chooseOne: [{ routine: flow }, { chooseOne: [{ routine: flow }, { routine: flow }] }] }"
        assertEquals(
            listOf("weeks[0].sessions[0].exercises[0].chooseOne[1].chooseOne: cannot be inside another chooseOne"),
            errors(version2(nested))
        )
        assertEquals(
            listOf("weeks[0].sessions[0].score: is only possible with kind: challenge"),
            errors(version2("{ routine: flow }", session = "kind: lift, score: time, "))
        )
        assertEquals(
            listOf("weeks[0].template: \"nope\" is not defined in weekTemplates"),
            errors("formatVersion: 2\nname: Test\nweeks: [{ name: A, template: nope }]")
        )
        assertEquals(
            listOf("weeks[0].sessions: is missing"),
            errors("formatVersion: 2\nname: Test\nweeks: [{ name: A }]")
        )
    }

    @Test
    fun `reports a wrong library`() {
        val library = """
            library:
              exercises:
                Bad Id: { name: A }
                clamshell: { muscles: [glutes, leg], equipment: [] }
              tips: { dip: [""] }
              media: {}
        """.trimIndent()
        val muscles = "chest, back, lower-back, traps, shoulders, biceps, triceps, forearms, core, glutes, quads, " +
            "hamstrings, adductors, abductors or calves"
        assertEquals(
            listOf(
                "library.exercises.Bad Id: must be an id such as barbell-squat, but is \"Bad Id\"",
                "library.exercises.clamshell.name: is missing",
                "library.exercises.clamshell.muscles[1]: must be $muscles, but is \"leg\"",
                "library.exercises.clamshell.equipment: must not be empty",
                "library.tips.dip[0]: must not be empty",
                "library.media: is not a known field"
            ),
            errors(version2("{ routine: flow }") + "\n" + library)
        )
        assertEquals(listOf("library: needs formatVersion: 2"), errors(plan(extra = "library: { tips: { dip: [A] } }")))
    }

    @Test
    fun `says when a version 1 file uses something new`() {
        val path = "weeks[0].sessions[0].exercises[0].sets[0]"
        assertEquals(listOf("$path.seconds: needs formatVersion: 2"), errors(plan("{ count: 3, seconds: 30 }")))
        assertEquals(
            listOf("$path.perSide: needs formatVersion: 2"),
            errors(plan("{ count: 3, reps: 5, perSide: true }"))
        )
    }

    private fun version2(item: String, session: String = "") = """
        formatVersion: 2
        name: Test
        routines:
          flow: { interval: { work: 30, rest: 30, rounds: 5 } }
        weeks:
          - { name: Week A, sessions: [{ name: Lift I, ${session}exercises: [$item] }] }
    """.trimIndent()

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
                "tips.Barbell Squat: must be an id such as barbell-squat, but is \"Barbell Squat\"",
                "oneRepMaxKg.barbell-squat: must be a number above 0 and up to 1000, but is \"heavy\""
            ),
            errors(text)
        )
    }

    @Test
    fun `rejects another format version without further errors`() {
        assertEquals(
            listOf("formatVersion: version 3 is not supported, only 1 to 2"),
            errors("formatVersion: 3\nplans: []")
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
        assertEquals("barbel-squat", success.plan.allExercises().single().exercise)
        assertEquals(
            listOf("weeks[0].sessions[0].exercises[0].exercise: \"barbel-squat\" is not in the exercise library"),
            success.warnings.map { it.toString() }
        )
    }
}

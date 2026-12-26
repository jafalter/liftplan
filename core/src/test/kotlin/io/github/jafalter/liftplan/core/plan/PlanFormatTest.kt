package io.github.jafalter.liftplan.core.plan

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertInstanceOf
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.EnumSource

class PlanFormatTest {
    private val sustain = mapOf(
        PlanFormat.YAML to resource("sustain.yaml"),
        PlanFormat.JSON to resource("sustain.json")
    )

    private val everyField = WorkoutPlan(
        name = "Größe: \"A\" # 1",
        weeks = listOf(
            Week(
                name = "yes",
                deload = true,
                sessions = listOf(
                    Session(
                        name = "1",
                        exercises = listOf(
                            PlannedExercise(
                                exercise = "barbell-squat",
                                optional = true,
                                note = "First line\nSecond: line",
                                perSide = true,
                                sets = listOf(
                                    FixedSets(count = 3, reps = 5, percent = 82.5, rir = RepsInReserve(1, 2)),
                                    TotalReps(totalReps = 100, percent = 60.0, rir = RepsInReserve(0)),
                                    FixedSets(count = 1, reps = 1)
                                )
                            )
                        )
                    )
                )
            )
        ),
        tips = mapOf("barbell-squat" to listOf("- Brace", "true", "A long tip ".repeat(30).trim())),
        oneRepMaxKg = mapOf("barbell-squat" to 100.0, "pull-up" to 32.25)
    )

    @ParameterizedTest
    @EnumSource
    fun `reads the real plan`(format: PlanFormat) {
        val plan = parse(sustain.getValue(format), format)

        assertEquals("Sustain", plan.name)
        assertEquals(8, plan.weeks.size)
        assertEquals(24, plan.weeks.sumOf { it.sessions.size })
        val exercises = plan.weeks.flatMap { it.sessions }.flatMap { it.exercises }
        assertEquals(32, exercises.map { it.exercise }.toSet().size)
        assertEquals(listOf(3, 7), plan.weeks.indices.filter { plan.weeks[it].deload })
        assertEquals(9, exercises.count { it.optional })
        assertEquals(3, exercises.flatMap { it.sets }.count { it is TotalReps })

        assertEquals(
            PlannedExercise("weighted-chin-up", listOf(FixedSets(4, 5, rir = RepsInReserve(1, 2)))),
            plan.weeks[0].sessions[1].exercises[0]
        )
        assertEquals(
            PlannedExercise(
                exercise = "lat-pulldown",
                sets = listOf(TotalReps(100, percent = 60.0)),
                optional = true,
                note = "Race to 100"
            ),
            plan.weeks[1].sessions[0].exercises[4]
        )
        assertEquals(listOf("Dumbbells work too"), plan.tips["barbell-bench-press"])
    }

    @Test
    fun `reads the same plan from YAML and JSON`() {
        assertEquals(
            parse(sustain.getValue(PlanFormat.YAML), PlanFormat.YAML),
            parse(sustain.getValue(PlanFormat.JSON), PlanFormat.JSON)
        )
    }

    @ParameterizedTest
    @EnumSource
    fun `export then import gives an identical plan`(format: PlanFormat) {
        val real = parse(sustain.getValue(format), format)
        assertEquals(real, parse(writePlan(real, format), format))
        assertEquals(everyField, parse(writePlan(everyField, format), format))
    }

    @Test
    fun `writes compact YAML without default values`() {
        val plan = WorkoutPlan(
            name = "Small",
            weeks = listOf(
                Week(
                    "Week A",
                    listOf(
                        Session(
                            "Lift I",
                            listOf(
                                PlannedExercise(
                                    "barbell-squat",
                                    listOf(FixedSets(3, 5, percent = 80.0, rir = RepsInReserve(1, 2)))
                                )
                            )
                        )
                    )
                )
            ),
            tips = mapOf("barbell-squat" to listOf("Brace"))
        )
        val expected = """
            formatVersion: 1
            name: Small
            weeks:
              - name: Week A
                sessions:
                  - name: Lift I
                    exercises:
                      - exercise: barbell-squat
                        sets:
                          - {count: 3, reps: 5, percent: 80, rir: 1-2}
            tips:
              barbell-squat:
                - Brace

        """.trimIndent()
        assertEquals(expected, writePlan(plan, PlanFormat.YAML))
    }

    @Test
    fun `the code samples in the documentation are valid`() {
        val samples = Regex("```(yaml|json)\n(.*?)```", RegexOption.DOT_MATCHES_ALL)
            .findAll(resource("plan-format.md"))
            .filter { "formatVersion" in it.value }
            .map { parse(it.groupValues[2], PlanFormat.valueOf(it.groupValues[1].uppercase())) }
            .toList()
        assertEquals(2, samples.size)
        assertEquals(samples[0], samples[1])
    }

    private fun parse(text: String, format: PlanFormat): WorkoutPlan {
        val result = parsePlan(text, format)
        val success = assertInstanceOf(PlanParseResult.Success::class.java, result) { result.toString() }
        assertTrue(success.warnings.isEmpty())
        return success.plan
    }

    private fun resource(name: String) =
        checkNotNull(javaClass.getResource("/$name")) { "$name not found" }.readText().replace("\r\n", "\n")
}

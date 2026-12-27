package io.github.jafalter.liftplan.core.plan

import io.github.jafalter.liftplan.core.library.Equipment
import io.github.jafalter.liftplan.core.library.Exercise
import io.github.jafalter.liftplan.core.library.Muscle
import io.github.jafalter.liftplan.core.library.OwnLibrary
import io.github.jafalter.liftplan.core.library.OwnMedia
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
                                work = setsOf(
                                    ExerciseSet(Reps(5), count = 3, load = Percent(82.5), rir = RepsInReserve(1, 2)),
                                    ExerciseSet(TotalReps(100), load = Percent(60.0), rir = RepsInReserve(0)),
                                    ExerciseSet(Reps(1), count = 1)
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
        val exercises = plan.allExercises()
        assertEquals(32, exercises.map { it.exercise }.toSet().size)
        assertEquals(listOf(3, 7), plan.weeks.indices.filter { plan.weeks[it].deload })
        assertEquals(9, exercises.count { it.optional })
        assertEquals(3, exercises.flatMap { (it.work as Sets).sets }.count { it.target is TotalReps })

        assertEquals(
            PlannedExercise("weighted-chin-up", setsOf(ExerciseSet(Reps(5), count = 4, rir = RepsInReserve(1, 2)))),
            plan.weeks[0].sessions[1].exercises[0]
        )
        assertEquals(
            PlannedExercise(
                exercise = "lat-pulldown",
                work = setsOf(ExerciseSet(TotalReps(100), load = Percent(60.0))),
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

    /** Everything that version 2 added. */
    private val version2 = """
        formatVersion: 2
        name: New types
        routines:
          mobility-flow:
            group: {type: flow, rounds: 2, restBetweenRounds: 60}
            exercises:
              - exercise: inchworm
                sets:
                  - {count: 1, reps: 5, perSide: true}
          jump-rope:
            interval: {work: 30, rest: 0, rounds: 10}
          sled:
            sets:
              - {count: 6, meters: 20, restSeconds: 60}
          home-cardio:
            exercise: easy-cardio
            sets:
              - {count: 1, seconds: 1200}
        weekTemplates:
          rotation-x:
            sessions:
              - name: Regen
                kind: regen
                durationMinutes: 40
                exercises:
                  - chooseOne:
                      - routine: sled
                      - routine: mobility-flow
                        hint: Pick when tired
                      - exercise: rowing
                        sets:
                          - {count: 1, meters: 2000}
                  - routine: jump-rope
                    optional: true
                    note: Easy pace
                  - name: Arms
                    group: {type: superset, rounds: 3}
                    exercises:
                      - exercise: barbell-curl
                        sets:
                          - {count: 1, reps: 10, kg: 22.5}
                      - exercise: band-pushdown
                        sets:
                          - {count: 1, reps: 15, band: medium}
        weeks:
          - name: Week 1
            template: rotation-x
          - name: Week 2
            deload: true
            sessions:
              - name: Test day
                kind: challenge
                score: time
                exercises:
                  - exercise: single-arm-row
                    perSide: true
                    scheme: ladder
                    steps: [15, 10, 5]
                    rm: 15
                    restSeconds: [60, 30]
                  - exercise: lat-pulldown
                    sets:
                      - {totalReps: 100, percent: 60, dropRule: Go lighter under 5 reps}

    """.trimIndent()

    @Test
    fun `reads everything that version 2 added`() {
        val plan = parse(version2, PlanFormat.YAML)

        assertEquals(
            mapOf(
                "mobility-flow" to ExerciseGroup(
                    type = GroupType.FLOW,
                    rounds = 2,
                    exercises = listOf(
                        PlannedExercise("inchworm", setsOf(ExerciseSet(Reps(5), perSide = true)))
                    ),
                    restBetweenRoundsSeconds = 60
                ),
                "jump-rope" to PlannedExercise("jump-rope", Interval(30, 0, 10)),
                "sled" to PlannedExercise("sled", setsOf(ExerciseSet(Meters(20), count = 6, restSeconds = 60))),
                "home-cardio" to PlannedExercise("easy-cardio", setsOf(ExerciseSet(Seconds(1200))))
            ),
            plan.routines
        )
        val regen = plan.sessionsOf(plan.weeks[0]).single()
        assertEquals(listOf(SessionKind.REGEN, 40, null), listOf(regen.kind, regen.durationMinutes, regen.score))
        assertEquals(
            listOf(
                ChooseOne(
                    listOf(
                        ChooseOne.Option(RoutineReference("sled")),
                        ChooseOne.Option(RoutineReference("mobility-flow"), hint = "Pick when tired"),
                        ChooseOne.Option(PlannedExercise("rowing", setsOf(ExerciseSet(Meters(2000)))))
                    )
                ),
                RoutineReference("jump-rope", optional = true, note = "Easy pace"),
                ExerciseGroup(
                    type = GroupType.SUPERSET,
                    rounds = 3,
                    exercises = listOf(
                        PlannedExercise("barbell-curl", setsOf(ExerciseSet(Reps(10), load = Kilograms(22.5)))),
                        PlannedExercise(
                            "band-pushdown",
                            setsOf(ExerciseSet(Reps(15), load = Band(BandStrength.MEDIUM)))
                        )
                    ),
                    name = "Arms"
                )
            ),
            regen.exercises
        )
        val challenge = plan.sessionsOf(plan.weeks[1]).single()
        assertEquals(Score.TIME, challenge.score)
        assertEquals(
            listOf(
                PlannedExercise(
                    "single-arm-row",
                    Ladder(listOf(15, 10, 5), RepMax(15), restSeconds = listOf(60, 30)),
                    perSide = true
                ),
                PlannedExercise(
                    "lat-pulldown",
                    setsOf(ExerciseSet(TotalReps(100), load = Percent(60.0), dropRule = "Go lighter under 5 reps"))
                )
            ),
            challenge.exercises
        )
        assertEquals(9, plan.allExercises().size)
    }

    @ParameterizedTest
    @EnumSource
    fun `version 2 survives export and import`(format: PlanFormat) {
        val plan = parse(version2, PlanFormat.YAML)
        assertEquals(plan, parse(writePlan(plan, format), format))
    }

    @Test
    fun `writes version 2 as compactly as it was written by hand`() {
        assertEquals(version2, writePlan(parse(version2, PlanFormat.YAML), PlanFormat.YAML))
    }

    @ParameterizedTest
    @EnumSource
    fun `a backup keeps own exercises and tips`(format: PlanFormat) {
        val plan = parse(version2, PlanFormat.YAML)
        val library = OwnLibrary(
            tips = mapOf("dip" to listOf("Lean: forward"), "push-up" to emptyList()),
            exercises = listOf(
                Exercise("rowing", "Rowing: 2 km", emptyList(), listOf(Muscle.LOWER_BACK), listOf(Equipment.OTHER)),
                Exercise("sled", "Sled", emptyList(), emptyList(), emptyList())
            )
        )
        val withMedia = library.copy(media = mapOf("dip" to OwnMedia(OwnMedia.Type.IMAGE, "x")))

        val text = writePlan(plan, format, withMedia)
        val result = parsePlan(text, format, knownExercises = setOf("dip")) as PlanParseResult.Success

        assertEquals(plan, result.plan)
        assertEquals(library, result.library)
        assertTrue(result.warnings.none { "rowing" in it.message || "sled" in it.message })
        assertTrue(result.warnings.any { "inchworm" in it.message })
    }

    @Test
    fun `names the exported file after the plan`() {
        val plan = parse(version2, PlanFormat.YAML)
        assertEquals("new-types.yaml", planFileName(plan, PlanFormat.YAML))
        assertEquals("plan.json", planFileName(plan.copy(name = "計画"), PlanFormat.JSON))
    }

    @Test
    fun `one rest in a ladder counts for every pause`() {
        val text = version2.replace("restSeconds: [60, 30]", "restSeconds: 45")
        val plan = parse(text, PlanFormat.YAML)
        val ladder = plan.allExercises().single { it.exercise == "single-arm-row" }.work as Ladder
        assertEquals(listOf(45, 45), ladder.restSeconds)
    }

    @ParameterizedTest
    @EnumSource
    fun `export then import gives an identical plan`(format: PlanFormat) {
        val real = parse(sustain.getValue(format), format)
        assertEquals(real, parse(writePlan(real, format), format))
        assertEquals(everyField, parse(writePlan(everyField, format), format))
    }

    @ParameterizedTest
    @EnumSource
    fun `recognises the format, also with a byte order mark`(format: PlanFormat) {
        val text = "\uFEFF" + sustain.getValue(format)
        assertEquals(format, guessFormat(text))
        assertEquals(format, guessFormat("\n  " + sustain.getValue(format)))
        assertEquals("Sustain", parse(text, format).name)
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
                                    setsOf(
                                        ExerciseSet(Reps(5), count = 3, load = Percent(80.0), rir = RepsInReserve(1, 2))
                                    )
                                )
                            )
                        )
                    )
                )
            ),
            tips = mapOf("barbell-squat" to listOf("Brace"))
        )
        val expected = """
            formatVersion: 2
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

    private fun setsOf(vararg sets: ExerciseSet) = Sets(sets.toList())

    private fun parse(text: String, format: PlanFormat): WorkoutPlan {
        val result = parsePlan(text, format)
        val success = assertInstanceOf(PlanParseResult.Success::class.java, result) { result.toString() }
        assertTrue(success.warnings.isEmpty())
        return success.plan
    }

    private fun resource(name: String) =
        checkNotNull(javaClass.getResource("/$name")) { "$name not found" }.readText().replace("\r\n", "\n")
}

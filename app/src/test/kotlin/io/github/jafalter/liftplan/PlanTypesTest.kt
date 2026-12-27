package io.github.jafalter.liftplan

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import io.github.jafalter.liftplan.core.plan.PlanFormat
import io.github.jafalter.liftplan.core.plan.PlanParseResult
import io.github.jafalter.liftplan.core.plan.parsePlan
import io.github.jafalter.liftplan.training.TrainingFiles
import org.junit.Rule
import org.junit.Test
import org.junit.rules.ExternalResource
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Shows a plan with everything that version 2 of the format added. */
@OptIn(ExperimentalTestApi::class)
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w411dp-h891dp-xhdpi")
class PlanTypesTest {
    @get:Rule(order = 0)
    val savedPlan = object : ExternalResource() {
        override fun before() {
            val result = parsePlan(PLAN, PlanFormat.YAML) as PlanParseResult.Success
            TrainingFiles(RuntimeEnvironment.getApplication().filesDir).plan.save(result.plan)
        }
    }

    @get:Rule(order = 1)
    val compose = createAndroidComposeRule<MainActivity>()

    @Test
    fun `shows every type of work`() {
        compose.waitUntilExactlyOneExists(hasText("Regen A"), timeoutMillis = 10_000)
        compose.save("home-regen")
        val expected = listOf(
            "Regeneration · about 40 min",
            "3 × 15 · medium band · 30 s rest",
            "Choose one",
            "6 × 20 m · 60 s rest",
            "10 × 30 s work, 30 s rest",
            "Flow · 2 rounds · 90 s rest between rounds",
            "1 × 5 per side",
            "Pick when tired",
            "3 × 30 s per side",
            "Easy cardio (optional)",
            "1 × 20 min",
            "15 / 10 / 5 reps per side · your 15RM weight · 60 s / 30 s rest",
            "3 × 8 · 24 kg",
            "100 reps in total · 60% of 1RM",
            "Go lighter under 5 reps"
        )
        for (text in expected) {
            compose.onNode(hasScrollToNodeAction()).performScrollToNode(hasText(text, substring = true))
            compose.onNodeWithText(text, substring = true).assertIsDisplayed()
        }
        compose.save("home-regen-end")
    }

    @Test
    fun `opens an exercise inside a routine`() {
        compose.waitUntilExactlyOneExists(hasText("Regen A"), timeoutMillis = 10_000)
        compose.onNode(hasScrollToNodeAction()).performScrollToNode(hasText("Inchworm"))
        compose.onNodeWithText("Inchworm").performClick()
        compose.onNodeWithText("Walk your hands out slowly").assertIsDisplayed()
        compose.onNodeWithContentDescription("Back").performClick()
        compose.onNodeWithText("Inchworm").assertIsDisplayed()
    }

    private companion object {
        val PLAN = """
            formatVersion: 2
            name: Types
            routines:
              mobility-flow:
                group: { type: flow, rounds: 2, restBetweenRounds: 90 }
                exercises:
                  - { exercise: inchworm, sets: [{ count: 1, reps: 5, perSide: true }] }
              jump-rope:
                interval: { work: 30, rest: 30, rounds: 10 }
              sled:
                sets: [{ count: 6, meters: 20, restSeconds: 60 }]
            weeks:
              - name: Week 1
                sessions:
                  - name: Regen A
                    kind: regen
                    durationMinutes: 40
                    exercises:
                      - exercise: face-pull
                        sets: [{ count: 3, reps: 15, band: medium, restSeconds: 30 }]
                      - chooseOne:
                          - { routine: sled }
                          - { routine: jump-rope }
                          - { routine: mobility-flow, hint: Pick when tired }
                      - exercise: side-plank
                        sets: [{ count: 3, seconds: 30, perSide: true }]
                      - exercise: easy-cardio
                        optional: true
                        sets: [{ count: 1, seconds: 1200 }]
                      - exercise: single-arm-high-pulley-row
                        perSide: true
                        scheme: ladder
                        steps: [15, 10, 5]
                        rm: 15
                        restSeconds: [60, 30]
                      - exercise: kettlebell-swing
                        sets: [{ count: 3, reps: 8, kg: 24 }]
                      - exercise: lat-pulldown
                        sets: [{ totalReps: 100, percent: 60, dropRule: Go lighter under 5 reps }]
            tips:
              inchworm: [Walk your hands out slowly]
        """.trimIndent()
    }
}

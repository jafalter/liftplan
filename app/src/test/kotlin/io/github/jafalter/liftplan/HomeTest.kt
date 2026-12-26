package io.github.jafalter.liftplan

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import io.github.jafalter.liftplan.core.rotation.Deload
import io.github.jafalter.liftplan.core.rotation.PlanState
import io.github.jafalter.liftplan.training.Training
import io.github.jafalter.liftplan.training.TrainingFiles
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Works through the starter plan on a simulated phone. */
@OptIn(ExperimentalTestApi::class)
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w411dp-h891dp-xhdpi")
class HomeTest {
    @get:Rule
    val compose = createAndroidComposeRule<MainActivity>()

    private val app get() = RuntimeEnvironment.getApplication() as LiftPlanApplication
    private val state get() = app.training.progress.current

    @Before
    fun waitForHome() {
        compose.waitUntilExactlyOneExists(hasText("Lift I"), timeoutMillis = 10_000)
        passDoubleTapTime()
    }

    @Test
    fun `a full cycle with both deloads and undo`() {
        compose.onNodeWithText("Week 1 - Block A (X)").assertIsDisplayed()
        compose.onNodeWithContentDescription("Undo last action").assertIsNotEnabled()

        tap("Comeback")
        compose.onNodeWithText("Comeback").assertIsSelected()
        compose.onAllNodesWithText("4 × 5 · 65.6% of 1RM").onFirst().assertIsDisplayed()
        tap("Finished")
        assertEquals(PlanState(week = 0, session = 1), state)

        tap("Deload week")
        compose.onAllNodesWithText("2 × 5 · 49.2% of 1RM").onFirst().assertIsDisplayed()
        tap("Skip")
        assertEquals(PlanState(week = 0, session = 2, deload = Deload.WEEK), state)
        compose.onNodeWithContentDescription("Undo last action").performClick()
        assertEquals(PlanState(week = 0, session = 1, deload = Deload.WEEK), state)
        passDoubleTapTime()
        tap("Finished")
        tap("Finished")
        assertEquals(PlanState(week = 1), state)

        repeat(6) { tap("Finished") }
        compose.onNodeWithText("Deload week, already lighter in your plan.").assertIsDisplayed()
        compose.onNodeWithText("Deload week").assertIsNotEnabled()
        compose.onNodeWithText("Comeback").assertIsEnabled()

        repeat(15) { tap("Finished") }
        compose.onNodeWithText("Week 1 - Block A (X)").assertIsDisplayed()
        assertEquals(PlanState(), state)
    }

    @Test
    fun `a deload can be switched off again`() {
        tap("Comeback")
        tap("Comeback")
        assertEquals(PlanState(), state)
    }

    @Test
    fun `a double tap finishes one session only`() {
        compose.mainClock.autoAdvance = false
        compose.onNodeWithText("Finished").performClick()
        compose.mainClock.advanceTimeBy(100)
        compose.onNodeWithText("Finished").performClick()
        compose.mainClock.advanceTimeBy(100)
        assertEquals(PlanState(session = 1), state)
    }

    @Test
    fun `a one-rep max gives weights in kg`() {
        compose.onNodeWithText("Barbell bench press").performClick()
        compose.onNodeWithText("Dumbbells work too").assertIsDisplayed()
        val field = compose.onNode(hasSetTextAction())
        field.performTextInput("102,5")
        compose.save("exercise-one-rep-max")
        compose.onNodeWithContentDescription("Back").performClick()
        compose.onNodeWithText("4 × 5 · 85 kg (82%)").assertIsDisplayed()
        compose.save("home")

        tap("Deload week")
        compose.onNodeWithText("2 × 5 · 50 kg (49.2%)").assertIsDisplayed()
        compose.save("home-deload")
    }

    @Test
    fun `a wrong one-rep max is not saved`() {
        compose.onNodeWithText("Barbell bench press").performClick()
        compose.onNode(hasSetTextAction()).performTextInput("0")
        compose.onNodeWithText("Enter a weight above 0 and up to 1000 kg.").assertIsDisplayed()
        assertEquals(null, app.training.oneRepMaxKg("barbell-bench-press"))

        compose.onNode(hasSetTextAction()).performTextClearance()
        compose.onNode(hasSetTextAction()).performTextInput("90")
        assertEquals(90.0, app.training.oneRepMaxKg("barbell-bench-press"))
        compose.onNode(hasSetTextAction()).performTextClearance()
        assertEquals(null, app.training.oneRepMaxKg("barbell-bench-press"))
    }

    @Test
    fun `opens an exercise that is not in the library`() {
        tap("Finished")
        compose.onNodeWithText("Dumbbell high pull").performClick()
        compose.onNodeWithText("This exercise is not in the library, so there is no video or drawing.")
            .assertIsDisplayed()
        compose.onNodeWithText("No tips yet.").assertIsDisplayed()
    }

    @Test
    fun `shows notes, reps in reserve, optional and per side`() {
        tap("Finished")
        compose.onNodeWithText("Weighted chin up").assertIsDisplayed()
        compose.onNodeWithText("4 × 5 · 1–2 reps in reserve").assertIsDisplayed()
        tap("Finished")
        compose.onNodeWithText("4 × 5 per side · 82% of 1RM").assertIsDisplayed()
        compose.onNode(hasScrollToNodeAction()).performScrollToNode(hasText("15/10/5 ladder"))
        compose.onNodeWithText("Alternating dumbbell bench press (optional)").assertIsDisplayed()
    }

    @Test
    fun `everything is still there after a restart`() {
        app.training.setOneRepMaxKg("barbell-squat", 140.0)
        tap("Finished")
        tap("Deload week")

        val restarted = Training(TrainingFiles(app.filesDir), app.library) { error("The plan was not saved") }
        assertEquals(app.training.plan, restarted.plan)
        assertEquals(140.0, restarted.oneRepMaxKg("barbell-squat"))
        assertEquals(PlanState(session = 1, deload = Deload.WEEK), restarted.progress.current)
        restarted.undo()
        assertEquals(PlanState(session = 1), restarted.progress.current)
    }

    @Test
    fun `a damaged file is kept and replaced by the starter plan`() {
        val plan = app.training.plan
        File(app.filesDir, "plan.json").writeText("{ broken")
        File(app.filesDir, "progress.json").writeText("")

        val restarted = Training(TrainingFiles(app.filesDir), app.library) { plan }
        assertEquals(plan, restarted.plan)
        assertEquals(PlanState(), restarted.progress.current)
        assertFalse(File(app.filesDir, "plan.json").exists())
        assertTrue(File(app.filesDir, "plan.json.damaged").exists())
    }

    @Test
    fun `the library uses the one-rep max and tips of the plan`() {
        val training = app.training
        training.setOneRepMaxKg("lying-triceps-extension", 40.0)
        assertEquals(40.0, training.oneRepMaxKg("ez-bar-skullcrusher"))
        assertTrue("Every rep explosive from the floor" in training.tipsFor("barbell-pendlay-row"))
        assertFalse(training.usesOneRepMax("dip"))
    }

    private fun tap(text: String) {
        compose.onNodeWithText(text).performClick()
        passDoubleTapTime()
    }

    private fun passDoubleTapTime() {
        compose.waitForIdle()
        compose.mainClock.advanceTimeBy(600)
    }
}

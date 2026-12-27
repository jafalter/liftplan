package io.github.jafalter.liftplan

import android.app.Activity
import android.content.Intent
import android.net.Uri
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import io.github.jafalter.liftplan.core.rotation.PlanState
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Imports plans on a simulated phone, with a stand-in for the file chooser of Android. */
@OptIn(ExperimentalTestApi::class)
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w411dp-h891dp-xhdpi")
class ImportTest {
    @get:Rule
    val compose = createAndroidComposeRule<MainActivity>()

    private val app get() = RuntimeEnvironment.getApplication() as LiftPlanApplication
    private val training get() = app.training
    private val file by lazy { File(app.cacheDir, "plan") }

    @Before
    fun openImport() {
        compose.waitUntilExactlyOneExists(hasText("Lift I"), timeoutMillis = 10_000)
        training.setOneRepMaxKg("barbell-squat", 140.0)
        training.setOneRepMaxKg("barbell-row", 80.0)
        repeat(4) { training.advance() }
        compose.onNodeWithContentDescription("More").performClick()
        compose.onNodeWithText("Import plan").performClick()
        compose.onNodeWithText("Current plan: Sustain").assertIsDisplayed()
    }

    @Test
    fun `imports another plan from the start`() {
        choose(plan(name = "Winter"))
        waitFor("Winter")
        compose.onNodeWithText("2 weeks, 4 sessions").assertIsDisplayed()
        compose.onNodeWithText("1 exercise has no video or drawing:").assertIsDisplayed()
        compose.onNodeWithText("• \"clamshell\" is not in the exercise library").assertIsDisplayed()
        compose.onNodeWithText("Keep my current place").assertIsOff()
        compose.save("import")
        assertEquals("Sustain", training.plan.name)

        compose.onNodeWithText("Use this plan").performClick()
        compose.onNodeWithText("Day 1").assertIsDisplayed()
        assertEquals("Winter", training.plan.name)
        assertEquals(PlanState(), training.progress.current)
        assertNull(training.progress.previous)
        assertEquals(mapOf("barbell-squat" to 150.0, "barbell-row" to 80.0), training.plan.oneRepMaxKg)
    }

    @Test
    fun `keeps the place for a new version of the same plan`() {
        choose(plan(name = "Sustain"))
        waitFor("Use this plan")
        compose.onNodeWithText("Keep my current place").assertIsOn()
        compose.onNodeWithText("Week 2 · Day 2", substring = true).assertIsDisplayed()
        compose.onNodeWithText("Use this plan").performClick()

        compose.onNodeWithText("Day 2").assertIsDisplayed()
        assertEquals(PlanState(week = 1, session = 1), training.progress.current)
    }

    @Test
    fun `imports JSON`() {
        choose(checkNotNull(app.assets.open("sustain.json").use { it.readBytes().decodeToString() }))
        waitFor("8 weeks, 24 sessions")
        compose.onNodeWithText("Use this plan").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun `lists the problems of a wrong file, and reads it again once it is corrected`() {
        val before = training.plan
        choose(plan(name = "Winter").replace("reps: 5", "reps: five").replace("percent", "percnt"))
        waitFor("5 problems in the file")
        compose.onNodeWithText("weekTemplates.x.sessions[0].exercises[0].sets[0].reps").assertIsDisplayed()
        compose.save("import-errors")
        assertEquals(before, training.plan)

        choose(plan(name = "Winter"), button = "Choose another file")
        waitFor("Use this plan")
    }

    @Test
    fun `explains why a file cannot be used`() {
        choose("x".repeat(1_000_001))
        waitFor("The file is too big to be a workout plan.")
        file.delete()
        choose(null, button = "Choose another file")
        waitFor("The file cannot be opened. Please choose it again.")
    }

    @Test
    fun `nothing happens when no file is chosen`() {
        compose.onNodeWithText("Choose file").performClick()
        val request = shadowOf(compose.activity).nextStartedActivityForResult
        shadowOf(compose.activity).receiveResult(request.intent, Activity.RESULT_CANCELED, null)
        compose.onNodeWithText("Choose file").assertIsDisplayed()
    }

    /** @param text null leaves the file as it is. */
    private fun choose(text: String?, button: String = "Choose file") {
        if (text != null) file.writeText(text)
        compose.onNodeWithText(button).performScrollTo().performClick()
        val request = shadowOf(compose.activity).nextStartedActivityForResult
        assertEquals(Intent.ACTION_OPEN_DOCUMENT, request.intent.action)
        val result = Intent().setData(Uri.fromFile(file))
        shadowOf(compose.activity).receiveResult(request.intent, Activity.RESULT_OK, result)
    }

    private fun waitFor(text: String) = compose.waitUntilExactlyOneExists(hasText(text), timeoutMillis = 10_000)

    private fun plan(name: String) = """
        formatVersion: 2
        name: $name
        weekTemplates:
          x:
            sessions:
              - name: Day 1
                exercises:
                  - exercise: barbell-squat
                    sets: [{ count: 3, reps: 5, percent: 80 }]
              - name: Day 2
                exercises:
                  - exercise: clamshell
                    sets: [{ count: 3, reps: 5, band: light }, { count: 1, reps: 5, percent: 10 }]
        weeks:
          - { name: Week 1, template: x }
          - { name: Week 2, template: x }
        oneRepMaxKg:
          barbell-squat: 150
    """.trimIndent()
}

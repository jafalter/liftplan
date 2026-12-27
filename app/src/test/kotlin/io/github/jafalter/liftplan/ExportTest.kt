package io.github.jafalter.liftplan

import android.app.Activity
import android.content.Intent
import android.net.Uri
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import io.github.jafalter.liftplan.core.library.Equipment
import io.github.jafalter.liftplan.core.library.Exercise
import io.github.jafalter.liftplan.core.library.Muscle
import io.github.jafalter.liftplan.core.library.OwnLibrary
import io.github.jafalter.liftplan.core.plan.PlanFormat
import io.github.jafalter.liftplan.core.plan.PlanParseResult
import io.github.jafalter.liftplan.core.plan.parsePlan
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Exports the plan on a simulated phone, with a stand-in for the file chooser of Android. */
@OptIn(ExperimentalTestApi::class)
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w411dp-h891dp-xhdpi")
class ExportTest {
    @get:Rule
    val compose = createAndroidComposeRule<MainActivity>()

    private val app get() = RuntimeEnvironment.getApplication() as LiftPlanApplication
    private val file by lazy { File(app.cacheDir, "export") }
    private val clamshell =
        Exercise("clamshell", "Clamshell", emptyList(), listOf(Muscle.GLUTES), listOf(Equipment.BAND))

    @Before
    fun changeSomething() {
        compose.waitUntilExactlyOneExists(hasText("Lift I"), timeoutMillis = 10_000)
        app.training.setOneRepMaxKg("barbell-squat", 142.5)
        app.training.setTips("barbell-squat", listOf("Belt from 100 kg"))
        app.library.saveExercise(clamshell)
        openFromMenu("Export plan")
    }

    @Test
    fun `a backup brings everything back`() {
        val plan = app.training.plan
        val own = app.library.own
        compose.onNodeWithText("Include my own data").assertIsOn()
        // A longer file is replaced completely.
        file.writeText("x".repeat(100_000))
        save(expectedName = "sustain.yaml")
        waitFor("The plan was saved.")
        compose.save("export")

        app.training.setOneRepMaxKg("barbell-squat", 60.0)
        app.training.setTips("barbell-squat", listOf("Something else"))
        app.library.deleteExercise("clamshell")
        compose.onNodeWithContentDescription("Back").performClick()
        openFromMenu("Import plan")
        compose.onNodeWithText("Choose file").performClick()
        answer(Intent.ACTION_OPEN_DOCUMENT)
        waitFor("Adds 1 own exercise to the library.")
        compose.onNodeWithText("Replaces your tips for 1 exercise.").assertIsDisplayed()
        compose.onNodeWithText("Use this plan").performScrollTo().performClick()
        compose.waitForIdle()

        assertEquals(plan, app.training.plan)
        assertEquals(own, app.library.own)
        assertEquals(clamshell, app.library.catalogue.find("clamshell"))
        assertEquals(listOf("Belt from 100 kg"), app.training.tipsFor("barbell-squat"))
    }

    @Test
    fun `a plan to share has no own data`() {
        compose.onNodeWithText("JSON").performClick()
        compose.onNodeWithText("Include my own data").performClick()
        save(expectedName = "sustain.json")
        waitFor("The plan was saved.")

        val text = file.readText()
        assertFalse("142.5" in text || "Belt" in text || "clamshell" in text)
        val result = parsePlan(text, PlanFormat.JSON) as PlanParseResult.Success
        assertEquals(app.training.plan.copy(oneRepMaxKg = emptyMap()), result.plan)
        assertEquals(OwnLibrary(), result.library)
    }

    @Test
    fun `says when saving did not work`() {
        file.mkdirs()
        save(expectedName = "sustain.yaml")
        waitFor("The file could not be saved. Please try again, or choose another place.")
    }

    private fun save(expectedName: String) {
        compose.onNodeWithText("Save file").performClick()
        val request = answer(Intent.ACTION_CREATE_DOCUMENT)
        assertEquals(expectedName, request.getStringExtra(Intent.EXTRA_TITLE))
    }

    /** Chooses [file] and gives the request of the app. */
    private fun answer(action: String): Intent {
        val request = shadowOf(compose.activity).nextStartedActivityForResult.intent
        assertEquals(action, request.action)
        shadowOf(compose.activity).receiveResult(request, Activity.RESULT_OK, Intent().setData(Uri.fromFile(file)))
        return request
    }

    private fun openFromMenu(entry: String) {
        compose.onNodeWithContentDescription("More").performClick()
        compose.onNodeWithText(entry).performClick()
        compose.waitForIdle()
    }

    private fun waitFor(text: String) = compose.waitUntilExactlyOneExists(hasText(text), timeoutMillis = 10_000)
}

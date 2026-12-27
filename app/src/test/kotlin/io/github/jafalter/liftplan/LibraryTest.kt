package io.github.jafalter.liftplan

import android.provider.Settings
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Clicks through the app on a simulated phone. Pictures of the screens are saved in `app/build/screens`. */
@OptIn(ExperimentalTestApi::class)
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w411dp-h891dp-xhdpi")
class LibraryTest {
    @get:Rule
    val compose = createAndroidComposeRule<MainActivity>()

    @Before
    fun openLibrary() {
        compose.waitUntilExactlyOneExists(hasText("Exercises"), timeoutMillis = 10_000)
        compose.onNodeWithText("Exercises").performClick()
        compose.waitUntilExactlyOneExists(hasText("318 exercises"), timeoutMillis = 10_000)
    }

    @Test
    fun `search, open an exercise and go back`() {
        compose.save("library")
        compose.onNodeWithText("Search exercises").performTextInput("bench barbell press")
        compose.onNodeWithText("Barbell bench press").performClick()

        compose.onNodeWithText("Chest, Triceps, Shoulders").assertIsDisplayed()
        compose.onNodeWithText("Keep both feet planted and push through the floor").assertIsDisplayed()
        compose.onNodeWithContentDescription("Demonstration of Barbell bench press").assertIsDisplayed()
        compose.save("exercise-video")

        compose.onNodeWithContentDescription("Back").performClick()
        compose.onNodeWithText("bench barbell press").assertIsDisplayed()
    }

    @Test
    fun `a new search starts at the top of the list`() {
        compose.onNode(hasScrollToNodeAction()).performScrollToNode(hasText("Dip"))
        compose.onNodeWithText("Search exercises").performTextInput("b")
        compose.onNodeWithText("Ab rollout on knees with barbell").assertIsDisplayed()
    }

    @Test
    fun `filter by muscle and equipment`() {
        compose.onNodeWithText("Any muscle").performClick()
        compose.onNodeWithText("Calves").performClick()
        compose.onNodeWithText("Any equipment").performClick()
        compose.onNodeWithText("Barbell").performClick()

        compose.onNodeWithText("Standing barbell calf raise").assertIsDisplayed()
        compose.save("library-filtered")

        compose.onNodeWithText("Search exercises").performTextInput("nonsense")
        compose.onNodeWithText("No exercise matches your search.").assertIsDisplayed()
        compose.onNodeWithContentDescription("Clear search").performClick()
        compose.onNodeWithText("Standing barbell calf raise").assertIsDisplayed()
    }

    @Test
    @Config(qualifiers = "+night")
    fun `a drawing shows both positions when animations are off`() {
        Settings.Global.putFloat(
            RuntimeEnvironment.getApplication().contentResolver,
            Settings.Global.ANIMATOR_DURATION_SCALE,
            0f
        )
        compose.onNodeWithText("Search exercises").performTextInput("weighted chin up")
        compose.onNodeWithText("Chin-up").performClick()

        compose.onNodeWithText("Start each rep from a full hang").assertIsDisplayed()
        Thread.sleep(500)
        compose.save("exercise-drawing-dark")
    }

    @Test
    fun `every exercise is credited`() {
        compose.onNodeWithContentDescription("Credits").performClick()
        compose.onNodeWithText("LiftPlan 1.", substring = true).assertIsDisplayed()
        compose.onNodeWithText("Read the licence").assertIsDisplayed()
        compose.save("credits")
        val app = RuntimeEnvironment.getApplication() as LiftPlanApplication
        for (exercise in app.library.catalogue.exercises) {
            compose.onNode(hasScrollToNodeAction()).performScrollToNode(hasText(exercise.name))
        }
    }
}

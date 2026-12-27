package io.github.jafalter.liftplan

import android.app.Activity
import android.content.ContentProvider
import android.content.ContentValues
import android.content.Intent
import android.database.Cursor
import android.graphics.Bitmap
import android.graphics.Color
import android.net.Uri
import android.os.ParcelFileDescriptor
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import io.github.jafalter.liftplan.core.library.Equipment
import io.github.jafalter.liftplan.core.library.Exercise
import io.github.jafalter.liftplan.core.library.ExerciseCatalogue
import io.github.jafalter.liftplan.core.library.Muscle
import io.github.jafalter.liftplan.core.library.OwnMedia
import io.github.jafalter.liftplan.library.Library
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Adds own tips, media and exercises on a simulated phone, with a stand-in for the gallery of Android. */
@OptIn(ExperimentalTestApi::class)
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w411dp-h891dp-xhdpi")
class OwnLibraryTest {
    @get:Rule
    val compose = createAndroidComposeRule<MainActivity>()

    private val app get() = RuntimeEnvironment.getApplication() as LiftPlanApplication
    private val library get() = app.library
    private val mediaFiles get() = library.mediaFolder.list().orEmpty().toList()

    @Before
    fun waitForHome() {
        compose.waitUntilExactlyOneExists(hasText("Lift I"), timeoutMillis = 10_000)
        Robolectric.setupContentProvider(Gallery::class.java, "gallery")
    }

    @Test
    fun `edits, orders, deletes and resets tips`() {
        val original = app.training.tipsFor("barbell-squat")
        tap("Barbell squat")
        tap("Edit tips")
        assertEquals("Stop 1-2 reps short of failure", original.first())

        compose.onNodeWithText("Stop 1-2 reps short of failure").performTextReplacement("Stop early")
        compose.onNodeWithContentDescription("Move tip 1 up").assertIsNotEnabled()
        compose.onNodeWithContentDescription("Move tip 1 down").performClick()
        compose.onNodeWithContentDescription("Delete tip 1").performClick()
        tap("Add tip")
        val last = original.size
        compose.onNodeWithText("Tip $last").performTextInput("Belt from 100 kg")
        compose.save("tips")
        val expected = listOf("Stop early") + original.drop(2) + "Belt from 100 kg"
        assertEquals(expected, app.training.tipsFor("barbell-squat"))
        assertEquals(expected, restarted().ownTipsFor("barbell-squat"))

        tap("Bring back the original tips")
        tap("Cancel")
        assertEquals(expected, app.training.tipsFor("barbell-squat"))
        tap("Bring back the original tips")
        tap("Bring back")
        assertEquals(original, app.training.tipsFor("barbell-squat"))
        compose.onNodeWithText("Bring back the original tips").assertDoesNotExist()

        compose.onNodeWithContentDescription("Back").performClick()
        compose.onNodeWithText("Stop 1-2 reps short of failure").assertIsDisplayed()
    }

    @Test
    fun `an empty tip is not saved, and all tips can be deleted`() {
        val training = app.training
        training.setTips("weighted-dip", listOf("  ", " Lean forward "))
        assertEquals(listOf("Lean forward"), training.tipsFor("weighted-dip"))
        assertEquals("shared with the same exercise", listOf("Lean forward"), training.tipsFor("dip"))
        training.setTips("weighted-dip", emptyList())
        assertEquals(emptyList<String>(), training.tipsFor("weighted-dip"))
    }

    @Test
    fun `adds, replaces and removes an own image`() {
        app.training.advance()
        tap("Dumbbell high pull")
        tap("Add image or video")
        choose("photo.png")
        waitFor("Your own image or video")
        compose.waitUntil(10_000) { hasDemonstration("Dumbbell high pull") }
        compose.save("exercise-own-image")
        val first = checkNotNull(library.ownMediaFor("dumbbell-high-pull"))
        assertEquals(OwnMedia.Type.IMAGE, first.type)
        assertEquals(listOf(first.file), mediaFiles)
        assertTrue("dumbbell-high-pull" in library.knownIds)
        assertEquals(first, restarted().ownMediaFor("dumbbell-high-pull"))

        openMenu("Use my own image or video")
        choose("photo.png")
        compose.waitUntil(10_000) { library.ownMediaFor("dumbbell-high-pull") != first }
        assertEquals(listOf(library.ownMediaFor("dumbbell-high-pull")?.file), mediaFiles)

        openMenu("Remove my image or video")
        tap("Remove")
        compose.onNodeWithText("Add image or video").assertIsDisplayed()
        assertEquals(emptyList<String>(), mediaFiles)
    }

    @Test
    fun `an own video replaces the one of the app`() {
        tap("Barbell squat")
        openMenu("Use my own image or video")
        choose("clip.mp4")
        waitFor("Your own image or video")
        assertEquals(OwnMedia.Type.VIDEO, library.ownMediaFor("barbell-squat")?.type)
        compose.onNodeWithText("Media:", substring = true).assertDoesNotExist()

        library.setOwnMedia("barbell-squat", null)
        compose.onNodeWithText("Media:", substring = true).performScrollTo().assertIsDisplayed()
    }

    @Test
    fun `a file that is not an image changes nothing`() {
        app.training.advance()
        tap("Dumbbell high pull")
        for (file in listOf("broken.png", "song.mp3", "missing.png")) {
            tap("Add image or video")
            choose(file)
            waitFor("This file cannot be used. Please choose another image or video.")
            assertNull(library.ownMediaFor("dumbbell-high-pull"))
            assertEquals(emptyList<String>(), mediaFiles)
        }
    }

    @Test
    fun `adds, edits and deletes an own exercise`() {
        tap("Exercises")
        compose.onNodeWithContentDescription("Add exercise").performClick()
        compose.onNodeWithText("Save").assertIsNotEnabled()
        compose.onNodeWithText("Name").performTextInput("Clamshell")
        compose.onNodeWithText("Id for plan files: clamshell").assertIsDisplayed()
        tap("Glutes")
        tap("Core")
        tap("Band")
        compose.save("form")
        tap("Save")
        compose.onNodeWithText("There is no video or drawing yet.").assertIsDisplayed()
        compose.onNodeWithText("Glutes, Core").assertIsDisplayed()

        openMenu("Edit exercise")
        compose.onNodeWithText("Clamshell").performTextReplacement("Banded clamshell")
        tap("Core")
        tap("Save")
        compose.onNodeWithText("Banded clamshell").assertIsDisplayed()
        val expected = Exercise(
            id = "clamshell",
            name = "Banded clamshell",
            aliases = emptyList(),
            muscles = listOf(Muscle.GLUTES),
            equipment = listOf(Equipment.BAND)
        )
        assertEquals(expected, library.catalogue.find("clamshell"))
        assertEquals(expected, restarted().catalogue.find("clamshell"))
        compose.onNodeWithContentDescription("Back").performClick()
        compose.onNodeWithText("319 exercises").assertIsDisplayed()
        compose.onNodeWithText("Search exercises").performTextInput("clamshell")
        tap("Banded clamshell")

        openMenu("Edit exercise")
        compose.onNodeWithText("Delete exercise").performScrollTo().performClick()
        tap("Delete")
        compose.onNodeWithText("No exercise matches your search.").assertIsDisplayed()
        assertNull(library.catalogue.find("clamshell"))
    }

    @Test
    fun `adds an exercise of the plan to the library`() {
        app.training.advance()
        tap("Dumbbell high pull")
        openMenu("Add to library")
        compose.onNodeWithText("Id for plan files: dumbbell-high-pull").assertIsDisplayed()
        tap("Save")
        compose.onNodeWithText("There is no video or drawing yet.").assertIsDisplayed()
        assertTrue(library.isOwnExercise("dumbbell-high-pull"))
    }

    @Test
    fun `an exercise that comes with a later version of the app wins`() {
        val own = Exercise("clamshell", "Mine", emptyList(), emptyList(), emptyList())
        library.saveExercise(own)
        library.setOwnTips("clamshell", listOf("My tip"))
        val bundled = ExerciseCatalogue(listOf(own.copy(name = "Clamshell")))

        val updated = Library(bundled, emptyMap(), app.filesDir)
        assertEquals("Clamshell", updated.catalogue.find("clamshell")?.name)
        assertFalse(updated.isOwnExercise("clamshell"))
        assertEquals(listOf("My tip"), updated.ownTipsFor("clamshell"))
    }

    /** The library as it is after closing and opening the app. */
    private fun restarted() = Library(ExerciseCatalogue(emptyList()), emptyMap(), app.filesDir)

    private fun hasDemonstration(name: String) = runCatching {
        compose.onNodeWithContentDescription("Demonstration of $name").assertExists()
    }.isSuccess

    private fun choose(name: String) {
        val request = shadowOf(compose.activity).nextStartedActivityForResult
        val result = Intent().setData(Uri.parse("content://gallery/$name"))
        shadowOf(compose.activity).receiveResult(request.intent, Activity.RESULT_OK, result)
    }

    private fun openMenu(entry: String) {
        compose.onNodeWithContentDescription("More").performClick()
        tap(entry)
    }

    private fun tap(text: String) {
        compose.onNodeWithText(text).performClick()
        compose.waitForIdle()
    }

    private fun waitFor(text: String) = compose.waitUntilExactlyOneExists(hasText(text), timeoutMillis = 10_000)

    /** Has one image and one video. Every other file is broken or missing. */
    class Gallery : ContentProvider() {
        override fun onCreate() = true

        override fun getType(uri: Uri): String = when (uri.path?.substringAfterLast('.')) {
            "png" -> "image/png"
            "mp4" -> "video/mp4"
            else -> "audio/mpeg"
        }

        override fun openFile(uri: Uri, mode: String): ParcelFileDescriptor {
            val name = checkNotNull(uri.lastPathSegment)
            val file = File(checkNotNull(context).cacheDir, name)
            when (name) {
                "photo.png" -> file.outputStream().use {
                    val picture = Bitmap.createBitmap(300, 200, Bitmap.Config.ARGB_8888)
                    picture.eraseColor(Color.RED)
                    picture.compress(Bitmap.CompressFormat.PNG, 100, it)
                }

                "missing.png" -> Unit

                else -> file.writeText("not a picture")
            }
            return ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY)
        }

        override fun query(
            uri: Uri,
            projection: Array<String>?,
            selection: String?,
            selectionArgs: Array<String>?,
            sortOrder: String?
        ): Cursor? = null

        override fun insert(uri: Uri, values: ContentValues?): Uri? = null

        override fun delete(uri: Uri, selection: String?, selectionArgs: Array<String>?) = 0

        override fun update(uri: Uri, values: ContentValues?, selection: String?, selectionArgs: Array<String>?) = 0
    }
}

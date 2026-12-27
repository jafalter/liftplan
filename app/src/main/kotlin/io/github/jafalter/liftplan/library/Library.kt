package io.github.jafalter.liftplan.library

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import io.github.jafalter.liftplan.core.library.Exercise
import io.github.jafalter.liftplan.core.library.ExerciseCatalogue
import io.github.jafalter.liftplan.core.library.OwnLibrary
import io.github.jafalter.liftplan.core.library.OwnMedia
import io.github.jafalter.liftplan.core.library.readOwnLibrary
import io.github.jafalter.liftplan.core.library.writeOwnLibrary
import io.github.jafalter.liftplan.storage.SavedFile
import java.io.File

/**
 * The exercises that come with the app, together with your own exercises, tips and media.
 *
 * Every change is saved right away. An id can also be an alias, or belong to an exercise that only the plan has.
 *
 * @param starterTips the tips that come with the app, by exercise id.
 */
class Library(
    private val bundled: ExerciseCatalogue,
    private val starterTips: Map<String, List<String>>,
    folder: File
) {
    private val file = SavedFile(File(folder, "library.json"), ::readOwnLibrary, ::writeOwnLibrary)

    /** Where the copies of your own images and videos are. */
    val mediaFolder = File(folder, "media")

    var own by mutableStateOf(file.load() ?: OwnLibrary())
        private set

    var catalogue by mutableStateOf(mergedCatalogue())
        private set

    /** Ids that are in the library or have a demonstration, for checking an imported plan. */
    val knownIds: Set<String> get() = catalogue.ids + own.media.keys

    /** The id under which tips and media are kept, so that `weighted-dip` and `dip` share them. */
    fun mainId(id: String): String = catalogue.find(id)?.id ?: id

    fun isOwnExercise(id: String): Boolean = id !in bundled.ids && own.exercises.any { it.id == id }

    fun starterTipsFor(id: String): List<String> = starterTips[mainId(id)].orEmpty()

    /** Gives null if you did not change them. */
    fun ownTipsFor(id: String): List<String>? = own.tips[mainId(id)]

    /** @param tips null brings back the original tips. */
    fun setOwnTips(id: String, tips: List<String>?) =
        update(own.copy(tips = if (tips == null) own.tips - mainId(id) else own.tips + (mainId(id) to tips)))

    fun ownMediaFor(id: String): OwnMedia? = own.media[mainId(id)]

    /** @param media null brings back the original media. The replaced file is deleted. */
    fun setOwnMedia(id: String, media: OwnMedia?) {
        val replaced = ownMediaFor(id)
        update(own.copy(media = if (media == null) own.media - mainId(id) else own.media + (mainId(id) to media)))
        if (replaced != null) File(mediaFolder, replaced.file).delete()
    }

    /** Adds one of your own exercises, or replaces the one with the same id. */
    fun saveExercise(exercise: Exercise) =
        updateExercises(own.copy(exercises = own.exercises.filter { it.id != exercise.id } + exercise))

    /** Adds the exercises and tips of a backup. They replace yours for the same exercises. */
    fun addFrom(backup: OwnLibrary) {
        val ids = backup.exercises.map { it.id }.toSet()
        updateExercises(
            own.copy(
                tips = own.tips + backup.tips,
                exercises = own.exercises.filter { it.id !in ids } + backup.exercises
            )
        )
    }

    /** Deletes one of your own exercises with its tips and media. */
    fun deleteExercise(id: String) {
        val media = own.media[id]
        updateExercises(
            OwnLibrary(
                tips = own.tips - id,
                media = own.media - id,
                exercises = own.exercises.filter { it.id != id }
            )
        )
        if (media != null) File(mediaFolder, media.file).delete()
    }

    private fun updateExercises(newOwn: OwnLibrary) {
        update(newOwn)
        catalogue = mergedCatalogue()
    }

    private fun update(newOwn: OwnLibrary) {
        file.save(newOwn)
        own = newOwn
    }

    /** A later version of the app may bring an exercise that you added before. Then the one of the app counts. */
    private fun mergedCatalogue(): ExerciseCatalogue {
        val added = own.exercises.filter { it.id !in bundled.ids }
        return ExerciseCatalogue((bundled.exercises + added).sortedBy { it.name.lowercase() })
    }
}

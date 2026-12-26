package io.github.jafalter.liftplan.training

import android.util.Log
import io.github.jafalter.liftplan.core.plan.PlanFormat
import io.github.jafalter.liftplan.core.plan.PlanParseResult
import io.github.jafalter.liftplan.core.plan.WorkoutPlan
import io.github.jafalter.liftplan.core.plan.parsePlan
import io.github.jafalter.liftplan.core.plan.writePlan
import io.github.jafalter.liftplan.core.rotation.Progress
import io.github.jafalter.liftplan.core.rotation.readProgress
import io.github.jafalter.liftplan.core.rotation.writeProgress
import java.io.File
import java.io.FileNotFoundException
import java.nio.file.Files
import java.nio.file.StandardCopyOption

/**
 * Saves the plan, with its one-rep maxes, and the progress as two files in [folder].
 *
 * A file that cannot be read is kept with the ending `.damaged`, so that it is not overwritten.
 */
class TrainingFiles(folder: File) {
    private val planFile = File(folder, "plan.json")
    private val progressFile = File(folder, "progress.json")

    /** Gives null if no plan is saved. */
    fun loadPlan(): WorkoutPlan? = load(planFile) { text ->
        when (val result = parsePlan(text, PlanFormat.JSON)) {
            is PlanParseResult.Success -> result.plan

            is PlanParseResult.Failure -> {
                Log.e(TAG, "Cannot read the saved plan: ${result.errors}")
                null
            }
        }
    }

    fun savePlan(plan: WorkoutPlan) = save(planFile, writePlan(plan, PlanFormat.JSON))

    /** Gives null if no progress is saved. */
    fun loadProgress(): Progress? = load(progressFile, ::readProgress)

    fun saveProgress(progress: Progress) = save(progressFile, writeProgress(progress))

    private fun <T : Any> load(file: File, parse: (String) -> T?): T? {
        val text = try {
            file.readText()
        } catch (_: FileNotFoundException) {
            return null
        }
        val content = parse(text)
        if (content == null) {
            Log.e(TAG, "${file.name} is damaged")
            file.renameTo(File(file.path + ".damaged"))
        }
        return content
    }

    /** Replaces the file in one step, so that a crash or an empty battery cannot leave half a file. */
    private fun save(file: File, text: String) {
        val newFile = File(file.path + ".new")
        newFile.outputStream().use {
            it.write(text.encodeToByteArray())
            it.fd.sync()
        }
        Files.move(newFile.toPath(), file.toPath(), StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING)
    }

    private companion object {
        const val TAG = "TrainingFiles"
    }
}

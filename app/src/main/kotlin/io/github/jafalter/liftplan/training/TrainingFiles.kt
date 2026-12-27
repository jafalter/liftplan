package io.github.jafalter.liftplan.training

import android.util.Log
import io.github.jafalter.liftplan.core.plan.PlanFormat
import io.github.jafalter.liftplan.core.plan.PlanParseResult
import io.github.jafalter.liftplan.core.plan.WorkoutPlan
import io.github.jafalter.liftplan.core.plan.parsePlan
import io.github.jafalter.liftplan.core.plan.writePlan
import io.github.jafalter.liftplan.core.rotation.readProgress
import io.github.jafalter.liftplan.core.rotation.writeProgress
import io.github.jafalter.liftplan.storage.SavedFile
import java.io.File

/** Saves the plan, with its one-rep maxes, and the progress as two files in [folder]. */
class TrainingFiles(folder: File) {
    val plan = SavedFile(File(folder, "plan.json"), ::readPlan) { writePlan(it, PlanFormat.JSON) }
    val progress = SavedFile(File(folder, "progress.json"), ::readProgress, ::writeProgress)
}

private fun readPlan(text: String): WorkoutPlan? = when (val result = parsePlan(text, PlanFormat.JSON)) {
    is PlanParseResult.Success -> result.plan

    is PlanParseResult.Failure -> {
        Log.e("TrainingFiles", "Cannot read the saved plan: ${result.errors}")
        null
    }
}

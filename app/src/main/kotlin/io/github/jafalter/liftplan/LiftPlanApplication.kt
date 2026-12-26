package io.github.jafalter.liftplan

import android.app.Application
import io.github.jafalter.liftplan.core.library.ExerciseCatalogue
import io.github.jafalter.liftplan.core.library.parseTips
import io.github.jafalter.liftplan.core.plan.PlanFormat
import io.github.jafalter.liftplan.core.plan.PlanParseResult
import io.github.jafalter.liftplan.core.plan.WorkoutPlan
import io.github.jafalter.liftplan.core.plan.parsePlan
import io.github.jafalter.liftplan.training.Training
import io.github.jafalter.liftplan.training.TrainingFiles

/** Reading [library] and [training] for the first time takes a moment, so do that off the main thread. */
class LiftPlanApplication : Application() {
    val library by lazy {
        Library(
            catalogue = ExerciseCatalogue.parse(readAsset("exercises/catalogue.json")),
            tips = parseTips(readAsset("tips.json"))
        )
    }

    val training by lazy { Training(TrainingFiles(filesDir), library, ::readStarterPlan) }

    /** The file comes from the `examples` folder of the repository. */
    private fun readStarterPlan(): WorkoutPlan =
        when (val result = parsePlan(readAsset("sustain.json"), PlanFormat.JSON)) {
            is PlanParseResult.Success -> result.plan
            is PlanParseResult.Failure -> error("The starter plan is not valid: ${result.errors}")
        }

    private fun readAsset(path: String) = assets.open(path).bufferedReader().use { it.readText() }
}

/** The exercises that come with the app, and their starter tips by exercise id. */
class Library(val catalogue: ExerciseCatalogue, val tips: Map<String, List<String>>)

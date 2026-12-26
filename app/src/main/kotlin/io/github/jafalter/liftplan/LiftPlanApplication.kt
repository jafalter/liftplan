package io.github.jafalter.liftplan

import android.app.Application
import io.github.jafalter.liftplan.core.library.ExerciseCatalogue
import io.github.jafalter.liftplan.core.library.parseTips

class LiftPlanApplication : Application() {
    /** Reading it for the first time takes a moment, so do that off the main thread. */
    val library by lazy {
        Library(
            catalogue = ExerciseCatalogue.parse(readAsset("exercises/catalogue.json")),
            tips = parseTips(readAsset("tips.json"))
        )
    }

    private fun readAsset(path: String) = assets.open(path).bufferedReader().use { it.readText() }
}

/** The exercises that come with the app, and their starter tips by exercise id. */
class Library(val catalogue: ExerciseCatalogue, val tips: Map<String, List<String>>)

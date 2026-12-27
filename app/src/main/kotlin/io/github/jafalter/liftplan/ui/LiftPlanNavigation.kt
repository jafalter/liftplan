package io.github.jafalter.liftplan.ui

import androidx.compose.runtime.Composable
import androidx.lifecycle.Lifecycle
import androidx.navigation.NavBackStackEntry
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import io.github.jafalter.liftplan.Library
import io.github.jafalter.liftplan.training.Training
import io.github.jafalter.liftplan.ui.home.HomeScreen
import io.github.jafalter.liftplan.ui.library.CreditsScreen
import io.github.jafalter.liftplan.ui.library.ExerciseScreen
import io.github.jafalter.liftplan.ui.library.LibraryScreen
import io.github.jafalter.liftplan.ui.planimport.ImportScreen

private const val HOME = "home"
private const val IMPORT = "import"
private const val LIBRARY = "library"
private const val CREDITS = "credits"
private const val EXERCISE = "exercise"
private const val EXERCISE_ID = "id"

@Composable
fun LiftPlanNavigation(library: Library, training: Training) {
    val navigation = rememberNavController()

    NavHost(navigation, startDestination = HOME) {
        composable(HOME) { entry ->
            HomeScreen(
                training = training,
                onOpenExercise = { entry.ifCurrent { navigation.navigate("$EXERCISE/$it") } },
                onOpenLibrary = { entry.ifCurrent { navigation.navigate(LIBRARY) } },
                onOpenImport = { entry.ifCurrent { navigation.navigate(IMPORT) } }
            )
        }
        composable(IMPORT) { entry ->
            ImportScreen(
                training = training,
                knownExercises = library.catalogue.ids,
                onBack = { entry.ifCurrent { navigation.popBackStack() } },
                onImported = { entry.ifCurrent { navigation.popBackStack() } }
            )
        }
        composable(LIBRARY) { entry ->
            LibraryScreen(
                catalogue = library.catalogue,
                onBack = { entry.ifCurrent { navigation.popBackStack() } },
                onOpenExercise = { entry.ifCurrent { navigation.navigate("$EXERCISE/${it.id}") } },
                onOpenCredits = { entry.ifCurrent { navigation.navigate(CREDITS) } }
            )
        }
        composable("$EXERCISE/{$EXERCISE_ID}") { entry ->
            val id = entry.arguments?.getString(EXERCISE_ID).orEmpty()
            ExerciseScreen(
                id = id,
                exercise = library.catalogue.find(id),
                training = training,
                onBack = { entry.ifCurrent { navigation.popBackStack() } }
            )
        }
        composable(CREDITS) { entry ->
            CreditsScreen(
                exercises = library.catalogue.exercises,
                onBack = { entry.ifCurrent { navigation.popBackStack() } }
            )
        }
    }
}

/** Ignores taps while the screen is already being left, so that a double tap does not navigate twice. */
private inline fun NavBackStackEntry.ifCurrent(action: () -> Unit) {
    if (lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) action()
}

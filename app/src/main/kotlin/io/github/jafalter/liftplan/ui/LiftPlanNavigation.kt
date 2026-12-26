package io.github.jafalter.liftplan.ui

import androidx.compose.runtime.Composable
import androidx.lifecycle.Lifecycle
import androidx.navigation.NavBackStackEntry
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import io.github.jafalter.liftplan.Library
import io.github.jafalter.liftplan.ui.library.CreditsScreen
import io.github.jafalter.liftplan.ui.library.ExerciseScreen
import io.github.jafalter.liftplan.ui.library.LibraryScreen

private const val LIBRARY = "library"
private const val CREDITS = "credits"
private const val EXERCISE = "exercise"
private const val EXERCISE_ID = "id"

@Composable
fun LiftPlanNavigation(library: Library) {
    val navigation = rememberNavController()

    NavHost(navigation, startDestination = LIBRARY) {
        composable(LIBRARY) { entry ->
            LibraryScreen(
                catalogue = library.catalogue,
                onOpenExercise = { entry.ifCurrent { navigation.navigate("$EXERCISE/${it.id}") } },
                onOpenCredits = { entry.ifCurrent { navigation.navigate(CREDITS) } }
            )
        }
        composable("$EXERCISE/{$EXERCISE_ID}") { entry ->
            library.catalogue.find(entry.arguments?.getString(EXERCISE_ID).orEmpty())?.let { exercise ->
                ExerciseScreen(
                    exercise = exercise,
                    tips = library.tips[exercise.id].orEmpty(),
                    onBack = { entry.ifCurrent { navigation.popBackStack() } }
                )
            }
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

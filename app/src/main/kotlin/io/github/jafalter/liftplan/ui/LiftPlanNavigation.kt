package io.github.jafalter.liftplan.ui

import androidx.compose.runtime.Composable
import androidx.lifecycle.Lifecycle
import androidx.navigation.NavBackStackEntry
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import io.github.jafalter.liftplan.library.Library
import io.github.jafalter.liftplan.training.Training
import io.github.jafalter.liftplan.ui.home.HomeScreen
import io.github.jafalter.liftplan.ui.library.CreditsScreen
import io.github.jafalter.liftplan.ui.library.ExerciseFormScreen
import io.github.jafalter.liftplan.ui.library.ExerciseScreen
import io.github.jafalter.liftplan.ui.library.LibraryScreen
import io.github.jafalter.liftplan.ui.library.TipsScreen
import io.github.jafalter.liftplan.ui.planfile.ExportScreen
import io.github.jafalter.liftplan.ui.planfile.ImportScreen

private const val HOME = "home"
private const val IMPORT = "import"
private const val EXPORT = "export"
private const val LIBRARY = "library"
private const val CREDITS = "credits"
private const val EXERCISE = "exercise"
private const val TIPS = "tips"
private const val FORM = "form"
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
                onOpenImport = { entry.ifCurrent { navigation.navigate(IMPORT) } },
                onOpenExport = { entry.ifCurrent { navigation.navigate(EXPORT) } }
            )
        }
        composable(IMPORT) { entry ->
            ImportScreen(
                training = training,
                library = library,
                onBack = { entry.ifCurrent { navigation.popBackStack() } },
                onImported = { entry.ifCurrent { navigation.popBackStack() } }
            )
        }
        composable(EXPORT) { entry ->
            ExportScreen(
                training = training,
                library = library,
                onBack = { entry.ifCurrent { navigation.popBackStack() } }
            )
        }
        composable(LIBRARY) { entry ->
            LibraryScreen(
                catalogue = library.catalogue,
                onBack = { entry.ifCurrent { navigation.popBackStack() } },
                onOpenExercise = { entry.ifCurrent { navigation.navigate("$EXERCISE/${it.id}") } },
                onAddExercise = { entry.ifCurrent { navigation.navigate(FORM) } },
                onOpenCredits = { entry.ifCurrent { navigation.navigate(CREDITS) } }
            )
        }
        composable("$EXERCISE/{$EXERCISE_ID}") { entry ->
            val id = entry.arguments?.getString(EXERCISE_ID).orEmpty()
            ExerciseScreen(
                id = id,
                library = library,
                training = training,
                onBack = { entry.ifCurrent { navigation.popBackStack() } },
                onEditTips = { entry.ifCurrent { navigation.navigate("$TIPS/$id") } },
                onEditExercise = { entry.ifCurrent { navigation.navigate("$FORM?$EXERCISE_ID=$id") } }
            )
        }
        composable("$TIPS/{$EXERCISE_ID}") { entry ->
            TipsScreen(
                id = entry.arguments?.getString(EXERCISE_ID).orEmpty(),
                training = training,
                onBack = { entry.ifCurrent { navigation.popBackStack() } }
            )
        }
        composable(
            route = "$FORM?$EXERCISE_ID={$EXERCISE_ID}",
            arguments = listOf(navArgument(EXERCISE_ID) { nullable = true })
        ) { entry ->
            val givenId = entry.arguments?.getString(EXERCISE_ID)
            ExerciseFormScreen(
                givenId = givenId,
                library = library,
                onBack = { entry.ifCurrent { navigation.popBackStack() } },
                onSaved = { id ->
                    entry.ifCurrent {
                        navigation.popBackStack()
                        if (givenId == null) navigation.navigate("$EXERCISE/$id")
                    }
                },
                onDeleted = {
                    // Also leaves the screen of the exercise, which no longer exists.
                    entry.ifCurrent { navigation.popBackStack("$EXERCISE/{$EXERCISE_ID}", inclusive = true) }
                }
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

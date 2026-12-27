package io.github.jafalter.liftplan.ui.library

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import io.github.jafalter.liftplan.R
import io.github.jafalter.liftplan.core.library.Exercise
import io.github.jafalter.liftplan.training.Training
import io.github.jafalter.liftplan.ui.ScreenTitleBar

/**
 * @param id the exercise id in the plan or the library.
 * @param exercise null if the plan uses an exercise that is not in the library.
 */
@Composable
fun ExerciseScreen(id: String, exercise: Exercise?, training: Training, onBack: () -> Unit) {
    val tips = training.tipsFor(id)
    Scaffold(topBar = { ScreenTitleBar(training.nameOf(id), onBack) }) { innerPadding ->
        Column(
            modifier = Modifier.padding(innerPadding).imePadding().verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            if (exercise == null) {
                Text(stringResource(R.string.exercise_no_media))
            } else {
                ExerciseMedia(exercise, Modifier.fillMaxWidth())
            }
            if (training.usesOneRepMax(id)) {
                OneRepMaxField(
                    weightKg = training.oneRepMaxKg(id),
                    onChange = { training.setOneRepMaxKg(id, it) },
                    modifier = Modifier.fillMaxWidth()
                )
            }
            Section(stringResource(R.string.exercise_tips)) {
                if (tips.isEmpty()) Text(stringResource(R.string.exercise_no_tips))
                for (tip in tips) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("•")
                        Text(tip)
                    }
                }
            }
            if (exercise != null) LibraryDetails(exercise)
        }
    }
}

@Composable
private fun LibraryDetails(exercise: Exercise) {
    Section(stringResource(R.string.exercise_muscles)) {
        Text(exercise.muscles.map { stringResource(it.label) }.joinToString())
    }
    Section(stringResource(R.string.exercise_equipment)) {
        Text(exercise.equipment.map { stringResource(it.label) }.joinToString())
    }
    Text(
        text = stringResource(R.string.exercise_credit, exercise.media.author),
        style = MaterialTheme.typography.bodySmall
    )
}

@Composable
private fun Section(title: String, content: @Composable () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(title, Modifier.semantics { heading() }, style = MaterialTheme.typography.titleMedium)
        content()
    }
}

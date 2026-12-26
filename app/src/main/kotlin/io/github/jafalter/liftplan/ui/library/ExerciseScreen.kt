package io.github.jafalter.liftplan.ui.library

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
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
import io.github.jafalter.liftplan.ui.ScreenTitleBar

@Composable
fun ExerciseScreen(exercise: Exercise, tips: List<String>, onBack: () -> Unit) {
    Scaffold(topBar = { ScreenTitleBar(exercise.name, onBack) }) { innerPadding ->
        Column(
            modifier = Modifier.verticalScroll(rememberScrollState()).padding(innerPadding).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            ExerciseMedia(exercise, Modifier.fillMaxWidth())
            Section(stringResource(R.string.exercise_tips)) {
                if (tips.isEmpty()) Text(stringResource(R.string.exercise_no_tips))
                for (tip in tips) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("•")
                        Text(tip)
                    }
                }
            }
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
    }
}

@Composable
private fun Section(title: String, content: @Composable () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(title, Modifier.semantics { heading() }, style = MaterialTheme.typography.titleMedium)
        content()
    }
}

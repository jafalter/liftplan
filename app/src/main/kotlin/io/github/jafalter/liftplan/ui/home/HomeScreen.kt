package io.github.jafalter.liftplan.ui.home

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import io.github.jafalter.liftplan.R
import io.github.jafalter.liftplan.core.plan.ExerciseSet
import io.github.jafalter.liftplan.core.plan.FixedSets
import io.github.jafalter.liftplan.core.plan.TotalReps
import io.github.jafalter.liftplan.core.rotation.Deload
import io.github.jafalter.liftplan.core.rotation.NextExercise
import io.github.jafalter.liftplan.core.rotation.NextSession
import io.github.jafalter.liftplan.core.rotation.NextSet
import io.github.jafalter.liftplan.core.rotation.nextSession
import io.github.jafalter.liftplan.training.Training
import io.github.jafalter.liftplan.ui.ScreenTitleBar
import io.github.jafalter.liftplan.ui.formatNumber
import kotlinx.coroutines.delay

private const val DOUBLE_TAP_MILLIS = 500L

@Composable
fun HomeScreen(training: Training, onOpenExercise: (String) -> Unit, onOpenLibrary: () -> Unit) {
    val progress = training.progress
    val session = remember(training.plan, progress) { nextSession(training.plan, progress) }

    Scaffold(
        topBar = {
            ScreenTitleBar(stringResource(R.string.app_name)) {
                IconButton(onClick = training::undo, enabled = progress.canUndo) {
                    Icon(painterResource(R.drawable.ic_undo), stringResource(R.string.home_undo))
                }
                TextButton(onClick = onOpenLibrary) { Text(stringResource(R.string.library_title)) }
            }
        },
        bottomBar = {
            key(progress.current.week, progress.current.session) { SessionButtons(training::advance) }
        }
    ) { innerPadding ->
        // Every session starts at the top of the list.
        key(progress.current.week, progress.current.session) {
            LazyColumn(Modifier.fillMaxWidth().padding(innerPadding)) {
                item { SessionHeader(session, training) }
                items(session.exercises) { exercise ->
                    ExerciseItem(
                        name = training.nameOf(exercise.exercise),
                        exercise = exercise,
                        onClick = { onOpenExercise(exercise.exercise) }
                    )
                }
            }
        }
    }
}

@Composable
private fun SessionHeader(session: NextSession, training: Training) {
    Column(
        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Text(session.weekName, style = MaterialTheme.typography.titleMedium)
        Text(session.sessionName, Modifier.semantics { heading() }, style = MaterialTheme.typography.headlineMedium)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            DeloadChip(stringResource(R.string.home_comeback), Deload.COMEBACK, session.deload, training)
            DeloadChip(stringResource(R.string.home_deload_week), Deload.WEEK, session.deload, training)
        }
        val percent = formatNumber(session.weightPercent)
        val explanation = when (session.deload) {
            Deload.COMEBACK -> stringResource(R.string.home_comeback_explanation, percent)
            Deload.WEEK -> stringResource(R.string.home_deload_week_explanation, percent)
            null -> if (session.isPlannedDeload) stringResource(R.string.home_planned_deload) else null
        }
        if (explanation != null) Text(explanation, style = MaterialTheme.typography.bodyMedium)
    }
}

@Composable
private fun DeloadChip(label: String, deload: Deload, active: Deload?, training: Training) {
    FilterChip(
        selected = active == deload,
        onClick = { if (active == deload) training.stopDeload() else training.startDeload(deload) },
        label = { Text(label) },
        enabled = training.canStart(deload)
    )
}

@Composable
private fun ExerciseItem(name: String, exercise: NextExercise, onClick: () -> Unit) {
    ListItem(
        supportingContent = {
            Column {
                for (set in exercise.sets) Text(describe(set, exercise.perSide))
                exercise.note?.let { Text(it) }
            }
        },
        modifier = Modifier.clickable(onClick = onClick)
    ) {
        Text(if (exercise.optional) stringResource(R.string.home_optional, name) else name)
    }
}

@Composable
private fun describe(next: NextSet, perSide: Boolean): String {
    val set = next.set
    val reps = when (set) {
        is FixedSets -> stringResource(R.string.home_sets, set.count, set.reps)
        is TotalReps -> pluralStringResource(R.plurals.home_total_reps, set.totalReps, set.totalReps)
    }
    return listOfNotNull(
        if (perSide) stringResource(R.string.home_per_side, reps) else reps,
        describeWeight(set, next.weightKg),
        set.rir?.let {
            val range = if (it.min == it.max) "${it.min}" else "${it.min}–${it.max}"
            stringResource(R.string.home_reps_in_reserve, range)
        }
    ).joinToString(" · ")
}

@Composable
private fun describeWeight(set: ExerciseSet, weightKg: Double?): String? {
    val percent = formatNumber(set.percent ?: return null)
    return if (weightKg == null) {
        stringResource(R.string.home_percent, percent)
    } else {
        stringResource(R.string.home_weight, formatNumber(weightKg), percent)
    }
}

@Composable
private fun SessionButtons(onAdvance: () -> Unit) {
    // A double tap would skip a session, and only one step can be undone.
    var ready by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        delay(DOUBLE_TAP_MILLIS)
        ready = true
    }
    val advance = { if (ready) onAdvance() }

    Surface(tonalElevation = 3.dp) {
        Row(
            modifier = Modifier.fillMaxWidth().navigationBarsPadding().padding(16.dp),
            horizontalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            OutlinedButton(onClick = advance, modifier = Modifier.weight(1f)) {
                Text(stringResource(R.string.home_skip))
            }
            Button(onClick = advance, modifier = Modifier.weight(1f)) {
                Text(stringResource(R.string.home_finished))
            }
        }
    }
}

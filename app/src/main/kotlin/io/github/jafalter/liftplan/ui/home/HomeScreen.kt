package io.github.jafalter.liftplan.ui.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import io.github.jafalter.liftplan.R
import io.github.jafalter.liftplan.core.rotation.Deload
import io.github.jafalter.liftplan.core.rotation.NextSession
import io.github.jafalter.liftplan.core.rotation.nextSession
import io.github.jafalter.liftplan.training.Training
import io.github.jafalter.liftplan.ui.ScreenTitleBar
import io.github.jafalter.liftplan.ui.formatNumber
import kotlinx.coroutines.delay

private const val DOUBLE_TAP_MILLIS = 500L

@Composable
fun HomeScreen(
    training: Training,
    onOpenExercise: (String) -> Unit,
    onOpenLibrary: () -> Unit,
    onOpenImport: () -> Unit
) {
    val progress = training.progress
    val session = remember(training.plan, progress) { nextSession(training.plan, progress) }

    Scaffold(
        topBar = {
            ScreenTitleBar(stringResource(R.string.app_name)) {
                IconButton(onClick = training::undo, enabled = progress.canUndo) {
                    Icon(painterResource(R.drawable.ic_undo), stringResource(R.string.home_undo))
                }
                TextButton(onClick = onOpenLibrary) { Text(stringResource(R.string.library_title)) }
                MoreMenu(onOpenImport)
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
                items(session.session.exercises) { item ->
                    SessionItemView(item, session, training::nameOf, onOpenExercise)
                }
            }
        }
    }
}

@Composable
private fun MoreMenu(onOpenImport: () -> Unit) {
    var open by remember { mutableStateOf(false) }
    Box {
        IconButton(onClick = { open = true }) {
            Icon(painterResource(R.drawable.ic_more), stringResource(R.string.home_more))
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            DropdownMenuItem(
                text = { Text(stringResource(R.string.import_title)) },
                onClick = {
                    open = false
                    onOpenImport()
                }
            )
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
        Text(session.session.name, Modifier.semantics { heading() }, style = MaterialTheme.typography.headlineMedium)
        val details = describe(session.session)
        if (details.isNotEmpty()) Text(details, style = MaterialTheme.typography.bodyMedium)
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

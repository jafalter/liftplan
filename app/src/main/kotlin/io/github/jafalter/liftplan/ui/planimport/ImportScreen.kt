package io.github.jafalter.liftplan.ui.planimport

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import io.github.jafalter.liftplan.R
import io.github.jafalter.liftplan.core.plan.PlanIssue
import io.github.jafalter.liftplan.core.plan.PlanParseResult
import io.github.jafalter.liftplan.core.plan.WorkoutPlan
import io.github.jafalter.liftplan.training.Training
import io.github.jafalter.liftplan.ui.ScreenTitleBar
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Checks a plan file and shows what is in it. The current plan is only replaced after confirming. */
@Composable
fun ImportScreen(training: Training, knownExercises: Set<String>, onBack: () -> Unit, onImported: () -> Unit) {
    val resolver = LocalContext.current.contentResolver
    var uri by rememberSaveable { mutableStateOf<Uri?>(null) }
    // Counts up so that the same file is read again after it was corrected.
    var attempt by rememberSaveable { mutableIntStateOf(0) }
    val chooser = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { chosen ->
        if (chosen != null) {
            uri = chosen
            attempt++
        }
    }
    val file by produceState<PlanFile?>(null, uri, attempt) {
        value = null
        value = uri?.let { withContext(Dispatchers.IO) { readPlanFile(resolver, it, knownExercises) } }
    }

    Scaffold(topBar = { ScreenTitleBar(stringResource(R.string.import_title), onBack) }) { innerPadding ->
        Column(
            modifier = Modifier.padding(innerPadding).verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Text(stringResource(R.string.import_current, training.plan.name))
            // Phones do not agree on a type for YAML files, so every file can be chosen.
            val choose = { chooser.launch(arrayOf("*/*")) }
            when (val current = file) {
                null -> {
                    Text(stringResource(R.string.import_explanation))
                    Button(onClick = choose) { Text(stringResource(R.string.import_choose)) }
                }

                PlanFile.Unreadable -> Problem(R.string.import_unreadable, choose)

                PlanFile.TooBig -> Problem(R.string.import_too_big, choose)

                is PlanFile.Checked -> when (val result = current.result) {
                    is PlanParseResult.Failure -> Errors(result.errors, choose)

                    is PlanParseResult.Success -> Confirmation(result, training, choose) { keepPlace ->
                        training.replacePlan(result.plan, keepPlace)
                        onImported()
                    }
                }
            }
        }
    }
}

@Composable
private fun Problem(message: Int, onChoose: () -> Unit) {
    Text(stringResource(message), color = MaterialTheme.colorScheme.error)
    ChooseAnother(onChoose)
}

@Composable
private fun Errors(errors: List<PlanIssue>, onChoose: () -> Unit) {
    Title(pluralStringResource(R.plurals.import_errors, errors.size, errors.size))
    Text(stringResource(R.string.import_nothing_changed))
    for (error in errors) {
        Column {
            if (error.path.isNotEmpty()) Text(error.path, style = MaterialTheme.typography.labelLarge)
            Text(error.message, color = MaterialTheme.colorScheme.error)
        }
    }
    ChooseAnother(onChoose)
}

@Composable
private fun Confirmation(
    result: PlanParseResult.Success,
    training: Training,
    onChoose: () -> Unit,
    onConfirm: (keepPlace: Boolean) -> Unit
) {
    val plan = result.plan
    val place = training.placeIn(plan)
    // The same name most likely means a new version of the same plan.
    var keepPlace by rememberSaveable(plan.name) { mutableStateOf(plan.name == training.plan.name) }

    Title(plan.name)
    Text(describeSize(plan))
    if (result.warnings.isNotEmpty()) {
        Column {
            Text(pluralStringResource(R.plurals.import_warnings, result.warnings.size, result.warnings.size))
            for (warning in result.warnings) {
                Text("• ${warning.message}", style = MaterialTheme.typography.bodySmall)
            }
        }
    }
    if (place != null) {
        Row(
            modifier = Modifier.fillMaxWidth().toggleable(keepPlace, role = Role.Checkbox) { keepPlace = it },
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Checkbox(checked = keepPlace, onCheckedChange = null, modifier = Modifier.padding(vertical = 12.dp))
            Column {
                Text(stringResource(R.string.import_keep_place))
                Text("${place.week} · ${place.session}", style = MaterialTheme.typography.bodySmall)
            }
        }
    }
    Text(stringResource(R.string.import_replaces, training.plan.name))
    Button(onClick = { onConfirm(keepPlace && place != null) }) { Text(stringResource(R.string.import_confirm)) }
    ChooseAnother(onChoose)
}

@Composable
private fun describeSize(plan: WorkoutPlan): String {
    val sessions = plan.weeks.sumOf { plan.sessionsOf(it).size }
    return listOf(
        pluralStringResource(R.plurals.import_weeks, plan.weeks.size, plan.weeks.size),
        pluralStringResource(R.plurals.import_sessions, sessions, sessions)
    ).joinToString()
}

@Composable
private fun Title(text: String) {
    Text(text, Modifier.semantics { heading() }, style = MaterialTheme.typography.titleLarge)
}

@Composable
private fun ChooseAnother(onClick: () -> Unit) {
    OutlinedButton(onClick = onClick) { Text(stringResource(R.string.import_choose_another)) }
}

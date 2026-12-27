package io.github.jafalter.liftplan.ui.planfile

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import io.github.jafalter.liftplan.R
import io.github.jafalter.liftplan.core.plan.PlanFormat
import io.github.jafalter.liftplan.core.plan.planFileName
import io.github.jafalter.liftplan.core.plan.writePlan
import io.github.jafalter.liftplan.library.Library
import io.github.jafalter.liftplan.training.Training
import io.github.jafalter.liftplan.ui.LabelledCheckbox
import io.github.jafalter.liftplan.ui.ScreenTitleBar
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** With a more exact type, Android could change the ending of the file name. */
private const val ANY_TYPE = "application/octet-stream"

private enum class ExportState { NOT_SAVED, SAVING, SAVED, FAILED }

/** Saves the current plan to a file that the import screen can read. */
@Composable
fun ExportScreen(training: Training, library: Library, onBack: () -> Unit) {
    val resolver = LocalContext.current.contentResolver
    val scope = rememberCoroutineScope()
    var format by rememberSaveable { mutableStateOf(PlanFormat.YAML) }
    var withOwnData by rememberSaveable { mutableStateOf(true) }
    var state by rememberSaveable { mutableStateOf(ExportState.NOT_SAVED) }

    val saver = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument(ANY_TYPE)) { uri ->
        if (uri != null) {
            val text = if (withOwnData) {
                writePlan(training.plan, format, library.own)
            } else {
                writePlan(training.plan.copy(oneRepMaxKg = emptyMap()), format)
            }
            state = ExportState.SAVING
            scope.launch {
                // Leaving the screen must not leave half a file.
                val isSaved = withContext(NonCancellable + Dispatchers.IO) { writePlanFile(resolver, uri, text) }
                state = if (isSaved) ExportState.SAVED else ExportState.FAILED
            }
        }
    }

    Scaffold(topBar = { ScreenTitleBar(stringResource(R.string.export_title), onBack) }) { innerPadding ->
        Column(
            modifier = Modifier.padding(innerPadding).verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Text(stringResource(R.string.import_current, training.plan.name))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                for (option in listOf(PlanFormat.YAML, PlanFormat.JSON)) {
                    FilterChip(
                        selected = format == option,
                        onClick = { format = option },
                        label = { Text(option.name) }
                    )
                }
            }
            LabelledCheckbox(
                checked = withOwnData,
                onChange = { withOwnData = it },
                label = stringResource(R.string.export_own_data),
                details = stringResource(R.string.export_own_data_details)
            )
            Text(stringResource(R.string.export_not_included), style = MaterialTheme.typography.bodySmall)
            Button(
                onClick = { saver.launch(planFileName(training.plan, format)) },
                enabled = state != ExportState.SAVING
            ) {
                Text(stringResource(R.string.export_save))
            }
            when (state) {
                ExportState.NOT_SAVED, ExportState.SAVING -> Unit

                ExportState.SAVED -> Text(stringResource(R.string.export_saved))

                ExportState.FAILED ->
                    Text(stringResource(R.string.export_failed), color = MaterialTheme.colorScheme.error)
            }
        }
    }
}

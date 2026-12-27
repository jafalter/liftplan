package io.github.jafalter.liftplan.ui.library

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import io.github.jafalter.liftplan.R
import io.github.jafalter.liftplan.core.library.Equipment
import io.github.jafalter.liftplan.core.library.Exercise
import io.github.jafalter.liftplan.core.library.Muscle
import io.github.jafalter.liftplan.core.library.exerciseIdFor
import io.github.jafalter.liftplan.core.plan.readableId
import io.github.jafalter.liftplan.library.Library
import io.github.jafalter.liftplan.ui.ConfirmDialog
import io.github.jafalter.liftplan.ui.ScreenTitleBar

/**
 * Adds or edits one of your own exercises.
 *
 * @param givenId the exercise to edit, or an id that the plan uses and that is not in the library yet. Null makes a new
 * id from the name.
 */
@Composable
fun ExerciseFormScreen(
    givenId: String?,
    library: Library,
    onBack: () -> Unit,
    onSaved: (String) -> Unit,
    onDeleted: () -> Unit
) {
    val existing = givenId?.let(library.catalogue::find)
    var name by rememberSaveable { mutableStateOf(existing?.name ?: givenId?.let(::readableId).orEmpty()) }
    var muscles by rememberSaveable { mutableStateOf(existing?.muscles.orEmpty()) }
    var equipment by rememberSaveable { mutableStateOf(existing?.equipment.orEmpty()) }
    var askDelete by rememberSaveable { mutableStateOf(false) }
    val id = givenId ?: exerciseIdFor(name, library.catalogue.ids)

    val title = stringResource(if (existing == null) R.string.form_title_new else R.string.form_title_edit)
    Scaffold(topBar = { ScreenTitleBar(title, onBack) }) { innerPadding ->
        Column(
            modifier = Modifier.padding(innerPadding).imePadding().verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                modifier = Modifier.fillMaxWidth(),
                label = { Text(stringResource(R.string.form_name)) },
                supportingText = { if (name.isNotBlank()) Text(stringResource(R.string.form_id, id)) },
                singleLine = true
            )
            Choices(stringResource(R.string.exercise_muscles), Muscle.entries, muscles, { it.label }) { muscles = it }
            Choices(stringResource(R.string.exercise_equipment), Equipment.entries, equipment, { it.label }) {
                equipment = it
            }
            Button(
                onClick = {
                    library.saveExercise(Exercise(id, name.trim(), emptyList(), muscles, equipment))
                    onSaved(id)
                },
                enabled = name.isNotBlank()
            ) {
                Text(stringResource(R.string.form_save))
            }
            if (existing != null) {
                TextButton(onClick = { askDelete = true }) { Text(stringResource(R.string.form_delete)) }
            }
        }
    }
    if (askDelete) {
        ConfirmDialog(
            question = stringResource(R.string.form_delete_question, name),
            confirmLabel = stringResource(R.string.form_delete_confirm),
            onConfirm = {
                askDelete = false
                onDeleted()
                library.deleteExercise(id)
            },
            onDismiss = { askDelete = false }
        )
    }
}

/** Keeps the order of choosing, so that the first muscle is the main one. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun <T> Choices(
    title: String,
    options: List<T>,
    chosen: List<T>,
    label: (T) -> Int,
    onChange: (List<T>) -> Unit
) {
    Column {
        Text(title, Modifier.semantics { heading() }, style = MaterialTheme.typography.titleMedium)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            for (option in options) {
                val isChosen = option in chosen
                FilterChip(
                    selected = isChosen,
                    onClick = { onChange(if (isChosen) chosen - option else chosen + option) },
                    label = { Text(stringResource(label(option))) }
                )
            }
        }
    }
}

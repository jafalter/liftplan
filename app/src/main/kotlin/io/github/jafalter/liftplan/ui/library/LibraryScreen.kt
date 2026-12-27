package io.github.jafalter.liftplan.ui.library

import androidx.annotation.StringRes
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import io.github.jafalter.liftplan.R
import io.github.jafalter.liftplan.core.library.Equipment
import io.github.jafalter.liftplan.core.library.Exercise
import io.github.jafalter.liftplan.core.library.ExerciseCatalogue
import io.github.jafalter.liftplan.core.library.Muscle
import io.github.jafalter.liftplan.ui.ScreenTitleBar

@Composable
fun LibraryScreen(
    catalogue: ExerciseCatalogue,
    onBack: () -> Unit,
    onOpenExercise: (Exercise) -> Unit,
    onAddExercise: () -> Unit,
    onOpenCredits: () -> Unit
) {
    var query by rememberSaveable { mutableStateOf("") }
    var muscle by rememberSaveable { mutableStateOf<Muscle?>(null) }
    var equipment by rememberSaveable { mutableStateOf<Equipment?>(null) }
    val exercises = remember(catalogue, query, muscle, equipment) { catalogue.search(query, muscle, equipment) }

    Scaffold(
        topBar = {
            ScreenTitleBar(stringResource(R.string.library_title), onBack) {
                IconButton(onClick = onAddExercise) {
                    Icon(painterResource(R.drawable.ic_add), stringResource(R.string.form_title_new))
                }
                IconButton(onClick = onOpenCredits) {
                    Icon(painterResource(R.drawable.ic_info), stringResource(R.string.credits_title))
                }
            }
        }
    ) { innerPadding ->
        Column(Modifier.padding(innerPadding).imePadding()) {
            SearchField(query, onChange = { query = it })
            Row(
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterMenu(R.string.library_any_muscle, Muscle.entries, muscle, { it.label }) { muscle = it }
                FilterMenu(R.string.library_any_equipment, Equipment.entries, equipment, { it.label }) {
                    equipment = it
                }
            }
            Text(
                text = if (exercises.isEmpty()) {
                    stringResource(R.string.library_empty)
                } else {
                    pluralStringResource(R.plurals.library_count, exercises.size, exercises.size)
                },
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
                style = MaterialTheme.typography.bodySmall
            )
            // A new search starts at the top of the list again.
            key(query, muscle, equipment) {
                ExerciseList(exercises, onOpenExercise)
            }
        }
    }
}

@Composable
private fun SearchField(query: String, onChange: (String) -> Unit) {
    OutlinedTextField(
        value = query,
        onValueChange = onChange,
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
        label = { Text(stringResource(R.string.library_search)) },
        trailingIcon = {
            if (query.isNotEmpty()) {
                IconButton(onClick = { onChange("") }) {
                    Icon(painterResource(R.drawable.ic_close), stringResource(R.string.library_clear_search))
                }
            }
        },
        singleLine = true
    )
}

@Composable
private fun <T> FilterMenu(
    @StringRes anyLabel: Int,
    options: List<T>,
    selected: T?,
    label: (T) -> Int,
    onSelect: (T?) -> Unit
) {
    var open by remember { mutableStateOf(false) }
    Box {
        FilterChip(
            selected = selected != null,
            onClick = { open = true },
            label = { Text(stringResource(selected?.let(label) ?: anyLabel)) }
        )
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            for (option in listOf(null) + options) {
                DropdownMenuItem(
                    text = { Text(stringResource(option?.let(label) ?: anyLabel)) },
                    onClick = {
                        onSelect(option)
                        open = false
                    }
                )
            }
        }
    }
}

@Composable
private fun ExerciseList(exercises: List<Exercise>, onOpen: (Exercise) -> Unit) {
    LazyColumn {
        items(exercises, key = { it.id }) { exercise ->
            val muscles = exercise.muscles.map { stringResource(it.label) }
            val equipment = exercise.equipment.map { stringResource(it.label) }
            ListItem(
                supportingContent = {
                    Text(
                        listOf(muscles, equipment).filter {
                            it.isNotEmpty()
                        }.joinToString(" · ") { it.joinToString() }
                    )
                },
                modifier = Modifier.clickable { onOpen(exercise) }
            ) {
                Text(exercise.name)
            }
        }
    }
}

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
import androidx.compose.material3.OutlinedButton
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
import io.github.jafalter.liftplan.core.library.Exercise
import io.github.jafalter.liftplan.library.Library
import io.github.jafalter.liftplan.training.Training
import io.github.jafalter.liftplan.ui.ConfirmDialog
import io.github.jafalter.liftplan.ui.MenuEntry
import io.github.jafalter.liftplan.ui.MoreMenu
import io.github.jafalter.liftplan.ui.ScreenTitleBar
import java.io.File

/** @param id the exercise id in the plan or the library. The plan can use exercises that are not in the library. */
@Composable
fun ExerciseScreen(
    id: String,
    library: Library,
    training: Training,
    onBack: () -> Unit,
    onEditTips: () -> Unit,
    onEditExercise: () -> Unit
) {
    val exercise = library.catalogue.find(id)
    val mediaChooser = rememberMediaChooser(id, library)
    var askRemoveMedia by rememberSaveable { mutableStateOf(false) }

    val menu = buildList {
        if (library.ownMediaFor(id) != null || exercise?.media != null) {
            add(MenuEntry(stringResource(R.string.exercise_media_replace), mediaChooser.open))
        }
        if (library.ownMediaFor(id) != null) {
            add(MenuEntry(stringResource(R.string.exercise_media_remove)) { askRemoveMedia = true })
        }
        if (library.isOwnExercise(id)) add(MenuEntry(stringResource(R.string.exercise_edit), onEditExercise))
        if (exercise == null) add(MenuEntry(stringResource(R.string.exercise_add_to_library), onEditExercise))
    }
    Scaffold(
        topBar = { ScreenTitleBar(training.nameOf(id), onBack) { if (menu.isNotEmpty()) MoreMenu(menu) } }
    ) { innerPadding ->
        Column(
            modifier = Modifier.padding(innerPadding).imePadding().verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Demonstration(id, training.nameOf(id), exercise, library, mediaChooser)
            if (training.usesOneRepMax(id)) {
                OneRepMaxField(
                    weightKg = training.oneRepMaxKg(id),
                    onChange = { training.setOneRepMaxKg(id, it) },
                    modifier = Modifier.fillMaxWidth()
                )
            }
            Tips(training.tipsFor(id), onEditTips)
            if (exercise != null) LibraryDetails(exercise, showsBundledMedia = library.ownMediaFor(id) == null)
        }
    }
    if (askRemoveMedia) {
        ConfirmDialog(
            question = stringResource(R.string.exercise_media_remove_question),
            confirmLabel = stringResource(R.string.exercise_media_remove_confirm),
            onConfirm = {
                askRemoveMedia = false
                library.setOwnMedia(id, null)
            },
            onDismiss = { askRemoveMedia = false }
        )
    }
}

@Composable
private fun Demonstration(id: String, name: String, exercise: Exercise?, library: Library, chooser: MediaChooser) {
    val ownMedia = library.ownMediaFor(id)
    val bundledMedia = exercise?.media
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (ownMedia != null) {
            OwnMediaView(name, ownMedia.type, File(library.mediaFolder, ownMedia.file), Modifier.fillMaxWidth())
            Text(stringResource(R.string.exercise_media_own), style = MaterialTheme.typography.bodySmall)
        } else if (bundledMedia != null) {
            BundledMedia(name, bundledMedia, Modifier.fillMaxWidth())
        } else {
            Text(
                stringResource(if (exercise == null) R.string.exercise_not_in_library else R.string.exercise_no_media)
            )
            OutlinedButton(onClick = chooser.open, enabled = !chooser.isCopying) {
                Text(stringResource(R.string.exercise_media_add))
            }
        }
        if (chooser.isCopying) Text(stringResource(R.string.exercise_media_copying))
        chooser.problem?.let { Text(stringResource(it), color = MaterialTheme.colorScheme.error) }
    }
}

@Composable
private fun Tips(tips: List<String>, onEdit: () -> Unit) {
    Section(stringResource(R.string.exercise_tips)) {
        if (tips.isEmpty()) Text(stringResource(R.string.exercise_no_tips))
        for (tip in tips) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("•")
                Text(tip)
            }
        }
        TextButton(onClick = onEdit) { Text(stringResource(R.string.exercise_edit_tips)) }
    }
}

@Composable
private fun LibraryDetails(exercise: Exercise, showsBundledMedia: Boolean) {
    if (exercise.muscles.isNotEmpty()) {
        Section(stringResource(R.string.exercise_muscles)) {
            Text(exercise.muscles.map { stringResource(it.label) }.joinToString())
        }
    }
    if (exercise.equipment.isNotEmpty()) {
        Section(stringResource(R.string.exercise_equipment)) {
            Text(exercise.equipment.map { stringResource(it.label) }.joinToString())
        }
    }
    val media = exercise.media
    if (media != null && showsBundledMedia) {
        Text(stringResource(R.string.exercise_credit, media.author), style = MaterialTheme.typography.bodySmall)
    }
}

@Composable
private fun Section(title: String, content: @Composable () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(title, Modifier.semantics { heading() }, style = MaterialTheme.typography.titleMedium)
        content()
    }
}

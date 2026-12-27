package io.github.jafalter.liftplan.ui.home

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import io.github.jafalter.liftplan.R
import io.github.jafalter.liftplan.core.plan.ChooseOne
import io.github.jafalter.liftplan.core.plan.ExerciseGroup
import io.github.jafalter.liftplan.core.plan.PlannedExercise
import io.github.jafalter.liftplan.core.plan.RoutineReference
import io.github.jafalter.liftplan.core.plan.SessionItem
import io.github.jafalter.liftplan.core.rotation.NextSession

/** Shows an exercise, or a group or choice with its exercises indented below. */
@Composable
fun SessionItemView(
    item: SessionItem,
    session: NextSession,
    nameOf: (String) -> String,
    onOpenExercise: (String) -> Unit,
    hint: String? = null
) {
    @Composable
    fun Nested(item: SessionItem, hint: String? = null) = SessionItemView(item, session, nameOf, onOpenExercise, hint)

    when (item) {
        is PlannedExercise -> Entry(
            title = nameOf(item.exercise),
            item = item,
            lines = describe(item, session) + listOfNotNull(hint),
            modifier = Modifier.clickable { onOpenExercise(item.exercise) }
        )

        is ExerciseGroup -> Column {
            val type = stringResource(item.type.label)
            val name = item.name
            val details = describeRounds(item)
            Entry(
                title = name ?: type,
                item = item,
                lines = listOfNotNull(if (name == null) details else "$type · $details", hint)
            )
            Column(Modifier.padding(start = 16.dp)) {
                for (exercise in item.exercises) Nested(exercise)
            }
        }

        is ChooseOne -> Column {
            Entry(title = stringResource(R.string.home_choose_one), item = item, lines = emptyList())
            Column(Modifier.padding(start = 16.dp)) {
                for (option in item.options) Nested(option.item, option.hint)
            }
        }

        is RoutineReference -> error("nextSession fills in routines")
    }
}

@Composable
private fun Entry(title: String, item: SessionItem, lines: List<String>, modifier: Modifier = Modifier) {
    val allLines = lines + listOfNotNull(item.note)
    ListItem(
        supportingContent = if (allLines.isEmpty()) {
            null
        } else {
            { Column { for (line in allLines) Text(line) } }
        },
        modifier = modifier
    ) {
        Text(
            text = if (item.optional) stringResource(R.string.home_optional, title) else title,
            style = if (item is PlannedExercise) {
                MaterialTheme.typography.bodyLarge
            } else {
                MaterialTheme.typography.titleMedium
            }
        )
    }
}

package io.github.jafalter.liftplan.ui.library

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import io.github.jafalter.liftplan.R
import io.github.jafalter.liftplan.training.Training
import io.github.jafalter.liftplan.ui.ConfirmDialog
import io.github.jafalter.liftplan.ui.ScreenTitleBar

/** Edits the tips of an exercise. Every change is saved right away. */
@Composable
fun TipsScreen(id: String, training: Training, onBack: () -> Unit) {
    var tips by rememberSaveable { mutableStateOf(training.tipsFor(id)) }
    var askReset by rememberSaveable { mutableStateOf(false) }

    fun change(newTips: List<String>) {
        tips = newTips
        training.setTips(id, newTips)
    }

    Scaffold(topBar = { ScreenTitleBar(stringResource(R.string.tips_title), onBack) }) { innerPadding ->
        Column(
            Modifier.padding(innerPadding).imePadding().verticalScroll(rememberScrollState()).padding(16.dp)
        ) {
            Text(training.nameOf(id))
            tips.forEachIndexed { index, tip ->
                TipRow(
                    tip = tip,
                    number = index + 1,
                    onChange = { text -> change(tips.mapIndexed { i, old -> if (i == index) text else old }) },
                    onMoveUp = { change(tips.moved(index, index - 1)) }.takeIf { index > 0 },
                    onMoveDown = { change(tips.moved(index, index + 1)) }.takeIf { index < tips.lastIndex },
                    onDelete = { change(tips.filterIndexed { i, _ -> i != index }) }
                )
            }
            TextButton(onClick = { change(tips + "") }) { Text(stringResource(R.string.tips_add)) }
            if (training.hasOwnTips(id)) {
                TextButton(onClick = { askReset = true }) { Text(stringResource(R.string.tips_reset)) }
            }
        }
    }
    if (askReset) {
        ConfirmDialog(
            question = stringResource(R.string.tips_reset_question),
            confirmLabel = stringResource(R.string.tips_reset_confirm),
            onConfirm = {
                askReset = false
                training.resetTips(id)
                tips = training.tipsFor(id)
            },
            onDismiss = { askReset = false }
        )
    }
}

/** @param onMoveUp null if it is already the first one. */
@Composable
private fun TipRow(
    tip: String,
    number: Int,
    onChange: (String) -> Unit,
    onMoveUp: (() -> Unit)?,
    onMoveDown: (() -> Unit)?,
    onDelete: () -> Unit
) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        OutlinedTextField(
            value = tip,
            onValueChange = onChange,
            modifier = Modifier.weight(1f),
            label = { Text(stringResource(R.string.tips_label, number)) }
        )
        TipButton(R.drawable.ic_up, stringResource(R.string.tips_move_up, number), onMoveUp)
        TipButton(R.drawable.ic_down, stringResource(R.string.tips_move_down, number), onMoveDown)
        TipButton(R.drawable.ic_close, stringResource(R.string.tips_delete, number), onDelete)
    }
}

@Composable
private fun TipButton(icon: Int, label: String, onClick: (() -> Unit)?) {
    IconButton(onClick = onClick ?: {}, enabled = onClick != null) { Icon(painterResource(icon), label) }
}

private fun List<String>.moved(from: Int, to: Int): List<String> = toMutableList().apply { add(to, removeAt(from)) }

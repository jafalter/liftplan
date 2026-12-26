package io.github.jafalter.liftplan.ui.library

import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import io.github.jafalter.liftplan.R
import io.github.jafalter.liftplan.ui.formatNumber

private val WEIGHT = Regex("""\d{1,4}([.,]\d{0,2})?""")
private const val MAX_WEIGHT_KG = 1000.0

/** Reports every valid weight while typing, and null when the field is emptied. */
@Composable
fun OneRepMaxField(weightKg: Double?, onChange: (Double?) -> Unit, modifier: Modifier = Modifier) {
    var text by rememberSaveable { mutableStateOf(weightKg?.let(::formatNumber).orEmpty()) }
    val isValid = text.isEmpty() || parseWeight(text) != null

    OutlinedTextField(
        value = text,
        onValueChange = {
            text = it.trim()
            val weight = parseWeight(text)
            if (weight != null || text.isEmpty()) onChange(weight)
        },
        modifier = modifier,
        label = { Text(stringResource(R.string.exercise_one_rep_max)) },
        suffix = { Text(stringResource(R.string.kg)) },
        supportingText = {
            Text(
                stringResource(if (isValid) R.string.exercise_one_rep_max_hint else R.string.exercise_one_rep_max_error)
            )
        },
        isError = !isValid,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
        singleLine = true
    )
}

private fun parseWeight(text: String): Double? =
    if (WEIGHT.matches(text)) text.replace(',', '.').toDouble().takeIf { it > 0 && it <= MAX_WEIGHT_KG } else null

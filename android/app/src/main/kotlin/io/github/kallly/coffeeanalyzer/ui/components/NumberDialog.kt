package io.github.kallly.coffeeanalyzer.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import io.github.kallly.coffeeanalyzer.core.Criterion
import io.github.kallly.coffeeanalyzer.core.Format
import io.github.kallly.coffeeanalyzer.core.ValueType
import io.github.kallly.coffeeanalyzer.ui.theme.LocalPalette
import kotlin.math.roundToInt

/** Saisie exacte d'un nombre ou d'une durée. « Vider » remet la case à inconnu. */
@Composable
fun NumberDialog(title: String, c: Criterion, value: Double?, timerSeconds: Int?, onSave: (String?) -> Unit, onDismiss: () -> Unit) {
    val duration = c.type == ValueType.DURATION
    val secs = value?.roundToInt()
    var main by remember { mutableStateOf(selected(if (duration) secs?.let { "${it / 60}" } else value?.let(Format::number))) }
    var sec by remember { mutableStateOf(selected(if (duration) secs?.let { "${it % 60}" } else null)) }
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { focus.requestFocus() }

    val blank = main.text.isBlank() && sec.text.isBlank()
    val typed: Double? = when {
        blank -> null
        duration -> (main.text.ifBlank { "0" }.toIntOrNull() to sec.text.ifBlank { "0" }.toIntOrNull()).let { (m, s) -> if (m == null || s == null) null else m * 60.0 + s }
        else -> main.text.replace(',', '.').toDoubleOrNull()
    }
    val ok = blank || (typed != null && typed in c.min..c.max)
    val submit = { if (ok) onSave(typed?.let(Format::raw)) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = LocalPalette.current.card,
        title = { Text(title, style = MaterialTheme.typography.titleLarge) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    NumberInput(main, { main = it }, if (duration) "min" else c.unit, Modifier.weight(1f).then(if (duration) Modifier else Modifier.focusRequester(focus)), !duration, submit)
                    if (duration) NumberInput(sec, { sec = it }, "s", Modifier.weight(1f).focusRequester(focus), false, submit)
                }
                if (!ok) Text(
                    if (duration) "Entre ${Format.duration(c.min.roundToInt())} et ${Format.duration(c.max.roundToInt())}" else "Entre ${Format.number(c.min)} et ${Format.number(c.max)} ${c.unit.orEmpty()}",
                    style = MaterialTheme.typography.bodySmall, color = LocalPalette.current.danger,
                )
                if (timerSeconds != null && timerSeconds > 0) Chip("Chronomètre : ${Format.duration(timerSeconds)}", false, { onSave("$timerSeconds") })
            }
        },
        confirmButton = { QuietButton("Valider", submit) },
        dismissButton = { if (value != null) QuietButton("Vider", { onSave(null) }, danger = true) else QuietButton("Annuler", onDismiss) },
    )
}

private fun selected(s: String?) = TextFieldValue(s.orEmpty(), TextRange(0, s?.length ?: 0))

@Composable
private fun NumberInput(value: TextFieldValue, onChange: (TextFieldValue) -> Unit, unit: String?, modifier: Modifier, decimal: Boolean, onDone: () -> Unit) =
    OutlinedTextField(
        value, { v -> if (v.text.length <= 6 && v.text.all { it.isDigit() || (decimal && it in ",.") }) onChange(v) }, modifier,
        singleLine = true, textStyle = MaterialTheme.typography.headlineMedium, suffix = unit?.let { { Text(it) } },
        keyboardOptions = KeyboardOptions(keyboardType = if (decimal) KeyboardType.Decimal else KeyboardType.Number, imeAction = ImeAction.Done),
        keyboardActions = KeyboardActions(onDone = { onDone() }),
    )

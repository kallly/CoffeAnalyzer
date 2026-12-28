package io.github.kallly.coffeeanalyzer.ui.components

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DateRangePicker
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.rememberDateRangePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import io.github.kallly.coffeeanalyzer.core.Option
import io.github.kallly.coffeeanalyzer.core.Period
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.Locale

private val short = DateTimeFormatter.ofPattern("d MMM yyyy", Locale.FRENCH)

/** Libellé court de la période, avec ses dates si elles sont choisies. */
fun periodText(p: Period): String = if (p.kind != Period.Kind.CUSTOM) p.kind.label else when {
    p.from != null && p.to != null -> "Du ${p.from!!.format(short)} au ${p.to!!.format(short)}"
    p.from != null -> "Depuis le ${p.from!!.format(short)}"
    else -> p.kind.label
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PeriodPicker(period: Period, onChange: (Period) -> Unit) {
    var open by remember { mutableStateOf(false) }
    ChipGroup(Period.Kind.entries.map { Option(it.name, if (it == Period.Kind.CUSTOM) periodText(period.copy(kind = it)) else it.label) }, period.kind.name, { id ->
        when (id) {
            Period.Kind.CUSTOM.name -> open = true
            null -> if (period.kind == Period.Kind.CUSTOM) open = true else onChange(Period())
            else -> onChange(Period(Period.Kind.valueOf(id)))
        }
    })
    if (open) {
        fun millis(d: LocalDate?) = d?.atStartOfDay(ZoneOffset.UTC)?.toInstant()?.toEpochMilli()
        fun date(ms: Long?) = ms?.let { Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate() }
        val state = rememberDateRangePickerState(millis(period.from), millis(period.to))
        DatePickerDialog(
            { open = false },
            confirmButton = { QuietButton("Valider", { open = false; date(state.selectedStartDateMillis)?.let { onChange(Period(Period.Kind.CUSTOM, it, date(state.selectedEndDateMillis) ?: it)) } }) },
            dismissButton = { QuietButton("Annuler", { open = false }) },
        ) { DateRangePicker(state, Modifier.weight(1f), title = { Text("Du premier au dernier jour", Modifier.padding(start = 24.dp, top = 16.dp), style = MaterialTheme.typography.titleSmall) }, showModeToggle = false) }
    }
}

/** Feuille avec la seule période. */
@Composable
fun PeriodPanel(period: Period, onChange: (Period) -> Unit, onClose: () -> Unit, extra: @Composable () -> Unit = {}) = Column(Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).padding(bottom = 20.dp)) {
    Text("Filtrer", style = MaterialTheme.typography.headlineSmall)
    Text("Période", Modifier.padding(top = 14.dp, bottom = 6.dp), style = MaterialTheme.typography.titleSmall)
    PeriodPicker(period, onChange)
    extra()
    PrimaryButton("Voir", onClose, Modifier.fillMaxWidth().padding(top = 20.dp))
}

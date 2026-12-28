package io.github.kallly.coffeeanalyzer.ui.timer

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import io.github.kallly.coffeeanalyzer.core.FormField
import io.github.kallly.coffeeanalyzer.core.Format
import io.github.kallly.coffeeanalyzer.data.TimerState
import io.github.kallly.coffeeanalyzer.ui.components.AppIcon
import io.github.kallly.coffeeanalyzer.ui.components.Chip
import io.github.kallly.coffeeanalyzer.ui.components.Hint
import io.github.kallly.coffeeanalyzer.ui.components.Icons
import io.github.kallly.coffeeanalyzer.ui.components.PrimaryButton
import io.github.kallly.coffeeanalyzer.ui.components.QuietButton
import io.github.kallly.coffeeanalyzer.ui.components.RoundButton
import io.github.kallly.coffeeanalyzer.ui.theme.LocalPalette
import kotlinx.coroutines.delay
import kotlin.math.roundToInt

class TimerActions(val toggle: () -> Unit = {}, val lap: () -> Unit = {}, val reset: () -> Unit = {})

@Composable
fun rememberElapsed(state: TimerState): Long {
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(state) {
        now = System.currentTimeMillis()
        while (state.running) { delay(100); now = System.currentTimeMillis() }
    }
    return state.elapsed(now)
}

fun clock(ms: Long): String = "%d:%02d".format(ms / 60000, ms / 1000 % 60)

/** Icône dans la barre du haut ; devient une pastille avec le temps quand il tourne. */
@Composable
fun TimerButton(state: TimerState, onClick: () -> Unit) {
    if (state.isEmpty) return RoundButton(Icons.Timer, "Chronomètre", onClick)
    val p = LocalPalette.current
    val elapsed = rememberElapsed(state)
    Row(
        Modifier.clip(RoundedCornerShape(24.dp)).background(if (state.running) p.accent else p.chip).clickable(onClickLabel = "Ouvrir le chronomètre", onClick = onClick)
            .heightIn(min = 48.dp).padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        val ink = if (state.running) p.onAccent else p.ink
        AppIcon(Icons.Timer, null, size = 18.dp, tint = ink)
        Text(clock(elapsed), style = MaterialTheme.typography.titleSmall, color = ink)
    }
}

/** `targets` = durées du café en cours où le temps peut être reporté. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TimerPanel(state: TimerState, actions: TimerActions, targets: List<FormField>, onReport: (FormField, Int) -> Unit) {
    val p = LocalPalette.current
    val elapsed = rememberElapsed(state)
    var picked by remember(state.laps.size) { mutableStateOf<Int?>(null) }
    var reported by remember { mutableStateOf<String?>(null) }
    Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).padding(bottom = 20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Row(verticalAlignment = Alignment.Bottom) {
            Text(clock(elapsed), style = MaterialTheme.typography.displayLarge)
            Text(",%d".format(elapsed / 100 % 10), Modifier.padding(bottom = 8.dp), style = MaterialTheme.typography.headlineSmall, color = p.muted)
        }
        Row(Modifier.padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
            QuietButton("Remettre à zéro", { actions.reset(); reported = null })
            PrimaryButton(if (state.running) "Pause" else if (state.isEmpty) "Démarrer" else "Reprendre", actions.toggle)
            if (state.running) QuietButton("Tour", actions.lap)
        }
        if (state.laps.isNotEmpty()) {
            Hint("Tours, touche un temps pour le reporter", Modifier.fillMaxWidth().padding(top = 16.dp, bottom = 6.dp))
            FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                state.laps.forEachIndexed { i, lap -> Chip("${i + 1}.  ${clock(lap)}", picked == i, { picked = if (picked == i) null else i }) }
            }
        }
        if (!state.isEmpty && targets.isNotEmpty()) {
            val seconds = ((picked?.let { state.laps.getOrNull(it) } ?: elapsed) / 1000.0).roundToInt()
            Text("Reporter ${Format.duration(seconds)} dans", Modifier.fillMaxWidth().padding(top = 16.dp, bottom = 6.dp), style = MaterialTheme.typography.titleSmall)
            FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                targets.forEach { f -> Chip(f.label, false, { onReport(f, seconds); reported = "${f.label} : ${Format.duration(seconds)}" }) }
            }
        }
        reported?.let { Text(it, Modifier.fillMaxWidth().padding(top = 10.dp), style = MaterialTheme.typography.labelLarge, color = p.carried) }
    }
}

package io.github.kallly.coffeeanalyzer.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import io.github.kallly.coffeeanalyzer.core.Derived
import io.github.kallly.coffeeanalyzer.core.Format
import io.github.kallly.coffeeanalyzer.core.MachineType
import io.github.kallly.coffeeanalyzer.core.Values
import io.github.kallly.coffeeanalyzer.ui.theme.LocalPalette
import io.github.kallly.coffeeanalyzer.ui.theme.Radius
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

private const val START = 135f
private const val SWEEP = 270f

/** Petit cadran : une portion par repère, celle du café en couleur, un point à l'endroit exact. */
@Composable
fun RatioGauge(zones: Int, mark: Derived.RatioMark?, modifier: Modifier = Modifier) {
    val p = LocalPalette.current
    // Le texte voisin dit déjà le ratio et son nom.
    Box(modifier.size(64.dp).clearAndSetSemantics {}, contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize().padding(4.dp)) {
            val w = 6.dp.toPx()
            val gap = 16f
            val part = (SWEEP - gap * (zones - 1)) / zones
            val at = Offset(w / 2, w / 2)
            val area = Size(size.width - w, size.height - w)
            repeat(zones) { i -> drawArc(if (i == mark?.zone) p.accent else p.line, START + i * (part + gap), part, false, at, area, style = Stroke(w, cap = StrokeCap.Round)) }
            if (mark != null) {
                val i = (mark.position * zones).toInt().coerceIn(0, zones - 1)
                val a = Math.toRadians((START + i * (part + gap) + part * (mark.position * zones - i)))
                val c = center + Offset(cos(a).toFloat(), sin(a).toFloat()) * (area.width / 2)
                drawCircle(p.card, w * .95f, c); drawCircle(p.ink, w * .65f, c)
            }
        }
        Text(mark?.let { Format.number(it.value) } ?: "?", style = MaterialTheme.typography.titleSmall, color = if (mark == null) p.muted else p.ink, maxLines = 1)
    }
}

/** Repères de la cafetière, avec les grammes correspondant à la dose du moment. */
@Composable
fun RatioPanel(type: MachineType, values: Values) {
    val p = LocalPalette.current
    val mark = Derived.ratioMark(type, values)
    val dose = values["dose"]?.number?.takeIf { it > 0 }
    val per = if (type.ratioWater == "yield") "en tasse" else "d'eau"
    Column(Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).padding(bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Quel ratio ?", style = MaterialTheme.typography.headlineSmall)
        Hint(if (mark == null) "Combien de grammes $per pour 1 g de café." else "Ton café : 1 g pour ${Format.number(mark.value)} g $per.")
        BoxWithConstraints(Modifier.fillMaxWidth().height(32.dp).clearAndSetSemantics {}, contentAlignment = Alignment.CenterStart) {
            Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                type.ratios.indices.forEach { i -> Box(Modifier.weight(1f).height(10.dp).clip(RoundedCornerShape(3.dp)).background(if (i == mark?.zone) p.accent else p.line)) }
            }
            if (mark != null) Box(Modifier.offset(x = (maxWidth - 6.dp) * mark.position.toFloat()).width(6.dp).height(24.dp).clip(RoundedCornerShape(3.dp)).background(p.ink))
        }
        type.ratios.forEachIndexed { i, z ->
            val on = i == mark?.zone
            Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(Radius.tile)).background(if (on) p.chip else p.card).padding(horizontal = 14.dp, vertical = 12.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(z.label, style = MaterialTheme.typography.titleMedium, color = if (on) p.accent else p.ink)
                    if (on) AppIcon(Icons.Check, "Ton café", size = 18.dp, tint = p.accent)
                    Text("1 pour ${Format.number(z.min)} à ${Format.number(z.max)}", Modifier.weight(1f), style = MaterialTheme.typography.titleSmall, textAlign = TextAlign.End)
                }
                Hint(z.help, Modifier.padding(top = 2.dp))
                if (dose != null) Text("Avec ${Format.number(dose)} g de café : ${(z.min * dose).roundToInt()} à ${(z.max * dose).roundToInt()} g $per", Modifier.padding(top = 4.dp), style = MaterialTheme.typography.bodyMedium)
            }
        }
        Hint("Des repères courants, pas des règles : garde ce qui te plaît.")
    }
}

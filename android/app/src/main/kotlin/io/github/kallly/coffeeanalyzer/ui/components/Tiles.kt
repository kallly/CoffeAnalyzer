package io.github.kallly.coffeeanalyzer.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.kallly.coffeeanalyzer.core.Criterion
import io.github.kallly.coffeeanalyzer.core.Entry
import io.github.kallly.coffeeanalyzer.core.FormField
import io.github.kallly.coffeeanalyzer.core.Format
import io.github.kallly.coffeeanalyzer.core.Grinder
import io.github.kallly.coffeeanalyzer.core.Origin
import io.github.kallly.coffeeanalyzer.core.Selection
import io.github.kallly.coffeeanalyzer.core.Taste
import io.github.kallly.coffeeanalyzer.core.ValueType
import io.github.kallly.coffeeanalyzer.ui.theme.LocalPalette
import io.github.kallly.coffeeanalyzer.ui.theme.Radius
import kotlin.math.roundToInt

/** Ce dont les cases ont besoin, en plus de leur valeur. */
data class TileContext(
    val format: Format,
    val taste: Taste,
    val grinder: Grinder = Grinder.TERMS,
    val heatMax: Int = 9,
    /** Valeurs du café précédent, montrées en gris pour les mesures. */
    val previous: Map<String, Entry> = emptyMap(),
    val varied: Set<String> = emptySet(),
    /** Temps du chronomètre, proposé dans la saisie d'une durée. */
    val timerSeconds: () -> Int? = { null },
)

private fun stateOf(e: Entry?, varied: Boolean) = when {
    e == null -> ValueState.EMPTY
    varied -> ValueState.VARIED
    e.origin == Origin.CARRIED -> ValueState.CARRIED
    else -> ValueState.SET
}

/** Range les cases sur deux colonnes ; une case large occupe toute la ligne sans laisser de trou au-dessus. */
@Composable
fun TileGrid(fields: List<FormField>, values: Map<String, Entry>, ctx: TileContext, onChange: (String, String?) -> Unit, modifier: Modifier = Modifier) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(TileGap)) {
        packTiles(fields) { isWide(it) }.forEach { row ->
            // Hauteur intrinsèque seulement à deux : elle coupe les pastilles qui passent à la ligne.
            Row(if (row.size > 1) Modifier.height(IntrinsicSize.Min) else Modifier, horizontalArrangement = Arrangement.spacedBy(TileGap)) {
                row.forEach { f -> FieldTile(f, values[f.id], ctx, { onChange(f.id, it) }, Modifier.weight(1f).then(if (row.size > 1) Modifier.fillMaxHeight() else Modifier)) }
            }
        }
    }
}

private fun isWide(f: FormField) = f.criterion.wide || f.criterion.type.let {
    it == ValueType.SCALE || it == ValueType.TEXT || it == ValueType.RATING || (it == ValueType.CHOICE && f.choices.sumOf { o -> o.label.length + 4 } > 19)
}

internal fun <T> packTiles(items: List<T>, wide: (T) -> Boolean): List<List<T>> {
    val rows = mutableListOf<MutableList<T>>()
    var open: MutableList<T>? = null
    for (item in items) when {
        wide(item) -> rows += mutableListOf(item)
        open != null -> { open.add(item); open = null }
        else -> open = mutableListOf(item).also { rows += it }
    }
    return rows
}

@Composable
fun FieldTile(f: FormField, entry: Entry?, ctx: TileContext, onChange: (String?) -> Unit, modifier: Modifier = Modifier) {
    val c = f.criterion
    val state = stateOf(entry, f.id in ctx.varied)
    val last = ctx.previous[f.id]?.takeIf { entry == null }?.let { ctx.format.value(c, it.value, ctx.grinder) }
    val stepper = c.type == ValueType.NUMBER || c.type == ValueType.DURATION
    TileFrame(f.label, state, modifier, help = c.help, last = last.takeIf { !stepper }) {
        when (c.type) {
            ValueType.NUMBER, ValueType.DURATION -> StepperBody(f, entry, state, ctx, last, onChange)
            ValueType.GRIND -> GrindBody(entry, state, ctx, f.spec.start, onChange)
            ValueType.HEAT -> HeatBody(entry, state, ctx.heatMax, onChange)
            ValueType.CHOICE, ValueType.BOOL -> ChipGroup(f.choices, entry?.value, onChange, state = state)
            ValueType.SCALE -> LevelRow(c, entry?.value, onChange, state)
            else -> Unit // arômes, défauts, note : composants dédiés de l'écran « En tasse »
        }
    }
}

@Composable
fun TileFrame(label: String, state: ValueState, modifier: Modifier = Modifier, help: String? = null, last: String? = null, content: @Composable ColumnScope.() -> Unit) {
    val p = LocalPalette.current
    val shape = RoundedCornerShape(Radius.tile)
    var showHelp by remember { mutableStateOf(false) }
    Column(
        modifier.clip(shape)
            .background(when (state) { ValueState.EMPTY -> p.background; ValueState.CARRIED -> p.carriedCard; else -> p.card })
            .then(if (state == ValueState.EMPTY) Modifier.dashedBorder(p.muted.copy(alpha = .55f), Radius.tile) else Modifier)
            .padding(12.dp)
            .semantics { stateDescription = when (state) { ValueState.EMPTY -> "Vide"; ValueState.CARRIED -> "Repris du café précédent"; ValueState.VARIED -> "Variation à tester"; ValueState.SET -> "Renseigné" } },
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
            Text(
                label, Modifier.weight(1f, fill = false).then(if (help != null) Modifier.clickable { showHelp = !showHelp } else Modifier),
                style = MaterialTheme.typography.labelMedium, color = p.muted,
            )
            if (state == ValueState.CARRIED) AppIcon(Icons.Carried, null, size = 14.dp, tint = p.carried)
            if (state == ValueState.VARIED) Text("Variation", Modifier.clip(RoundedCornerShape(6.dp)).background(p.accent).padding(horizontal = 6.dp, vertical = 1.dp), style = MaterialTheme.typography.labelSmall, color = p.onAccent)
            if (help != null) Text("?", Modifier.clearAndSetSemantics {}, style = MaterialTheme.typography.labelSmall, color = p.accent)
        }
        if (last != null) Hint("Dernier : $last")
        if (showHelp && help != null) Hint(help, Modifier.padding(top = 2.dp))
        Spacer(Modifier.height(7.dp))
        Spacer(Modifier.weight(1f)) // aligne les boutons de deux cases voisines
        content()
    }
}

@Composable
private fun SquareStep(plus: Boolean, label: String, state: ValueState, onClick: () -> Unit) {
    val p = LocalPalette.current
    Box(
        Modifier.size(44.dp).clip(RoundedCornerShape(Radius.chip)).background(if (state == ValueState.CARRIED) p.card else p.chip)
            .clickable(role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) { AppIcon(if (plus) Icons.Plus else Icons.Minus, "${if (plus) "Augmenter" else "Diminuer"} : $label", size = 20.dp) }
}

@Composable
private fun StepperRow(text: String?, unit: String?, label: String, state: ValueState, big: Boolean, last: String? = null, onStep: (Int) -> Unit, onOpen: () -> Unit) {
    val p = LocalPalette.current
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        SquareStep(false, label, state) { onStep(-1) }
        Box(
            Modifier.weight(1f).heightIn(min = 44.dp).clip(RoundedCornerShape(10.dp)).clickable(onClickLabel = "Saisir $label", onClick = onOpen)
                .semantics { contentDescription = if (text == null) "$label, vide" + (last?.let { ", dernier : $it" } ?: "") else listOfNotNull("$label, $text", unit).joinToString(" ") },
            contentAlignment = Alignment.Center,
        ) {
            val size = when { big -> 34.sp; (text?.length ?: 0) > 4 -> 19.sp; else -> 26.sp }
            if (text == null && last != null) Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text("dernier", style = MaterialTheme.typography.labelSmall, color = p.muted)
                Text(last, style = MaterialTheme.typography.labelMedium, color = p.muted, maxLines = 1)
            } else Text(
                buildAnnotatedString {
                    append(text ?: "–")
                    if (text != null && unit != null) withStyle(SpanStyle(fontSize = 14.sp)) { append(" $unit") }
                },
                style = MaterialTheme.typography.headlineMedium.copy(fontSize = size), maxLines = 1,
                color = when (state) { ValueState.CARRIED -> p.carried; ValueState.EMPTY -> p.muted; ValueState.VARIED -> p.accent; ValueState.SET -> p.ink },
            )
        }
        SquareStep(true, label, state) { onStep(1) }
    }
}

@Composable
private fun StepperBody(f: FormField, entry: Entry?, state: ValueState, ctx: TileContext, last: String?, onChange: (String?) -> Unit) {
    val c = f.criterion
    var open by remember { mutableStateOf(false) }
    val now = entry?.number
    val base = ctx.previous[f.id]?.number ?: f.spec.start ?: c.start
    val isDuration = c.type == ValueType.DURATION
    StepperRow(
        text = now?.let { if (isDuration) Format.duration(it.roundToInt()) else Format.number(it) },
        unit = c.unit, label = f.label, state = state, big = false, last = last,
        // Premier appui sur une case vide : part du repère, que la personne ajuste ensuite.
        onStep = { d -> onChange(Format.raw(if (now == null) base else (now + d * c.step).coerceIn(c.min, c.max))) },
        onOpen = { open = true },
    )
    if (open) NumberDialog(f.label, c, now, if (isDuration) remember { ctx.timerSeconds() } else null, { onChange(it); open = false }) { open = false }
}

@Composable
private fun GrindBody(entry: Entry?, state: ValueState, ctx: TileContext, start: Double?, onChange: (String?) -> Unit) {
    val g = ctx.grinder
    val now = entry?.number
    var open by remember { mutableStateOf(false) }
    val step = if (g.numeric) g.step else 1.0
    val lo = if (g.numeric) g.min else 0.0
    val hi = if (g.numeric) g.max else Grinder.ZONES - 1.0
    if (g.numeric) {
        StepperRow(
            now?.let(Format::number), null, "Mouture", state, big = true,
            onStep = { d -> onChange(Format.raw(if (now == null) ctx.previous["grind"]?.number ?: g.fromPosition(start ?: .5) else (now + d * step).coerceIn(lo, hi))) },
            onOpen = { open = true },
        )
    }
    GrindScale(now?.let(g::position), now?.let(g::zone), ctx.format, state) { pos -> onChange(Format.raw(g.fromPosition(pos))) }
    if (open) {
        val c = Criterion("grind", "Mouture", io.github.kallly.coffeeanalyzer.core.Role.SETTING, ValueType.NUMBER, min = lo, max = hi, step = step)
        NumberDialog("Mouture, de ${Format.number(lo)} à ${Format.number(hi)}", c, now, null, { onChange(it); open = false }) { open = false }
    }
}

/** Échelle fine → grossière en 7 termes ; on peut la toucher ou la faire glisser. */
@Composable
fun GrindScale(position: Double?, zone: Int?, format: Format, state: ValueState, onPick: ((Double) -> Unit)? = null) {
    val p = LocalPalette.current
    val pick by rememberUpdatedState(onPick)
    val color = if (state == ValueState.CARRIED) p.carried else p.accent
    Column(Modifier.padding(top = 4.dp)) {
        BoxWithConstraints(
            Modifier.fillMaxWidth().height(36.dp)
                .pointerInput(Unit) { detectTapGestures { pick?.invoke((it.x / size.width).toDouble().coerceIn(0.0, .9999)) } }
                .pointerInput(Unit) { detectHorizontalDragGestures { ch, _ -> pick?.invoke((ch.position.x / size.width).toDouble().coerceIn(0.0, .9999)) } }
                .semantics { contentDescription = "Échelle de mouture, " + (zone?.let(format::grindTerm) ?: "vide") },
            contentAlignment = Alignment.CenterStart,
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                repeat(Grinder.ZONES) { i -> Box(Modifier.weight(1f).height(10.dp).clip(RoundedCornerShape(3.dp)).background(if (i == zone) color else p.line)) }
            }
            if (position != null) Box(
                Modifier.offset(x = (maxWidth - 6.dp) * position.toFloat()).width(6.dp).height(24.dp).clip(RoundedCornerShape(3.dp)).background(p.ink),
            )
        }
        val middle = zone != null && zone != 0 && zone != Grinder.ZONES - 1
        Box(Modifier.fillMaxWidth()) {
            // En grande police, seul le terme choisi tient sur la ligne.
            if (!middle || LocalDensity.current.fontScale < 1.2f) {
                Hint(format.grindTerm(0), Modifier.align(Alignment.CenterStart).clearAndSetSemantics {})
                Hint(format.grindTerm(Grinder.ZONES - 1), Modifier.align(Alignment.CenterEnd).clearAndSetSemantics {})
            }
            if (middle) Text(
                format.grindTerm(zone!!), Modifier.align(Alignment.Center), style = MaterialTheme.typography.labelMedium, color = if (state == ValueState.CARRIED) p.carried else p.ink,
            )
        }
    }
}

@Composable
private fun HeatBody(entry: Entry?, state: ValueState, max: Int, onChange: (String?) -> Unit) {
    val p = LocalPalette.current
    val now = entry?.number?.roundToInt()
    Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
        (1..max).forEach { i ->
            val on = now != null && i <= now
            Box(
                Modifier.weight(1f).height(44.dp).clip(RoundedCornerShape(8.dp))
                    .background(when { on && state == ValueState.CARRIED -> p.carried; on -> p.accent; state == ValueState.CARRIED -> p.card; else -> p.chip })
                    .selectable(i == now, role = Role.RadioButton) { onChange(if (i == now) null else "$i") }
                    .semantics { contentDescription = "Puissance $i sur $max" },
                contentAlignment = Alignment.Center,
            ) {
                if (max <= 10 || i == now) Text(
                    "$i", Modifier.clearAndSetSemantics {}, style = MaterialTheme.typography.labelMedium,
                    color = when { on && state == ValueState.CARRIED -> p.carriedCard; on -> p.onAccent; else -> p.muted },
                )
            }
        }
    }
}

/** Intensité de 0 à 5, en un appui. */
@Composable
fun LevelRow(c: Criterion, value: String?, onChange: (String?) -> Unit, state: ValueState = ValueState.SET, showLabel: Boolean = false) {
    val p = LocalPalette.current
    val now = value?.toDoubleOrNull()?.roundToInt()
    val lo = c.min.roundToInt(); val hi = c.max.roundToInt()
    Row(verticalAlignment = Alignment.CenterVertically) {
        if (showLabel) Column(Modifier.width(118.dp)) {
            Text(c.shortLabel, style = MaterialTheme.typography.titleSmall)
            Hint(when (now) { null -> "Non noté"; lo -> c.lowLabel ?: "$now"; hi -> c.highLabel ?: "$now"; else -> "$now sur $hi" })
        }
        Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(3.dp)) {
            (lo..hi).forEach { i ->
                val on = now != null && i <= now
                Box(
                    Modifier.weight(1f).height(44.dp).clip(RoundedCornerShape(9.dp))
                        .background(when { on && i == now -> p.accent; on -> p.accent.copy(alpha = .45f); else -> p.chip })
                        .selectable(i == now, role = Role.RadioButton) { onChange(if (i == now) null else "$i") }
                        .semantics { contentDescription = "${c.label}, $i sur $hi" },
                    contentAlignment = Alignment.Center,
                ) { Text("$i", Modifier.clearAndSetSemantics {}, style = MaterialTheme.typography.labelMedium, color = when { i == now -> p.onAccent; on -> p.ink; else -> p.muted }) }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AromaPicker(raw: String?, taste: Taste, onChange: (String?) -> Unit, allowNone: Boolean = true) {
    val sel = Selection.parse(raw)
    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        taste.aromas.forEach { f -> Chip(f.label, f.id in sel, { onChange(Selection.toggleFamily(raw, f.id)) }, multi = true) }
        if (allowNone) Chip("Aucun arôme net", raw == Selection.NONE, { onChange(Selection.toggleNone(raw)) }, multi = true)
    }
    taste.aromas.filter { it.id in sel }.forEach { f ->
        Column(Modifier.fillMaxWidth().padding(top = 10.dp).clip(RoundedCornerShape(Radius.chip)).background(LocalPalette.current.background).padding(10.dp)) {
            Text("${f.label}, plus précisément ?", style = MaterialTheme.typography.labelMedium)
            Hint("Facultatif", Modifier.padding(bottom = 6.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                f.details.forEach { d -> Chip(d.label, "${f.id}.${d.id}" in sel, { onChange(Selection.toggleDetail(raw, f.id, d.id)) }, multi = true) }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DefectPicker(raw: String?, taste: Taste, onChange: (String?) -> Unit) {
    val p = LocalPalette.current
    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Chip("Aucun défaut", raw == Selection.NONE, { onChange(Selection.toggleNone(raw)) }, multi = true)
        taste.defects.forEach { d ->
            val level = Selection.defectLevel(raw, d.id)
            Chip(
                when (level) { 1 -> "${d.label}, léger"; 2 -> "${d.label}, marqué"; else -> d.label }, level > 0, { onChange(Selection.cycleDefect(raw, d.id)) }, multi = true,
                prefix = if (level > 0) ({
                    Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) { repeat(level) { Box(Modifier.size(7.dp).clip(RoundedCornerShape(4.dp)).background(p.onAccent)) } }
                }) else null,
            )
        }
    }
}

/** Note de 0 à 10 par demi-points. Tant qu'elle est vide, aucun curseur n'est affiché. */
@Composable
fun RatingPicker(value: String?, onChange: (String?) -> Unit) {
    val p = LocalPalette.current
    val now = value?.toDoubleOrNull()
    val change by rememberUpdatedState(onChange)
    fun at(x: Float, w: Int) = Format.raw(((x / w).coerceIn(0f, 1f) * 20).roundToInt() / 2.0)
    Column {
        Row(verticalAlignment = Alignment.CenterVertically) {
            SquareStep(false, "note", ValueState.SET) { onChange(Format.raw(((now ?: 5.5) - .5).coerceIn(0.0, 10.0))) }
            Text(
                buildAnnotatedString {
                    append(now?.let(Format::number) ?: "–")
                    withStyle(SpanStyle(fontSize = 18.sp, color = p.muted)) { append(" /10") }
                },
                Modifier.weight(1f), style = MaterialTheme.typography.displayMedium, textAlign = TextAlign.Center, color = if (now == null) p.muted else p.ink,
            )
            SquareStep(true, "note", ValueState.SET) { onChange(Format.raw(((now ?: 4.5) + .5).coerceIn(0.0, 10.0))) }
        }
        BoxWithConstraints(
            Modifier.fillMaxWidth().padding(top = 6.dp).height(44.dp)
                .pointerInput(Unit) { detectTapGestures { change(at(it.x, size.width)) } }
                .pointerInput(Unit) { detectHorizontalDragGestures { ch, _ -> change(at(ch.position.x, size.width)) } }
                .semantics { contentDescription = "Curseur de note" },
            contentAlignment = Alignment.CenterStart,
        ) {
            Box(Modifier.fillMaxWidth().height(12.dp).clip(RoundedCornerShape(6.dp)).background(p.line))
            if (now != null) {
                val w = maxWidth
                Box(Modifier.width(w * (now / 10).toFloat()).height(12.dp).clip(RoundedCornerShape(6.dp)).background(p.accent))
                Box(Modifier.offset(x = (w - 28.dp) * (now / 10).toFloat()).size(28.dp).clip(RoundedCornerShape(14.dp)).background(p.card).padding(4.dp).clip(RoundedCornerShape(10.dp)).background(p.accent))
            }
        }
        if (now == null) Hint("Touche la barre pour noter")
    }
}

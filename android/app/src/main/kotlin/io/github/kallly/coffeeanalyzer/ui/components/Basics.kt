package io.github.kallly.coffeeanalyzer.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.kallly.coffeeanalyzer.core.Option
import io.github.kallly.coffeeanalyzer.ui.theme.LocalPalette
import io.github.kallly.coffeeanalyzer.ui.theme.Radius

val ScreenPadding = 16.dp
val TileGap = 8.dp

@Composable
fun TopBar(title: String, onBack: (() -> Unit)? = null, subtitle: String? = null, actions: @Composable RowScope.() -> Unit = {}) {
    Row(
        Modifier.fillMaxWidth().statusBarsPadding().padding(start = if (onBack != null) 4.dp else ScreenPadding, end = 12.dp, top = 6.dp, bottom = 6.dp)
            .heightIn(min = 56.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (onBack != null) RoundButton(Icons.Back, "Retour", onBack, filled = false)
        Column(Modifier.weight(1f).padding(horizontal = 4.dp)) {
            Text(title, style = MaterialTheme.typography.headlineMedium, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.semantics { heading() })
            if (subtitle != null) Text(subtitle, style = MaterialTheme.typography.bodySmall, color = LocalPalette.current.muted, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically, content = actions)
    }
}

/** Bas d'écran fixe avec l'action principale. */
@Composable
fun BottomBar(content: @Composable RowScope.() -> Unit) = Column(Modifier.background(LocalPalette.current.background)) {
    HorizontalDivider(color = LocalPalette.current.line)
    Row(
        Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = ScreenPadding, vertical = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically, content = content,
    )
}

@Composable
fun RoundButton(icon: ImageVector, description: String, onClick: () -> Unit, modifier: Modifier = Modifier, filled: Boolean = true, size: Dp = 48.dp, container: Color = LocalPalette.current.chip) =
    Box(
        modifier.size(size).clip(CircleShape).then(if (filled) Modifier.background(container) else Modifier).clickable(role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) { AppIcon(icon, description) }

@Composable
fun PrimaryButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true) =
    Button(onClick, modifier.height(54.dp), enabled, shape = RoundedCornerShape(Radius.button), contentPadding = PaddingValues(horizontal = 24.dp)) {
        Text(text, style = MaterialTheme.typography.titleSmall.copy(fontSize = MaterialTheme.typography.bodyLarge.fontSize), maxLines = 1)
    }

/** Deuxième action d'un panneau : visible, sans disputer la place à la première. */
@Composable
fun SecondaryButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, icon: ImageVector? = null) {
    val p = LocalPalette.current
    Button(onClick, modifier.heightIn(min = 54.dp), shape = RoundedCornerShape(Radius.button), colors = ButtonDefaults.buttonColors(p.chip, p.ink), contentPadding = PaddingValues(horizontal = 24.dp)) {
        if (icon != null) AppIcon(icon, null, Modifier.padding(end = 8.dp), 20.dp, p.accent)
        Text(text, style = MaterialTheme.typography.titleSmall.copy(fontSize = MaterialTheme.typography.bodyLarge.fontSize))
    }
}

@Composable
fun QuietButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, icon: ImageVector? = null, danger: Boolean = false) {
    val tint = if (danger) LocalPalette.current.danger else LocalPalette.current.accent
    TextButton(onClick, modifier.heightIn(min = 48.dp), contentPadding = PaddingValues(horizontal = 12.dp)) {
        if (icon != null) { AppIcon(icon, null, Modifier.padding(end = 6.dp), 18.dp, tint) }
        Text(text, style = MaterialTheme.typography.labelLarge, color = tint)
    }
}

@Composable
fun SectionTitle(text: String, modifier: Modifier = Modifier, trailing: @Composable () -> Unit = {}) =
    Row(modifier.fillMaxWidth().padding(top = 14.dp, bottom = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(text, Modifier.weight(1f).semantics { heading() }, style = MaterialTheme.typography.titleLarge)
        trailing()
    }

@Composable
fun Hint(text: String, modifier: Modifier = Modifier) = Text(text, modifier, style = MaterialTheme.typography.bodySmall, color = LocalPalette.current.muted)

@Composable
fun CardBox(modifier: Modifier = Modifier, onClick: (() -> Unit)? = null, padding: Dp = 14.dp, color: Color = LocalPalette.current.card, content: @Composable ColumnScope.() -> Unit) {
    val shape = RoundedCornerShape(Radius.tile)
    val inner: @Composable () -> Unit = { Column(Modifier.padding(padding), content = content) }
    if (onClick != null) Surface(onClick, modifier, shape = shape, color = color, contentColor = LocalPalette.current.ink) { inner() }
    else Surface(modifier, shape = shape, color = color, contentColor = LocalPalette.current.ink) { inner() }
}

/** Ligne de menu : libellé, détail, flèche. */
@Composable
fun MenuRow(title: String, detail: String? = null, onClick: () -> Unit, leading: @Composable (() -> Unit)? = null, trailing: @Composable () -> Unit = { AppIcon(Icons.Next, null, tint = LocalPalette.current.muted) }) =
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).clickable(onClick = onClick).heightIn(min = 56.dp).padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        leading?.invoke()
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall)
            if (!detail.isNullOrBlank()) Hint(detail)
        }
        trailing()
    }

enum class ValueState { EMPTY, CARRIED, SET, VARIED }

fun Modifier.dashedBorder(color: Color, radius: Dp) = drawBehind {
    drawRoundRect(color, cornerRadius = CornerRadius(radius.toPx()), style = Stroke(1.5.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(5.dp.toPx(), 4.dp.toPx()))))
}

@Composable
fun Chip(text: String, selected: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier, state: ValueState = ValueState.SET, multi: Boolean = false, prefix: @Composable (() -> Unit)? = null) {
    val p = LocalPalette.current
    val shape = RoundedCornerShape(Radius.chip)
    val carried = selected && state == ValueState.CARRIED
    val bg = when { carried -> p.card; selected -> p.accent; state == ValueState.CARRIED -> p.card.copy(alpha = .55f); else -> p.chip }
    Box(
        modifier.clip(shape).background(bg)
            .then(if (carried) Modifier.border(BorderStroke(2.dp, p.carried), shape) else Modifier)
            .selectable(selected, role = if (multi) Role.Checkbox else Role.RadioButton, onClick = onClick)
            .defaultMinSize(minWidth = 48.dp, minHeight = 44.dp).padding(horizontal = 12.dp),
        contentAlignment = Alignment.Center,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            prefix?.invoke()
            Text(text, style = MaterialTheme.typography.labelMedium, color = when { carried -> p.carried; selected -> p.onAccent; else -> p.ink })
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ChipGroup(options: List<Option>, selected: String?, onSelect: (String?) -> Unit, modifier: Modifier = Modifier, state: ValueState = ValueState.SET) =
    FlowRow(modifier, horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        options.forEach { o -> Chip(o.label, o.id == selected, { onSelect(if (o.id == selected) null else o.id) }, state = state) }
    }

@Composable
fun AppTextField(value: String, onChange: (String) -> Unit, label: String, modifier: Modifier = Modifier, singleLine: Boolean = true, placeholder: String? = null, minLines: Int = 1, keyboard: KeyboardType = KeyboardType.Unspecified, hidden: Boolean = false, trailing: @Composable (() -> Unit)? = null) {
    val p = LocalPalette.current
    OutlinedTextField(
        value, onChange, modifier.fillMaxWidth(), label = { Text(label) }, singleLine = singleLine, minLines = minLines, trailingIcon = trailing,
        keyboardOptions = if (keyboard == KeyboardType.Unspecified) KeyboardOptions.Default else KeyboardOptions(KeyboardCapitalization.None, false, keyboard),
        visualTransformation = if (hidden) PasswordVisualTransformation() else VisualTransformation.None,
        placeholder = placeholder?.let { { Text(it, color = p.muted) } },
        textStyle = MaterialTheme.typography.bodyLarge, shape = RoundedCornerShape(Radius.chip),
        colors = OutlinedTextFieldDefaults.colors(
            focusedContainerColor = p.card, unfocusedContainerColor = p.card, unfocusedBorderColor = p.line, focusedBorderColor = p.accent,
            unfocusedLabelColor = p.muted, focusedLabelColor = p.accent,
        ),
    )
}

@Composable
fun VSpace(h: Dp) = Spacer(Modifier.height(h))

package io.github.kallly.coffeeanalyzer.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import io.github.kallly.coffeeanalyzer.core.Tips
import io.github.kallly.coffeeanalyzer.ui.theme.LocalPalette

@Composable
fun TipsText(markdown: String, modifier: Modifier = Modifier) {
    val p = LocalPalette.current
    val blocks = remember(markdown) { Tips.parse(markdown) }
    Column(modifier, verticalArrangement = Arrangement.spacedBy(7.dp)) {
        blocks.forEach { b ->
            val text = buildAnnotatedString { b.spans.forEach { s -> if (s.bold) withStyle(SpanStyle(fontWeight = FontWeight.Bold)) { append(s.text) } else append(s.text) } }
            when (b.kind) {
                Tips.Kind.TITLE -> Text(text, Modifier.padding(top = 10.dp).semantics { heading() }, style = MaterialTheme.typography.titleLarge)
                Tips.Kind.BULLET -> Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Box(Modifier.padding(top = 8.dp).size(6.dp).clip(CircleShape).background(p.accent))
                    Text(text, style = MaterialTheme.typography.bodyLarge)
                }
                Tips.Kind.NOTE -> Text(text, Modifier.fillMaxWidth().padding(top = 6.dp).clip(RoundedCornerShape(12.dp)).background(p.carriedCard).padding(12.dp), style = MaterialTheme.typography.bodyMedium, color = p.carried)
                Tips.Kind.TEXT -> Text(text, style = MaterialTheme.typography.bodyLarge)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppSheet(onDismiss: () -> Unit, content: @Composable () -> Unit) =
    ModalBottomSheet(onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true), containerColor = LocalPalette.current.card, contentColor = LocalPalette.current.ink) {
        Box(Modifier.navigationBarsPadding()) { content() }
    }

@Composable
fun TipsPanel(machineName: String, markdown: String, onEdit: () -> Unit) =
    Column(Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).padding(bottom = 24.dp)) {
        Text("Conseils, $machineName", style = MaterialTheme.typography.headlineSmall)
        if (markdown.isBlank()) Hint("Aucun conseil pour l'instant.", Modifier.padding(vertical = 16.dp)) else TipsText(markdown)
        QuietButton("Modifier ces conseils", onEdit, icon = Icons.Edit)
    }

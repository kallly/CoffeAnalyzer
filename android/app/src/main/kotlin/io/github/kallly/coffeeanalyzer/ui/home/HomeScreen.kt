package io.github.kallly.coffeeanalyzer.ui.home

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.kallly.coffeeanalyzer.core.Bean
import io.github.kallly.coffeeanalyzer.core.Brew
import io.github.kallly.coffeeanalyzer.core.Catalog
import io.github.kallly.coffeeanalyzer.core.Format
import io.github.kallly.coffeeanalyzer.core.Machine
import io.github.kallly.coffeeanalyzer.ui.brew.shortDate
import io.github.kallly.coffeeanalyzer.ui.components.CardBox
import io.github.kallly.coffeeanalyzer.ui.components.Hint
import io.github.kallly.coffeeanalyzer.ui.components.Icons
import io.github.kallly.coffeeanalyzer.ui.components.MachineArt
import io.github.kallly.coffeeanalyzer.ui.components.PrimaryButton
import io.github.kallly.coffeeanalyzer.ui.components.QuietButton
import io.github.kallly.coffeeanalyzer.ui.components.RoundButton
import io.github.kallly.coffeeanalyzer.ui.components.ScreenPadding
import io.github.kallly.coffeeanalyzer.ui.components.SectionTitle
import io.github.kallly.coffeeanalyzer.ui.components.TileGap
import io.github.kallly.coffeeanalyzer.ui.components.TopBar
import io.github.kallly.coffeeanalyzer.ui.components.VSpace
import io.github.kallly.coffeeanalyzer.ui.theme.LocalPalette

data class HomeUi(val machines: List<Machine>, val beans: List<Bean>, val brews: List<Brew>) {
    val drafts = brews.filter { it.isDraft }
    val recent = brews.filterNot { it.isDraft }.take(4)
}

class HomeActions(
    val start: (Machine) -> Unit = {},
    val open: (String) -> Unit = {},
    val discard: (String) -> Unit = {},
    val addMachine: () -> Unit = {},
    val settings: () -> Unit = {},
)

private val steps = listOf("préparation", "pendant", "en tasse")

@Composable
fun HomeScreen(ui: HomeUi, a: HomeActions, modifier: Modifier = Modifier) {
    val p = LocalPalette.current
    var toDiscard by remember { mutableStateOf<Brew?>(null) }
    Column(modifier.fillMaxSize().background(p.background)) {
        TopBar("Que prépares-tu ?") { RoundButton(Icons.Settings, "Réglages", a.settings) }
        Column(Modifier.verticalScroll(rememberScrollState()).padding(horizontal = ScreenPadding).padding(bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(TileGap)) {
            ui.drafts.forEach { d -> DraftCard(d, ui, { a.open(d.id) }) { toDiscard = d } }
            val machines = ui.machines.filter { !it.archived }
            machines.chunked(2).forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(TileGap)) {
                    row.forEach { m -> MachineTile(m, ui.brews.count { !it.isDraft && it.machineId == m.id }, { a.start(m) }, Modifier.weight(1f)) }
                    if (row.size == 1) Box(Modifier.weight(1f))
                }
            }
            if (machines.isEmpty()) CardBox(Modifier.fillMaxWidth()) {
                Text("Ajoute ta première cafetière", style = MaterialTheme.typography.titleLarge)
                Hint("L'appli n'affichera que les cases utiles pour elle.", Modifier.padding(vertical = 6.dp))
                PrimaryButton("Ajouter une cafetière", a.addMachine)
            }
            if (ui.recent.isNotEmpty()) {
                SectionTitle("Derniers cafés")
                ui.recent.forEach { b -> RecentRow(b, ui) { a.open(b.id) } }
            }
        }
    }
    toDiscard?.let { d ->
        AlertDialog(
            { toDiscard = null }, containerColor = p.card,
            title = { Text("Abandonner ce café ?", style = MaterialTheme.typography.titleLarge) },
            text = { Text("Ce que tu as déjà noté sera supprimé.") },
            confirmButton = { QuietButton("Abandonner", { a.discard(d.id); toDiscard = null }, danger = true) },
            dismissButton = { QuietButton("Garder", { toDiscard = null }) },
        )
    }
}

@Composable
private fun DraftCard(d: Brew, ui: HomeUi, onOpen: () -> Unit, onDiscard: () -> Unit) {
    val p = LocalPalette.current
    val type = Catalog.default.type(d.typeId)
    CardBox(Modifier.fillMaxWidth(), onOpen) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            MachineArt(type.illustration, p.accent, p.accent.copy(alpha = .22f), Modifier.width(44.dp))
            Column(Modifier.weight(1f)) {
                Text("En cours, ${steps[d.step.coerceIn(0, 2)]}", style = MaterialTheme.typography.labelMedium, color = p.accent)
                Text(ui.machines.firstOrNull { it.id == d.machineId }?.name ?: type.label, style = MaterialTheme.typography.titleLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                ui.beans.firstOrNull { it.id == d.beanId }?.let { Hint(it.name) }
            }
            RoundButton(Icons.Trash, "Abandonner ce café", onDiscard, filled = false)
        }
        VSpace(10.dp)
        PrimaryButton("Reprendre", onOpen, Modifier.fillMaxWidth())
    }
}

@Composable
private fun MachineTile(m: Machine, count: Int, onClick: () -> Unit, modifier: Modifier) {
    val p = LocalPalette.current
    CardBox(modifier, onClick) {
        MachineArt(Catalog.default.type(m.typeId).illustration, p.ink, p.accent.copy(alpha = .28f), Modifier.width(76.dp).align(Alignment.CenterHorizontally).padding(vertical = 6.dp))
        Text(m.name, Modifier.padding(top = 6.dp), style = MaterialTheme.typography.titleLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Hint(when (count) { 0 -> "Pas encore de café"; 1 -> "1 café noté"; else -> "$count cafés notés" })
    }
}

@Composable
private fun RecentRow(b: Brew, ui: HomeUi, onClick: () -> Unit) {
    val p = LocalPalette.current
    val type = Catalog.default.type(b.typeId)
    CardBox(Modifier.fillMaxWidth(), onClick, padding = 12.dp) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            MachineArt(type.illustration, p.muted, p.chip, Modifier.width(30.dp))
            Column(Modifier.weight(1f)) {
                Text(ui.beans.firstOrNull { it.id == b.beanId }?.name ?: "Café non précisé", style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Hint("${ui.machines.firstOrNull { it.id == b.machineId }?.name ?: type.label}, ${shortDate(b.startedAt)}")
            }
            Text(
                b.number("rating")?.let { Format.number(it) } ?: "–",
                Modifier.clip(RoundedCornerShape(10.dp)).background(p.chip).padding(horizontal = 12.dp, vertical = 6.dp), style = MaterialTheme.typography.titleMedium,
            )
        }
    }
}

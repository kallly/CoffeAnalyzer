package io.github.kallly.coffeeanalyzer.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import io.github.kallly.coffeeanalyzer.core.Catalog
import io.github.kallly.coffeeanalyzer.core.CsvExport
import io.github.kallly.coffeeanalyzer.core.Format
import io.github.kallly.coffeeanalyzer.core.Grinder
import io.github.kallly.coffeeanalyzer.core.Machine
import io.github.kallly.coffeeanalyzer.core.Questions
import io.github.kallly.coffeeanalyzer.ui.equipment.hiddenSummary
import io.github.kallly.coffeeanalyzer.core.ValueType
import io.github.kallly.coffeeanalyzer.data.AppSettings
import io.github.kallly.coffeeanalyzer.data.ThemeChoice
import io.github.kallly.coffeeanalyzer.ui.components.AppTextField
import io.github.kallly.coffeeanalyzer.ui.components.CardBox
import io.github.kallly.coffeeanalyzer.ui.components.Chip
import io.github.kallly.coffeeanalyzer.ui.components.Hint
import io.github.kallly.coffeeanalyzer.ui.components.Icons
import io.github.kallly.coffeeanalyzer.ui.components.MachineArt
import io.github.kallly.coffeeanalyzer.ui.components.MenuRow
import io.github.kallly.coffeeanalyzer.ui.components.QuietButton
import io.github.kallly.coffeeanalyzer.ui.components.SectionTitle
import io.github.kallly.coffeeanalyzer.ui.components.TileGap
import io.github.kallly.coffeeanalyzer.ui.equipment.NumberTile
import io.github.kallly.coffeeanalyzer.ui.equipment.Screen
import io.github.kallly.coffeeanalyzer.ui.theme.Carnet
import io.github.kallly.coffeeanalyzer.ui.theme.Labo
import io.github.kallly.coffeeanalyzer.ui.theme.LocalPalette
import io.github.kallly.coffeeanalyzer.ui.theme.Nuit
import io.github.kallly.coffeeanalyzer.ui.theme.Palette

class SettingsActions(
    val back: () -> Unit = {},
    val theme: (ThemeChoice) -> Unit = {},
    val machine: (String) -> Unit = {},
    val addMachine: () -> Unit = {},
    val grinder: (String?) -> Unit = {},
    val terms: () -> Unit = {},
    val tolerances: () -> Unit = {},
    val csv: (CsvExport.Style) -> Unit = {},
    val backup: () -> Unit = {},
    val restore: () -> Unit = {},
    val delete: () -> Unit = {},
    val server: () -> Unit = {},
    val questions: () -> Unit = {},
)

@Composable
fun SettingsScreen(s: AppSettings, machines: List<Machine>, grinders: List<Grinder>, a: SettingsActions, done: Int = 0, server: String = "Facultatif, pour des analyses plus poussées") = Screen("Réglages", a.back) {
    val catalog = Catalog.default
    SectionTitle("Couleurs")
    Row(horizontalArrangement = Arrangement.spacedBy(TileGap)) {
        ThemeTile("Auto", listOf(Carnet, Nuit), s.theme == ThemeChoice.AUTO, Modifier.weight(1f)) { a.theme(ThemeChoice.AUTO) }
        ThemeTile("Carnet", listOf(Carnet), s.theme == ThemeChoice.CARNET, Modifier.weight(1f)) { a.theme(ThemeChoice.CARNET) }
        ThemeTile("Labo", listOf(Labo), s.theme == ThemeChoice.LABO, Modifier.weight(1f)) { a.theme(ThemeChoice.LABO) }
        ThemeTile("Nuit", listOf(Nuit), s.theme == ThemeChoice.NUIT, Modifier.weight(1f)) { a.theme(ThemeChoice.NUIT) }
    }
    if (s.theme == ThemeChoice.AUTO) Hint("Carnet le jour, Nuit quand le téléphone est en mode sombre.")
    SectionTitle("Mes cafetières") { QuietButton("Ajouter", a.addMachine, icon = Icons.Plus) }
    CardBox(Modifier.fillMaxWidth()) {
        val active = machines.filter { !it.archived }
        if (active.isEmpty()) Hint("Aucune cafetière.")
        active.forEach { m ->
            val t = catalog.type(m.typeId)
            MenuRow(m.name, if (m.name == t.label) "Réglages, questions, conseils" else t.label, { a.machine(m.id) }, leading = { MachineArt(t.illustration, LocalPalette.current.ink, LocalPalette.current.accent.copy(alpha = .28f), Modifier.width(30.dp)) })
        }
    }
    val active = machines.filter { !it.archived }
    if (active.isNotEmpty()) CardBox(Modifier.fillMaxWidth()) {
        MenuRow("Questions affichées", remember(active) { Questions(catalog).hiddenCount(active) }.let { if (it == 0) "Masquer ce que tu ne veux pas noter" else hiddenSummary(it) }, a.questions)
    }
    SectionTitle("Mouture") { QuietButton("Ajouter un moulin", { a.grinder(null) }, icon = Icons.Plus) }
    CardBox(Modifier.fillMaxWidth()) {
        grinders.filter { !it.archived }.forEach { g -> MenuRow(g.name, if (g.numeric) "De ${Format.number(g.min)} à ${Format.number(g.max)}" else "En termes", { a.grinder(g.id) }) }
        MenuRow("Termes de mouture", s.grindTerms.ifEmpty { catalog.grindTerms }.let { "${it.first()} à ${it.last().lowercase()}" }, a.terms)
    }
    SectionTitle("Analyse")
    CardBox(Modifier.fillMaxWidth()) {
        MenuRow("Tolérances", "Quand deux cafés comptent comme identiques", a.tolerances)
        MenuRow("Serveur d'analyse", server, a.server)
    }
    SectionTitle("Mes données")
    CardBox(Modifier.fillMaxWidth()) {
        var csv by remember { mutableStateOf(false) }
        MenuRow("Exporter en CSV", if (done == 0) "Aucun café terminé" else if (done == 1) "1 café, pour un tableur" else "Les $done cafés, pour un tableur", { if (done > 0) csv = !csv })
        if (csv) {
            Hint("Quel format de tableur ?", Modifier.padding(bottom = 6.dp))
            Row(Modifier.padding(bottom = 8.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Chip("Excel en français", false, { a.csv(CsvExport.Style.FRENCH); csv = false }); Chip("International", false, { a.csv(CsvExport.Style.INTERNATIONAL); csv = false })
            }
        }
        MenuRow("Sauvegarder", "Tout, photos comprises, dans un fichier", a.backup)
        MenuRow("Restaurer une sauvegarde", "Ajoute ce qui manque, n'efface rien", a.restore)
        if (done > 0) MenuRow("Supprimer des cafés", "Trier et effacer rapidement l'historique", a.delete)
    }
}

@Composable
private fun ThemeTile(name: String, palettes: List<Palette>, selected: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val p = LocalPalette.current
    val shape = RoundedCornerShape(14.dp)
    Column(modifier.clip(shape).selectable(selected, role = Role.RadioButton, onClick = onClick).padding(2.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Row(Modifier.fillMaxWidth().height(74.dp).clip(shape).border(if (selected) 3.dp else 1.dp, if (selected) p.accent else p.line, shape)) {
            palettes.forEach { q ->
                Column(Modifier.weight(1f).height(74.dp).background(q.background).padding(8.dp), verticalArrangement = Arrangement.spacedBy(5.dp, Alignment.CenterVertically), horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(Modifier.size(20.dp).clip(CircleShape).background(q.accent))
                    Box(Modifier.fillMaxWidth().height(8.dp).clip(CircleShape).background(q.carried))
                    Box(Modifier.fillMaxWidth().height(8.dp).clip(CircleShape).background(q.line))
                }
            }
        }
        Text(name, Modifier.padding(vertical = 6.dp), style = MaterialTheme.typography.labelMedium, textAlign = TextAlign.Center)
    }
}

@Composable
fun GrindTermsScreen(terms: List<String>, onChange: (List<String>) -> Unit, onBack: () -> Unit) = Screen("Termes de mouture", onBack) {
    Hint("Du plus fin au plus grossier. Utilisés partout dans l'appli.")
    val defaults = Catalog.default.grindTerms
    // État local : le texte ne dépend pas de l'aller-retour vers le stockage.
    var now by remember { mutableStateOf(terms.ifEmpty { defaults }) }
    fun change(l: List<String>) { now = l; onChange(if (l == defaults) emptyList() else l) }
    now.forEachIndexed { i, t -> AppTextField(t, { v -> change(now.toMutableList().also { it[i] = v }) }, defaults[i]) }
    if (now != defaults) QuietButton("Remettre les termes d'origine", { change(defaults) })
}

@Composable
fun TolerancesScreen(values: Map<String, Double>, format: Format, onChange: (Map<String, Double>) -> Unit, onBack: () -> Unit) = Screen("Tolérances", onBack) {
    Hint("Deux cafés comptent comme la même recette si chaque réglage diffère au plus de ces écarts. Les choix (filtre, tassage…) doivent être égaux.")
    val criteria = Catalog.default.criteria.values.filter { c -> c.role == io.github.kallly.coffeeanalyzer.core.Role.SETTING && c.type.isNumeric && (c.tol != null || c.tolPct != null) }
    criteria.chunked(2).forEach { row ->
        Row(horizontalArrangement = Arrangement.spacedBy(TileGap)) {
            row.forEach { c ->
                val pct = c.tolPct != null
                val unit = if (pct) "%" else if (c.type == ValueType.DURATION) "s" else c.unit
                NumberTile(c.label, values[c.id] ?: c.tolPct ?: c.tol!!, 0.0, if (pct) 50.0 else 100.0, if (c.id == "dose") 0.1 else 1.0, format, Modifier.weight(1f), unit) { v -> onChange(values + (c.id to v)) }
            }
            if (row.size == 1) Box(Modifier.weight(1f))
        }
    }
    if (values.isNotEmpty()) QuietButton("Remettre les tolérances d'origine", { onChange(emptyMap()) })
}

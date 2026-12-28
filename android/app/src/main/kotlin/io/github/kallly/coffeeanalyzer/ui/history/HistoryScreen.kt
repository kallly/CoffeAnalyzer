package io.github.kallly.coffeeanalyzer.ui.history

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import io.github.kallly.coffeeanalyzer.core.Brew
import io.github.kallly.coffeeanalyzer.core.Format
import io.github.kallly.coffeeanalyzer.core.Library
import io.github.kallly.coffeeanalyzer.core.Option
import io.github.kallly.coffeeanalyzer.core.Period
import io.github.kallly.coffeeanalyzer.core.Recipes
import io.github.kallly.coffeeanalyzer.core.Selection
import io.github.kallly.coffeeanalyzer.data.PhotoStore
import io.github.kallly.coffeeanalyzer.ui.components.AppIcon
import io.github.kallly.coffeeanalyzer.ui.components.AppSheet
import io.github.kallly.coffeeanalyzer.ui.components.BottomBar
import io.github.kallly.coffeeanalyzer.ui.components.CardBox
import io.github.kallly.coffeeanalyzer.ui.components.Chip
import io.github.kallly.coffeeanalyzer.ui.components.ChipGroup
import io.github.kallly.coffeeanalyzer.ui.components.Hint
import io.github.kallly.coffeeanalyzer.ui.components.Icons
import io.github.kallly.coffeeanalyzer.ui.components.MachineArt
import io.github.kallly.coffeeanalyzer.ui.components.PeriodPicker
import io.github.kallly.coffeeanalyzer.ui.components.PrimaryButton
import io.github.kallly.coffeeanalyzer.ui.components.QuietButton
import io.github.kallly.coffeeanalyzer.ui.components.RoundButton
import io.github.kallly.coffeeanalyzer.ui.components.ScreenPadding
import io.github.kallly.coffeeanalyzer.ui.components.TileGap
import io.github.kallly.coffeeanalyzer.ui.components.TopBar
import io.github.kallly.coffeeanalyzer.ui.theme.LocalPalette
import java.time.format.DateTimeFormatter
import java.util.Locale

data class HistoryFilter(val machine: String? = null, val bean: String? = null, val minRating: Int? = null, val aroma: String? = null, val period: Period = Period()) {
    val count get() = listOf(machine, bean, minRating, aroma).count { it != null } + if (period.isAll) 0 else 1
    fun accepts(b: Brew) = (machine == null || b.machineId == machine) && (bean == null || b.beanId == bean) &&
        period.accepts(b) && (minRating == null || (b.number("rating") ?: -1.0) >= minRating) && (aroma == null || aroma in Selection.families(b.text("aromas")))
}

data class HistoryUi(val lib: Library, val brews: List<Brew>, val recipes: Recipes)

class HistoryActions(
    val open: (String) -> Unit = {},
    val compare: (List<String>) -> Unit = {},
    val share: (List<Brew>) -> Unit = {},
)

private val month = DateTimeFormatter.ofPattern("MMMM yyyy", Locale.FRENCH)
internal val dayFormat: DateTimeFormatter = DateTimeFormatter.ofPattern("EEE d MMM, H'\u00A0h\u00A0'mm", Locale.FRENCH)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun HistoryScreen(ui: HistoryUi, a: HistoryActions, modifier: Modifier = Modifier, photos: PhotoStore? = null, initialGroups: Boolean = false, initialSelection: Set<String> = emptySet()) {
    var filter by remember { mutableStateOf(HistoryFilter()) }
    var groups by rememberSaveable { mutableStateOf(initialGroups) }
    var selection by remember { mutableStateOf(initialSelection) }
    var sheet by remember { mutableStateOf(false) }
    val shown = remember(ui, filter) { ui.brews.filter { !it.isDraft && filter.accepts(it) } }
    val same = remember(shown) { ui.recipes.groups(shown) }
    val selecting = selection.isNotEmpty()
    fun toggle(id: String) { selection = if (id in selection) selection - id else selection + id }

    BackHandler(selecting) { selection = emptySet() }
    Column(modifier.fillMaxSize().background(LocalPalette.current.background)) {
        if (selecting) TopBar(if (selection.size == 1) "1 café choisi" else "${selection.size} cafés choisis", { selection = emptySet() }) { QuietButton("Tout", { selection = shown.map { it.id }.toSet() }) }
        else TopBar("Historique") {
            FilterButton(filter.count) { sheet = true }
        }
        LazyColumn(Modifier.weight(1f), contentPadding = PaddingValues(start = ScreenPadding, end = ScreenPadding, bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(TileGap)) {
            if (!selecting) item {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Chip("Tous les cafés", !groups, { groups = false }); Chip("Mêmes recettes" + if (same.isNotEmpty()) " (${same.size})" else "", groups, { groups = true })
                }
            }
            if (groups && !selecting) {
                if (same.isEmpty()) item { EmptyCard("Pas encore de recette refaite", "Refais un café à l'identique : tu verras si le résultat est régulier.") }
                items(same, key = { it.first().id }) { g -> GroupCard(g, ui) { a.compare(g.map { it.id }) } }
            } else {
                if (shown.isEmpty()) item {
                    if (filter.count > 0) EmptyCard("Aucun café avec ces filtres", null) else EmptyCard("Ton historique est vide", "Il se remplit à chaque café terminé.")
                }
                shown.groupBy { it.localTime.format(month) }.forEach { (m, list) ->
                    item(key = m) { Text(m.replaceFirstChar { it.uppercase() }, Modifier.padding(top = 8.dp), style = MaterialTheme.typography.titleMedium, color = LocalPalette.current.muted) }
                    items(list, key = { it.id }) { b ->
                        BrewRow(b, ui.lib, photos, b.id in selection, selecting, { if (selecting) toggle(b.id) else a.open(b.id) }) { toggle(b.id) }
                    }
                }
                if (shown.size > 1 && !selecting) item { Hint("Appui long pour choisir plusieurs cafés, les comparer ou les envoyer.") }
            }
        }
        if (selecting) BottomBar {
            if (selection.size > 1) QuietButton("Comparer", { a.compare(selection.toList()) }, Modifier.weight(1f))
            else Hint("Choisis-en un autre pour comparer", Modifier.weight(1f))
            PrimaryButton("Envoyer", { a.share(shown.filter { it.id in selection }) })
        }
    }
    if (sheet) AppSheet({ sheet = false }) { FilterPanel(ui, filter, shown.size, { filter = it }) { sheet = false } }
}

@Composable
internal fun FilterButton(count: Int, onClick: () -> Unit) {
    val p = LocalPalette.current
    Box {
        RoundButton(Icons.Filter, if (count == 0) "Filtrer" else "Filtrer, $count actif" + if (count > 1) "s" else "", onClick)
        if (count > 0) Box(Modifier.align(Alignment.TopEnd).size(20.dp).clip(RoundedCornerShape(10.dp)).background(p.accent), contentAlignment = Alignment.Center) { Text("$count", style = MaterialTheme.typography.labelSmall, color = p.onAccent) }
    }
}

@Composable
internal fun EmptyCard(title: String, text: String?) = CardBox(Modifier.fillMaxWidth()) {
    Text(title, style = MaterialTheme.typography.titleLarge); text?.let { Hint(it, Modifier.padding(top = 4.dp)) }
}

@Composable
internal fun RatingBadge(rating: Double?) = Text(
    rating?.let(Format::number) ?: "–",
    Modifier.clip(RoundedCornerShape(10.dp)).background(LocalPalette.current.chip).padding(horizontal = 12.dp, vertical = 6.dp), style = MaterialTheme.typography.titleMedium,
)

@Composable
private fun BrewRow(b: Brew, lib: Library, photos: PhotoStore?, selected: Boolean, selecting: Boolean, onClick: () -> Unit, onLong: () -> Unit) {
    val p = LocalPalette.current
    val aromas = Selection.families(b.text("aromas")).let { s -> lib.catalog.taste.aromas.filter { it.id in s }.take(3).joinToString(", ") { it.label } }
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(if (selected) p.carriedCard else p.card)
            .combinedClickable(onClick = onClick, onLongClick = onLong, onLongClickLabel = "Choisir").padding(12.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        val photo = b.photos.firstOrNull()
        when {
            selecting -> Box(Modifier.size(48.dp).clip(RoundedCornerShape(12.dp)).background(if (selected) p.carried else p.chip), contentAlignment = Alignment.Center) { if (selected) AppIcon(Icons.Check, "Choisi", tint = p.carriedCard) }
            photo != null && photos != null -> AsyncImage(photos.file(photo), null, Modifier.size(48.dp).clip(RoundedCornerShape(12.dp)), contentScale = ContentScale.Crop)
            else -> Box(Modifier.size(48.dp).clip(RoundedCornerShape(12.dp)).background(p.chip), contentAlignment = Alignment.Center) { MachineArt(lib.catalog.type(b.typeId).illustration, p.ink, p.accent.copy(alpha = .3f), Modifier.width(30.dp)) }
        }
        Column(Modifier.weight(1f)) {
            Text(lib.bean(b)?.name ?: "Café non précisé", style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Hint("${lib.machineName(b)}, ${b.localTime.format(dayFormat)}")
            if (aromas.isNotEmpty()) Hint(aromas)
        }
        RatingBadge(b.number("rating"))
    }
}

fun ratingRange(g: List<Brew>): String {
    val r = g.mapNotNull { it.number("rating") }
    return when { r.isEmpty() -> "pas de note"; r.min() == r.max() -> "note ${Format.number(r.min())}"; else -> "notes de ${Format.number(r.min())} à ${Format.number(r.max())}" }
}

@Composable
private fun GroupCard(g: List<Brew>, ui: HistoryUi, onClick: () -> Unit) {
    val p = LocalPalette.current
    val moved = ui.recipes.tasteSpread(g).filter { it.criterion.id != "rating" && it.range >= 2 }.take(2)
    CardBox(Modifier.fillMaxWidth(), onClick) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            MachineArt(ui.lib.catalog.type(g.first().typeId).illustration, p.ink, p.accent.copy(alpha = .3f), Modifier.width(38.dp))
            Column(Modifier.weight(1f)) {
                Text("${g.size} fois la même recette", style = MaterialTheme.typography.titleLarge)
                Hint("${ui.lib.machineName(g.first())}, ${ui.lib.bean(g.first())?.name.orEmpty()}")
                Hint(ratingRange(g).replaceFirstChar { it.uppercase() })
            }
            AppIcon(Icons.Next, null, tint = p.muted)
        }
        Text(
            if (moved.isEmpty()) "Goût régulier" else "A bougé : " + moved.joinToString(" et ") { it.criterion.shortLabel.lowercase() },
            Modifier.padding(top = 10.dp).clip(RoundedCornerShape(8.dp)).background(if (moved.isEmpty()) p.carriedCard else p.chip).padding(horizontal = 10.dp, vertical = 5.dp),
            style = MaterialTheme.typography.labelMedium, color = if (moved.isEmpty()) p.carried else p.ink,
        )
    }
}

@Composable
fun FilterPanel(ui: HistoryUi, f: HistoryFilter, results: Int, onChange: (HistoryFilter) -> Unit, onClose: () -> Unit) {
    val done = ui.brews.filterNot { it.isDraft }
    // Ne propose que ce qui existe dans l'historique.
    val machines = done.distinctBy { it.machineId }.map { Option(it.machineId, ui.lib.machineName(it)) }
    val beans = ui.lib.beans.filter { b -> done.any { it.beanId == b.id } }.map { Option(it.id, it.name) }
    val aromas = done.flatMap { Selection.families(it.text("aromas")) }.toSet().let { s -> ui.lib.catalog.taste.aromas.filter { it.id in s }.map { Option(it.id, it.label) } }
    Column(Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).padding(bottom = 20.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Filtrer", Modifier.weight(1f), style = MaterialTheme.typography.headlineSmall)
            if (f.count > 0) QuietButton("Tout effacer", { onChange(HistoryFilter()) })
        }
        @Composable fun block(title: String, options: List<Option>, selected: String?, pick: (String?) -> Unit) {
            if (options.size < 2 && selected == null) return
            Text(title, Modifier.padding(top = 14.dp, bottom = 6.dp), style = MaterialTheme.typography.titleSmall)
            ChipGroup(options, selected, pick)
        }
        Text("Période", Modifier.padding(top = 14.dp, bottom = 6.dp), style = MaterialTheme.typography.titleSmall)
        PeriodPicker(f.period) { onChange(f.copy(period = it)) }
        block("Cafetière", machines, f.machine) { onChange(f.copy(machine = it)) }
        block("Paquet", beans, f.bean) { onChange(f.copy(bean = it)) }
        block("Note d'au moins", listOf(5, 6, 7, 8, 9).map { Option("$it", "$it") }, f.minRating?.toString()) { onChange(f.copy(minRating = it?.toInt())) }
        block("Arôme", aromas, f.aroma) { onChange(f.copy(aroma = it)) }
        PrimaryButton(when (results) { 0 -> "Aucun café"; 1 -> "Voir 1 café"; else -> "Voir $results cafés" }, onClose, Modifier.fillMaxWidth().padding(top = 20.dp))
    }
}

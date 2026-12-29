package io.github.kallly.coffeeanalyzer.ui.history

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import io.github.kallly.coffeeanalyzer.core.Brew
import io.github.kallly.coffeeanalyzer.core.Criterion
import io.github.kallly.coffeeanalyzer.core.Derived
import io.github.kallly.coffeeanalyzer.core.Format
import io.github.kallly.coffeeanalyzer.core.Library
import io.github.kallly.coffeeanalyzer.core.Profile
import io.github.kallly.coffeeanalyzer.core.Recipes
import io.github.kallly.coffeeanalyzer.core.Stage
import io.github.kallly.coffeeanalyzer.core.Trial
import io.github.kallly.coffeeanalyzer.core.ValueType
import io.github.kallly.coffeeanalyzer.data.PhotoStore
import io.github.kallly.coffeeanalyzer.ui.beans.ProfileRadar
import io.github.kallly.coffeeanalyzer.ui.beans.excludedText
import io.github.kallly.coffeeanalyzer.ui.brew.beanDetail
import io.github.kallly.coffeeanalyzer.ui.components.BottomBar
import io.github.kallly.coffeeanalyzer.ui.components.CardBox
import io.github.kallly.coffeeanalyzer.ui.components.Chip
import io.github.kallly.coffeeanalyzer.ui.components.Hint
import io.github.kallly.coffeeanalyzer.ui.components.Icons
import io.github.kallly.coffeeanalyzer.ui.components.MenuRow
import io.github.kallly.coffeeanalyzer.ui.components.PrimaryButton
import io.github.kallly.coffeeanalyzer.ui.components.AppSheet
import io.github.kallly.coffeeanalyzer.ui.components.QuietButton
import io.github.kallly.coffeeanalyzer.ui.components.Radar
import io.github.kallly.coffeeanalyzer.ui.components.RadarLegend
import io.github.kallly.coffeeanalyzer.ui.components.RadarSeries
import io.github.kallly.coffeeanalyzer.ui.components.RatioCard
import io.github.kallly.coffeeanalyzer.ui.components.RatioPanel
import io.github.kallly.coffeeanalyzer.ui.components.RoundButton
import io.github.kallly.coffeeanalyzer.ui.components.ScreenPadding
import io.github.kallly.coffeeanalyzer.ui.components.SecondaryButton
import io.github.kallly.coffeeanalyzer.ui.components.SeriesStyle
import io.github.kallly.coffeeanalyzer.ui.components.TileGap
import io.github.kallly.coffeeanalyzer.ui.components.TopBar
import io.github.kallly.coffeeanalyzer.ui.equipment.Screen
import io.github.kallly.coffeeanalyzer.ui.theme.LocalPalette
import java.time.format.DateTimeFormatter
import java.util.Locale

class DetailActions(
    val back: () -> Unit = {},
    val share: () -> Unit = {},
    val edit: () -> Unit = {},
    val again: () -> Unit = {},
    val delete: () -> Unit = {},
    val group: (List<String>) -> Unit = {},
)

private val fullDay = DateTimeFormatter.ofPattern("EEE d MMM yyyy, H'\u00A0h\u00A0'mm", Locale.FRENCH)

@Composable
fun BrewDetailScreen(b: Brew, lib: Library, same: List<Brew>, a: DetailActions, photos: PhotoStore? = null, habit: Profile? = null, trial: Trial? = null) {
    val p = LocalPalette.current
    val catalog = lib.catalog
    val type = catalog.type(b.typeId)
    var confirm by remember { mutableStateOf(false) }
    var ratio by remember { mutableStateOf(false) }
    if (ratio) AppSheet({ ratio = false }) { RatioPanel(type, b.values) }
    Column(Modifier.fillMaxSize().background(p.background)) {
        TopBar(lib.bean(b)?.name ?: lib.machineName(b), a.back, b.localTime.format(fullDay).replaceFirstChar { it.uppercase() }) {
            RoundButton(Icons.Edit, "Modifier", a.edit)
            RoundButton(Icons.Share, "Envoyer", a.share)
        }
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = ScreenPadding).padding(bottom = 20.dp), verticalArrangement = Arrangement.spacedBy(TileGap)) {
            if (b.photos.isNotEmpty()) LazyRow(horizontalArrangement = Arrangement.spacedBy(TileGap)) {
                items(b.photos) { n -> AsyncImage(photos?.file(n), "Photo du café", Modifier.height(210.dp).then(if (b.photos.size == 1) Modifier.fillParentMaxWidth() else Modifier.width(250.dp)).clip(RoundedCornerShape(16.dp)).background(p.chip), contentScale = ContentScale.Crop) }
            }
            CardBox(Modifier.fillMaxWidth()) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Goût", Modifier.weight(1f), style = MaterialTheme.typography.titleLarge)
                    b.number("rating")?.let { Text("${Format.number(it)}/10", style = MaterialTheme.typography.headlineMedium) }
                }
                Hint("Préparé avec : ${lib.machineName(b)}")
                val tastes = catalog.radar.map { b.number(it.id) }
                if (tastes.count { it != null } >= 3) {
                    // Zone = goût habituel de ce paquet sur cette cafetière, s'il y a assez de cafés.
                    if (habit?.hasBand == true) ProfileRadar(habit, RadarSeries("Ce café", tastes, p.actual))
                    else Radar(catalog.radar.map { it.shortLabel }, listOf(RadarSeries("Ce café", tastes, p.actual, fill = true)))
                }
                else catalog.radar.filter { it.id in b.values }.forEach { ValueRow(it.shortLabel, lib.value(it, b)) }
                listOf("aromas", "defects", "redo").map(catalog::criterion).forEach { c -> lib.value(c, b)?.let { ValueRow(c.label, it) } }
                val unknown = (listOf("rating") + catalog.taste.radar + listOf("aromas", "defects")).map(catalog::criterion).filter { it.id !in b.values && it.id !in lib.hidden(b) }
                if (unknown.isNotEmpty()) Hint("Non noté : " + unknown.joinToString(", ") { it.shortLabel.lowercase(Locale.FRENCH) }, Modifier.padding(top = 8.dp))
            }
            if (b.note.isNotBlank()) CardBox(Modifier.fillMaxWidth()) { Text("Notes", style = MaterialTheme.typography.titleLarge); Text(b.note, Modifier.padding(top = 4.dp)) }
            trial?.let { TrialCard(it, lib) { a.group(listOf(it.base.id, b.id)) } }
            if (same.size > 1) CardBox(Modifier.fillMaxWidth()) { MenuRow("${same.size} fois la même recette", ratingRange(same).replaceFirstChar { it.uppercase() }, { a.group(same.map { it.id }) }) }
            lib.bean(b)?.let { bean -> CardBox(Modifier.fillMaxWidth()) { Text(bean.fullName, style = MaterialTheme.typography.titleLarge); beanDetail(bean, lib.format, b.startedAt)?.let { Hint(it) } } }
            Section("Préparation", type.fields(Stage.PREP).map { (it.label ?: catalog.criterion(it.criterionId).label) to catalog.criterion(it.criterionId) }, b, lib)
            if (Derived.ratio(type, b.values) != null) RatioCard(type, b.values) { ratio = true }
            Section("Pendant et en tasse", (type.during + type.cup).map { (it.label ?: catalog.criterion(it.criterionId).label) to catalog.criterion(it.criterionId) }, b, lib)
            QuietButton("Supprimer ce café", { confirm = true }, icon = Icons.Trash, danger = true)
        }
        BottomBar { Hint("Reprend ces réglages", Modifier.weight(1f)); PrimaryButton("Refaire ce café", a.again) }
    }
    if (confirm) AlertDialog(
        { confirm = false }, containerColor = p.card,
        title = { Text("Supprimer ce café ?", style = MaterialTheme.typography.titleLarge) }, text = { Text("Il disparaîtra de l'historique et de l'analyse.") },
        confirmButton = { QuietButton("Supprimer", { confirm = false; a.delete() }, danger = true) }, dismissButton = { QuietButton("Garder", { confirm = false }) },
    )
}

/** Bilan d'une variation : ce qui a changé, et si on peut y croire. */
@Composable
private fun TrialCard(t: Trial, lib: Library, onCompare: () -> Unit) = CardBox(Modifier.fillMaxWidth()) {
    Text("Variation testée", style = MaterialTheme.typography.titleLarge)
    t.changed.forEach { c -> Text("${c.label} : ${lib.value(c, t.base) ?: "vide"} → ${lib.value(c, t.brew) ?: "vide"}", Modifier.padding(top = 4.dp)) }
    if (t.changed.isEmpty()) Text("Finalement, le réglage n'a pas changé.", Modifier.padding(top = 4.dp))
    Text(
        when {
            t.compared == 0 -> "Note le goût des deux cafés pour voir la différence."
            t.effects.isEmpty() -> "Pas de différence nette de goût."
            else -> t.effects.joinToString(", ") { (c, d) -> "${c.shortLabel} ${if (d > 0) "+" else "−"}${Format.number(kotlin.math.abs(d))}" }
        },
        Modifier.padding(top = 8.dp), style = MaterialTheme.typography.titleMedium,
    )
    if (t.compared > 0) Hint(if (t.changed.size > 1) "Plusieurs réglages ont changé : difficile de savoir lequel compte." else "Un seul essai : refais-le pour confirmer.", Modifier.padding(top = 2.dp))
    QuietButton("Comparer les deux", onCompare)
}

@Composable
private fun Section(title: String, items: List<Pair<String, Criterion>>, b: Brew, lib: Library) {
    val rows = items.mapNotNull { (l, c) -> lib.value(c, b)?.let { l to it } }
    if (rows.isEmpty()) return
    CardBox(Modifier.fillMaxWidth()) {
        Text(title, Modifier.padding(bottom = 4.dp), style = MaterialTheme.typography.titleLarge)
        rows.forEachIndexed { i, (l, v) -> if (i > 0) HorizontalDivider(color = LocalPalette.current.line); ValueRow(l, v) }
    }
}

@Composable
private fun ValueRow(label: String, value: String?) = Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
    Text(label, Modifier.weight(.9f), color = LocalPalette.current.muted, style = MaterialTheme.typography.bodyMedium)
    Text(value ?: "–", Modifier.weight(1.1f), textAlign = TextAlign.End, style = MaterialTheme.typography.titleSmall)
}

/** Compare 2 cafés ou plus : une phrase de conclusion, le radar, puis ce qui pourrait expliquer l'écart. */
@Composable
fun CompareScreen(brews: List<Brew>, lib: Library, recipes: Recipes, onBack: () -> Unit, onShare: () -> Unit, onOpen: (String) -> Unit) {
    val p = LocalPalette.current
    val list = remember(brews) { brews.sortedBy { it.startedAt } }
    val identical = remember(brews) { list.drop(1).all { recipes.same(list.first(), it) } }
    val spread = recipes.tasteSpread(list)
    val tastes = spread.filter { it.criterion.id != "rating" }
    val moved = tastes.filter { it.range >= 2 }.take(3)
    val stable = tastes.isNotEmpty() && moved.isEmpty()
    val axes = lib.catalog.radar
    val few = list.size <= 3
    val profile = remember(brews) { Profile(lib.catalog, list) }
    val colors = listOf(p.actual, p.target, p.third)
    val styles = listOf(SeriesStyle.SOLID, SeriesStyle.DASHED, SeriesStyle.DOTTED)
    fun day(b: Brew) = b.localTime.format(dayFormat)
    Screen(if (identical) "Même recette" else "Comparaison", onBack, { BottomBar { Hint("${list.size} cafés", Modifier.weight(1f)); PrimaryButton("Envoyer", onShare) } }, subtitle = list.map(lib::machineName).distinct().joinToString(", ")) {
        CardBox(Modifier.fillMaxWidth()) {
            Text(
                when {
                    tastes.isEmpty() -> "Pas assez de goûts notés pour comparer"
                    stable && identical -> "Résultat régulier : les goûts bougent d'un point au plus"
                    stable -> "Goûts très proches"
                    else -> "Surtout différent sur : " + moved.joinToString(", ") { it.criterion.shortLabel.lowercase(Locale.FRENCH) }
                },
                style = MaterialTheme.typography.titleLarge,
            )
            Hint(ratingRange(list).replaceFirstChar { it.uppercase() }, Modifier.padding(top = 2.dp))
            if (tastes.isNotEmpty()) {
                val rows = axes.map { c -> list.map { it.number(c.id) } }
                val series = if (few) list.mapIndexed { i, b -> RadarSeries(day(b), rows.map { it[i] }, colors[i], styles[i]) }
                else listOfNotNull(profile.best?.let { b -> RadarSeries("Le mieux noté, ${Format.number(b.number("rating")!!)}/10", axes.map { b.number(it.id) }, p.actual) })
                if (few) { Radar(axes.map { it.shortLabel }, series); RadarLegend(series) } else ProfileRadar(profile, series.firstOrNull())
                if (!few) excludedText(profile)?.let { Hint("$it.", Modifier.padding(top = 6.dp)) }
                val gaps = axes.filter { c -> list.any { c.id !in it.values } }
                if (gaps.isNotEmpty()) Hint("Pas noté à chaque fois : " + gaps.joinToString(", ") { it.shortLabel.lowercase(Locale.FRENCH) }, Modifier.padding(top = 6.dp))
            }
        }
        val diff = recipes.differences(list)
        val fresh = list.map { b -> Derived.daysSince(lib.bean(b)?.values?.get("roast_date"), b.startedAt) }
        val beans = list.map { lib.bean(it)?.name }
        CardBox(Modifier.fillMaxWidth()) {
            Text(if (identical) "Ce qui différait quand même" else "Ce qui différait", style = MaterialTheme.typography.titleLarge)
            Hint(if (identical) "Des pistes pour expliquer un écart, pas des preuves." else "Les cases égales ne sont pas affichées.", Modifier.padding(bottom = 4.dp))
            val rows = buildList {
                if (beans.distinct().size > 1) add("Paquet" to beans.map { it ?: "–" })
                if (fresh.filterNotNull().distinct().size > 1) add("Jours depuis torréfaction" to if (few) fresh.map { it?.toString() ?: "–" } else fresh.filterNotNull().let { listOf("${it.min()} à ${it.max()}") })
                diff.forEach { c ->
                    // Au-delà de trois cafés, une plage se lit mieux qu'une liste.
                    val ends = if (few || !c.type.isNumeric || c.type == ValueType.GRIND) null else list.filter { it.number(c.id) != null }.sortedBy { it.number(c.id) }
                    add(c.label to if (ends == null) list.map { lib.value(c, it) ?: "–" } else listOf("${lib.value(c, ends.first())} à ${lib.value(c, ends.last())}"))
                }
            }
            if (rows.isEmpty()) Text("Rien de noté : la différence vient d'autre chose, ou du palais du jour.")
            if (few) rows.forEachIndexed { i, (l, v) -> if (i > 0) HorizontalDivider(color = p.line); DiffRow(l, v, colors) }
            else rows.forEachIndexed { i, (l, v) -> if (i > 0) HorizontalDivider(color = p.line); ValueRow(l, v.filter { it != "–" }.distinct().let { d -> if (d.size > 3) "${d.size} valeurs" else d.joinToString(", ") }) }
        }
        CardBox(Modifier.fillMaxWidth()) {
            Text("Les cafés", style = MaterialTheme.typography.titleLarge)
            list.forEach { b -> MenuRow(day(b).replaceFirstChar { it.uppercase() }, lib.bean(b)?.name, { onOpen(b.id) }) { RatingBadge(b.number("rating")) } }
        }
    }
}

@Composable
private fun DiffRow(label: String, values: List<String>, colors: List<androidx.compose.ui.graphics.Color>) = Column(Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
    Hint(label)
    Row(Modifier.padding(top = 3.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        values.forEachIndexed { i, v ->
            Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.width(4.dp).height(18.dp).clip(RoundedCornerShape(2.dp)).background(colors[i]))
                Text(v, style = MaterialTheme.typography.titleSmall)
            }
        }
    }
}

/** Choix avant l'envoi. */
@Composable
fun SharePanel(count: Int, photos: Int, onSend: (withPhotos: Boolean) -> Unit, onCopy: () -> Unit, onZip: () -> Unit) = Column(Modifier.padding(horizontal = 20.dp).padding(bottom = 20.dp)) {
    var with by remember { mutableStateOf(photos > 0) }
    Text(if (count == 1) "Envoyer ce café" else "Envoyer $count cafés", style = MaterialTheme.typography.headlineSmall)
    Hint("Un texte rédigé avec toutes les informations, prêt pour un ami ou un assistant.", Modifier.padding(top = 4.dp, bottom = 12.dp))
    if (photos > 0) Chip(if (photos == 1) "Avec la photo" else "Avec les $photos photos", with, { with = !with }, multi = true)
    PrimaryButton("Choisir l'appli", { onSend(with) }, Modifier.fillMaxWidth().padding(top = 16.dp))
    SecondaryButton("Copier le texte", onCopy, Modifier.fillMaxWidth().padding(top = 8.dp, bottom = 4.dp), Icons.Copy)
    QuietButton(if (photos > 0) "Télécharger le texte et les photos (ZIP)" else "Télécharger en fichier (ZIP)", onZip, Modifier.fillMaxWidth())
}

package io.github.kallly.coffeeanalyzer.ui.analysis

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import io.github.kallly.coffeeanalyzer.core.Analysis
import io.github.kallly.coffeeanalyzer.core.Brew
import io.github.kallly.coffeeanalyzer.core.Confidence
import io.github.kallly.coffeeanalyzer.core.Criterion
import io.github.kallly.coffeeanalyzer.core.Factor
import io.github.kallly.coffeeanalyzer.core.Format
import io.github.kallly.coffeeanalyzer.core.Library
import io.github.kallly.coffeeanalyzer.core.Option
import io.github.kallly.coffeeanalyzer.core.BrewPlan
import io.github.kallly.coffeeanalyzer.core.PerfectAsk
import io.github.kallly.coffeeanalyzer.core.Period
import io.github.kallly.coffeeanalyzer.core.Scope
import io.github.kallly.coffeeanalyzer.data.Advisor
import io.github.kallly.coffeeanalyzer.core.Recipes
import io.github.kallly.coffeeanalyzer.core.Step
import io.github.kallly.coffeeanalyzer.core.Toward
import io.github.kallly.coffeeanalyzer.core.ValueType
import io.github.kallly.coffeeanalyzer.core.VariationAsk
import io.github.kallly.coffeeanalyzer.core.Variations
import io.github.kallly.coffeeanalyzer.ui.components.AppIcon
import io.github.kallly.coffeeanalyzer.ui.components.AppSheet
import io.github.kallly.coffeeanalyzer.ui.components.CardBox
import io.github.kallly.coffeeanalyzer.ui.components.Chip
import io.github.kallly.coffeeanalyzer.ui.components.ChipGroup
import io.github.kallly.coffeeanalyzer.ui.components.Hint
import io.github.kallly.coffeeanalyzer.ui.components.Icons
import io.github.kallly.coffeeanalyzer.ui.components.LevelRow
import io.github.kallly.coffeeanalyzer.ui.components.MenuRow
import io.github.kallly.coffeeanalyzer.ui.components.PeriodPanel
import io.github.kallly.coffeeanalyzer.ui.components.PrimaryButton
import io.github.kallly.coffeeanalyzer.ui.components.periodText
import io.github.kallly.coffeeanalyzer.ui.components.QuietButton
import io.github.kallly.coffeeanalyzer.ui.components.Radar
import io.github.kallly.coffeeanalyzer.ui.components.RadarLegend
import io.github.kallly.coffeeanalyzer.ui.components.RadarSeries
import io.github.kallly.coffeeanalyzer.ui.components.ScreenPadding
import io.github.kallly.coffeeanalyzer.ui.components.SeriesStyle
import io.github.kallly.coffeeanalyzer.ui.components.TileGap
import io.github.kallly.coffeeanalyzer.ui.components.TopBar
import io.github.kallly.coffeeanalyzer.ui.history.EmptyCard
import io.github.kallly.coffeeanalyzer.ui.history.FilterButton
import io.github.kallly.coffeeanalyzer.ui.history.dayFormat
import io.github.kallly.coffeeanalyzer.ui.history.ratingRange
import io.github.kallly.coffeeanalyzer.ui.theme.LocalPalette
import io.github.kallly.coffeeanalyzer.ui.theme.Radius
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.Locale
import kotlin.coroutines.CoroutineContext
import kotlin.math.abs
import kotlin.math.round

enum class AnalysisTab(val label: String) { GOAL("Trouver un goût"), LEVERS("Leviers"), REGULAR("Régularité"), TRY("Essayer") }

class AnalysisActions(val again: (Brew) -> Unit = {}, val open: (String) -> Unit = {}, val group: (List<String>) -> Unit = {}, val attempt: (BrewPlan) -> Unit = {})

internal fun cups(n: Int) = if (n == 1) "1 café" else "$n cafés"
internal fun low(s: String) = s.lowercase(Locale.FRENCH)
private fun isPlain(b: Brew) = b.text("served_with").let { it == null || it == "black" }

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AnalysisScreen(lib: Library, recipes: Recipes, brews: List<Brew>, a: AnalysisActions, modifier: Modifier = Modifier, initial: AnalysisTab = AnalysisTab.GOAL, compute: CoroutineContext = Dispatchers.Default, /** Null si aucun serveur n'est activé. */ advisor: Advisor? = null, tolerances: Map<String, Double> = emptyMap()) {
    val done = remember(brews) { brews.filterNot { it.isDraft } }
    val machines = remember(done, lib) { done.groupBy { it.machineId }.entries.sortedByDescending { it.value.size }.map { Option(it.key, lib.machineName(it.value.first())) } }
    var tab by rememberSaveable { mutableStateOf(initial) }
    var picked by rememberSaveable { mutableStateOf<String?>(null) }
    var roast by rememberSaveable { mutableStateOf<String?>(null) }
    var milk by rememberSaveable { mutableStateOf(false) }
    var dates by rememberSaveable { mutableStateOf(Period().encode()) }
    val period = Period.decode(dates)
    var sheet by remember { mutableStateOf(false) }
    Column(modifier.fillMaxSize().background(LocalPalette.current.background)) {
        TopBar("Analyse") { if (done.isNotEmpty()) FilterButton(listOf(!period.isAll, milk, roast != null).count { it }) { sheet = true } }
        Column(Modifier.verticalScroll(rememberScrollState()).padding(horizontal = ScreenPadding).padding(bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(TileGap)) {
            if (done.isEmpty()) {
                CardBox(Modifier.fillMaxWidth()) {
                    Text("Rien à analyser pour l'instant", style = MaterialTheme.typography.titleLarge)
                    Hint("Termine un premier café et note son goût. Tu pourras ensuite chercher la recette d'un goût précis.", Modifier.padding(top = 4.dp))
                }
                return@Column
            }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                AnalysisTab.entries.forEach { t -> Chip(t.label, t == tab, { tab = t }) }
            }
            val machine = picked?.takeIf { m -> machines.any { it.id == m } } ?: machines.first().id
            if (machines.size > 1) ChipGroup(machines, machine, { if (it != null) picked = it })
            val own = done.filter { it.machineId == machine && period.accepts(it) }
            // Café noir et café au lait ne se comparent pas.
            val both = own.any(::isPlain) && own.any { !isPlain(it) }
            val served = if (both) own.filter { isPlain(it) != milk } else own
            val roastField = lib.catalog.beanField("roast")
            fun roastOf(b: Brew) = lib.bean(b)?.values?.get("roast")
            val roasts = roastField.choices.filter { o -> served.any { roastOf(it) == o.id } }
            val keep = roast?.takeIf { r -> roasts.any { it.id == r } }
            val shown = remember(done, machine, milk, keep, lib, dates) { if (keep == null) served else served.filter { roastOf(it) == keep } }
            val active = listOfNotNull(periodText(period).takeIf { !period.isAll }, "avec lait ou sucre".takeIf { both && milk }, keep?.let { k -> "torréfaction " + low(roasts.first { it.id == k }.label) })
            if (active.isNotEmpty()) Row(verticalAlignment = Alignment.CenterVertically) {
                Hint(active.joinToString(", ").replaceFirstChar { it.uppercase() } + " : ${cups(shown.size)}", Modifier.weight(1f))
                QuietButton("Tout voir", { dates = Period().encode(); milk = false; roast = null })
            }
            if (sheet) AppSheet({ sheet = false }) {
                PeriodPanel(period, { dates = it.encode() }, { sheet = false }) {
                    if (roasts.size > 1 || keep != null) { Text("Torréfaction", Modifier.padding(top = 14.dp, bottom = 6.dp), style = MaterialTheme.typography.titleSmall); ChipGroup(roasts, keep, { roast = it }) }
                    if (both) { Text("Servi", Modifier.padding(top = 14.dp, bottom = 6.dp), style = MaterialTheme.typography.titleSmall); ChipGroup(listOf(Option("no", "Noir"), Option("yes", "Avec lait ou sucre")), if (milk) "yes" else "no", { milk = it == "yes" }) }
                }
            }
            if (shown.isEmpty()) { EmptyCard("Aucun café sur cette période", "Change les filtres pour en voir plus."); return@Column }
            val analysis = remember(shown, recipes, lib) { Analysis(lib, recipes, shown) }
            val levers by produceState<Analysis.Levers?>(null, analysis) { value = null; value = withContext(compute) { analysis.levers() } }

            when (tab) {
                AnalysisTab.GOAL -> Goal(lib, recipes, done, analysis, levers, a) { target, aromas -> advisor?.let { PerfectCard(lib, it, PerfectAsk(machine, shown.map { b -> b.id }, target, aromas), shown, a) } }
                AnalysisTab.LEVERS -> { Levers(levers); advisor?.let { InsightCard(lib, it, Scope(machine, shown.map { b -> b.id }), shown, a) } }
                AnalysisTab.REGULAR -> Regular(lib, analysis, a)
                AnalysisTab.TRY -> Try(lib, recipes, shown, machine, keep, a, advisor, tolerances)
            }
        }
    }
}

/** Trois points et un mot : toujours affichés avec une conclusion. */
@Composable
internal fun ConfidenceLine(c: Confidence, detail: String) = Row(Modifier.padding(top = 4.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
    val p = LocalPalette.current
    Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) { repeat(3) { i -> Box(Modifier.size(8.dp).clip(CircleShape).background(if (i <= c.ordinal) p.ink else p.line)) } }
    Hint("${c.label}, $detail")
}

// ---- 1. Trouver un goût

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Goal(lib: Library, recipes: Recipes, brews: List<Brew>, analysis: Analysis, levers: Analysis.Levers?, a: AnalysisActions, server: @Composable (Map<String, Double>, List<String>) -> Unit) {
    val p = LocalPalette.current
    val axes = lib.catalog.radar
    val profiles = lib.catalog.taste.profiles
    var profile by rememberSaveable { mutableStateOf<String?>(profiles.first().id) }
    var values by rememberSaveable { mutableStateOf(axes.map { profiles.first().target[it.id] ?: 2.5 }) }
    var aromas by rememberSaveable { mutableStateOf(profiles.first().aromas) }
    var fine by rememberSaveable { mutableStateOf(false) }
    val result = remember(analysis, values, aromas) { analysis.search(axes.mapIndexed { i, c -> c.id to values[i] }.toMap(), aromas.toSet()) }
    val found = remember(result, levers, brews) {
        val s = result?.let { Toward(lib, recipes).steps(it.closest, axes.mapIndexed { i, c -> c.id to values[i] }.toMap(), brews, levers?.found.orEmpty()) }.orEmpty()
        // Déjà au goût voulu : on ne propose un changement que pour corriger un problème.
        if (result?.gap != null) s else s.filter { it.fixes != null }
    }
    // Déjà très proche : le refaire d'abord, le changement n'est qu'une finition.
    val near = result != null && result.distance <= .6 && found.none { it.fixes != null }
    val steps = if (near) emptyList() else found
    fun move(i: Int, v: Double) { val s = round(v * 2) / 2; if (values[i] != s) { values = values.toMutableList().also { it[i] = s }; profile = null } }

    CardBox(Modifier.fillMaxWidth()) {
        Text("Quel goût cherches-tu ?", style = MaterialTheme.typography.titleLarge)
        Hint("Choisis un profil ou déplace les pointes.", Modifier.padding(bottom = 8.dp))
        ChipGroup(profiles.map { Option(it.id, it.label) }, profile, { id ->
            profiles.firstOrNull { it.id == id }?.let { t -> profile = id; values = axes.map { c -> t.target[c.id] ?: 2.5 }; aromas = t.aromas }
        })
        val target = RadarSeries("Ce que tu cherches", values, p.target, SeriesStyle.DASHED)
        val series = listOfNotNull(result?.let { s -> RadarSeries("Ton café le plus proche", axes.map { s.closest.number(it.id) }, p.actual, fill = true) }, target)
        Radar(axes.map { it.shortLabel }, series, draggable = target, onDrag = ::move)
        RadarLegend(series.reversed())
        QuietButton(if (fine) "Masquer le réglage précis" else "Régler précisément, ajouter des arômes", { fine = !fine })
        if (fine) {
            axes.forEachIndexed { i, c -> LevelRow(c, Format.raw(round(values[i])), { v -> v?.toDoubleOrNull()?.let { move(i, it) } }, showLabel = true) }
            Text("Arômes voulus", Modifier.padding(top = 12.dp, bottom = 6.dp), style = MaterialTheme.typography.titleSmall)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                lib.catalog.taste.aromas.forEach { f -> Chip(f.label, f.id in aromas, { aromas = if (f.id in aromas) aromas - f.id else aromas + f.id; profile = null }, multi = true) }
            }
        } else if (aromas.isNotEmpty()) Hint("Arômes voulus : " + lib.catalog.taste.aromas.filter { it.id in aromas }.joinToString(", ") { low(it.label) })
    }
    if (result == null) {
        CardBox(Modifier.fillMaxWidth()) { Text("Aucun café avec assez de goûts notés", style = MaterialTheme.typography.titleLarge); Hint("Il en faut au moins trois sur le radar pour comparer.") }
        return
    }
    CardBox(Modifier.fillMaxWidth()) {
        Text(when { result.far -> "Pas encore obtenu : pars du plus proche"; steps.isNotEmpty() -> "Presque : pars de ce café"; else -> "Refais ce café" }, style = MaterialTheme.typography.titleLarge)
        Hint("${lib.bean(result.closest)?.name ?: "Café non précisé"}, ${result.closest.localTime.format(dayFormat)}" + (result.closest.number("rating")?.let { ", noté ${Format.number(it)}/10" } ?: ""))
        ConfidenceLine(result.confidence, "${low(result.closeness)}, comparé à ${cups(result.compared)}")
        result.gap?.let { g ->
            Text((if (g.missing > 0) "Pas assez : " else "En trop : ") + low(g.criterion.shortLabel) + ".", Modifier.padding(top = 8.dp))
        }
        if (steps.isNotEmpty()) StepPicker(steps, a)
        else if (near) found.firstOrNull()?.let { Hint("Pour affiner ensuite, sans garantie : ${low(it.label)}, de ${it.fromText} à ${it.toText}.", Modifier.padding(top = 2.dp)) }
        else if (result.gap != null) Hint("Aucun changement connu et pas encore essayé ne va clairement vers ce goût. L'onglet « Essayer » aide à en découvrir.", Modifier.padding(top = 4.dp))
        val (settings, aims) = result.lines.partition { it.factor.setting }
        Text(if (steps.isEmpty()) "Réglages" else "Réglages de départ", Modifier.padding(top = 20.dp), style = MaterialTheme.typography.titleMedium)
        settings.forEach { RecipeLine(it, result.compared) }
        if (aims.isNotEmpty()) { Text(if (steps.isEmpty()) "À viser pendant la préparation" else "Ce que ça donnait", Modifier.padding(top = 16.dp), style = MaterialTheme.typography.titleMedium); aims.forEach { RecipeLine(it, result.compared) } }
        if (result.lines.any { it.at != null && !it.neverVaried }) RadarBarLegend(result.near.size)
        if (steps.isEmpty()) PrimaryButton("Faire ce café", { a.again(result.closest) }, Modifier.fillMaxWidth().padding(top = 14.dp))
        else QuietButton("Refaire à l'identique", { a.again(result.closest) }, Modifier.fillMaxWidth().padding(top = 10.dp), icon = Icons.Repeat)
        QuietButton("Voir sa fiche", { a.open(result.closest.id) }, Modifier.fillMaxWidth())
    }
    server(axes.mapIndexed { i, c -> c.id to values[i] }.toMap(), aromas)
}

/** Un changement à la fois vers le goût cherché, le plus utile d'abord. */
@Composable
private fun StepPicker(steps: List<Step>, a: AnalysisActions) {
    val p = LocalPalette.current
    var picked by remember(steps) { mutableStateOf(0) }
    val s = steps[picked.coerceAtMost(steps.lastIndex)]
    Column(Modifier.fillMaxWidth().padding(top = 14.dp).clip(RoundedCornerShape(Radius.tile)).background(p.chip).padding(14.dp)) {
        Text("Un essai pour t'en rapprocher", style = MaterialTheme.typography.titleMedium)
        Text(s.label, Modifier.padding(top = 8.dp), style = MaterialTheme.typography.labelMedium, color = p.muted)
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(s.fromText, Modifier.weight(1f, fill = false), style = MaterialTheme.typography.titleMedium, color = p.muted)
            AppIcon(Icons.Next, "devient", tint = p.muted)
            Text(s.toText, Modifier.weight(1f, fill = false), style = MaterialTheme.typography.titleLarge, color = p.accent)
        }
        fun list(l: List<Pair<Criterion, Int>>) = l.joinToString(", ") { (c, way) -> "${low(c.shortLabel)} en ${if (way > 0) "hausse" else "baisse"}" }
        s.fixes?.let { Text("Peut corriger : ${low(it)}.", Modifier.padding(top = 8.dp)) }
        if (s.helps.isNotEmpty()) Text("Effet possible : ${list(s.helps)}.", Modifier.padding(top = if (s.fixes == null) 8.dp else 2.dp))
        if (s.watch.isNotEmpty()) Text("À surveiller : ${list(s.watch)}.", Modifier.padding(top = 2.dp))
        Text("C'est un essai, pas une garantie.", Modifier.padding(top = 10.dp), style = MaterialTheme.typography.titleSmall)
        Hint(if (s.seen != null) "Tendance vue sur ${cups(s.seen!!)} à toi : le prochain peut être différent." else "Basé sur un repère général : ton café, ton moulin et ta machine peuvent réagir autrement.", Modifier.padding(top = 2.dp))
        if (s.aim) Hint("Garde les mêmes réglages et arrête la tasse à ${s.toText}.")
        PrimaryButton("Essayer ce changement", { if (s.aim) a.again(s.base) else a.attempt(s.plan) }, Modifier.fillMaxWidth().padding(top = 12.dp))
    }
    if (steps.size > 1) {
        Hint("Une seule chose à la fois. Autres pistes :", Modifier.padding(top = 10.dp, bottom = 6.dp))
        ChipGroup(steps.mapIndexed { i, o -> Option("$i", o.label) }, "$picked", { if (it != null) picked = it.toInt() })
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun RadarBarLegend(near: Int) = FlowRow(Modifier.padding(top = 14.dp), horizontalArrangement = Arrangement.spacedBy(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
    val p = LocalPalette.current
    @Composable fun item(text: String, mark: @Composable () -> Unit) = Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) { mark(); Hint(text) }
    item("Ce café") { Box(Modifier.size(12.dp).clip(CircleShape).background(p.actual)) }
    if (near > 1) item("Les $near plus proches") { Box(Modifier.size(22.dp, 8.dp).clip(CircleShape).background(p.actual.copy(alpha = .4f))) }
    item("Tout ce que tu as essayé") { Box(Modifier.size(22.dp, 8.dp).clip(CircleShape).background(p.chip)) }
}

@Composable
private fun RecipeLine(l: Analysis.Line, compared: Int) = Column(Modifier.fillMaxWidth().padding(top = 10.dp)) {
    val p = LocalPalette.current
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(l.factor.label, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium, color = p.muted)
        Text(l.value, style = MaterialTheme.typography.titleSmall)
    }
    val tried = l.tried
    val at = l.at
    when {
        at == null || tried == null || l.neverVaried -> Unit
        else -> {
            Canvas(Modifier.fillMaxWidth().padding(vertical = 5.dp).height(14.dp).semantics { contentDescription = "Essayé de ${l.lowText} à ${l.highText}. Cafés les plus proches : ${l.zoneText ?: l.value}." }) {
                val r = 7.dp.toPx(); val h = 8.dp.toPx(); val y = (size.height - h) / 2
                fun x(v: Double) = r + ((v - tried.start) / (tried.endInclusive - tried.start)).toFloat() * (size.width - 2 * r)
                drawRoundRect(p.chip, Offset(0f, y), Size(size.width, h), CornerRadius(h / 2))
                l.zone?.let { z -> drawRoundRect(p.actual.copy(alpha = .4f), Offset(x(z.start) - h / 2, y), Size(x(z.endInclusive) - x(z.start) + h, h), CornerRadius(h / 2)) }
                drawCircle(p.card, r + 2.dp.toPx(), Offset(x(at), size.height / 2)); drawCircle(p.actual, r, Offset(x(at), size.height / 2))
            }
            Row { Hint(l.lowText.orEmpty(), Modifier.weight(1f)); Hint(l.highText.orEmpty()) }
        }
    }
    when {
        l.neverVaried -> if (compared > 1) Hint("Toujours pareil jusqu'ici")
        l.loose -> Hint("Compte peu pour ce goût")
        at == null && l.zoneText != null -> Hint("Marche aussi : ${low(l.zoneText!!)}")
    }
}

// ---- 2. Ce qui change le goût

private fun direction(f: Factor, up: Boolean) = if (f.optionId != null) f.label else direction(f.label, f.type, up)

internal fun direction(label: String, type: ValueType, up: Boolean) = when {
    type == ValueType.GRIND -> "$label plus ${if (up) "grossière" else "fine"}"
    else -> "$label en ${if (up) "hausse" else "baisse"}"
}

@Composable
private fun Levers(levers: Analysis.Levers?) {
    when {
        levers == null -> CardBox(Modifier.fillMaxWidth()) { Text("Calcul en cours…") }
        !levers.enough -> CardBox(Modifier.fillMaxWidth()) {
            Text("Encore trop tôt pour conclure", style = MaterialTheme.typography.titleLarge)
            Hint("${cups(levers.rated)} avec un goût noté sur ${Analysis.MIN_LEVER} au minimum. En changeant un seul réglage à la fois, tu iras plus vite.", Modifier.padding(top = 4.dp))
        }
        levers.found.isEmpty() -> CardBox(Modifier.fillMaxWidth()) {
            Text("Aucun effet net pour l'instant", style = MaterialTheme.typography.titleLarge)
            Hint("Sur ${cups(levers.rated)}, rien ne dépasse le hasard. Ce n'est pas une preuve d'absence d'effet.", Modifier.padding(top = 4.dp))
        }
        else -> {
            Hint("Ce qui change vraiment le goût, d'après ${cups(levers.rated)}. On compare chaque café à ceux du même paquet.", Modifier.padding(horizontal = 2.dp))
            levers.found.forEach { LeverCard(it) }
        }
    }
    if (levers != null && levers.never.isNotEmpty()) CardBox(Modifier.fillMaxWidth()) {
        Text("Jamais changé", style = MaterialTheme.typography.titleMedium)
        Text(levers.never.joinToString(", ") { it.label })
        Hint("Impossible de savoir si ça joue sur le goût tant que tu n'as pas essayé autre chose.", Modifier.padding(top = 2.dp))
    }
}

@Composable
private fun LeverCard(l: Analysis.Lever) = CardBox(Modifier.fillMaxWidth()) {
    val p = LocalPalette.current
    val option = l.factor.optionId != null
    Text(if (option) "${l.factor.label} : ${low(l.highText.orEmpty())}" else direction(l.factor, true), style = MaterialTheme.typography.titleLarge)
    val amount = Format.number(round(abs(l.effect) * 2) / 2)
    Text("${l.taste.shortLabel} en ${if (l.effect > 0) "hausse" else "baisse"}, d'environ $amount point${if (abs(l.effect) >= 1.75) "s" else ""}", Modifier.padding(top = 2.dp), style = MaterialTheme.typography.titleSmall)
    if (l.also.isNotEmpty()) Hint("Aussi : " + l.also.joinToString(", ") { (c, e) -> "${low(c.shortLabel)} en ${if (e > 0) "hausse" else "baisse"}" })
    ConfidenceLine(l.confidence, "vu sur ${cups(l.count)}")
    val max = l.taste.max.takeIf { it > 0 } ?: 10.0
    Row(Modifier.padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Column(Modifier.height(130.dp), Arrangement.SpaceBetween, Alignment.End) { Hint(Format.number(max)); Hint("0") }
        Canvas(Modifier.weight(1f).height(130.dp).semantics { contentDescription = "Chaque point est un café. ${l.taste.label} selon ${low(l.factor.label)}." }) {
            val r = 5.dp.toPx(); val pad = 9.dp.toPx()
            val lo = l.points.minOf { it.first }; val hi = l.points.maxOf { it.first }
            fun x(v: Double) = pad + ((v - lo) / (hi - lo)).toFloat() * (size.width - 2 * pad)
            fun y(v: Double) = size.height - pad - (v.coerceIn(0.0, max) / max).toFloat() * (size.height - 2 * pad)
            for (k in 0..5) drawLine(p.line, Offset(0f, y(max * k / 5)), Offset(size.width, y(max * k / 5)), 1.dp.toPx())
            l.points.forEach { (a, b) -> drawCircle(p.actual.copy(alpha = .55f), r, Offset(x(a), y(b))) }
            drawLine(p.target, Offset(x(lo), y(l.line.first)), Offset(x(hi), y(l.line.second)), 3.dp.toPx())
        }
    }
    Row(Modifier.padding(start = 22.dp, top = 2.dp)) { Hint(if (option) "Autre" else l.lowText.orEmpty(), Modifier.weight(1f)); Hint(l.highText.orEmpty()) }
    Hint("${l.taste.shortLabel} de chaque café (points) et tendance (trait).", Modifier.padding(top = 6.dp))
    l.mixedWith?.let { Text("Attention : tu changeais « ${low(it)} » en même temps. L'effet peut venir de l'un ou de l'autre.", Modifier.padding(top = 6.dp), style = MaterialTheme.typography.bodyMedium) }
    if (!l.factor.setting) Hint("C'est une mesure, pas un réglage : cherche ce qui la fait varier.", Modifier.padding(top = 4.dp))
}

// ---- 3. Régularité

@Composable
private fun Regular(lib: Library, analysis: Analysis, a: AnalysisActions) {
    val p = LocalPalette.current
    val r = analysis.regularity()
    if (r == null) {
        CardBox(Modifier.fillMaxWidth()) {
            Text("Pas encore de recette refaite", style = MaterialTheme.typography.titleLarge)
            Hint("Refais un café avec les mêmes réglages et note son goût : tu sauras si un écart vient de la recette ou du hasard.", Modifier.padding(top = 4.dp))
        }
        return
    }
    val rating = r.rating
    // Même échelle pour juger : la note sur 10 vaut deux fois un goût sur 5.
    val typical = rating?.div(2) ?: r.taste ?: 0.0
    CardBox(Modifier.fillMaxWidth()) {
        Text(when { typical <= .3 -> "Résultats très réguliers"; typical <= .6 -> "Résultats assez réguliers"; else -> "Tes cafés varient, même à recette égale" }, style = MaterialTheme.typography.titleLarge)
        if (rating != null) Text("Entre deux cafés identiques, ta note change de ${Format.number(round(rating * 10) / 10)} point${if (rating >= 1.95) "s" else ""} en moyenne.", Modifier.padding(top = 4.dp))
        ConfidenceLine(r.confidence, "${if (r.groups.size == 1) "1 recette refaite" else "${r.groups.size} recettes refaites"}, ${cups(r.count)}")
    }
    val tastes = r.gaps.filter { it.criterion.type == ValueType.SCALE }.sortedByDescending { it.average }
    if (tastes.isNotEmpty()) CardBox(Modifier.fillMaxWidth()) {
        Text("Écart moyen par goût", style = MaterialTheme.typography.titleLarge)
        Hint("Un changement plus petit que ça peut n'être que du hasard.")
        tastes.forEach { GapBar(it.criterion, it.average) }
    }
    CardBox(Modifier.fillMaxWidth()) {
        Text("Recettes refaites", style = MaterialTheme.typography.titleLarge)
        r.groups.forEach { g -> MenuRow("${g.size} fois, ${ratingRange(g)}", listOfNotNull(lib.bean(g.first())?.name, g.first().localTime.format(dayFormat)).joinToString(", dès le "), { a.group(g.map { it.id }) }) }
    }
}

// ---- 4. Essayer autre chose

@Composable
private fun Try(lib: Library, recipes: Recipes, brews: List<Brew>, machineId: String, roast: String?, a: AnalysisActions, advisor: Advisor?, tolerances: Map<String, Double>) {
    val p = LocalPalette.current
    val machine = lib.machines.firstOrNull { it.id == machineId && !it.archived }
    val beans = lib.beans.filter { !it.archived && (roast == null || it.values["roast"] == roast) }
    var beanId by rememberSaveable { mutableStateOf<String?>(null) }
    var cups by rememberSaveable { mutableStateOf<String?>(null) }
    var page by rememberSaveable { mutableStateOf(0) }
    var amount by rememberSaveable { mutableStateOf(1) }
    val many = if (advisor == null) 1 else amount
    val bean = beanId?.takeIf { id -> beans.any { it.id == id } }
    val sizes = brews.mapNotNull { it.number("cups") }.distinct().sorted()
    val plan = remember(lib, recipes, brews, machine, bean, cups) { machine?.let { Variations(lib, recipes).propose(it, brews, bean, cups?.toDoubleOrNull()) } }

    CardBox(Modifier.fillMaxWidth()) {
        Text(if (many == 1) "Change une seule chose" else "Change $many choses à la fois", style = MaterialTheme.typography.titleLarge)
        Hint(if (many == 1) "Le but n'est pas le meilleur café, mais d'apprendre ce que change chaque réglage." else "On explore plus vite, mais il faut plusieurs essais pour savoir quel changement a compté.")
        if (advisor != null) { Text("Combien de changements ?", Modifier.padding(top = 12.dp, bottom = 6.dp), style = MaterialTheme.typography.titleSmall); ChipGroup(listOf(Option("1", "Un"), Option("2", "Deux"), Option("3", "Trois")), "$many", { if (it != null) amount = it.toInt() }) }
        if (beans.size > 1) { Text("Avec quel café ?", Modifier.padding(top = 12.dp, bottom = 6.dp), style = MaterialTheme.typography.titleSmall); ChipGroup(beans.map { Option(it.id, it.name) }, bean, { beanId = it; page = 0 }) }
        if (sizes.size > 1) { Text("Pour combien de tasses ?", Modifier.padding(top = 12.dp, bottom = 6.dp), style = MaterialTheme.typography.titleSmall); ChipGroup(sizes.map { Option(Format.raw(it), Format.number(it)) }, cups, { cups = it; page = 0 }) }
        if (many == 1) plan?.let { t ->
            Text("Recette de départ", Modifier.padding(top = 14.dp), style = MaterialTheme.typography.titleSmall)
            Hint("${lib.bean(t.base)?.name ?: "Café non précisé"}, ${t.base.localTime.format(dayFormat)}" + (t.base.number("rating")?.let { ", noté ${Format.number(it)}/10" } ?: ""))
            if (!t.sameBean) Hint("Faite avec un autre paquet : le goût peut aussi changer pour cette raison.")
            if (!t.sameCups) Hint("Faite pour un autre nombre de tasses.")
        }
    }
    if (many > 1 && advisor != null) {
        RemoteTry(lib, advisor, VariationAsk(machineId, brews.map { it.id }, many, bean, cups?.toDoubleOrNull(), tolerances), brews, a)
        return
    }
    val ideas = plan?.ideas.orEmpty()
    if (ideas.isEmpty()) CardBox(Modifier.fillMaxWidth()) {
        Text("Pas d'idée pour l'instant", style = MaterialTheme.typography.titleLarge)
        Hint(if (machine == null) "Cette cafetière n'est plus dans tes réglages." else "Remplis plus de réglages sur ton prochain café : l'appli ne varie que ce qu'elle connaît.", Modifier.padding(top = 4.dp))
    }
    if (ideas.isEmpty()) return
    val pages = (ideas.size + 2) / 3
    ideas.drop(page % pages * 3).take(3).forEach { v ->
        CardBox(Modifier.fillMaxWidth()) {
            Text(v.label, style = MaterialTheme.typography.titleMedium, color = p.muted)
            Row(Modifier.padding(top = 2.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(v.fromText, style = MaterialTheme.typography.titleLarge, color = p.muted)
                AppIcon(Icons.Next, "devient", tint = p.muted)
                Text(v.toText, style = MaterialTheme.typography.headlineSmall, color = p.accent)
            }
            v.criterion.learn?.let { Text(it, Modifier.padding(top = 8.dp)) }
            Hint(when (v.tries) { 0 -> "Jamais changé sur cette cafetière."; 1 -> "Changé une seule fois jusqu'ici."; else -> "Changé ${v.tries} fois, mais jamais dans cette recette." }, Modifier.padding(top = 4.dp))
            PrimaryButton("Faire ce café", { a.attempt(v.plan) }, Modifier.fillMaxWidth().padding(top = 12.dp))
        }
    }
    if (pages > 1) QuietButton("Voir d'autres idées", { page++ }, Modifier.fillMaxWidth(), icon = Icons.Repeat)
}

@Composable
private fun GapBar(c: Criterion, v: Double) = Row(Modifier.fillMaxWidth().padding(top = 10.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
    val p = LocalPalette.current
    Text(c.shortLabel, Modifier.width(92.dp), style = MaterialTheme.typography.bodyMedium)
    Canvas(Modifier.weight(1f).height(10.dp)) {
        drawRoundRect(p.chip, cornerRadius = CornerRadius(size.height / 2))
        if (v > 0) drawRoundRect(p.actual, size = Size((v / c.max).toFloat() * size.width, size.height), cornerRadius = CornerRadius(size.height / 2))
    }
    Text(Format.number(round(v * 10) / 10), Modifier.width(30.dp), style = MaterialTheme.typography.titleSmall)
}

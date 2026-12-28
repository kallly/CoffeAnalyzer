package io.github.kallly.coffeeanalyzer.ui.analysis

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import io.github.kallly.coffeeanalyzer.core.Brew
import io.github.kallly.coffeeanalyzer.core.BrewForm
import io.github.kallly.coffeeanalyzer.core.BrewPlan
import io.github.kallly.coffeeanalyzer.core.Confidence
import io.github.kallly.coffeeanalyzer.core.Criterion
import io.github.kallly.coffeeanalyzer.core.Curve
import io.github.kallly.coffeeanalyzer.core.Format
import io.github.kallly.coffeeanalyzer.core.Insights
import io.github.kallly.coffeeanalyzer.core.Library
import io.github.kallly.coffeeanalyzer.core.Link
import io.github.kallly.coffeeanalyzer.core.Option
import io.github.kallly.coffeeanalyzer.core.Perfect
import io.github.kallly.coffeeanalyzer.core.PerfectAsk
import io.github.kallly.coffeeanalyzer.core.RemoteIdeas
import io.github.kallly.coffeeanalyzer.core.Scope
import io.github.kallly.coffeeanalyzer.core.Stage
import io.github.kallly.coffeeanalyzer.core.VariationAsk
import io.github.kallly.coffeeanalyzer.data.Advisor
import io.github.kallly.coffeeanalyzer.data.ServerException
import io.github.kallly.coffeeanalyzer.ui.components.AppIcon
import io.github.kallly.coffeeanalyzer.ui.components.CardBox
import io.github.kallly.coffeeanalyzer.ui.components.ChipGroup
import io.github.kallly.coffeeanalyzer.ui.components.Hint
import io.github.kallly.coffeeanalyzer.ui.components.Icons
import io.github.kallly.coffeeanalyzer.ui.components.PrimaryButton
import io.github.kallly.coffeeanalyzer.ui.components.QuietButton
import io.github.kallly.coffeeanalyzer.ui.components.Radar
import io.github.kallly.coffeeanalyzer.ui.components.RadarBand
import io.github.kallly.coffeeanalyzer.ui.components.RadarLegend
import io.github.kallly.coffeeanalyzer.ui.components.RadarSeries
import io.github.kallly.coffeeanalyzer.ui.components.SeriesStyle
import io.github.kallly.coffeeanalyzer.ui.history.dayFormat
import io.github.kallly.coffeeanalyzer.ui.theme.LocalPalette
import kotlin.math.abs

private sealed interface Answer<out T> {
    data object Waiting : Answer<Nothing>
    data class Failed(val message: String, val retry: () -> Unit) : Answer<Nothing>
    data class Done<T>(val value: T) : Answer<T>
}

/** Pose la question à l'affichage, et la repose si elle change. */
@Composable
private fun <T> rememberAnswer(question: Any, ask: suspend () -> T): Answer<T> {
    var attempt by remember(question) { mutableStateOf(0) }
    var answer by remember(question) { mutableStateOf<Answer<T>>(Answer.Waiting) }
    LaunchedEffect(question, attempt) {
        answer = Answer.Waiting
        answer = try { Answer.Done(ask()) } catch (e: ServerException) { Answer.Failed(e.message.orEmpty()) { attempt++ } }
    }
    return answer
}

@Composable
private fun <T> AnswerBox(answer: Answer<T>, waiting: String, content: @Composable (T) -> Unit) = when (answer) {
    Answer.Waiting -> Hint(waiting, Modifier.padding(top = 8.dp))
    is Answer.Failed -> Column(Modifier.padding(top = 8.dp)) {
        Text(answer.message)
        Hint("Le reste de l'analyse se fait sur le téléphone et reste disponible.")
        QuietButton("Réessayer", answer.retry)
    }
    is Answer.Done -> content(answer.value)
}

/** Une recette du serveur n'est montrée que si l'appli peut vraiment la faire. */
private fun usable(lib: Library, base: Brew?, changes: Map<String, String>): Boolean {
    val machine = lib.machines.firstOrNull { it.id == base?.machineId && !it.archived } ?: return false
    val fields = BrewForm(lib.catalog).available(machine, Stage.PREP).associateBy { it.id }
    return changes.all { (id, v) -> fields[id]?.let { f -> if (f.choices.isEmpty()) v.toDoubleOrNull() != null else f.choices.any { it.id == v } } == true }
}

@Composable
private fun Change(lib: Library, base: Brew, id: String, to: String) {
    val p = LocalPalette.current
    val c = lib.catalog.criterion(id)
    Column {
        Text(c.label, style = MaterialTheme.typography.labelMedium, color = p.muted)
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(lib.value(c, base) ?: "vide", style = MaterialTheme.typography.titleMedium, color = p.muted)
            AppIcon(Icons.Next, "devient", tint = p.muted)
            Text(lib.format.value(c, to, lib.grinder(base)), style = MaterialTheme.typography.titleLarge, color = p.accent)
        }
    }
}

private fun tenth(v: Double) = Format.number(kotlin.math.round(v * 10) / 10)
private fun origin(lib: Library, b: Brew) = "${lib.bean(b)?.name ?: "Café non précisé"}, ${b.localTime.format(dayFormat)}"

// ---- Café parfait

@Composable
internal fun PerfectCard(lib: Library, advisor: Advisor, ask: PerfectAsk, brews: List<Brew>, a: AnalysisActions, start: Boolean = false) = CardBox(Modifier.fillMaxWidth()) {
    var asked by remember(ask) { mutableStateOf(start) }
    Text("Une meilleure recette ?", style = MaterialTheme.typography.titleLarge)
    if (!asked) {
        Hint("Le serveur peut calculer une recette plus proche de ce goût, même si tu ne l'as jamais faite.")
        PrimaryButton("Demander au serveur", { asked = true }, Modifier.fillMaxWidth().padding(top = 12.dp))
        return@CardBox
    }
    AnswerBox(rememberAnswer(ask) { advisor.perfect(ask) }, "Calcul en cours… La première fois peut prendre une minute.") { PerfectResult(lib, ask, it, brews, a) }
}

@Composable
private fun PerfectResult(lib: Library, ask: PerfectAsk, r: Perfect, brews: List<Brew>, a: AnalysisActions) {
    val p = LocalPalette.current
    val recipes = r.recipes.filter { x -> usable(lib, brews.firstOrNull { it.id == x.base }, x.changes) }
    if (recipes.isEmpty()) {
        Text("Pas encore de recette fiable", Modifier.padding(top = 8.dp), style = MaterialTheme.typography.titleSmall)
        Hint("Sur ${cups(r.count)}, tes réglages n'expliquent pas encore ces goûts mieux que la moyenne. Varie-les avec « Essayer », puis redemande.")
        return
    }
    var index by rememberSaveable(ask) { mutableStateOf(0) }
    val x = recipes[index.coerceAtMost(recipes.lastIndex)]
    val base = brews.first { it.id == x.base }
    if (recipes.size > 1) ChipGroup(recipes.indices.map { Option("$it", "Idée ${it + 1}") }, "$index", { if (it != null) index = it.toInt() }, Modifier.padding(top = 10.dp))
    val axes = lib.catalog.radar
    val by = x.tastes.associateBy { it.taste }
    val band = RadarBand("Marge d'erreur", axes.map { by[it.id]?.low }, axes.map { by[it.id]?.high }, p.actual)
    val series = listOf(RadarSeries("Ce que tu cherches", axes.map { ask.target[it.id] }, p.target, SeriesStyle.DASHED), RadarSeries("Goût prévu", axes.map { by[it.id]?.mean }, p.actual))
    Radar(axes.map { it.shortLabel }, series, Modifier.padding(top = 8.dp), band = band)
    RadarLegend(series, band)
    ConfidenceLine(Confidence.entries[x.confidence.coerceIn(0, 2)], if (x.near == 0) "aucun café proche de cette recette" else "${cups(x.near)} proche${if (x.near > 1) "s" else ""} de cette recette")
    by["rating"]?.takeIf { it.solid }?.let { Text("Note prévue : entre ${Format.number(it.low)} et ${Format.number(it.high)} sur 10", Modifier.padding(top = 8.dp)) }
    Text("Pars de ce café", Modifier.padding(top = 14.dp), style = MaterialTheme.typography.titleMedium)
    Hint(origin(lib, base))
    Column(Modifier.padding(top = 10.dp), Arrangement.spacedBy(10.dp)) { x.changes.forEach { (id, v) -> Change(lib, base, id, v) } }
    if (r.missing.isNotEmpty()) Hint("Pas encore prévisible : ${r.missing.joinToString(", ") { low(lib.catalog.criterion(it).shortLabel) }}. Pour ces goûts, c'est la moyenne du paquet.", Modifier.padding(top = 12.dp))
    PrimaryButton("Faire ce café", { a.attempt(BrewPlan(base, x.beanId, x.changes)) }, Modifier.fillMaxWidth().padding(top = 14.dp))
}

// ---- Courbes et liens

@Composable
internal fun InsightCard(lib: Library, advisor: Advisor, ask: Scope, brews: List<Brew>, a: AnalysisActions) = CardBox(Modifier.fillMaxWidth()) {
    Text("Vu par le serveur", style = MaterialTheme.typography.titleLarge)
    AnswerBox(rememberAnswer(ask) { advisor.insights(ask) }, "Calcul en cours… La première fois peut prendre une minute.") { InsightResult(lib, it, brews, a) }
}

@Composable
private fun InsightResult(lib: Library, r: Insights, brews: List<Brew>, a: AnalysisActions) {
    val best = r.tastes.filter { it.valid }.maxByOrNull { 1 - it.error / it.plainError } ?: r.tastes.firstOrNull()
    if (best == null) { Hint("Note le goût de quelques cafés pour commencer."); return }
    var picked by rememberSaveable { mutableStateOf<String?>(null) }
    val t = r.tastes.firstOrNull { it.taste == picked } ?: best
    val c = lib.catalog.criterion(t.taste)
    Hint("Quel goût regarder ?", Modifier.padding(bottom = 6.dp))
    ChipGroup(r.tastes.map { Option(it.taste, lib.catalog.criterion(it.taste).shortLabel) }, t.taste, { if (it != null) picked = it })
    val error = tenth(t.error); val plain = tenth(t.plainError)
    if (t.valid) {
        Text("Tes réglages permettent de le prévoir à $error point${if (t.error >= 2) "s" else ""} près.", Modifier.padding(top = 12.dp), style = MaterialTheme.typography.titleSmall)
        Hint("Contre $plain avec la simple moyenne du paquet. Vérifié sur ${cups(t.count)}, chacun prévu sans l'avoir vu.")
        t.curves.forEach { CurveChart(lib, it, c) }
    } else {
        Text("Pas encore prévisible", Modifier.padding(top = 12.dp), style = MaterialTheme.typography.titleSmall)
        Hint("Sur ${cups(t.count)}, tes réglages ne disent rien de plus que la moyenne du paquet.")
    }
    val links = r.links.filter { it.taste == t.taste }.sortedWith(compareBy({ !it.sure }, { -abs(it.r) })).distinctBy { it.factor }.take(5)
    if (links.isNotEmpty()) {
        Text("Ce qui bouge avec ce goût", Modifier.padding(top = 18.dp), style = MaterialTheme.typography.titleMedium)
        Hint("À paquet égal. Bouger ensemble ne prouve pas que l'un cause l'autre.")
        links.forEach { LinkRow(lib, it) }
    }
    val odd = r.odd.filter { id -> brews.any { it.id == id } }
    if (odd.isNotEmpty()) {
        Text(if (odd.size == 1) "1 café mis de côté" else "${odd.size} cafés mis de côté", Modifier.padding(top = 18.dp), style = MaterialTheme.typography.titleMedium)
        Hint("Leur goût ne ressemble pas du tout à ce que donnent d'habitude ces réglages. Erreur de saisie ou raté ?")
        odd.take(3).forEach { id -> QuietButton(origin(lib, brews.first { it.id == id }), { a.open(id) }) }
    }
}

@Composable
private fun CurveChart(lib: Library, curve: Curve, taste: Criterion) {
    val p = LocalPalette.current
    val c = lib.catalog.criterion(curve.factor)
    val grinder = lib.grinders.firstOrNull { it.id == curve.grinderId }
    val text = curve.points.map { lib.format.value(c, it.raw, grinder) }
    val max = taste.max.takeIf { it > 0 } ?: 5.0
    val peak = curve.points.indices.maxBy { curve.points[it].y }
    Text("Selon ${low(c.label)}", Modifier.padding(top = 16.dp), style = MaterialTheme.typography.titleMedium)
    val span = curve.points.maxOf { it.y } - curve.points.minOf { it.y }
    // Le sens en mots : la courbe seule se lit moins vite.
    Hint(
        when {
            curve.choice -> "Le plus haut avec : ${low(text[peak])}"
            peak in 1 until curve.points.lastIndex && curve.points[peak].y - maxOf(curve.points.first().y, curve.points.last().y) > span * .25 -> "Le plus haut vers ${low(text[peak])}"
            else -> "De ${tenth(curve.points.first().y)} à ${tenth(curve.points.last().y)} quand on passe de ${low(text.first())} à ${low(text.last())}"
        },
    )
    Row(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Column(Modifier.height(120.dp), Arrangement.SpaceBetween, Alignment.End) { Hint(Format.number(max)); Hint("0") }
        Canvas(Modifier.weight(1f).height(120.dp).semantics { contentDescription = "${taste.label} selon ${low(c.label)} : " + curve.points.indices.joinToString(", ") { "${text[it]}, ${tenth(curve.points[it].y)}" } }) {
            val pad = 9.dp.toPx()
            val n = curve.points.size
            fun x(i: Int) = pad + (size.width - 2 * pad) * i / (n - 1)
            fun y(v: Double) = size.height - pad - (v / max).toFloat() * (size.height - 2 * pad)
            for (k in 0..5) drawLine(p.line, Offset(0f, y(max * k / 5)), Offset(size.width, y(max * k / 5)), 1.dp.toPx())
            val w = 3.dp.toPx()
            if (curve.choice) curve.points.forEachIndexed { i, q ->
                drawLine(p.actual.copy(alpha = .4f), Offset(x(i), y(q.low)), Offset(x(i), y(q.high)), 10.dp.toPx(), StrokeCap.Round)
                drawCircle(p.card, 7.dp.toPx(), Offset(x(i), y(q.y))); drawCircle(p.actual, 5.dp.toPx(), Offset(x(i), y(q.y)))
            } else {
                drawPath(Path().apply {
                    curve.points.forEachIndexed { i, q -> if (i == 0) moveTo(x(i), y(q.high)) else lineTo(x(i), y(q.high)) }
                    for (i in n - 1 downTo 0) lineTo(x(i), y(curve.points[i].low))
                    close()
                }, p.actual.copy(alpha = .25f))
                for (i in 1 until n) drawLine(p.actual, Offset(x(i - 1), y(curve.points[i - 1].y)), Offset(x(i), y(curve.points[i].y)), w, StrokeCap.Round)
            }
        }
    }
    Row(Modifier.padding(start = 20.dp, top = 2.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) { Hint(text.first(), Modifier.weight(1f)); Hint(text.last()) }
}

@Composable
private fun LinkRow(lib: Library, l: Link) = Column(Modifier.fillMaxWidth().padding(top = 10.dp)) {
    val p = LocalPalette.current
    val c = lib.catalog.criterion(l.factor)
    val name = l.option?.let { o -> "${c.label} : ${low(c.choices.firstOrNull { it.id == o }?.label ?: o)}" } ?: direction(c.label, c.type, true)
    val word = if (!l.sure) "pas sûr" else "${low(lib.catalog.criterion(l.taste).shortLabel)} en ${if (l.r > 0) "hausse" else "baisse"}"
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(name, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium, color = if (l.sure) p.ink else p.muted)
        Text(word, style = MaterialTheme.typography.labelMedium, color = p.muted)
    }
    Canvas(Modifier.fillMaxWidth().padding(vertical = 4.dp).height(10.dp)) {
        val mid = size.width / 2
        drawRoundRect(p.chip, Offset.Zero, size, CornerRadius(size.height / 2))
        val w = abs(l.r).toFloat() * mid
        drawRoundRect(if (!l.sure) p.muted.copy(alpha = .35f) else if (l.r > 0) p.target else p.actual, Offset(if (l.r > 0) mid else mid - w, 0f), Size(w, size.height), CornerRadius(3.dp.toPx()))
        drawLine(p.ink, Offset(mid, 0f), Offset(mid, size.height), 2.dp.toPx())
    }
}

// ---- Essais à plusieurs changements

@Composable
internal fun RemoteTry(lib: Library, advisor: Advisor, ask: VariationAsk, brews: List<Brew>, a: AnalysisActions) {
    val answer = rememberAnswer(ask) { advisor.variations(ask) }
    if (answer !is Answer.Done) { CardBox(Modifier.fillMaxWidth()) { AnswerBox(answer, "Le serveur cherche des essais utiles…") {} }; return }
    val r: RemoteIdeas = answer.value
    val base = brews.firstOrNull { it.id == r.base }
    val ideas = r.ideas.filter { usable(lib, base, it.changes) }
    if (base == null || ideas.isEmpty()) {
        CardBox(Modifier.fillMaxWidth()) { Text("Pas d'idée pour l'instant", style = MaterialTheme.typography.titleLarge); Hint("Remplis plus de réglages sur ton prochain café, ou demande moins de changements.") }
        return
    }
    Hint("Recette de départ : ${origin(lib, base)}" + (base.number("rating")?.let { ", noté ${Format.number(it)}/10" } ?: ""))
    ideas.forEach { idea ->
        CardBox(Modifier.fillMaxWidth()) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) { idea.changes.forEach { (id, v) -> Change(lib, base, id, v) } }
            val names = idea.changes.keys.filter { idea.tries[it] == 0 }.map { low(lib.catalog.criterion(it).label) }
            Text(
                when {
                    idea.apart != null -> "D'habitude, tu changes ${idea.apart!!.joinToString(" et ") { low(lib.catalog.criterion(it).label) }} ensemble. Les séparer dira lequel compte."
                    names.isNotEmpty() -> "Jamais changé jusqu'ici : ${names.joinToString(", ")}."
                    else -> "Cette combinaison n'a jamais été faite."
                },
                Modifier.padding(top = 10.dp),
            )
            val expect = idea.expect.entries.sortedByDescending { abs(it.value) }.take(3)
            if (expect.isNotEmpty()) Hint("Le serveur s'attend à : " + expect.joinToString(", ") { (t, d) -> "${low(lib.catalog.criterion(t).shortLabel)} ${if (d > 0) "+" else "−"}${Format.number(abs(d))}" }, Modifier.padding(top = 4.dp))
            PrimaryButton("Faire ce café", { a.attempt(BrewPlan(base, ask.bean ?: base.beanId, idea.changes)) }, Modifier.fillMaxWidth().padding(top = 12.dp))
        }
    }
}

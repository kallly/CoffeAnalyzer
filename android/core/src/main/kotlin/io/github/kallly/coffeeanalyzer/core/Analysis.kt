package io.github.kallly.coffeeanalyzer.core

import kotlin.math.abs
import kotlin.math.sqrt
import kotlin.random.Random

enum class Confidence(val label: String) { LOW("Confiance faible"), MEDIUM("Confiance moyenne"), GOOD("Bonne confiance") }

/** Ce qui peut expliquer un goût : une case, ou une valeur calculée. */
class Factor(val id: String, val label: String, val setting: Boolean, val type: ValueType, val optionId: String? = null, val value: (Brew) -> Double?, val text: (Brew) -> String?)

/**
 * Analyse locale d'un ensemble de cafés comparables (une cafetière, noir ou avec lait).
 * Répond à trois questions : quelle recette pour ce goût, qu'est-ce qui change le goût, suis-je régulier.
 */
class Analysis(private val lib: Library, private val recipes: Recipes, brews: List<Brew>) {
    private val catalog = lib.catalog
    val brews = brews.filterNot { it.isDraft }
    private val tastes = listOf(catalog.criterion("rating")) + catalog.radar

    // ---- Facteurs

    private val fields = this.brews.map { it.typeId }.distinct().flatMap { catalog.type(it).run { prep + during } }.distinctBy { it.criterionId }

    private fun raw(c: Criterion, b: Brew): Double? = when {
        c.type == ValueType.GRIND -> b.number(c.id)?.let { (lib.grinder(b) ?: Grinder.TERMS).position(it) }
        c.type.isNumeric -> b.number(c.id)
        c.ordinal -> c.choices.indexOfFirst { it.id == b.text(c.id) }.takeIf { it >= 0 }?.toDouble()
        else -> null
    }

    /** Critères ordonnés, plus fraîcheur et ratio. */
    val ordered: List<Factor> = fields.mapNotNull { f ->
        val c = catalog.criterion(f.criterionId)
        if (!c.type.isNumeric && !c.ordinal) null else Factor(c.id, f.label ?: c.label, c.role == Role.SETTING, c.type, value = { raw(c, it) }, text = { lib.value(c, it) })
    } + listOf(
        Factor(FRESH, "Jours depuis torréfaction", false, ValueType.NUMBER, value = { fresh(it)?.toDouble() }, text = { b -> fresh(b)?.let { "$it j" } }),
        Factor(RATIO, "Ratio", false, ValueType.NUMBER, value = { ratio(it) }, text = { b -> ratio(b)?.let { "1 pour ${Format.number(Math.round(it * 10) / 10.0)}" } }),
    )

    private fun fresh(b: Brew) = Derived.daysSince(lib.bean(b)?.values?.get("roast_date"), b.startedAt)
    private fun ratio(b: Brew) = Derived.ratio(catalog.type(b.typeId), b.values)

    /** Une option contre toutes les autres, pour les choix sans ordre. */
    private val nominal: List<Factor> = fields.flatMap { f ->
        val c = catalog.criterion(f.criterionId)
        if (c.id == "served_with" || c.ordinal || c.type !in setOf(ValueType.CHOICE, ValueType.BOOL)) return@flatMap emptyList()
        val seen = c.choices.filter { o -> this.brews.any { it.text(c.id) == o.id } }
        // Deux options : une seule comparaison suffit.
        (if (seen.size == 2) seen.take(1) else seen).map { o ->
            Factor(c.id, f.label ?: c.label, c.role == Role.SETTING, c.type, o.id, { b -> b.text(c.id)?.let { if (it == o.id) 1.0 else 0.0 } }, { lib.value(c, it) })
        }
    }

    // ---- 1. Quelle recette pour ce goût ?

    data class Line(val factor: Factor, val value: String, val at: Double?, val zone: ClosedFloatingPointRange<Double>?, val zoneText: String?, val tried: ClosedFloatingPointRange<Double>?, val lowText: String?, val highText: String?) {
        val neverVaried get() = tried != null && tried.start == tried.endInclusive
        /** La zone couvre presque tout ce qui a été essayé : ce réglage ne départage pas. */
        val loose get() = tried != null && zone != null && !neverVaried && (zone.endInclusive - zone.start) >= .8 * (tried.endInclusive - tried.start)
    }
    data class Gap(val criterion: Criterion, /** Positif : il en manque. */ val missing: Double)
    data class Search(val closest: Brew, val near: List<Brew>, /** Écart moyen par goût, en points. */ val distance: Double, val compared: Int, val confidence: Confidence, val lines: List<Line>, val gap: Gap?) {
        val closeness get() = when { distance <= .6 -> "Très proche"; distance <= 1.1 -> "Proche"; distance <= 1.7 -> "Assez loin"; else -> "Loin" }
        val far get() = distance > 1.1
    }

    private fun distance(b: Brew, target: Map<String, Double>): Double? {
        val d = target.mapNotNull { (id, t) -> b.number(id)?.let { (it - t) * (it - t) } }
        return if (d.size < minOf(3, target.size)) null else sqrt(d.average())
    }

    private fun score(b: Brew, d: Double, aromas: Set<String>): Double {
        val have = b.text("aromas")?.let(Selection::families)
        // Arômes non notés : ni bonus, ni malus complet.
        val aroma = if (aromas.isEmpty()) 0.0 else if (have == null) .5 else aromas.count { it !in have }.toDouble() / aromas.size
        val defects = Selection.parse(b.text("defects")).sumOf { it.substringAfter(':', "0").toDoubleOrNull() ?: 0.0 }
        val liked = b.number("rating")?.let { (10 - it) / 10 } ?: .5
        return d + aroma * .8 + defects * .25 + liked * .5
    }

    /** Null si aucun café n'a assez de goûts notés. */
    fun search(target: Map<String, Double>, aromas: Set<String> = emptySet()): Search? {
        val ranked = brews.mapNotNull { b -> distance(b, target)?.let { Triple(b, it, score(b, it, aromas)) } }.sortedBy { it.third }
        val (closest, d, s) = ranked.firstOrNull() ?: return null
        val near = ranked.filter { it.third <= s + .5 }.take(maxOf(3, ranked.size / 6)).map { it.first }
        val gap = target.mapNotNull { (id, t) -> closest.number(id)?.let { Gap(catalog.criterion(id), t - it) } }.maxByOrNull { abs(it.missing) }?.takeIf { abs(it.missing) >= 1 }
        val confidence = when {
            ranked.size >= 15 && near.size >= 3 && d <= 1.1 -> Confidence.GOOD
            ranked.size >= 6 && d <= 1.1 -> Confidence.MEDIUM
            else -> Confidence.LOW
        }
        val all = ranked.map { it.first }
        val main = catalog.type(closest.typeId).run { prep.filterNot { it.more } + during }
        val lines = main.mapNotNull { f ->
            val c = catalog.criterion(f.criterionId)
            val text = lib.value(c, closest) ?: return@mapNotNull null
            val factor = ordered.firstOrNull { it.id == c.id } ?: Factor(c.id, f.label ?: c.label, c.role == Role.SETTING, c.type, value = { null }, text = { lib.value(c, it) })
            val at = factor.value(closest)
            fun span(l: List<Brew>) = l.filter { factor.value(it) != null }.sortedBy { factor.value(it) }
            val n = span(near); val t = span(all)
            if (at == null) return@mapNotNull Line(factor, text, null, null, near.mapNotNull(factor.text).distinct().takeIf { it.size > 1 }?.joinToString(", "), null, null, null)
            val low = factor.text(n.first()); val high = factor.text(n.last())
            Line(factor, text, at, factor.value(n.first())!!..factor.value(n.last())!!, if (low == high) null else "$low à $high", factor.value(t.first())!!..factor.value(t.last())!!, factor.text(t.first()), factor.text(t.last()))
        }
        return Search(closest, near, d, ranked.size, confidence, lines, gap)
    }

    // ---- 2. Qu'est-ce qui change le goût ?

    data class Lever(
        val factor: Factor, val taste: Criterion,
        /** Différence de goût, en points, entre les valeurs basses et hautes essayées. */
        val effect: Double,
        val count: Int, val confidence: Confidence, val points: List<Pair<Double, Double>>,
        /** Droite de tendance : goût aux deux extrémités. */
        val line: Pair<Double, Double>, val lowText: String?, val highText: String?,
        /** Autre réglage qui bougeait en même temps : impossible de les départager. */
        val mixedWith: String?,
        /** Autres goûts nettement changés par le même facteur, avec leur différence. */
        val also: List<Pair<Criterion, Double>> = emptyList(),
    )
    data class Levers(val found: List<Lever>, /** Réglages toujours identiques : effet impossible à voir. */ val never: List<Factor>, val rated: Int, val enough: Boolean)

    /**
     * Compare chaque réglage à chaque goût, à paquet égal (un paquet amer ne fait pas accuser la mouture).
     * Test par permutation à l'intérieur de chaque paquet, puis correction pour le nombre de comparaisons (Benjamini-Hochberg, 5 %).
     */
    fun levers(max: Int = 3): Levers {
        val rated = brews.filter { b -> tastes.any { it.id in b.values } }
        val never = ordered.filter { f -> f.setting && brews.count { f.value(it) != null } >= 3 && brews.mapNotNull(f.value).distinct().size == 1 }
        if (rated.size < MIN_LEVER) return Levers(emptyList(), never, rated.size, false)
        data class Test(val lever: Lever, val p: Double)
        val tests = mutableListOf<Test>()
        var count = 0
        for (f in ordered + nominal) for (t in tastes) {
            val rows = rated.mapNotNull { b -> f.value(b)?.let { x -> b.number(t.id)?.let { y -> Row(b, x, y) } } }
                .groupBy { it.brew.beanId ?: "?" }.values.filter { it.size >= 2 }
            val flat = rows.flatten()
            if (flat.size < MIN_LEVER || flat.map { it.x }.distinct().size < 2) continue
            if (f.optionId != null && flat.count { it.x == 1.0 }.let { it < 4 || flat.size - it < 4 }) continue
            val r = Within(rows)
            if (r.sxx < 1e-9 || r.syy < 1e-9) continue
            count++
            val p = r.permutation(Random(f.id.hashCode() * 31 + t.id.hashCode()))
            val xs = flat.map { it.x }.sorted()
            val lo = xs[(xs.size - 1) / 10]; val hi = xs[xs.size - 1 - (xs.size - 1) / 10]
            val (a, z) = if (f.optionId != null) 0.0 to 1.0 else lo to hi
            val mx = xs.average(); val my = flat.map { it.y }.average()
            val sorted = flat.sortedBy { it.x }
            val conf = when { flat.size >= 20 && p < .002 -> Confidence.GOOD; flat.size >= 12 -> Confidence.MEDIUM; else -> Confidence.LOW }
            tests += Test(
                Lever(f, t, r.slope * (z - a), flat.size, conf, flat.map { it.x to it.y }, (my + r.slope * (xs.first() - mx)) to (my + r.slope * (xs.last() - mx)),
                    f.text(sorted.first().brew), f.text(sorted.last().brew), partner(f, flat.map { it.brew })), p,
            )
        }
        val sorted = tests.sortedBy { it.p }
        val cut = sorted.indices.lastOrNull { sorted[it].p <= .05 * (it + 1) / count } ?: -1
        val noise = regularity()?.gaps?.associate { it.criterion.id to it.average }.orEmpty()
        val found = sorted.take(cut + 1).map { it.lever }
            // Un effet plus petit que l'écart entre deux cafés identiques ne se remarque pas.
            .filter { abs(it.effect) >= maxOf(.75, noise[it.taste.id] ?: 0.0) }
            .sortedByDescending { abs(it.effect) / it.taste.max }
        // Une mesure qui ne fait que suivre un réglage déjà retenu (la durée suit la mouture) n'apprend rien de plus.
        val kept = found.filter { l -> l.factor.setting || found.none { s -> s.factor.setting && s.taste.id == l.taste.id && abs(link(l.factor, s.factor, rated)) > .6 } }
        val levers = kept.groupBy { it.factor.id to it.factor.optionId }.values.map { g -> g.first().copy(also = g.drop(1).map { it.taste to it.effect }) }.distinctBy { it.factor.id }.take(max)
        return Levers(levers, never, rated.size, true)
    }

    private class Row(val brew: Brew, val x: Double, val y: Double)

    /** Régression « à paquet égal » : chaque valeur est comparée à la moyenne de son paquet. */
    private class Within(groups: List<List<Row>>) {
        private val x = groups.map { g -> g.map { it.x }.let { v -> val m = v.average(); DoubleArray(v.size) { v[it] - m } } }
        private val y = groups.map { g -> g.map { it.y }.let { v -> val m = v.average(); DoubleArray(v.size) { v[it] - m } } }
        val sxx = x.sumOf { g -> g.sumOf { it * it } }
        val syy = y.sumOf { g -> g.sumOf { it * it } }
        private fun sxy() = x.indices.sumOf { i -> x[i].indices.sumOf { x[i][it] * y[i][it] } }
        val slope = if (sxx > 0) sxy() / sxx else 0.0

        fun permutation(random: Random): Double {
            val seen = abs(sxy()) - 1e-9
            var hits = 0
            for (n in 1..ROUNDS) {
                y.forEach { it.shuffle(random) }
                if (abs(sxy()) >= seen && ++hits == STOP) return hits.toDouble() / n
            }
            return (hits + 1.0) / (ROUNDS + 1)
        }
        private companion object { const val ROUNDS = 5000; const val STOP = 15 }
    }

    private fun partner(f: Factor, list: List<Brew>): String? = ordered.filter { it.setting && it.id != f.id && f.setting }.firstOrNull { o ->
        list.count { f.value(it) != null && o.value(it) != null } >= maxOf(4.0, list.size * .7) && abs(link(f, o, list)) > .85
    }?.label

    private fun link(f: Factor, o: Factor, list: List<Brew>) = correlation(list.mapNotNull { b -> f.value(b)?.let { x -> o.value(b)?.let { x to it } } })

    private fun correlation(p: List<Pair<Double, Double>>): Double {
        if (p.size < 4) return 0.0
        val a = p.map { it.first }.average(); val b = p.map { it.second }.average()
        val d = sqrt(p.sumOf { (it.first - a) * (it.first - a) } * p.sumOf { (it.second - b) * (it.second - b) })
        return if (d < 1e-9) 0.0 else p.sumOf { (it.first - a) * (it.second - b) } / d
    }

    // ---- 3. Suis-je régulier ?

    data class TasteGap(val criterion: Criterion, /** Écart moyen entre deux cafés identiques. */ val average: Double)
    data class Regularity(val groups: List<List<Brew>>, val gaps: List<TasteGap>, val confidence: Confidence) {
        val count get() = groups.sumOf { it.size }
        val rating get() = gaps.firstOrNull { it.criterion.type == ValueType.RATING }?.average
        /** Moyenne des écarts de goût, sur l'échelle de 0 à 5. */
        val taste get() = gaps.filter { it.criterion.type == ValueType.SCALE }.takeIf { it.isNotEmpty() }?.map { it.average }?.average()
    }

    private val regular: Regularity? by lazy {
        val groups = recipes.groups(this.brews)
        val gaps = tastes.mapNotNull { t ->
            val d = groups.flatMap { g -> val v = g.mapNotNull { it.number(t.id) }; v.indices.flatMap { i -> (i + 1 until v.size).map { abs(v[i] - v[it]) } } }
            if (d.isEmpty()) null else TasteGap(t, d.average())
        }
        val pairs = groups.sumOf { it.size - 1 }
        if (gaps.isEmpty()) null else Regularity(groups, gaps, when { pairs >= 10 -> Confidence.GOOD; pairs >= 4 -> Confidence.MEDIUM; else -> Confidence.LOW })
    }
    fun regularity(): Regularity? = regular

    companion object {
        const val FRESH = "_fresh"
        const val RATIO = "_ratio"
        const val MIN_LEVER = 8
    }
}

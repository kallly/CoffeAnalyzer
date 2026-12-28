package io.github.kallly.coffeeanalyzer.core

import kotlin.math.abs
import kotlin.math.floor

/** Goût habituel d'un ensemble de cafés, sans ceux qui sortent de la norme, et le mieux noté. */
class Profile(private val catalog: Catalog, all: List<Brew>) {
    data class Axis(val criterion: Criterion, val count: Int, val median: Double?, val low: Double?, val high: Double?)

    /** Cafés servis avec lait ou sucre, écartés s'il en existe d'autres : leur goût n'est pas comparable. */
    val mixed: List<Brew>
    val brews: List<Brew>
    /** Cafés non représentatifs : au moins deux goûts très loin de la médiane. La note n'entre pas en compte : un café toujours mauvais reste la norme. */
    val outliers: List<Brew>
    /** Goûts isolés hors norme, retirés de la zone sans écarter le reste du café. */
    val strikes: Int
    val axes: List<Axis>
    /** Le mieux noté parmi les cafés représentatifs, le plus récent en cas d'égalité. */
    val best: Brew?

    init {
        val done = all.filterNot { it.isDraft }
        val (withMilk, plain) = done.partition { b -> b.text("served_with").let { it != null && it != "black" } }
        val use = plain.ifEmpty { withMilk }
        mixed = if (plain.isEmpty()) emptyList() else withMilk
        brews = use

        val odd: Map<String, Set<String>> = catalog.radar.associate { c -> c.id to abnormal(use, c.id) }
        val candidates = use.filter { b -> odd.values.count { b.id in it } >= 2 }
        // Au-delà d'un quart, ce ne sont plus des exceptions : l'habitude est simplement variée.
        val out = if (candidates.size * 4 <= use.size) candidates else emptyList()
        outliers = out
        val kept = use - out.toSet()
        best = kept.filter { it.number("rating") != null }.maxWithOrNull(compareBy({ it.number("rating") }, { it.startedAt }))
        strikes = odd.values.sumOf { ids -> kept.count { it.id in ids } }
        axes = catalog.radar.map { c ->
            val v = kept.filter { it.id !in odd.getValue(c.id) }.mapNotNull { it.number(c.id) }.sorted()
            Axis(c, v.size, v.takeIf { it.isNotEmpty() }?.let { quantile(it, .5) }, v.takeIf { it.size >= MIN_BAND }?.let { quantile(it, .1) }, v.takeIf { it.size >= MIN_BAND }?.let { quantile(it, .9) })
        }
    }

    /** Café écarté mieux noté que [best] : un coup de chance ou une erreur, à signaler. */
    val luckier get() = outliers.filter { (it.number("rating") ?: -1.0) > (best?.number("rating") ?: -1.0) }.maxByOrNull { it.number("rating")!! }

    val hasBand get() = axes.count { it.low != null } >= 3
    /** Goûts marqués, puis goûts discrets, d'après la médiane. */
    val strong get() = axes.filter { (it.median ?: 0.0) >= 3.5 }.sortedByDescending { it.median }
    val weak get() = axes.filter { a -> a.median.let { it != null && it <= 1.5 } }.sortedBy { it.median }

    /** Familles d'arômes notées, les plus fréquentes d'abord. */
    val aromas: List<Pair<Option, Int>> by lazy {
        val seen = brews.map { Selection.families(it.text("aromas")) }
        catalog.taste.aromas.map { f -> Option(f.id, f.label) to seen.count { f.id in it } }.filter { it.second > 0 }.sortedByDescending { it.second }
    }
    /** Cafés où les arômes ont été notés, « aucun » compris. */
    val aromasNoted get() = brews.count { it.text("aromas") != null }

    private fun abnormal(list: List<Brew>, id: String): Set<String> {
        val known = list.mapNotNull { b -> b.number(id)?.let { b.id to it } }
        if (known.size < MIN_ROBUST) return emptySet()
        val m = quantile(known.map { it.second }.sorted(), .5)
        val mad = quantile(known.map { abs(it.second - m) }.sorted(), .5)
        // Médiane et écart médian : une valeur folle ne déplace pas la norme. Plancher : 2 points d'écart restent normaux.
        val limit = 3.5 * maxOf(1.4826 * mad, .6)
        return known.filter { abs(it.second - m) > limit }.map { it.first }.toSet()
    }

    private fun quantile(sorted: List<Double>, q: Double): Double {
        val at = (sorted.size - 1) * q
        val i = floor(at).toInt()
        return sorted[i] + (sorted[minOf(i + 1, sorted.lastIndex)] - sorted[i]) * (at - i)
    }

    companion object { const val MIN_BAND = 3; private const val MIN_ROBUST = 5 }
}

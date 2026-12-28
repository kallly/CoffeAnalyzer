package io.github.kallly.coffeeanalyzer.core

import kotlin.math.abs

/** Repère les cafés faits « exactement pareil », aux tolérances près. */
class Recipes(private val catalog: Catalog, grinders: List<Grinder>, private val tolerances: Map<String, Double> = emptyMap()) {
    private val grinders = grinders.associateBy { it.id }

    enum class Match { SAME, DIFFERENT, UNKNOWN }

    fun compare(c: Criterion, a: Brew, b: Brew): Match {
        val x = a.values[c.id]?.value
        val y = b.values[c.id]?.value
        if (x == null || y == null) return Match.UNKNOWN
        if (!c.type.isNumeric) return if (x == y) Match.SAME else Match.DIFFERENT
        val p = x.toDoubleOrNull() ?: return Match.UNKNOWN
        val q = y.toDoubleOrNull() ?: return Match.UNKNOWN
        if (c.type == ValueType.GRIND) {
            if (a.grinderId != b.grinderId) return Match.DIFFERENT
            // En termes, « fine » et « moyenne-fine » sont deux réglages différents.
            if (grinders[a.grinderId]?.numeric != true) return if (p == q) Match.SAME else Match.DIFFERENT
        }
        return if (abs(p - q) <= allowed(c, p, q) + 1e-9) Match.SAME else Match.DIFFERENT
    }

    private fun allowed(c: Criterion, a: Double, b: Double): Double = when {
        c.tolPct != null -> (tolerances[c.id] ?: c.tolPct) / 100 * maxOf(abs(a), abs(b))
        else -> tolerances[c.id] ?: c.tol ?: 0.0
    }

    private fun settings(type: MachineType) = type.prep.map { it to catalog.criterion(it.criterionId) }

    /**
     * Même cafetière, même paquet, et chaque réglage connu des deux côtés est égal.
     * Une case principale remplie d'un seul côté empêche de conclure ; une case secondaire, non.
     */
    fun same(a: Brew, b: Brew): Boolean {
        if (a.machineId != b.machineId || a.typeId != b.typeId || a.beanId == null || a.beanId != b.beanId) return false
        var known = 0
        for ((field, c) in settings(catalog.type(a.typeId))) when (compare(c, a, b)) {
            Match.DIFFERENT -> return false
            Match.SAME -> if (!field.more) known++
            Match.UNKNOWN -> if (!field.more && ((c.id in a.values) != (c.id in b.values))) return false
        }
        return known >= MIN_KNOWN
    }

    /** Groupes d'au moins deux cafés identiques, comparés au plus ancien du groupe pour ne pas dériver de proche en proche. */
    fun groups(brews: List<Brew>): List<List<Brew>> {
        val out = mutableListOf<MutableList<Brew>>()
        for (b in brews.filterNot { it.isDraft }.sortedBy { it.startedAt }) {
            (out.firstOrNull { same(it.first(), b) } ?: mutableListOf<Brew>().also(out::add)).add(b)
        }
        return out.filter { it.size > 1 }.sortedByDescending { g -> g.last().startedAt }
    }

    data class Spread(val criterion: Criterion, val values: List<Double?>) {
        val known = values.filterNotNull()
        val min get() = known.min()
        val max get() = known.max()
        val range get() = if (known.size < 2) 0.0 else max - min
    }

    /** Écarts de goût, du plus grand au plus petit. */
    fun tasteSpread(brews: List<Brew>): List<Spread> =
        (listOf("rating") + catalog.taste.radar).map { id -> Spread(catalog.criterion(id), brews.map { it.number(id) }) }
            .filter { it.known.size >= 2 }.sortedByDescending { it.range / it.criterion.max }

    /** Cases (réglages, mesures) qui ne sont pas toutes égales : les explications possibles d'un goût différent. */
    fun differences(brews: List<Brew>): List<Criterion> {
        val ids = brews.map { catalog.type(it.typeId).allFields.map(Field::criterionId) }.flatten().distinct()
        return ids.map(catalog::criterion).filter { c ->
            brews.mapNotNull { it.values[c.id]?.value }.distinct().size > 1 ||
                (c.type == ValueType.GRIND && brews.map { it.grinderId }.distinct().size > 1 && brews.any { c.id in it.values })
        }
    }

    private companion object { const val MIN_KNOWN = 3 }
}

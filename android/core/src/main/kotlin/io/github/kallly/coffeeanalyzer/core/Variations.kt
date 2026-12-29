package io.github.kallly.coffeeanalyzer.core

import kotlin.math.abs
import kotlin.math.max
import kotlin.math.roundToInt

/** Un seul réglage changé par rapport à [base]. */
data class Variation(val base: Brew, val beanId: String?, val criterion: Criterion, val label: String, val to: String, val fromText: String, val toText: String, /** Cafés où ce réglage différait déjà du départ. */ val tries: Int) {
    val plan get() = BrewPlan(base, beanId, mapOf(criterion.id to to))
}

/** Café à faire à partir d'un autre, avec quelques réglages changés. */
data class BrewPlan(val base: Brew, val beanId: String?, val changes: Map<String, String>)

data class VariationPlan(val base: Brew, val sameBean: Boolean, val sameCups: Boolean, val ideas: List<Variation>)

/** Propose des essais raisonnables et jamais faits, pour élargir ce qu'on sait. */
class Variations(private val lib: Library, private val recipes: Recipes) {
    private val catalog = lib.catalog
    private val form = BrewForm(catalog)

    /** Idées triées : les réglages les moins explorés d'abord. Null si aucun café de départ. */
    fun propose(machine: Machine, brews: List<Brew>, beanId: String? = null, cups: Double? = null): VariationPlan? {
        val done = brews.filter { !it.isDraft && it.machineId == machine.id && it.typeId == machine.typeId }
        val roast = lib.beans.firstOrNull { it.id == beanId }?.values?.get("roast")
        val base = done.maxWithOrNull(compareBy(
            { beanId == null || it.beanId == beanId },
            { cups == null || it.number("cups") == cups },
            { roast == null || lib.bean(it)?.values?.get("roast") == roast },
            { it.number("rating") ?: 5.0 },
            { it.startedAt },
        )) ?: return null
        val bean = beanId ?: base.beanId
        val start = base.copy(beanId = bean)
        val fields = form.visible(machine, Stage.PREP, base.values)
        val ideas = fields.withIndex().mapNotNull { (order, f) ->
            val now = base.values[f.id]?.value ?: return@mapNotNull null
            val best = options(f, now, base, machine)
                .filter { to -> val trial = start.copy(values = form.prune(start.values + (f.id to Entry(to)))); done.none { recipes.same(trial, it) } }
                // Entre deux sens possibles, le moins exploré.
                .minByOrNull { to -> done.count { it.text(f.id) == to || closer(it.number(f.id), to.toDoubleOrNull(), now.toDoubleOrNull()) } } ?: return@mapNotNull null
            val tries = done.count { it.id != base.id && it.values[f.id] != null && recipes.compare(f.criterion, base, it) == Recipes.Match.DIFFERENT }
            (tries + if (f.spec.more) 3 else 0) * 100 + order to Variation(base, bean, f.criterion, f.label, best, lib.format.value(f.criterion, now, lib.grinder(base)), lib.format.value(f.criterion, best, lib.grinder(base)), tries)
        }.sortedBy { it.first }.map { it.second }
        return VariationPlan(base, beanId == null || base.beanId == beanId, cups == null || base.number("cups") == cups, ideas)
    }

    /** Vrai si [x] est du même côté du départ que [to]. */
    private fun closer(x: Double?, to: Double?, now: Double?) = x != null && to != null && now != null && (x - now) * (to - now) > 0

    internal fun options(f: FormField, now: String, base: Brew, machine: Machine): List<String> {
        val delta = f.spec.delta ?: return emptyList()
        val c = f.criterion
        val n = now.toDoubleOrNull()
        return when (c.type) {
            ValueType.BOOL -> listOf(if (now == "yes") "no" else "yes")
            ValueType.CHOICE -> {
                val all = f.choices.map { it.id }
                val i = all.indexOf(now)
                (if (c.ordinal && i >= 0) listOfNotNull(all.getOrNull(i + 1), all.getOrNull(i - 1)) else all - now).filter { it !in f.spec.avoid }
            }
            ValueType.GRIND -> {
                val g = lib.grinder(base) ?: Grinder.TERMS
                // Le chiffre n'a de sens que sur un moulin encore utilisé.
                if (n == null || g.archived) return emptyList()
                val step = if (g.numeric) max(g.step, (abs(g.max - g.min) / Grinder.ZONES * NUMERIC_SHARE / g.step).roundToInt() * g.step) else delta
                val (lo, hi) = if (g.numeric) g.min to g.max else 0.0 to Grinder.ZONES - 1.0
                around(n, step, lo, hi).filter { inside(g.position(it), f.spec.safe) }.map(Format::raw)
            }
            ValueType.HEAT -> if (n == null) emptyList() else around(n, delta, 1.0, machine.heatMax.toDouble()).filter { inside(it / machine.heatMax, f.spec.safe) }.map(Format::raw)
            else -> if (n == null) emptyList() else {
                val safe = f.spec.safeBy.entries.firstNotNullOfOrNull { (k, m) -> base.text(k)?.let(m::get) } ?: f.spec.safe
                around(n, delta, c.min, c.max).filter { inside(it, safe) }.map(Format::raw)
            }
        }
    }

    private fun around(n: Double, step: Double, lo: Double, hi: Double) = listOf(n + step, n - step).filter { it in lo..hi }
    private fun inside(v: Double, safe: List<Double>) = safe.size < 2 || v >= safe[0] - 1e-9 && v <= safe[1] + 1e-9

    /** Moulin chiffré : un tiers de terme, sinon le saut serait trop grand. */
    private companion object { const val NUMERIC_SHARE = .35 }
}

/** Bilan d'une variation, comparée à son café de départ. */
data class Trial(val base: Brew, val brew: Brew, val changed: List<Criterion>, val effects: List<Pair<Criterion, Double>>, val compared: Int) {
    companion object {
        fun of(lib: Library, base: Brew, brew: Brew, regular: Analysis.Regularity?): Trial {
            val catalog = lib.catalog
            val changed = catalog.type(brew.typeId).prep.map { catalog.criterion(it.criterionId) }.filter { it.id in base.values && it.id in brew.values && base.text(it.id) != brew.text(it.id) }
            val noise = regular?.gaps?.associate { it.criterion.id to it.average }.orEmpty()
            val gaps = (listOf("rating") + catalog.taste.radar).mapNotNull { id -> base.number(id)?.let { a -> brew.number(id)?.let { catalog.criterion(id) to it - a } } }
            return Trial(base, brew, changed, gaps.filter { (c, d) -> abs(d) >= 1 && abs(d) > (noise[c.id] ?: 0.0) }.sortedByDescending { (c, d) -> abs(d) / c.max.coerceAtLeast(5.0) }, gaps.size)
        }
    }
}

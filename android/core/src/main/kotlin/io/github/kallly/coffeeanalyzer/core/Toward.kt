package io.github.kallly.coffeeanalyzer.core

import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.sign

/** Un seul changement qui devrait rapprocher [base] du goût cherché. */
data class Step(
    val base: Brew, val criterion: Criterion, val label: String, val to: String, val fromText: String, val toText: String,
    /** Goûts du radar et sens attendu (1 ou -1) : ceux qui vont vers la cible, puis les autres. */
    val helps: List<Pair<Criterion, Int>>, val watch: List<Pair<Criterion, Int>>,
    /** Problème observé que ce changement corrige, ex. « Écoulement trop rapide ». */
    val fixes: String?,
    /** Nombre de cafés où cet effet a été vu ; null = repère général du catalogue. */
    val seen: Int?,
) {
    /** Mesure à viser à la main (poids en tasse) : aucun réglage à préremplir. */
    val aim get() = criterion.role != Role.SETTING
    val plan get() = BrewPlan(base, base.beanId, if (aim) emptyMap() else mapOf(criterion.id to to))
}

/** « Essayer », mais avec un but : choisit les changements qui vont vers un goût. */
class Toward(private val lib: Library, private val recipes: Recipes) {
    private val catalog = lib.catalog
    private val form = BrewForm(catalog)
    private val variations = Variations(lib, recipes)

    /** Du plus utile au moins utile ; vide si rien de raisonnable ne va dans le bon sens. */
    fun steps(base: Brew, target: Map<String, Double>, brews: List<Brew>, levers: List<Analysis.Lever> = emptyList(), max: Int = 3): List<Step> {
        val machine = lib.machines.firstOrNull { it.id == base.machineId && !it.archived } ?: return emptyList()
        val type = catalog.type(base.typeId)
        val done = brews.filter { !it.isDraft && it.machineId == machine.id }
        val gaps = target.mapNotNull { (id, t) -> base.number(id)?.let { id to t - it } }.toMap()
        val problems = type.during.flatMap { f ->
            val c = catalog.criterion(f.criterionId)
            f.fix[base.text(c.id)].orEmpty().map { (id, way) -> id to (way to "${f.label ?: c.label} ${lib.value(c, base)?.lowercase()}") }
        }.toMap()

        fun rate(c: Criterion, label: String, now: String, to: String): Pair<Double, Step>? {
            val way = way(c, base, now, to)
            val problem = problems[c.id]
            // Ne jamais aggraver un problème déjà observé.
            if (problem != null && way != problem.first) return null
            val seen = mutableMapOf<String, Int>()
            val all = catalog.radar.mapNotNull { t ->
                val lever = levers.firstOrNull { it.factor.id == c.id && it.mixedWith == null && it.effect(t.id) != null }
                val e = if (lever != null) {
                    val s = lever.factor.optionId.let { o -> if (o == null) way else if (to == o) 1 else if (now == o) -1 else 0 }
                    (lever.effect(t.id)!!.sign * s * OBSERVED).also { if (it != 0.0) seen[t.id] = lever.count }
                } else (c.effects[t.id] ?: 0).toDouble() * way
                if (e == 0.0) null else t to e
            }
            fun toTarget(t: Criterion, e: Double) = gaps[t.id]?.let { abs(it) >= CLOSE && it * e > 0 } == true
            // Dès qu'un effet utile a été vu chez la personne, on n'y mélange pas les repères généraux.
            val observed = all.any { (t, e) -> t.id in seen && toTarget(t, e) }
            val effects = if (observed) all.filter { (t, _) -> t.id in seen } else all
            val (helps, others) = effects.partition { (t, e) -> toTarget(t, e) }
            if (helps.isEmpty() && problem == null) return null
            val score = effects.sumOf { (t, e) -> val g = gaps[t.id] ?: 0.0; if (abs(g) >= CLOSE) e * g.coerceIn(-2.0, 2.0) else -abs(e) * .25 } + if (problem != null) FIX else 0.0
            if (score <= 0) return null
            fun signs(l: List<Pair<Criterion, Double>>) = l.map { (t, e) -> t to e.sign.toInt() }
            val grinder = lib.grinder(base)
            return score to Step(base, c, label, to, lib.format.value(c, now, grinder), lib.format.value(c, to, grinder), signs(helps), signs(others), problem?.second, if (observed) seen.values.max() else null)
        }

        val settings = form.visible(machine, Stage.PREP, base.values).flatMap { f ->
            val now = base.text(f.id) ?: return@flatMap emptyList()
            variations.options(f, now, base, machine)
                .filter { to -> val trial = base.copy(values = form.prune(base.values + (f.id to Entry(to)))); done.none { recipes.same(trial, it) } }
                .mapNotNull { rate(f.criterion, f.label, now, it) }
        }
        val out = if (type.ratioWater == "yield" && "yield_target" !in base.values) aims(type, base, done).mapNotNull { (now, to) -> rate(catalog.criterion("yield"), catalog.criterion("yield").label, now, to) } else emptyList()
        return (settings + out).sortedByDescending { it.first }.map { it.second }.distinctBy { it.criterion.id }.take(max)
    }

    /** Un peu moins ou un peu plus en tasse, sans sortir des repères de ratio ni refaire un essai. */
    private fun aims(type: MachineType, base: Brew, done: List<Brew>): List<Pair<String, String>> {
        val now = base.number("yield") ?: return emptyList()
        val dose = base.number("dose")?.takeIf { it > 0 } ?: return emptyList()
        if (type.ratios.isEmpty()) return emptyList()
        return listOf(now * (1 - SHARE), now * (1 + SHARE)).map { it.roundToInt().toDouble() }
            .filter { to -> to / dose in type.ratios.first().min..type.ratios.last().max && done.none { b -> recipes.same(base, b) && b.number("yield")?.let { abs(it - to) <= to * .05 } == true } }
            .map { Format.raw(now) to Format.raw(it) }
    }

    /** 1 si [to] est « plus » que [now] (plus grossier, plus chaud, oui), -1 si moins, 0 sans ordre. */
    private fun way(c: Criterion, base: Brew, now: String, to: String): Int {
        fun at(v: String): Double? = when {
            c.type == ValueType.BOOL -> if (v == "yes") 1.0 else 0.0
            c.type == ValueType.GRIND -> v.toDoubleOrNull()?.let { (lib.grinder(base) ?: Grinder.TERMS).position(it) }
            c.type.isNumeric -> v.toDoubleOrNull()
            c.ordinal -> c.choices.indexOfFirst { it.id == v }.takeIf { it >= 0 }?.toDouble()
            else -> null
        }
        return ((at(to) ?: return 0) - (at(now) ?: return 0)).sign.toInt()
    }

    private fun Analysis.Lever.effect(id: String) = if (taste.id == id) effect else also.firstOrNull { it.first.id == id }?.second

    private companion object {
        /** Ce que la personne a vraiment observé pèse plus que les repères généraux (1 ou 2). */
        const val OBSERVED = 3.0
        const val FIX = 4.0
        /** Écart de goût sous lequel on est déjà arrivé. */
        const val CLOSE = .75
        const val SHARE = .15
    }
}

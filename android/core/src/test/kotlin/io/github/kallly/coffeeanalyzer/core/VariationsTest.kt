package io.github.kallly.coffeeanalyzer.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class VariationsTest {
    private val c = Catalog.default
    private val g = Grinder("g", "Moulin", numeric = true, min = 0.0, max = 70.0)
    private val machines = c.machineTypes.map { t -> Machine(t.id, t.id, t.label, t.capabilities.associate { it.id to it.options.maxBy { o -> o.enables.size }.id }) }
    private val lib = Library(c, machines, listOf(g), listOf(Bean("a", "A", values = mapOf("roast" to "light")), Bean("b", "B", values = mapOf("roast" to "dark"))), Format(c))
    private val variations = Variations(lib, Recipes(c, listOf(g)))
    private val form = BrewForm(c)
    private var n = 0L
    private fun brew(m: String, bean: String, vararg v: Pair<String, Any>) = Brew("x${++n}", m, m, bean, grinderId = "g", startedAt = n, finishedAt = n, values = v.associate { it.first to Entry(it.second.toString()) })
    private fun espresso(vararg v: Pair<String, Any>) = brew("espresso", "a", "grind" to 12, "dose" to 18, "basket" to "double", "tamp" to "normal", *v)

    /** Remplit au hasard toutes les cases d'une machine, dans les bornes. */
    private fun random(m: Machine, r: Random): Brew {
        var values: Values = emptyMap()
        repeat(2) {
            for (f in form.visible(m, Stage.PREP, values)) {
                val s = f.spec.safe
                val v: String = when (f.criterion.type) {
                    ValueType.CHOICE, ValueType.BOOL -> f.choices.random(r).id
                    ValueType.GRIND -> Format.raw(g.fromPosition(s[0] + r.nextDouble() * (s[1] - s[0])))
                    ValueType.HEAT -> "${r.nextInt(1, 10)}"
                    else -> if (s.isEmpty()) Format.raw(f.criterion.start) else Format.raw(Math.round(s[0] + r.nextDouble() * (s[1] - s[0])).toDouble())
                }
                if (f.id !in values) values = form.set(values, f.id, v)
            }
        }
        return Brew("r${++n}", m.id, m.typeId, "a", grinderId = "g", startedAt = n, finishedAt = n, values = values)
    }

    @Test fun `un seul changement, dans les limites, jamais teste, sur toutes les cafetieres`() {
        val recipes = Recipes(c, listOf(g))
        for (m in machines) for (seed in 1..15) {
            val r = Random(seed)
            val done = List(6) { random(m, r) }
            val plan = variations.propose(m, done)!!
            assertTrue(m.id, plan.ideas.size >= 3)
            assertEquals(plan.ideas.size, plan.ideas.map { it.criterion.id }.distinct().size)
            for (v in plan.ideas) {
                assertTrue(v.to != plan.base.text(v.criterion.id))
                val trial = plan.base.copy(id = "t", values = form.prune(plan.base.values + (v.criterion.id to Entry(v.to))))
                assertTrue(v.toString(), done.none { recipes.same(trial, it) })
                val f = c.type(m.typeId).prep.first { it.criterionId == v.criterion.id }
                assertNotNull(f.delta); assertFalse(v.to in f.avoid); assertNotNull(v.criterion.learn)
                val x = v.to.toDoubleOrNull() ?: continue
                val safe = f.safeBy["basket"]?.get(plan.base.text("basket")) ?: f.safe
                val at = when (v.criterion.type) { ValueType.GRIND -> g.position(x); ValueType.HEAT -> x / m.heatMax; else -> x }
                assertTrue("$m ${v.criterion.id} $at $safe", at >= safe[0] - 1e-9 && at <= safe[1] + 1e-9)
            }
        }
    }

    @Test fun `une recette deja testee n'est pas reproposee`() {
        val base = espresso("rating" to 9)
        val first = variations.propose(machines.first { it.id == "espresso" }, listOf(base))!!.ideas.first { it.criterion.id == "grind" }
        val done = base.copy(id = "d", values = base.values + ("grind" to Entry(first.to)) - "rating")
        val again = variations.propose(machines.first { it.id == "espresso" }, listOf(base, done))!!.ideas.firstOrNull { it.criterion.id == "grind" }
        assertTrue(again == null || again.to != first.to)
    }

    @Test fun `le moins explore passe devant, et le depart est le mieux note du paquet`() {
        val m = machines.first { it.id == "espresso" }
        val l = listOf(espresso("rating" to 7), espresso("rating" to 9), espresso("grind" to 15, "rating" to 5), brew("espresso", "b", "grind" to 12, "dose" to 17, "tamp" to "normal", "rating" to 10))
        val plan = variations.propose(m, l, "a")!!
        assertEquals(l[1].id, plan.base.id); assertTrue(plan.sameBean)
        assertTrue(plan.ideas.indexOfFirst { it.criterion.id == "tamp" } < plan.ideas.indexOfFirst { it.criterion.id == "grind" })
        assertNull(variations.propose(m, emptyList()))
    }

    @Test fun `un paquet jamais prepare part d'une torrefaction semblable et le dit`() {
        val lib2 = Library(c, machines, listOf(g), lib.beans + Bean("n", "N", values = mapOf("roast" to "dark")), Format(c))
        val dark = brew("espresso", "b", "grind" to 14, "dose" to 18, "basket" to "double", "rating" to 6)
        val plan = Variations(lib2, Recipes(c, listOf(g))).propose(machines.first { it.id == "espresso" }, listOf(espresso("rating" to 9), dark), "n")!!
        assertEquals(dark.id, plan.base.id); assertFalse(plan.sameBean); assertTrue(plan.ideas.all { it.beanId == "n" })
    }

    @Test fun `le bilan ignore les ecarts plus petits que d'habitude`() {
        val a = espresso("bitterness" to 4, "acidity" to 2, "rating" to 6); val b = espresso("grind" to 15, "bitterness" to 2, "acidity" to 3, "rating" to 6)
        val noise = Analysis.Regularity(emptyList(), listOf(Analysis.TasteGap(c.criterion("acidity"), 1.2)), Confidence.LOW)
        val t = Trial.of(lib, a, b, noise)
        assertEquals(listOf("grind"), t.changed.map { it.id }); assertEquals(listOf("bitterness" to -2.0), t.effects.map { it.first.id to it.second }); assertEquals(3, t.compared)
    }
}

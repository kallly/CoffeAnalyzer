package io.github.kallly.coffeeanalyzer.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TowardTest {
    private val c = Catalog.default
    /** Moulin où le plus grand chiffre est le plus fin. */
    private val g = Grinder("g", "Moulin", numeric = true, min = 0.0, max = 70.0, fineIsLow = false)
    private val lib = Library(c, listOf(Machine("m", "espresso", "Expresso")), listOf(g), listOf(Bean("a", "A")), Format(c))
    private val recipes = Recipes(c, listOf(g))
    private val toward = Toward(lib, recipes)
    private fun brew(id: String, vararg v: Pair<String, Any>) = Brew(id, "m", "espresso", "a", grinderId = "g", startedAt = 1, finishedAt = 1, values = v.associate { it.first to Entry("${it.second}") })
    private val base = brew("b", "grind" to 61, "dose" to 9.0, "basket" to "single", "tamp" to "normal", "yield" to 34, "time_total" to 11, "flow_espresso" to "fast", "body" to 1, "bitterness" to 2, "acidity" to 3)
    private val target = mapOf("body" to 3.0, "bitterness" to 2.0, "acidity" to 3.0)

    @Test fun `trop rapide et pas assez de corps, mouture plus fine d'abord`() {
        val steps = toward.steps(base, target, listOf(base))
        val first = steps.first()
        assertEquals("grind", first.criterion.id)
        assertTrue(first.to.toDouble() > 61)
        assertEquals("Écoulement trop rapide", first.fixes)
        assertEquals(listOf("body" to 1), first.helps.map { it.first.id to it.second })
        assertTrue("bitterness" to 1 in first.watch.map { it.first.id to it.second })
        assertNull(first.seen)
        assertEquals(mapOf("grind" to first.to), first.plan.changes)
        // Les autres pistes vont aussi vers plus de corps.
        assertEquals("9.5", steps.first { it.criterion.id == "dose" }.to)
        val out = steps.first { it.aim }
        assertEquals("29", out.to); assertTrue(out.plan.changes.isEmpty())
    }

    @Test fun `le sens suit la cible, sans aggraver l'ecoulement`() {
        val light = mapOf("body" to 1.0, "bitterness" to 1.0, "acidity" to 3.0)
        val strong = base.copy(values = base.values + mapOf("body" to Entry("4"), "bitterness" to Entry("4"), "flow_espresso" to Entry("steady")))
        assertTrue(toward.steps(strong, light, listOf(strong)).first { it.criterion.id == "grind" }.to.toDouble() < 61)
        val fast = strong.copy(values = strong.values + ("flow_espresso" to Entry("fast")))
        assertFalse(toward.steps(fast, light, listOf(fast)).any { it.criterion.id == "grind" && it.to.toDouble() < 61 })
    }

    @Test fun `deja essaye, deja atteint ou inconnu, rien n'est propose`() {
        val finer = toward.steps(base, target, listOf(base)).first().to
        val tried = base.copy(id = "t", values = base.values + ("grind" to Entry(finer)))
        assertFalse(toward.steps(base, target, listOf(base, tried)).any { it.criterion.id == "grind" })
        val good = base.copy(values = base.values + mapOf("body" to Entry("3"), "flow_espresso" to Entry("steady")))
        assertTrue(toward.steps(good, target, listOf(good)).isEmpty())
        // Dose vide = inconnue : ni dose ni poids en tasse à proposer.
        val unknown = base.copy(values = base.values - "dose")
        assertTrue(toward.steps(unknown, target, listOf(unknown)).none { it.criterion.id == "dose" || it.aim })
    }

    @Test fun `ce qui est observe chez la personne passe avant le repere general`() {
        val steady = base.copy(values = base.values + ("flow_espresso" to Entry("steady")))
        val f = Factor("grind", "Mouture", true, ValueType.GRIND, value = { null }, text = { null })
        val lever = Analysis.Lever(f, c.criterion("body"), 2.0, 14, Confidence.MEDIUM, emptyList(), 0.0 to 0.0, null, null, null)
        val s = toward.steps(steady, target, listOf(steady), listOf(lever)).first()
        assertEquals("grind", s.criterion.id); assertTrue(s.to.toDouble() < 61); assertEquals(14, s.seen); assertTrue(s.watch.isEmpty())
    }
}

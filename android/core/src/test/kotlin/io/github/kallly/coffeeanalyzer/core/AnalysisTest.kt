package io.github.kallly.coffeeanalyzer.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.roundToInt
import kotlin.random.Random

/** Données simulées dont la réponse est connue : l'analyse doit la retrouver, et ne rien inventer sur du hasard. */
class AnalysisTest {
    private val c = Catalog.default
    private val g = Grinder("g", "Moulin", numeric = true, min = 0.0, max = 70.0)
    private val lib = Library(c, listOf(Machine("m", "espresso", "Expresso")), listOf(g), listOf(Bean("a", "A"), Bean("b", "B")), Format(c))
    private fun analysis(l: List<Brew>) = Analysis(lib, Recipes(c, listOf(g)), l)
    private var n = 0L
    private fun brew(bean: String, vararg v: Pair<String, Any>) = Brew("x${++n}", "m", "espresso", bean, grinderId = "g", startedAt = n, finishedAt = n, values = v.associate { it.first to Entry(it.second.toString()) })
    private fun taste(x: Double) = x.roundToInt().coerceIn(0, 5)

    /** Vrai effet : mouture grossière = moins amer ; plus de dose = plus de corps. Le reste est du bruit. */
    private fun real(seed: Int, size: Int = 40) = Random(seed).let { r ->
        List(size) {
            val bean = if (it % 2 == 0) "a" else "b"; val grind = r.nextInt(8, 21); val dose = r.nextInt(14, 21)
            brew(bean, "grind" to grind, "dose" to dose, "time_total" to r.nextInt(22, 36), "yield" to 36,
                "bitterness" to taste(5.5 - .3 * (grind - 8) - (if (bean == "b") 1 else 0) + r.nextDouble(-.7, .7)),
                "body" to taste(1 + .5 * (dose - 14) + r.nextDouble(-.7, .7)),
                "acidity" to r.nextInt(1, 5), "sweetness" to r.nextInt(1, 5), "aroma" to r.nextInt(1, 5), "finish" to r.nextInt(1, 5), "rating" to r.nextInt(4, 10))
        }
    }
    private fun noise(seed: Int, size: Int = 30) = Random(seed).let { r ->
        List(size) {
            brew(if (r.nextBoolean()) "a" else "b", "grind" to r.nextInt(8, 21), "dose" to r.nextInt(14, 21), "tamp" to listOf("light", "normal", "strong").random(r), "time_total" to r.nextInt(22, 36), "yield" to r.nextInt(30, 45), "temp_read" to r.nextInt(88, 97),
                "acidity" to r.nextInt(0, 6), "bitterness" to r.nextInt(0, 6), "body" to r.nextInt(0, 6), "sweetness" to r.nextInt(0, 6), "aroma" to r.nextInt(0, 6), "finish" to r.nextInt(0, 6), "rating" to r.nextInt(3, 10))
        }
    }

    @Test fun `les vrais leviers sont retrouves, dans le bon sens`() {
        for (seed in 1..10) {
            val found = analysis(real(seed)).levers().found.associateBy { it.factor.id to it.taste.id }
            assertTrue("$seed ${found.keys}", found.getValue("grind" to "bitterness").effect < -1)
            assertTrue("$seed ${found.keys}", found.getValue("dose" to "body").effect > 1)
        }
    }

    @Test fun `le hasard ne donne presque jamais de levier`() {
        val wrong = (1..60).count { analysis(noise(it)).levers().found.isNotEmpty() }
        assertTrue("$wrong faux leviers sur 60", wrong <= 6)
    }

    @Test fun `la difference entre deux paquets n'est pas attribuee a la mouture`() {
        // Paquet A toujours moulu fin et amer, paquet B grossier et doux : rien ne vient de la mouture.
        val r = Random(4)
        val l = List(30) { val a = it % 2 == 0; brew(if (a) "a" else "b", "grind" to (if (a) 10 else 18) + r.nextInt(-1, 2), "bitterness" to (if (a) 4 else 1) + r.nextInt(0, 2)) }
        assertTrue(analysis(l).levers().found.isEmpty())
    }

    @Test fun `trop peu de cafes, aucune conclusion, et les reglages jamais changes sont signales`() {
        val l = analysis(List(4) { brew("a", "dose" to 18, "grind" to 10 + it, "bitterness" to it) }).levers()
        assertFalse(l.enough); assertTrue(l.found.isEmpty()); assertEquals(listOf("dose"), l.never.map { it.id })
    }

    @Test fun `deux reglages changes ensemble sont signales comme indissociables`() {
        val r = Random(2)
        val l = List(20) { val k = it % 7; brew("a", "grind" to 8 + k * 2, "dose" to 14 + k, "bitterness" to taste(5.0 - .7 * k + r.nextDouble(-.4, .4))) }
        assertNotNull(analysis(l).levers().found.first().mixedWith)
    }

    @Test fun `une duree qui suit la mouture n'est pas un levier de plus`() {
        val r = Random(5)
        val l = List(30) { val gr = r.nextInt(8, 19); brew("a", "grind" to gr, "time_total" to 45 - gr + r.nextInt(-1, 2), "bitterness" to taste(5.2 - .35 * (gr - 8) + r.nextDouble(-.5, .5))) }
        assertEquals(listOf("grind"), analysis(l).levers().found.map { it.factor.id })
    }

    @Test fun `la recette part du cafe le plus proche du gout vise`() {
        val soft = brew("a", "grind" to 18, "dose" to 18, "bitterness" to 1, "acidity" to 2, "sweetness" to 4, "body" to 3, "rating" to 8)
        val soft2 = brew("a", "grind" to 16, "dose" to 18, "bitterness" to 1, "acidity" to 2, "sweetness" to 4, "body" to 3, "rating" to 7)
        val hard = brew("a", "grind" to 9, "dose" to 18, "bitterness" to 5, "acidity" to 1, "sweetness" to 1, "body" to 5, "rating" to 8)
        val blank = brew("a", "grind" to 40, "dose" to 18)
        val s = analysis(listOf(hard, soft, soft2, blank)).search(mapOf("bitterness" to 1.0, "acidity" to 2.0, "sweetness" to 4.0, "body" to 3.0, "aroma" to 3.0))!!
        assertEquals(soft, s.closest); assertEquals(3, s.compared); assertEquals("Très proche", s.closeness); assertEquals(Confidence.LOW, s.confidence); assertNull(s.gap)
        val grind = s.lines.first { it.factor.id == "grind" }
        assertEquals(g.position(16.0), grind.zone!!.start, 1e-9); assertEquals(g.position(18.0), grind.zone!!.endInclusive, 1e-9)
        assertEquals(g.position(9.0), grind.tried!!.start, 1e-9)
        assertTrue(s.lines.first { it.factor.id == "dose" }.neverVaried)
    }

    @Test fun `un gout jamais obtenu est annonce comme loin`() {
        val s = analysis(List(8) { brew("a", "dose" to 18, "bitterness" to 5, "acidity" to 0, "sweetness" to 0, "body" to 5) }).search(mapOf("bitterness" to 0.0, "acidity" to 4.0, "sweetness" to 5.0, "body" to 2.0))!!
        assertTrue(s.far); assertEquals("Loin", s.closeness); assertEquals(Confidence.LOW, s.confidence); assertNotNull(s.gap)
        assertNull(analysis(listOf(brew("a", "dose" to 18))).search(mapOf("bitterness" to 1.0)))
    }

    @Test fun `la regularite mesure l'ecart entre cafes identiques`() {
        fun same(rating: Double, bitter: Int) = brew("a", "grind" to 12, "dose" to 18, "basket" to "double", "tamp" to "normal", "rating" to rating, "bitterness" to bitter)
        val r = analysis(listOf(same(7.0, 2), same(8.0, 4), brew("a", "grind" to 30, "dose" to 18, "basket" to "double", "tamp" to "normal", "rating" to 2))).regularity()!!
        assertEquals(1.0, r.rating!!, 1e-9); assertEquals(2.0, r.taste!!, 1e-9); assertEquals(2, r.count)
        assertNull(analysis(noise(3, 3)).regularity())
    }
}

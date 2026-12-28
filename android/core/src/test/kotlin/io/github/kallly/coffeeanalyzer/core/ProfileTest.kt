package io.github.kallly.coffeeanalyzer.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ProfileTest {
    private val c = Catalog.default
    private var n = 0L
    private fun brew(acid: Int?, bitter: Int?, body: Int?, rating: Double? = null, served: String? = null) = Brew(
        "p${++n}", "m", "espresso", "b", startedAt = n, finishedAt = n,
        values = listOfNotNull(acid?.let { "acidity" to "$it" }, bitter?.let { "bitterness" to "$it" }, body?.let { "body" to "$it" }, rating?.let { "rating" to "$it" }, served?.let { "served_with" to it })
            .associate { it.first to Entry(it.second) },
    )
    private fun Profile.axis(id: String) = axes.first { it.criterion.id == id }

    @Test fun `un cafe rate est ecarte de la zone`() {
        val usual = listOf(brew(2, 2, 4), brew(2, 3, 4), brew(1, 2, 4), brew(2, 2, 3), brew(2, 2, 4))
        val bad = brew(5, 5, 0)
        val p = Profile(c, usual + bad)
        assertEquals(listOf(bad), p.outliers)
        assertTrue(p.axis("bitterness").high!! <= 3); assertTrue(p.axis("body").low!! >= 3)
    }

    @Test fun `un seul gout aberrant retire ce gout, pas le cafe`() {
        val p = Profile(c, List(5) { brew(2, 2, 4) } + brew(5, 2, 4))
        assertTrue(p.outliers.isEmpty()); assertEquals(1, p.strikes)
        assertEquals(2.0, p.axis("acidity").high!!, 0.0); assertEquals(6, p.axis("bitterness").count)
    }

    @Test fun `des gouts simplement varies ne sont pas ecartes`() {
        val p = Profile(c, listOf(brew(0, 5, 1), brew(5, 0, 4), brew(1, 4, 2), brew(4, 1, 5), brew(2, 3, 0), brew(3, 2, 3)))
        assertTrue(p.outliers.isEmpty()); assertEquals(0, p.strikes)
    }

    @Test fun `trop peu de cafes ou gout jamais note, pas de zone`() {
        val p = Profile(c, listOf(brew(2, 2, null), brew(3, 2, null)))
        assertFalse(p.hasBand); assertNull(p.axis("acidity").low); assertNull(p.axis("body").median)
    }

    @Test fun `le meilleur est le mieux note, et le lait est mis a part`() {
        val milk = brew(1, 1, 5, 9.5, "milk"); val older = brew(2, 3, 4, 8.0); val best = brew(2, 2, 4, 8.0, "black")
        val p = Profile(c, listOf(older, best, brew(1, 2, 3), milk))
        assertEquals(best, p.best); assertEquals(listOf(milk), p.mixed)
        assertEquals(milk, Profile(c, listOf(milk)).best)
        assertNull(Profile(c, listOf(brew(1, 1, 1))).best)
    }
}

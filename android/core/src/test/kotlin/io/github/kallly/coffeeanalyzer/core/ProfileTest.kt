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

    @Test fun `un paquet toujours mauvais reste la norme, seul le cafe different est ecarte`() {
        // Six cafés ratés à 2/10 qui se ressemblent, et un très bon qui n'a rien à voir.
        val bad = List(6) { brew(1, 5, 1 + it % 2, 2.0) }
        val lucky = brew(4, 1, 5, 9.0)
        val p = Profile(c, bad + lucky)
        assertEquals(listOf(lucky), p.outliers); assertEquals(2.0, p.best!!.number("rating")!!, 0.0); assertEquals(lucky, p.luckier)
        assertEquals(5.0, p.axis("bitterness").median!!, 0.0)
    }

    @Test fun `periodes`() {
        val today = java.time.LocalDate.of(2026, 12, 28)
        fun on(d: String) = brew(1, 1, 1).copy(startedAt = java.time.LocalDate.parse(d).atTime(12, 0).atZone(java.time.ZoneId.systemDefault()).toInstant().toEpochMilli())
        assertTrue(Period(Period.Kind.MONTH).accepts(on("2026-12-01"), today)); assertFalse(Period(Period.Kind.MONTH).accepts(on("2026-11-30"), today))
        assertTrue(Period(Period.Kind.DAYS_30).accepts(on("2026-11-29"), today)); assertFalse(Period(Period.Kind.DAYS_30).accepts(on("2026-11-28"), today))
        val custom = Period(Period.Kind.CUSTOM, java.time.LocalDate.of(2026, 12, 2), java.time.LocalDate.of(2026, 12, 4))
        assertTrue(custom.accepts(on("2026-12-04"), today)); assertFalse(custom.accepts(on("2026-12-05"), today))
        assertEquals(custom, Period.decode(custom.encode())); assertEquals(Period(), Period.decode(Period().encode()))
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

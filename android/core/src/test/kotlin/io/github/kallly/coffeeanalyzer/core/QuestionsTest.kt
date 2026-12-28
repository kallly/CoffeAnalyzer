package io.github.kallly.coffeeanalyzer.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class QuestionsTest {
    private val catalog = Catalog.default
    private val form = BrewForm(catalog)
    private val questions = Questions(catalog)
    private val espresso = Machine("e", "espresso", "Expresso", mapOf("preinfusion" to "manual"))
    private val chemex = Machine("c", "chemex", "Chemex")
    private val moka = Machine("m", "moka", "Italienne")
    private fun find(label: String, vararg m: Machine) = questions.list(m.toList()).single { it.label == label }

    @Test fun `un seul interrupteur pour toute la preinfusion, sur chaque cafetiere`() {
        val q = find("Préinfusion", espresso, chemex, moka)
        assertEquals(setOf("preinf_on", "preinf_pause", "bloom", "bloom_water", "bloom_time"), q.ids)
        assertEquals(setOf("preinf_on", "preinf_pause"), questions.show(espresso, q, false).hidden)
        assertNull(questions.shown(moka, q))
        assertEquals(chemex, questions.show(questions.show(chemex, q, false), q, true))
    }

    @Test fun `masquee, une question reste vide partout`() {
        val m = questions.show(chemex, find("Préinfusion", chemex), false)
        val old = Brew("b", "c", "chemex", values = mapOf("bloom" to Entry("yes"), "bloom_time" to Entry("40"), "dose" to Entry("30")), startedAt = 1, finishedAt = 2)
        val carried = form.carry(m, old)
        assertEquals(setOf("dose"), carried.keys)
        assertTrue(form.missing(m, carried).none { it.id.startsWith("bloom") })
        assertTrue(form.missing(chemex, carried).any { it.id == "bloom" })
    }

    @Test fun `brouillon, ce qui etait repris s'en va, ce qui a ete note reste`() {
        val m = questions.show(chemex, find("Préinfusion", chemex), false)
        val carried = mapOf("bloom" to Entry("yes", Origin.CARRIED), "bloom_time" to Entry("40", Origin.CARRIED), "dose" to Entry("30", Origin.CARRIED))
        assertEquals(setOf("dose"), form.dropHidden(m, carried).keys)
        val typed = mapOf("bloom" to Entry("yes"), "bloom_time" to Entry("40"))
        assertEquals(typed, form.dropHidden(m, typed))
    }

    @Test fun `gout masquable, et chaque case dans une seule question`() {
        assertTrue("redo" in find("À refaire", moka).ids)
        val all = questions.list(listOf(espresso, chemex, moka, Machine("f", "french_press", "Française")))
        assertEquals(all.flatMap { it.ids }.toSet().size, all.sumOf { it.ids.size })
        assertEquals(all.size, all.distinctBy { it.part to it.label }.size)
    }

    @Test fun `nouvelle cafetiere, reprend ce qui est masque partout`() {
        val pre = find("Préinfusion", espresso, chemex)
        val e = questions.show(espresso, pre, false)
        assertTrue("bloom" in questions.inherit(chemex, listOf(e)).hidden)
        assertFalse("bloom" in questions.inherit(Machine("f", "french_press", "Française"), listOf(e, chemex)).hidden)
        assertEquals(emptySet<String>(), questions.inherit(chemex, emptyList()).hidden)
        assertEquals(1, questions.hiddenCount(listOf(e, chemex)))
    }

    @Test fun `export, une question masquee n'est pas dite non renseignee`() {
        val b = Brew("b", "c", "chemex", values = mapOf("dose" to Entry("30")), startedAt = 1, finishedAt = 2)
        fun text(m: Machine) = TextExport(Library(catalog, listOf(m), emptyList(), emptyList(), Format(catalog))).brews(listOf(b))
        val hidden = questions.show(questions.show(chemex, find("Préinfusion", chemex), false), find("Acidité", chemex), false)
        assertTrue("préinfusion" in text(chemex) && "acidité" in text(chemex))
        assertFalse("préinfusion" in text(hidden) || "acidité" in text(hidden))
    }
}

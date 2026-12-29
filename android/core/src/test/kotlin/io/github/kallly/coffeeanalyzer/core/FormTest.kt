package io.github.kallly.coffeeanalyzer.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class FormTest {
    private val catalog = Catalog.default
    private val form = BrewForm(catalog)
    private val onOff = Machine(
        "m", "espresso", "Percolateur",
        mapOf("temperature" to "read", "preinfusion" to "manual", "stop" to "manual", "grinding" to "portafilter"),
    )
    private fun brew(machine: Machine, vararg v: Pair<String, String>) =
        Brew("b", machine.id, machine.typeId, values = v.associate { it.first to Entry(it.second) }, startedAt = 1, finishedAt = 2)

    private fun ids(m: Machine, s: Stage) = form.available(m, s).map { it.id }

    @Test fun `machine on-off, temperature lue mais pas reglable`() {
        assertTrue("temp_read" in ids(onOff, Stage.DURING))
        assertFalse("temp_set" in ids(onOff, Stage.PREP))
        assertFalse("pressure_read" in ids(onOff, Stage.DURING))
        assertTrue("preinf_on" in ids(onOff, Stage.PREP))
    }

    @Test fun `aucune mesure ni gout repris, quelle que soit la machine`() {
        for (type in catalog.machineTypes) {
            val m = Machine("m", type.id, type.label, type.capabilities.associate { it.id to it.options.last().id })
            val all = catalog.criteria.values.associate { it.id to Entry(it.choices.firstOrNull()?.id ?: "3") }
            val carried = form.carry(m, Brew("b", "m", type.id, values = all, startedAt = 1, finishedAt = 2))
            assertTrue(carried.isNotEmpty())
            assertTrue(carried.keys.all { catalog.criterion(it).role == Role.SETTING })
            assertTrue(carried.values.all { it.origin == Origin.CARRIED })
        }
    }

    @Test fun `une case vide reste vide`() {
        val carried = form.carry(onOff, brew(onOff, "dose" to "18"))
        assertEquals(setOf("dose"), carried.keys)
        assertTrue(form.missing(onOff, carried).any { it.id == "grind" })
    }

    @Test fun `ratio nomme selon la cafetiere, sans rien inventer`() {
        fun mark(type: String, dose: Number, water: Number) = catalog.type(type).let { Derived.ratioMark(it, mapOf("dose" to Entry("$dose"), it.ratioWater to Entry("$water"))) }!!
        assertEquals("Ristretto", mark("espresso", 18, 25).label)
        assertEquals("Expresso", mark("espresso", 18, 36).label)
        // 2,46 s'affiche 2,5 : le nom suit le chiffre affiché.
        assertEquals("Lungo", mark("espresso", 18, 44.3).label)
        assertEquals("Lungo", mark("espresso", 10, 40).label)
        assertEquals("Équilibré", mark("chemex", 30, 500).label)
        assertNull(mark("espresso", 18, 90).zone); assertEquals(1.0, mark("espresso", 18, 90).position, 0.0)
        assertEquals("Très concentré", mark("espresso", 18, 9).label)
        assertEquals(.5, mark("espresso", 10, 20).position, 1e-9)
        assertNull(Derived.ratioMark(catalog.type("espresso"), mapOf("dose" to Entry("18"))))
    }

    @Test fun `ratio, meme cafe ou meme tasse`() {
        val (ristretto, espresso, _) = catalog.type("espresso").ratios
        assertEquals("14,1 à 23,5 g", espresso.water(9.4))
        assertEquals("13,8 à 22,9 g", espresso.dose(34.4))
        assertEquals("23 à 34 g", ristretto.dose(34.4))
        assertEquals("450 à 510 g", catalog.type("chemex").ratios[1].water(30.0))
    }

    @Test fun `critere masque ni affiche ni repris`() {
        val m = onOff.copy(hidden = setOf("dose"))
        assertFalse("dose" in ids(m, Stage.PREP))
        assertFalse("dose" in form.carry(m, brew(onOff, "dose" to "18")))
    }

    @Test fun `pas de reprise entre types differents`() {
        assertTrue(form.carry(onOff, brew(Machine("x", "moka", "x"), "dose" to "18")).isEmpty())
    }

    @Test fun `modifier marque la valeur, vider la retire`() {
        val carried = form.carry(onOff, brew(onOff, "dose" to "18"))
        assertEquals(Origin.ENTERED, form.set(carried, "dose", "19").getValue("dose").origin)
        assertNull(form.set(carried, "dose", null)["dose"])
    }

    @Test fun `couper la preinfusion retire ses details`() {
        var v = form.set(emptyMap(), "bloom", "yes")
        v = form.set(v, "bloom_time", "40")
        v = form.set(v, "bloom", "no")
        assertEquals(setOf("bloom"), v.keys)
    }

    @Test fun `moulin chiffre vers termes`() {
        val g = Grinder("g", "0-70", numeric = true, min = 0.0, max = 70.0)
        assertEquals(0, g.zone(0.0)); assertEquals(6, g.zone(70.0)); assertEquals(4, g.zone(42.0))
        assertEquals(0.6, g.position(42.0), 1e-9)
        assertEquals(42.0, g.fromPosition(0.6), 1e-9)
        val inverse = g.copy(fineIsLow = false)
        assertEquals(6, inverse.zone(0.0)); assertEquals(0, inverse.zone(70.0))
        assertEquals(0.4, inverse.position(42.0), 1e-9)
        val custom = g.copy(bounds = listOf(5.0, 12.0, 20.0, 30.0, 40.0, 55.0))
        assertEquals(1, custom.zone(5.0)); assertEquals(4, custom.zone(39.0))
        for (r in listOf(0.0, 13.0, 41.0, 70.0)) assertEquals(r, custom.fromPosition(custom.position(r)), 1e-9)
    }

    @Test fun `aucun est une reponse, pas un vide`() {
        assertEquals("none", Selection.toggleNone(null))
        assertEquals("fruity", Selection.toggleFamily("none", "fruity"))
        assertEquals("fruity,fruity.citrus", Selection.toggleDetail(null, "fruity", "citrus"))
        assertNull(Selection.toggleFamily("fruity,fruity.citrus", "fruity"))
        assertEquals("burnt:1", Selection.cycleDefect("none", "burnt"))
        assertEquals("burnt:2", Selection.cycleDefect("burnt:1", "burnt"))
        assertNull(Selection.cycleDefect("burnt:2", "burnt"))
    }

    @Test fun `mise en forme francaise`() {
        val f = Format(catalog)
        assertEquals("18,5 g", f.value(catalog.criterion("dose"), "18.5"))
        assertEquals("4 min 05", f.value(catalog.criterion("time_total"), "245"))
        assertEquals("42 (moyenne-grossière)", f.value(catalog.criterion("grind"), "42", Grinder("g", "g", true, 0.0, 70.0)))
        assertEquals("Fruité (agrumes)", f.value(catalog.criterion("aromas"), "fruity,fruity.citrus"))
    }

    @Test fun `calculs absents si donnee absente`() {
        val t = catalog.type("espresso")
        assertNull(Derived.ratio(t, mapOf("dose" to Entry("18"))))
        assertEquals(2.0, Derived.ratio(t, mapOf("dose" to Entry("18"), "yield" to Entry("36")))!!, 1e-9)
        assertNull(Derived.daysSince(null, 0))
    }
}

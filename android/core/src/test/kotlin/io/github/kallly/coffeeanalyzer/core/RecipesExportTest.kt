package io.github.kallly.coffeeanalyzer.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RecipesExportTest {
    private val catalog = Catalog.default
    private val grinder = Grinder("g", "Moulin", numeric = true, min = 0.0, max = 70.0)
    private val recipes = Recipes(catalog, listOf(grinder))
    private val base = mapOf("grind" to "42", "dose" to "30", "water" to "500", "water_temp" to "94")
    private fun brew(id: String, v: Map<String, String> = base, at: Long = 1_767_000_000_000, bean: String? = "b") =
        Brew(id, "m", "chemex", bean, grinderId = "g", values = v.mapValues { Entry(it.value) }, startedAt = at, finishedAt = at, zone = "Europe/Paris")

    @Test fun `identique aux tolerances pres`() {
        assertTrue(recipes.same(brew("1"), brew("2", base + ("dose" to "30.3") + ("water" to "510") + ("grind" to "43"))))
        assertFalse(recipes.same(brew("1"), brew("2", base + ("dose" to "31"))))
        assertFalse(recipes.same(brew("1"), brew("2", bean = "autre")))
        assertFalse(recipes.same(brew("1", bean = null), brew("2", bean = null)))
        assertTrue(Recipes(catalog, listOf(grinder), mapOf("dose" to 1.0)).same(brew("1"), brew("2", base + ("dose" to "31"))))
    }

    @Test fun `une inconnue principale empeche de conclure`() {
        assertFalse(recipes.same(brew("1"), brew("2", base - "water_temp")))
        assertTrue(recipes.same(brew("1", base + ("water_type" to "tap")), brew("2")))
        assertFalse("trop peu d'informations", recipes.same(brew("1", mapOf("dose" to "30")), brew("2", mapOf("dose" to "30"))))
    }

    @Test fun `en termes, deux termes voisins sont differents`() {
        val r = Recipes(catalog, listOf(Grinder("g", "Mots")))
        assertFalse(r.same(brew("1", base + ("grind" to "4")), brew("2", base + ("grind" to "5"))))
    }

    @Test fun `le groupe ne derive pas de proche en proche`() {
        val l = listOf(42, 43, 44).mapIndexed { i, g -> brew("$i", base + ("grind" to "$g"), 1000L + i) }
        assertEquals(listOf(listOf("0", "1")), recipes.groups(l).map { g -> g.map { it.id } })
    }

    @Test fun `ecarts de gout et explications`() {
        val l = listOf(brew("1", base + ("rating" to "6") + ("bitterness" to "1") + ("time_total" to "240")), brew("2", base + ("rating" to "8") + ("bitterness" to "4") + ("time_total" to "290")))
        assertEquals(listOf("bitterness", "rating"), recipes.tasteSpread(l).map { it.criterion.id })
        assertEquals(listOf("time_total"), recipes.differences(l).map { it.id })
    }

    private val lib = Library(
        catalog, listOf(Machine("m", "chemex", "Ma Chemex")), listOf(grinder),
        listOf(Bean("b", "Guji; \"nature\"", "Atelier", mapOf("roast" to "light", "roast_date" to "2025-12-19"))), Format(catalog),
    )

    @Test fun `texte redige, inconnu signale`() {
        val t = TextExport(lib).brews(listOf(brew("1", base + ("aromas" to "none") + ("time_total" to "245"))))
        for (s in listOf("Ma Chemex (chemex)", "mouture 42 (moyenne-grossière)", "durée totale 4 min 05", "aucun arôme net", "torréfié 10 jours avant", "1 g de café pour 16,7 g d'eau")) assertTrue("$s absent :\n$t", s in t)
        val missing = t.lines().first { it.startsWith("Non renseigné") }
        assertTrue("amertume" in missing); assertFalse("arômes," in missing.replace("intensité aromatique", ""))
    }

    @Test fun `csv lisible par un tableur francais`() {
        val csv = CsvExport(lib).export(listOf(brew("1", base + ("dose" to "18.5")).copy(note = "=HYPERLINK(1)\nsuite")))
        assertTrue(csv.startsWith("\uFEFFIdentifiant;Date;Heure;Jour;"))
        assertTrue("\"Guji; \"\"nature\"\"\"" in csv)
        assertTrue(";18,5;" in csv)
        assertTrue("\"'=HYPERLINK(1)\nsuite\"" in csv)
        val head = csv.lineSequence().first().split(';')
        assertEquals(head.size, head.distinct().size)
        val en = CsvExport(lib).export(listOf(brew("1", base + ("dose" to "18.5"))), CsvExport.Style.INTERNATIONAL)
        assertTrue(",18.5," in en)
    }

    @Test fun `csv, case vide reste vide`() {
        val lines = CsvExport(lib.let { Library(it.catalog, it.machines, it.grinders, emptyList(), it.format) }).export(listOf(brew("1"))).trim().split("\r\n").map { it.split(';') }
        assertEquals(lines[0].size, lines[1].size)
        assertEquals("", lines[1][lines[0].indexOf("Amertume (0 à 5)")])
        assertEquals("30", lines[1][lines[0].indexOf("Dose de café (g)")])
    }
}

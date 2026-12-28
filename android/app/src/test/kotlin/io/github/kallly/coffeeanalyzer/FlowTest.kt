package io.github.kallly.coffeeanalyzer

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import io.github.kallly.coffeeanalyzer.core.Bean
import io.github.kallly.coffeeanalyzer.core.BrewForm
import io.github.kallly.coffeeanalyzer.core.Catalog
import io.github.kallly.coffeeanalyzer.core.Grinder
import io.github.kallly.coffeeanalyzer.core.Origin
import io.github.kallly.coffeeanalyzer.data.CoffeeDatabase
import io.github.kallly.coffeeanalyzer.data.Repository
import io.github.kallly.coffeeanalyzer.data.TimerStore
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class FlowTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val form = BrewForm(Catalog.default)
    private var clock = 1000L
    private fun open() = Room.databaseBuilder(context, CoffeeDatabase::class.java, "test.db").allowMainThreadQueries().build()
    private var db = open()
    private fun repo() = Repository(db.dao(), form) { clock++ }

    @After fun close() { db.close(); context.deleteDatabase("test.db") }

    @Test fun `un brouillon survit a la fermeture de l'appli`() = runTest {
        repo().save(Fixtures.espresso)
        val b = repo().startBrew(Fixtures.espresso)
        repo().save(b.copy(values = form.set(b.values, "dose", "18.5"), step = 1, note = "test"))
        db.close(); db = open()
        val back = repo().brew(b.id)!!
        assertTrue(back.isDraft)
        assertEquals("18.5", back.text("dose")); assertEquals(1, back.step); assertEquals("test", back.note)
    }

    @Test fun `le cafe suivant reprend les reglages, pas les mesures`() = runTest {
        val r = repo()
        r.save(Fixtures.espresso); r.save(Fixtures.grinder); r.save(Bean("b", "Guji"))
        val first = r.startBrew(Fixtures.espresso)
        assertTrue(first.values.isEmpty())
        var v = first.values
        for ((k, x) in listOf("grind" to "12", "dose" to "18", "time_total" to "28", "yield" to "36", "rating" to "8", "aromas" to "fruity")) v = form.set(v, k, x)
        r.finish(first.copy(values = v, beanId = "b"))

        val next = r.startBrew(Fixtures.espresso)
        assertEquals(setOf("grind", "dose"), next.values.keys)
        assertTrue(next.values.values.all { it.origin == Origin.CARRIED })
        assertEquals("b", next.beanId); assertEquals(first.id, next.carriedFrom)
        assertFalse(r.brew(first.id)!!.isDraft)
    }

    @Test fun `un brouillon non termine ne sert pas de modele`() = runTest {
        val r = repo()
        val d = r.startBrew(Fixtures.moka)
        r.save(d.copy(values = form.set(emptyMap(), "dose", "16")))
        assertTrue(r.startBrew(Fixtures.moka).values.isEmpty())
    }

    @Test fun `changer de moulin ne reprend pas le chiffre de mouture`() = runTest {
        val r = repo()
        r.save(Fixtures.grinder)
        val d = r.startBrew(Fixtures.moka)
        r.finish(d.copy(values = form.set(form.set(emptyMap(), "grind", "20"), "dose", "16")))
        r.save(Fixtures.grinder.copy(archived = true)); r.save(Grinder("g2", "Autre", numeric = true))
        assertEquals(setOf("dose"), r.startBrew(Fixtures.moka).values.keys)
    }

    @Test fun `vider une case la supprime vraiment`() = runTest {
        val r = repo()
        val b = r.startBrew(Fixtures.moka)
        val filled = b.copy(values = form.set(emptyMap(), "dose", "16"))
        r.save(filled); r.save(filled.copy(values = form.set(filled.values, "dose", null)))
        assertNull(r.brew(b.id)!!.values["dose"])
    }

    @Test fun `conseils modifies conserves, conseils d'origine suivent l'appli`() = runTest {
        val r = repo()
        r.save(Fixtures.moka.copy(tips = "- mon conseil")); r.save(Fixtures.chemex)
        val m = r.machines.first().associateBy { it.id }
        assertEquals("- mon conseil", m.getValue("m3").tips)
        // null = lu dans le catalogue embarqué, donc remplacé par celui de la prochaine version.
        assertNull(m.getValue("m1").tips)
    }

    @Test fun `le chronometre continue appli fermee`() {
        val prefs = context.getSharedPreferences("t", 0)
        var now = 10_000L
        TimerStore(prefs) { now }.toggle()
        now += 30_000
        val reopened = TimerStore(prefs) { now }
        assertEquals(30_000, reopened.state.value.elapsed(now))
        reopened.toggle(); now += 5_000
        assertEquals(30_000, reopened.state.value.elapsed(now))
    }

    @Test fun `une variation pre-remplit le depart avec un seul changement marque`() = runTest {
        val r = repo()
        r.save(Fixtures.espresso); r.save(Fixtures.grinder); r.save(Fixtures.beans[1]); r.save(Fixtures.beans[0])
        val lib = io.github.kallly.coffeeanalyzer.core.Library(Catalog.default, listOf(Fixtures.espresso), listOf(Fixtures.grinder), Fixtures.beans, io.github.kallly.coffeeanalyzer.core.Format(Catalog.default))
        val v = io.github.kallly.coffeeanalyzer.core.Variations(lib, io.github.kallly.coffeeanalyzer.core.Recipes(Catalog.default, listOf(Fixtures.grinder))).propose(Fixtures.espresso, listOf(Fixtures.sameA), "b1", null)!!.ideas.first()
        val b = r.brew(r.startBrew(Fixtures.espresso, Fixtures.sameA, v.plan).id)!!
        assertEquals("s1", b.baseBrewId); assertEquals("b1", b.beanId); assertEquals(listOf(v.criterion.id), b.variedCriteria)
        assertEquals(setOf(v.criterion.id), b.values.filter { (k, e) -> e.value != Fixtures.sameA.text(k) }.keys)
        assertEquals(Origin.EXPERIMENT, b.values.getValue(v.criterion.id).origin)
        assertNull(b.text("rating")); assertNull(b.text("time_total"))
    }
}

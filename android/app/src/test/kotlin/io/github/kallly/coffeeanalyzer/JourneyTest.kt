package io.github.kallly.coffeeanalyzer

import android.content.ClipboardManager
import android.content.Context
import android.os.Looper
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.room.Room
import androidx.test.espresso.Espresso
import androidx.test.core.app.ApplicationProvider
import io.github.kallly.coffeeanalyzer.core.Bean
import io.github.kallly.coffeeanalyzer.core.Brew
import io.github.kallly.coffeeanalyzer.core.Entry
import io.github.kallly.coffeeanalyzer.core.Machine
import io.github.kallly.coffeeanalyzer.core.Origin
import io.github.kallly.coffeeanalyzer.data.AppSettings
import io.github.kallly.coffeeanalyzer.data.CoffeeDatabase
import io.github.kallly.coffeeanalyzer.ui.AppNav
import io.github.kallly.coffeeanalyzer.ui.theme.CoffeeTheme
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf

/** Parcours complet dans la vraie navigation, comme une personne qui découvre l'appli. */
@RunWith(RobolectricTestRunner::class)
class JourneyTest {
    @get:Rule val rule = createComposeRule()
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val container = AppContainer(context, Room.inMemoryDatabaseBuilder(context, CoffeeDatabase::class.java).allowMainThreadQueries().build())

    private fun waitText(t: String) = rule.waitUntil(5000) { rule.onAllNodesWithText(t).fetchSemanticsNodes().isNotEmpty() }
    private fun tap(t: String) { waitText(t); rule.onAllNodesWithText(t).onFirst().performClick() }
    private fun waitDesc(d: String) = rule.waitUntil(5000) { rule.onAllNodes(hasContentDescription(d)).fetchSemanticsNodes().isNotEmpty() }
    private fun tapDesc(d: String) { waitDesc(d); rule.onNodeWithContentDescription(d).performScrollTo().performClick() }

    @Test fun `du premier lancement au deuxieme cafe`() {
        // Les réglages sont partagés par tous les tests du processus.
        runBlocking { container.settings.update { AppSettings() } }
        rule.setContent {
            val s by container.settings.flow.collectAsState(null)
            s?.let { CoffeeTheme(it.theme) { AppNav(container, it) } }
        }
        tap("Italienne"); tap("Continuer"); tap("Continuer"); tap("Commencer")
        waitText("Pas encore de café"); tap("Italienne")

        waitText("Choisir un paquet"); tap("Choisir un paquet")
        waitText("Nom du café"); rule.onNodeWithText("Nom du café").performTextInput("Brésil")
        tap("Ajouter et choisir")
        waitText("Brésil")
        tapDesc("Augmenter : Dose de café"); waitDesc("Dose de café, 16 g")
        tapDesc("Augmenter : Dose de café"); waitDesc("Dose de café, 16,5 g")
        tapDesc("Puissance 5 sur 9")

        // Quitter puis reprendre.
        rule.onNodeWithContentDescription("Retour").performClick()
        tap("Reprendre"); waitDesc("Dose de café, 16,5 g")

        // Ratio : inconnu tant que l'eau manque ; les repères s'ouvrent d'un appui.
        waitText("Quel ratio viser ?"); rule.onNodeWithText("Quel ratio viser ?").performScrollTo().performClick()
        waitText("Classique"); waitText("Avec 16,5 g de café"); waitText("132 à 182 g d'eau")
        Espresso.pressBack(); rule.waitUntil(5000) { rule.onAllNodesWithText("Classique").fetchSemanticsNodes().isEmpty() }

        tap("Continuer"); tapDesc("Augmenter : Durée totale"); waitDesc("Durée totale, 5 min")
        tap("Continuer"); tapDesc("Amertume, 3 sur 5")
        tap("Terminer"); tap("Ajouter à l'historique")
        waitText("Derniers cafés")
        rule.onNodeWithText("1 café noté").assertIsDisplayed()

        tap("Italienne"); waitDesc("Dose de café, 16,5 g")
        val (second, first) = runBlocking { container.repository.brews.first() }.sortedBy { it.isDraft }.let { it[1] to it[0] }
        assertEquals("300", first.text("time_total")); assertEquals("3", first.text("bitterness"))
        assertEquals(setOf("dose", "heat"), second.values.keys)
        assertEquals(Origin.CARRIED, second.values.getValue("dose").origin)
        assertNull(second.text("time_total"))
        assertEquals(first.beanId, second.beanId)
    
        // Historique : fiche, puis refaire ce café.
        rule.onNodeWithContentDescription("Retour").performClick()
        tap("Historique"); waitText("Tous les cafés"); tap("Brésil")
        waitText("Préparation"); tap("Refaire ce café"); waitDesc("Dose de café, 16,5 g")
        assertEquals(first.id, runBlocking { container.repository.brews.first() }.first { it.isDraft && it.id != second.id }.carriedFrom)

        // Paquet : son goût d'après les cafés terminés seulement.
        rule.onNodeWithContentDescription("Retour").performClick()
        tap("Mes cafés"); tap("Brésil")
        waitText("D'après 1 café")
    }

    @Test fun `masquer la preinfusion, meme avec un cafe en cours`() {
        val chemex = Machine("c", "chemex", "Chemex")
        runBlocking {
            container.settings.update { AppSettings(onboarded = true) }
            container.repository.save(chemex)
            container.repository.save(Brew("old", "c", "chemex", values = mapOf("dose" to Entry("30"), "bloom" to Entry("yes"), "bloom_time" to Entry("40")), startedAt = 1, finishedAt = 2))
            container.repository.startBrew(chemex)
        }
        rule.setContent {
            val s by container.settings.flow.collectAsState(null)
            s?.let { CoffeeTheme(it.theme) { AppNav(container, it) } }
        }
        tap("Reprendre"); waitText("Préinfusion"); rule.onNodeWithContentDescription("Retour").performClick()
        waitDesc("Réglages"); rule.onNodeWithContentDescription("Réglages").performClick()
        waitText("Questions affichées"); rule.onNodeWithText("Questions affichées").performScrollTo().performClick()
        waitText("Préinfusion"); rule.onNodeWithText("Préinfusion").performScrollTo().performClick()
        rule.waitUntil(5000) { runBlocking { container.repository.machines.first() }.single().hidden == setOf("bloom", "bloom_water", "bloom_time") }
        rule.onNodeWithContentDescription("Retour").performClick()
        waitText("1 masquée"); rule.onNodeWithContentDescription("Retour").performClick()

        tap("Reprendre"); waitDesc("Dose de café, 30 g")
        assertEquals(0, rule.onAllNodesWithText("Préinfusion").fetchSemanticsNodes().size)
        tap("Continuer"); tap("Continuer"); tap("Terminer"); tap("Ajouter à l'historique"); waitText("Derniers cafés")
        val (old, new) = runBlocking { container.repository.brews.first() }.sortedBy { it.startedAt }
        assertEquals(setOf("dose"), new.values.keys)
        assertEquals("40", old.text("bloom_time"))
    }

    @Test fun `copier le texte d'un cafe`() {
        runBlocking {
            container.settings.update { AppSettings(onboarded = true) }
            container.repository.save(Machine("c", "chemex", "Chemex"))
            container.repository.save(Bean("b", "Sidamo"))
            container.repository.save(Brew("old", "c", "chemex", beanId = "b", values = mapOf("dose" to Entry("30"), "water" to Entry("500")), note = "Très bon", startedAt = 1, finishedAt = 2))
        }
        rule.setContent {
            val s by container.settings.flow.collectAsState(null)
            s?.let { CoffeeTheme(it.theme) { AppNav(container, it) } }
        }
        waitText("Sidamo"); rule.onNodeWithText("Sidamo").performScrollTo().performClick()
        // Les repères de ratio s'ouvrent aussi depuis un café déjà noté.
        waitText("Ratio équilibré"); rule.onNodeWithText("Ratio équilibré").performScrollTo().performClick()
        waitText("33 à 42 g de café")
        Espresso.pressBack(); rule.waitUntil(5000) { rule.onAllNodesWithText("Quel ratio ?").fetchSemanticsNodes().isEmpty() }
        waitDesc("Envoyer"); rule.onNodeWithContentDescription("Envoyer").performClick()
        tap("Copier le texte")
        val clipboard = context.getSystemService(ClipboardManager::class.java)
        rule.waitUntil(5000) { rule.waitForIdle(); shadowOf(Looper.getMainLooper()).idle(); clipboard.hasPrimaryClip() }
        val text = clipboard.primaryClip!!.getItemAt(0).text.toString()
        assertEquals(runBlocking { container.exporter.text(container.repository.brews.first()) }, text)
        assert("30 g" in text && "Très bon" in text) { text }
        rule.waitUntil(5000) { rule.onAllNodesWithText("Copier le texte").fetchSemanticsNodes().isEmpty() }
    }
}

package io.github.kallly.coffeeanalyzer

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTouchInput
import io.github.kallly.coffeeanalyzer.core.Catalog
import io.github.kallly.coffeeanalyzer.core.Format
import io.github.kallly.coffeeanalyzer.core.Library
import io.github.kallly.coffeeanalyzer.core.Recipes
import io.github.kallly.coffeeanalyzer.ui.analysis.AnalysisActions
import io.github.kallly.coffeeanalyzer.ui.analysis.AnalysisScreen
import io.github.kallly.coffeeanalyzer.ui.theme.CoffeeTheme
import io.github.kallly.coffeeanalyzer.ui.history.DeleteScreen
import io.github.kallly.coffeeanalyzer.ui.history.HistoryUi
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class AnalysisFlowTest {
    @get:Rule val rule = createComposeRule()
    private val f = Fixtures

    @Test fun `tirer une pointe du radar change le gout cherche`() {
        rule.setContent {
            CoffeeTheme { AnalysisScreen(Library(Catalog.default, f.machines, listOf(f.grinder), f.beans, Format(Catalog.default)), Recipes(Catalog.default, listOf(f.grinder)), f.simulated, AnalysisActions()) }
        }
        rule.onNodeWithText("Équilibré").assertIsSelected()
        rule.onNode(hasContentDescription("Ce que tu cherches : Acidité 2,5", substring = true)).performTouchInput {
            // Acidité : pointe du haut, à mi-rayon.
            val from = Offset(centerX, centerY - width * .16f)
            down(from); moveBy(Offset(0f, -width * .05f)); moveBy(Offset(0f, -width * .2f)); up()
        }
        rule.onNodeWithText("Équilibré").assertIsNotSelected()
        rule.onNode(hasContentDescription("Ce que tu cherches : Acidité 5", substring = true)).assertExists()
        rule.onNodeWithText("Corsé").performClick()
        rule.onNode(hasContentDescription("Ce que tu cherches : Acidité 1,", substring = true)).assertExists()
    }

    @Test fun `le changement propose vers la cible part dans le prochain cafe`() {
        val first = f.espressoDraft.copy(id = "f1", finishedAt = f.espressoDraft.startedAt, values = f.espressoDraft.values + mapOf("flow_espresso" to "fast", "acidity" to "3", "aroma" to "3", "sweetness" to "3", "finish" to "3", "body" to "0", "bitterness" to "2").mapValues { io.github.kallly.coffeeanalyzer.core.Entry(it.value) })
        val plans = mutableListOf<io.github.kallly.coffeeanalyzer.core.BrewPlan>()
        rule.setContent {
            CoffeeTheme { AnalysisScreen(Library(Catalog.default, f.machines, listOf(f.grinder), f.beans, Format(Catalog.default)), Recipes(Catalog.default, listOf(f.grinder)), listOf(first), AnalysisActions(attempt = { plans += it })) }
        }
        rule.onNodeWithText("Peut corriger : écoulement trop rapide.").assertExists()
        rule.onNodeWithText("C'est un essai, pas une garantie.").assertExists()
        rule.onNodeWithText("Essayer ce changement").performScrollTo().performClick()
        assertEquals(setOf("grind"), plans.single().changes.keys)
        assertEquals("f1", plans.single().base.id)
    }

    @Test fun `supprimer marque, se ravise, puis valide`() {
        val deleted = mutableListOf<String>()
        val lib = Library(Catalog.default, f.machines, listOf(f.grinder), f.beans, Format(Catalog.default))
        rule.setContent { CoffeeTheme { DeleteScreen(HistoryUi(lib, listOf(f.sameA, f.sameB, f.sameC), Recipes(Catalog.default, listOf(f.grinder))), {}, { l -> deleted += l.map { it.id } }) } }
        repeat(2) { rule.onAllNodes(hasContentDescription("Marquer pour suppression")).onFirst().performClick() }
        rule.onNodeWithText("Supprimer 2 cafés").assertExists()
        rule.onAllNodes(hasContentDescription("Garder ce café")).onFirst().performClick()
        assertEquals(emptyList<String>(), deleted)
        rule.onNodeWithText("Supprimer 1 café").performClick()
        assertEquals(listOf("s2"), deleted)
    }
}

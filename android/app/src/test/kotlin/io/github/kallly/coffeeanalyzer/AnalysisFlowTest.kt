package io.github.kallly.coffeeanalyzer

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import io.github.kallly.coffeeanalyzer.core.Catalog
import io.github.kallly.coffeeanalyzer.core.Format
import io.github.kallly.coffeeanalyzer.core.Library
import io.github.kallly.coffeeanalyzer.core.Recipes
import io.github.kallly.coffeeanalyzer.ui.analysis.AnalysisActions
import io.github.kallly.coffeeanalyzer.ui.analysis.AnalysisScreen
import io.github.kallly.coffeeanalyzer.ui.theme.CoffeeTheme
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
}

package io.github.kallly.coffeeanalyzer

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.github.takahirom.roborazzi.captureRoboImage
import io.github.kallly.coffeeanalyzer.core.Brew
import io.github.kallly.coffeeanalyzer.core.Catalog
import io.github.kallly.coffeeanalyzer.core.Format
import io.github.kallly.coffeeanalyzer.core.Machine
import io.github.kallly.coffeeanalyzer.data.AppSettings
import io.github.kallly.coffeeanalyzer.data.ThemeChoice
import io.github.kallly.coffeeanalyzer.data.TimerState
import io.github.kallly.coffeeanalyzer.ui.Tab
import io.github.kallly.coffeeanalyzer.ui.TabBar
import io.github.kallly.coffeeanalyzer.ui.beans.BeanEditScreen
import io.github.kallly.coffeeanalyzer.ui.beans.BeansScreen
import io.github.kallly.coffeeanalyzer.ui.brew.BeanPanel
import io.github.kallly.coffeeanalyzer.ui.brew.BrewActions
import io.github.kallly.coffeeanalyzer.ui.brew.BrewScreen
import io.github.kallly.coffeeanalyzer.ui.brew.BrewUi
import io.github.kallly.coffeeanalyzer.ui.brew.RecapPanel
import io.github.kallly.coffeeanalyzer.ui.components.TipsPanel
import io.github.kallly.coffeeanalyzer.ui.equipment.GrinderEditScreen
import io.github.kallly.coffeeanalyzer.ui.equipment.MachineEditScreen
import io.github.kallly.coffeeanalyzer.ui.equipment.OnboardingScreen
import io.github.kallly.coffeeanalyzer.ui.equipment.TipsEditScreen
import io.github.kallly.coffeeanalyzer.ui.home.HomeActions
import io.github.kallly.coffeeanalyzer.ui.home.HomeScreen
import io.github.kallly.coffeeanalyzer.ui.home.HomeUi
import io.github.kallly.coffeeanalyzer.ui.settings.SettingsActions
import io.github.kallly.coffeeanalyzer.ui.settings.SettingsScreen
import io.github.kallly.coffeeanalyzer.ui.settings.TolerancesScreen
import io.github.kallly.coffeeanalyzer.ui.theme.CoffeeTheme
import io.github.kallly.coffeeanalyzer.ui.theme.LocalPalette
import io.github.kallly.coffeeanalyzer.ui.timer.TimerActions
import io.github.kallly.coffeeanalyzer.ui.timer.TimerPanel
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Captures des vrais écrans. `./gradlew recordRoborazziDebug` écrit dans docs/captures. */
@RunWith(RobolectricTestRunner::class)
class CaptureTest {
    private val f = Fixtures
    private val format = Format(Catalog.default)

    private fun shot(name: String, theme: ThemeChoice = ThemeChoice.CARNET, content: @Composable () -> Unit) =
        captureRoboImage("../../docs/captures/$name.png") { CoffeeTheme(theme) { content() } }

    private fun sheet(name: String, theme: ThemeChoice = ThemeChoice.CARNET, content: @Composable () -> Unit) =
        shot(name, theme) { Box(Modifier.background(LocalPalette.current.card).padding(top = 20.dp)) { content() } }

    private fun ui(m: Machine, b: Brew, prev: Brew?) = BrewUi(b, m, f.beans, listOf(f.grinder), prev, AppSettings())

    @Composable
    private fun Flow(ui: BrewUi, timer: TimerState = TimerState()) = BrewScreen(ui, timer, TimerActions(), BrewActions())

    private val home = HomeUi(f.machines, f.beans, listOf(f.chemexDraft, f.espressoDone, f.chemexDone, f.mokaDone))

    @Composable
    private fun Home(ui: HomeUi) = Column(Modifier.fillMaxSize()) { HomeScreen(ui, HomeActions(), Modifier.weight(1f)); TabBar(Tab.HOME) {} }

    @Test fun home() = shot("home") { Home(home) }
    @Test fun homeNight() = shot("home-nuit", ThemeChoice.NUIT) { Home(home) }
    @Test fun onboarding() = shot("onboarding") { OnboardingScreen(format, 0, listOf("espresso", "chemex")) { _, _ -> } }
    @Test @Config(qualifiers = "+h1000dp") fun onboardingCaps() = shot("onboarding-capacites") { OnboardingScreen(format, 2, listOf("espresso")) { _, _ -> } }

    @Test fun prepChemex() = shot("prep-chemex") { Flow(ui(f.chemex, f.chemexDraft, f.chemexDone)) }
    @Test fun prepChemexLabo() = shot("prep-chemex-labo", ThemeChoice.LABO) { Flow(ui(f.chemex, f.chemexDraft, f.chemexDone)) }
    @Test fun prepChemexNuit() = shot("prep-chemex-nuit", ThemeChoice.NUIT) { Flow(ui(f.chemex, f.chemexDraft, f.chemexDone)) }
    @Test @Config(fontScale = 1.5f) fun prepLargeFont() = shot("prep-grande-police") { Flow(ui(f.chemex, f.chemexDraft, f.chemexDone)) }
    @Test @Config(qualifiers = "+h1300dp") fun prepEspressoEmpty() = shot("prep-expresso-vide") { Flow(ui(f.espresso, Brew("x", "m2", "espresso", startedAt = f.at(28)), null)) }
    @Test @Config(qualifiers = "+h1300dp") fun prepMoka() = shot("prep-italienne") { Flow(ui(f.moka, Brew("x", "m3", "moka", startedAt = f.at(28)), null)) }
    @Test fun during() = shot("pendant-expresso") { Flow(ui(f.espresso, f.espressoDraft, f.espressoDone), TimerState(accumulated = 29_400)) }
    @Test @Config(qualifiers = "+h2150dp") fun cup() = shot("tasse-expresso") { Flow(ui(f.espresso, f.espressoCup, f.espressoDone)) }

    @Test fun recap() = sheet("recap") { RecapPanel(ui(f.espresso, f.espressoCup, f.espressoDone), {}, {}) }
    @Test fun timer() = sheet("chronometre") { TimerPanel(TimerState(accumulated = 29_400, laps = listOf(7_200, 12_100)), TimerActions(), ui(f.espresso, f.espressoDraft, null).timerTargets) { _, _ -> } }
    @Test fun tips() = sheet("conseils") { TipsPanel("Expresso", Catalog.default.tips.getValue("espresso")) {} }
    @Test fun tipsEdit() = shot("conseils-edition") { TipsEditScreen(f.espresso, {}, {}) }
    @Test fun beanPicker() = sheet("choix-cafe") { BeanPanel(f.beans, "b1", f.at(28), format, {}, {}) }

    @Test fun beans() = shot("mes-cafes") { Column { BeansScreen(f.beans, mapOf("b1" to 12, "b2" to 1), format, f.at(28), {}, Modifier.weight(1f)); TabBar(Tab.BEANS) {} } }
    @Test @Config(qualifiers = "+h2300dp") fun beanEdit() = shot("fiche-paquet") { BeanEditScreen(f.beans[0], false, format, {}, {}) }
    @Test @Config(qualifiers = "+h1300dp") fun machineEdit() = shot("cafetiere-expresso") { MachineEditScreen(f.espresso, false, listOf(f.grinder), format, {}, {}, {}) }
    @Test @Config(qualifiers = "+h1500dp") fun grinderEdit() = shot("moulin") { GrinderEditScreen(f.grinder, false, format, {}, {}) }
    @Test @Config(qualifiers = "+h1100dp") fun settings() = shot("reglages") { SettingsScreen(AppSettings(), f.machines, listOf(f.grinder), SettingsActions()) }
    @Test fun tolerances() = shot("tolerances") { TolerancesScreen(emptyMap(), format, {}, {}) }
}

package io.github.kallly.coffeeanalyzer

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Paint
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import coil3.ImageLoader
import coil3.SingletonImageLoader
import com.github.takahirom.roborazzi.captureRoboImage
import io.github.kallly.coffeeanalyzer.core.Brew
import io.github.kallly.coffeeanalyzer.core.Catalog
import io.github.kallly.coffeeanalyzer.core.Format
import io.github.kallly.coffeeanalyzer.core.Library
import io.github.kallly.coffeeanalyzer.core.Machine
import io.github.kallly.coffeeanalyzer.core.Profile
import io.github.kallly.coffeeanalyzer.core.Recipes
import io.github.kallly.coffeeanalyzer.core.TextExport
import io.github.kallly.coffeeanalyzer.data.AppSettings
import io.github.kallly.coffeeanalyzer.data.PhotoStore
import io.github.kallly.coffeeanalyzer.data.ThemeChoice
import io.github.kallly.coffeeanalyzer.data.TimerState
import io.github.kallly.coffeeanalyzer.ui.Tab
import io.github.kallly.coffeeanalyzer.ui.TabBar
import io.github.kallly.coffeeanalyzer.ui.analysis.AnalysisActions
import io.github.kallly.coffeeanalyzer.ui.analysis.AnalysisScreen
import io.github.kallly.coffeeanalyzer.ui.analysis.AnalysisTab
import io.github.kallly.coffeeanalyzer.ui.beans.BeanDetailScreen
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
import io.github.kallly.coffeeanalyzer.ui.history.BrewDetailScreen
import io.github.kallly.coffeeanalyzer.ui.history.CompareScreen
import io.github.kallly.coffeeanalyzer.ui.history.DetailActions
import io.github.kallly.coffeeanalyzer.ui.history.FilterPanel
import io.github.kallly.coffeeanalyzer.ui.history.HistoryActions
import io.github.kallly.coffeeanalyzer.ui.history.HistoryFilter
import io.github.kallly.coffeeanalyzer.ui.history.HistoryScreen
import io.github.kallly.coffeeanalyzer.ui.history.HistoryUi
import io.github.kallly.coffeeanalyzer.ui.history.SharePanel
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
import kotlinx.coroutines.Dispatchers
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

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

    private fun RatioShot(name: String, theme: ThemeChoice = ThemeChoice.CARNET) = sheet(name, theme) { io.github.kallly.coffeeanalyzer.ui.components.RatioPanel(Catalog.default.type("espresso"), f.espressoDraft.values) }
    @Test fun ratio() = RatioShot("ratio")
    @Test fun ratioNight() = RatioShot("ratio-nuit", ThemeChoice.NUIT)
    @Test @Config(fontScale = 1.5f) fun ratioLarge() = RatioShot("ratio-grande-police")
    @Test @Config(fontScale = 1.5f) fun ratioCardLarge() = shot("ratio-carte-grande-police") { Flow(ui(f.espresso, f.espressoDraft, f.espressoDone)) }
    @Test fun ratioCardNight() = shot("ratio-carte-nuit", ThemeChoice.NUIT) { Flow(ui(f.espresso, f.espressoDraft, f.espressoDone)) }
    @Test @Config(qualifiers = "+h1300dp") fun ratioPrep() = shot("ratio-preparation") { Flow(ui(f.chemex, f.chemexDraft, f.chemexDone)) }
    @Test fun recap() = sheet("recap") { RecapPanel(ui(f.espresso, f.espressoCup, f.espressoDone), {}, {}) }
    @Test fun timer() = sheet("chronometre") { TimerPanel(TimerState(accumulated = 29_400, laps = listOf(7_200, 12_100)), TimerActions(), ui(f.espresso, f.espressoDraft, null).timerTargets) { _, _ -> } }
    @Test fun tips() = sheet("conseils") { TipsPanel("Expresso", Catalog.default.tips.getValue("espresso")) {} }
    private fun MokaTips(name: String, theme: ThemeChoice = ThemeChoice.CARNET) = sheet(name, theme) { TipsPanel("Italienne", Catalog.default.tips.getValue("moka")) {} }
    @Test @Config(qualifiers = "+h1700dp") fun mokaTips() = MokaTips("conseils-italienne")
    @Test @Config(qualifiers = "+h1700dp") fun mokaTipsNight() = MokaTips("conseils-italienne-nuit", ThemeChoice.NUIT)
    @Test @Config(qualifiers = "+h2600dp", fontScale = 1.5f) fun mokaTipsLarge() = MokaTips("conseils-italienne-grande-police")
    @Test fun tipsEdit() = shot("conseils-edition") { TipsEditScreen(f.espresso, {}, {}) }
    @Test fun beanPicker() = sheet("choix-cafe") { BeanPanel(f.beans, "b1", f.at(28), format, {}, {}) }

    @Test fun beans() = shot("mes-cafes") { Column { BeansScreen(f.beans, mapOf("b1" to 12, "b2" to 1), format, f.at(28), {}, Modifier.weight(1f)); TabBar(Tab.BEANS) {} } }
    @Test @Config(qualifiers = "+h2300dp") fun beanEdit() = shot("fiche-paquet") { BeanEditScreen(f.beans[0], false, format, {}, {}) }
    @Test @Config(qualifiers = "+h1300dp") fun machineEdit() = shot("cafetiere-expresso") { MachineEditScreen(f.espresso, false, listOf(f.grinder), format, {}, {}, {}) }
    @Test @Config(qualifiers = "+h1500dp") fun grinderEdit() = shot("moulin") { GrinderEditScreen(f.grinder, false, format, {}, {}) }
    @Test @Config(qualifiers = "+h1450dp") fun settings() = shot("reglages") { SettingsScreen(AppSettings(), f.machines, listOf(f.grinder), SettingsActions(), 12) }
    private val someHidden get() = io.github.kallly.coffeeanalyzer.core.Questions(Catalog.default).let { q ->
        f.machines.map { m -> q.list(f.machines).filter { it.label in setOf("Préinfusion", "Type d'eau", "Défauts") || it.label == "Écoulement" && m.typeId == "chemex" }.fold(m) { x, y -> q.show(x, y, false) } }
    }
    private fun QuestionShot(name: String, theme: ThemeChoice = ThemeChoice.CARNET) = shot(name, theme) { io.github.kallly.coffeeanalyzer.ui.equipment.QuestionsScreen(someHidden, {}, {}) }
    @Test @Config(qualifiers = "+h3100dp") fun questions() = QuestionShot("questions")
    @Test fun questionsNight() = QuestionShot("questions-nuit", ThemeChoice.NUIT)
    @Test @Config(fontScale = 1.5f) fun questionsLarge() = QuestionShot("questions-grande-police")
    @Test @Config(qualifiers = "+h1500dp") fun settingsHidden() = shot("reglages-questions") { SettingsScreen(AppSettings(), someHidden, listOf(f.grinder), SettingsActions(), 12) }
    @Test fun tolerances() = shot("tolerances") { TolerancesScreen(emptyMap(), format, {}, {}) }

    private val lib = Library(Catalog.default, f.machines, listOf(f.grinder), f.beans, format)
    private val recipes = Recipes(Catalog.default, listOf(f.grinder))
    private val history = HistoryUi(lib, f.history, recipes)
    private val same = listOf(f.sameA, f.sameB, f.sameC)

    @Composable
    private fun Hist(groups: Boolean = false, selection: Set<String> = emptySet()) =
        Column { HistoryScreen(history, HistoryActions(), Modifier.weight(1f), initialGroups = groups, initialSelection = selection); TabBar(Tab.HISTORY) {} }

    @Test fun history() = shot("historique") { Hist() }
    @Test fun historyNight() = shot("historique-nuit", ThemeChoice.NUIT) { Hist() }
    @Test @Config(fontScale = 1.5f) fun historyLarge() = shot("historique-grande-police") { Hist() }
    @Test fun historyGroups() = shot("historique-recettes") { Hist(groups = true) }
    @Test fun historySelect() = shot("historique-choix") { Hist(selection = setOf("s1", "s2")) }
    @Test fun historyFilter() = sheet("historique-filtres") { FilterPanel(history, HistoryFilter(machine = "m2"), 4, {}) {} }
    @Test @Config(qualifiers = "+h1650dp") fun detail() {
        val photos = PhotoStore(ApplicationProvider.getApplicationContext())
        drawCup(photos.file("tasse.jpg"))
        val direct = Dispatchers.Unconfined
        SingletonImageLoader.setUnsafe(ImageLoader.Builder(ApplicationProvider.getApplicationContext<Context>()).interceptorCoroutineContext(direct).fetcherCoroutineContext(direct).decoderCoroutineContext(direct).build())
        shot("fiche-cafe") { BrewDetailScreen(f.sameA, lib, same, DetailActions(), photos) }
    }
    @Test @Config(fontScale = 1.5f) fun detailLarge() = shot("fiche-cafe-grande-police") { BrewDetailScreen(f.sameA.copy(photos = emptyList()), lib, same, DetailActions()) }
    @Test @Config(qualifiers = "+h1350dp") fun compare() = shot("comparaison") { CompareScreen(same, lib, recipes, {}, {}) {} }
    @Test fun compareNight() = shot("comparaison-nuit", ThemeChoice.NUIT) { CompareScreen(same, lib, recipes, {}, {}) {} }
    @Test @Config(qualifiers = "+h1350dp") fun compareMany() = shot("comparaison-groupe") { CompareScreen(f.history.filter { it.machineId == "m2" && it.id != "e0" } + f.sameA.copy(id = "s4", startedAt = f.at(25)), lib, recipes, {}, {}) {} }
    @Composable
    private fun BeanPage(brews: List<Brew> = f.wellKnown) = BeanDetailScreen(f.beans[1], brews, lib, f.at(28), {}, {}, {}, {})
    @Test @Config(qualifiers = "+h1650dp") fun beanDetail() = shot("paquet") { BeanPage() }
    @Test fun beanDetailNight() = shot("paquet-nuit", ThemeChoice.NUIT) { BeanPage() }
    @Test @Config(fontScale = 1.5f) fun beanDetailLarge() = shot("paquet-grande-police") { BeanPage() }
    @Test fun beanDetailFew() = shot("paquet-debut") { BeanPage(listOf(f.sameA)) }
    @Test fun detailHabit() = shot("fiche-cafe-habitude") { BrewDetailScreen(f.sameB, lib, emptyList(), DetailActions(), habit = Profile(Catalog.default, f.wellKnown.filter { it.machineId == "m2" })) }
    @Composable
    private fun Ana(tab: AnalysisTab, brews: List<Brew> = f.simulated) = Column { AnalysisScreen(lib, recipes, brews, AnalysisActions(), Modifier.weight(1f), tab, Dispatchers.Unconfined); TabBar(Tab.ANALYSIS) {} }
    @Test @Config(qualifiers = "+h1750dp") fun analysisGoal() = shot("analyse-gout") { Ana(AnalysisTab.GOAL) }
    /** Premier café, trop rapide et sans corps : il faut dire quoi changer. */
    private val firstShot = f.espressoDraft.copy(id = "f1", finishedAt = f.espressoDraft.startedAt, values = f.espressoDraft.values + mapOf("yield" to 61, "time_total" to 14, "flow_espresso" to "fast", "acidity" to 3, "aroma" to 3, "sweetness" to 2, "finish" to 3, "body" to 1, "bitterness" to 2, "rating" to 5).mapValues { io.github.kallly.coffeeanalyzer.core.Entry("${it.value}") })
    @Test @Config(qualifiers = "+h1600dp") fun goalFirst() = shot("analyse-cible") { Ana(AnalysisTab.GOAL, listOf(firstShot)) }
    @Test @Config(qualifiers = "+h1600dp") fun goalFirstNight() = shot("analyse-cible-nuit", ThemeChoice.NUIT) { Ana(AnalysisTab.GOAL, listOf(firstShot)) }
    @Test @Config(fontScale = 1.5f, qualifiers = "+h2100dp") fun goalFirstLarge() = shot("analyse-cible-grande-police") { Ana(AnalysisTab.GOAL, listOf(firstShot)) }
    @Test fun analysisGoalNight() = shot("analyse-gout-nuit", ThemeChoice.NUIT) { Ana(AnalysisTab.GOAL) }
    @Test @Config(fontScale = 1.5f, qualifiers = "+h1500dp") fun analysisGoalLarge() = shot("analyse-gout-grande-police") { Ana(AnalysisTab.GOAL) }
    @Test @Config(qualifiers = "+h1400dp") fun analysisLevers() = shot("analyse-leviers") { Ana(AnalysisTab.LEVERS) }
    @Test fun analysisLeversNight() = shot("analyse-leviers-nuit", ThemeChoice.NUIT) { Ana(AnalysisTab.LEVERS) }
    @Test @Config(qualifiers = "+h1100dp") fun analysisRegular() = shot("analyse-regularite") { Ana(AnalysisTab.REGULAR) }
    @Test @Config(qualifiers = "+h1300dp") fun analysisTry() = shot("analyse-essayer") { Ana(AnalysisTab.TRY) }
    @Test fun analysisTryNight() = shot("analyse-essayer-nuit", ThemeChoice.NUIT) { Ana(AnalysisTab.TRY) }
    @Test @Config(fontScale = 1.5f) fun analysisTryLarge() = shot("analyse-essayer-grande-police") { Ana(AnalysisTab.TRY) }
    @Test fun trial() = shot("essai-bilan") {
        val b = f.sameB.copy(id = "t", values = f.sameB.values + ("grind" to io.github.kallly.coffeeanalyzer.core.Entry("15")), baseBrewId = "s1", variedCriteria = listOf("grind"))
        BrewDetailScreen(b, lib, emptyList(), DetailActions(), trial = io.github.kallly.coffeeanalyzer.core.Trial.of(lib, f.sameA, b, null))
    }
    @Test fun trialBrew() = shot("essai-saisie") {
        val v = f.sameA.values.filterKeys { it in setOf("dose", "basket", "tamp") }.mapValues { it.value.copy(origin = io.github.kallly.coffeeanalyzer.core.Origin.CARRIED) } + ("grind" to io.github.kallly.coffeeanalyzer.core.Entry("15", io.github.kallly.coffeeanalyzer.core.Origin.EXPERIMENT))
        Flow(ui(f.espresso, f.sameA.copy(id = "t", finishedAt = null, values = v, baseBrewId = "s1", variedCriteria = listOf("grind"), startedAt = f.at(28)), f.sameA))
    }
    @Test fun period() = sheet("filtre-periode") { io.github.kallly.coffeeanalyzer.ui.components.PeriodPanel(io.github.kallly.coffeeanalyzer.core.Period(io.github.kallly.coffeeanalyzer.core.Period.Kind.MONTH), {}, {}) }
    @Test fun delete() = shot("supprimer") { io.github.kallly.coffeeanalyzer.ui.history.DeleteScreen(history, {}, {}, setOf("k0", "s2")) }
    @Test fun deleteNight() = shot("supprimer-nuit", ThemeChoice.NUIT) { io.github.kallly.coffeeanalyzer.ui.history.DeleteScreen(history, {}, {}, setOf("k0", "s2")) }
    @Test @Config(fontScale = 1.5f) fun deleteLarge() = shot("supprimer-grande-police") { io.github.kallly.coffeeanalyzer.ui.history.DeleteScreen(history, {}, {}, setOf("k0", "s2")) }
    /** Réponses réelles du serveur sur les cafés fictifs, enregistrées par ServerFlowTest. */
    private object Recorded : io.github.kallly.coffeeanalyzer.data.Advisor {
        private inline fun <reified T> read(name: String): T = kotlinx.serialization.json.Json.decodeFromString(java.io.File("src/test/resources/server/$name.json").readText())
        override suspend fun insights(ask: io.github.kallly.coffeeanalyzer.core.Scope): io.github.kallly.coffeeanalyzer.core.Insights = read("insights")
        override suspend fun perfect(ask: io.github.kallly.coffeeanalyzer.core.PerfectAsk): io.github.kallly.coffeeanalyzer.core.Perfect = read("perfect")
        override suspend fun variations(ask: io.github.kallly.coffeeanalyzer.core.VariationAsk): io.github.kallly.coffeeanalyzer.core.RemoteIdeas = read("variations")
    }

    @Composable
    private fun Cards(content: @Composable (List<String>) -> Unit) = Column(Modifier.background(LocalPalette.current.background).padding(16.dp), verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(8.dp)) { content(f.simulated.map { it.id }) }

    @Composable
    private fun PerfectShot() = Cards { ids -> io.github.kallly.coffeeanalyzer.ui.analysis.PerfectCard(lib, Recorded, io.github.kallly.coffeeanalyzer.core.PerfectAsk("m2", ids, f.profile, listOf("fruity")), f.simulated, AnalysisActions(), start = true) }

    @Test @Config(qualifiers = "+h1300dp") fun serverPerfect() = shot("serveur-recette") { PerfectShot() }
    @Test @Config(qualifiers = "+h1300dp") fun serverPerfectNight() = shot("serveur-recette-nuit", ThemeChoice.NUIT) { PerfectShot() }
    @Test @Config(qualifiers = "+h1300dp", fontScale = 1.5f) fun serverPerfectLarge() = shot("serveur-recette-grande-police") { PerfectShot() }
    @Test @Config(qualifiers = "+h1700dp") fun serverInsights() = shot("serveur-courbes") { Cards { ids -> io.github.kallly.coffeeanalyzer.ui.analysis.InsightCard(lib, Recorded, io.github.kallly.coffeeanalyzer.core.Scope("m2", ids), f.simulated, AnalysisActions()) } }
    @Test @Config(qualifiers = "+h1700dp") fun serverInsightsNight() = shot("serveur-courbes-nuit", ThemeChoice.NUIT) { Cards { ids -> io.github.kallly.coffeeanalyzer.ui.analysis.InsightCard(lib, Recorded, io.github.kallly.coffeeanalyzer.core.Scope("m2", ids), f.simulated, AnalysisActions()) } }
    @Test @Config(qualifiers = "+h1300dp") fun serverTry() = shot("serveur-essais") { Cards { ids -> io.github.kallly.coffeeanalyzer.ui.analysis.RemoteTry(lib, Recorded, io.github.kallly.coffeeanalyzer.core.VariationAsk("m2", ids, 2), f.simulated, AnalysisActions()) } }
    @Test fun serverOff() = shot("serveur-injoignable") {
        val down = object : io.github.kallly.coffeeanalyzer.data.Advisor by Recorded { override suspend fun insights(ask: io.github.kallly.coffeeanalyzer.core.Scope): io.github.kallly.coffeeanalyzer.core.Insights = throw io.github.kallly.coffeeanalyzer.data.ServerException("Serveur injoignable.") }
        Cards { ids -> io.github.kallly.coffeeanalyzer.ui.analysis.InsightCard(lib, down, io.github.kallly.coffeeanalyzer.core.Scope("m2", ids), f.simulated, AnalysisActions()) }
    }
    private val home1 = io.github.kallly.coffeeanalyzer.data.ServerConfig(io.github.kallly.coffeeanalyzer.core.ServerAddress("192.168.1.20", 8420, false), "0123456789abcdef", true)
    @Test fun serverSettings() = shot("serveur-reglages") { io.github.kallly.coffeeanalyzer.ui.settings.ServerScreen(home1, io.github.kallly.coffeeanalyzer.data.ServerStatus(at = f.at(28), brews = 34), io.github.kallly.coffeeanalyzer.ui.settings.ServerActions()) }
    @Test fun serverSettingsNew() = shot("serveur-reglages-vide") { io.github.kallly.coffeeanalyzer.ui.settings.ServerScreen(io.github.kallly.coffeeanalyzer.data.ServerConfig(), io.github.kallly.coffeeanalyzer.data.ServerStatus(), io.github.kallly.coffeeanalyzer.ui.settings.ServerActions()) }
    @Test @Config(qualifiers = "+h1300dp", fontScale = 1.5f) fun serverSettingsLarge() = shot("serveur-reglages-grande-police", ThemeChoice.NUIT) { io.github.kallly.coffeeanalyzer.ui.settings.ServerScreen(home1.copy(address = io.github.kallly.coffeeanalyzer.core.ServerAddress("cafe.example.org", 8420, false), enabled = false), io.github.kallly.coffeeanalyzer.data.ServerStatus(), io.github.kallly.coffeeanalyzer.ui.settings.ServerActions(), "Serveur injoignable.") }

    @Test fun analysisFew() = shot("analyse-debut") { Ana(AnalysisTab.LEVERS, listOf(f.sameA, f.sameB, f.sameC)) }
    @Test fun analysisEmpty() = shot("analyse-vide") { Ana(AnalysisTab.GOAL, emptyList()) }
    @Test fun share() = sheet("envoi") { SharePanel(2, 3, {}, {}) {} }
    @Test fun shareNight() = sheet("envoi-nuit", ThemeChoice.NUIT) { SharePanel(1, 0, {}, {}) {} }
    @Test @Config(fontScale = 1.5f) fun shareLarge() = sheet("envoi-grande-police") { SharePanel(2, 3, {}, {}) {} }
    @Test fun exportText() = File("../../docs/captures/exemple-export.txt").apply { parentFile!!.mkdirs() }.writeText(TextExport(lib).brews(same.take(2)))

    /** Photo dessinée : une tasse vue du dessus. */
    private fun drawCup(file: File) {
        val b = Bitmap.createBitmap(1200, 800, Bitmap.Config.ARGB_8888)
        val c = android.graphics.Canvas(b); val p = Paint(Paint.ANTI_ALIAS_FLAG)
        c.drawColor(0xFFB98F68.toInt())
        for ((r, col) in listOf(330f to 0xFFE9E4DC, 235f to 0xFFFFFFFF, 205f to 0xFF7A4A22, 150f to 0xFFA8713C)) { p.color = col.toInt(); c.drawCircle(600f, 400f, r, p) }
        file.outputStream().use { b.compress(Bitmap.CompressFormat.JPEG, 90, it) }
    }
}

package io.github.kallly.coffeeanalyzer.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import io.github.kallly.coffeeanalyzer.AppContainer
import io.github.kallly.coffeeanalyzer.core.Bean
import io.github.kallly.coffeeanalyzer.core.Format
import io.github.kallly.coffeeanalyzer.core.Grinder
import io.github.kallly.coffeeanalyzer.data.AppSettings
import io.github.kallly.coffeeanalyzer.data.Repository
import io.github.kallly.coffeeanalyzer.ui.beans.BeanEditScreen
import io.github.kallly.coffeeanalyzer.ui.beans.BeansScreen
import io.github.kallly.coffeeanalyzer.ui.brew.BrewActions
import io.github.kallly.coffeeanalyzer.ui.brew.BrewScreen
import io.github.kallly.coffeeanalyzer.ui.brew.BrewViewModel
import io.github.kallly.coffeeanalyzer.ui.components.AppIcon
import io.github.kallly.coffeeanalyzer.ui.components.Icons
import io.github.kallly.coffeeanalyzer.ui.equipment.GrinderEditScreen
import io.github.kallly.coffeeanalyzer.ui.equipment.MachineEditScreen
import io.github.kallly.coffeeanalyzer.ui.equipment.MachineTypeScreen
import io.github.kallly.coffeeanalyzer.ui.equipment.OnboardingScreen
import io.github.kallly.coffeeanalyzer.ui.equipment.TipsEditScreen
import io.github.kallly.coffeeanalyzer.ui.equipment.newMachine
import io.github.kallly.coffeeanalyzer.ui.home.HomeActions
import io.github.kallly.coffeeanalyzer.ui.home.HomeScreen
import io.github.kallly.coffeeanalyzer.ui.home.HomeUi
import io.github.kallly.coffeeanalyzer.ui.settings.GrindTermsScreen
import io.github.kallly.coffeeanalyzer.ui.settings.SettingsActions
import io.github.kallly.coffeeanalyzer.ui.settings.SettingsScreen
import io.github.kallly.coffeeanalyzer.ui.settings.TolerancesScreen
import io.github.kallly.coffeeanalyzer.ui.theme.LocalPalette
import io.github.kallly.coffeeanalyzer.ui.timer.TimerActions
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable

object Routes {
    @Serializable object Home
    @Serializable object Beans
    @Serializable data class BeanEdit(val id: String? = null)
    @Serializable data class BrewEdit(val id: String)
    @Serializable object Settings
    @Serializable object MachineTypes
    @Serializable data class MachineEdit(val id: String? = null, val type: String? = null)
    @Serializable data class TipsEdit(val machineId: String)
    @Serializable data class GrinderEdit(val id: String? = null)
    @Serializable object GrindTerms
    @Serializable object Tolerances
}

enum class Tab(val label: String, val icon: ImageVector, val route: Any) {
    HOME("Accueil", Icons.Home, Routes.Home), BEANS("Mes cafés", Icons.Bag, Routes.Beans)
}

@Composable
fun TabBar(current: Tab, onPick: (Tab) -> Unit) = Column(Modifier.background(LocalPalette.current.card)) {
    val p = LocalPalette.current
    HorizontalDivider(color = p.line)
    Row(Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 8.dp, vertical = 6.dp)) {
        Tab.entries.forEach { t ->
            val on = t == current
            Column(
                Modifier.weight(1f).clip(RoundedCornerShape(14.dp)).selectable(on, role = Role.Tab) { onPick(t) }.heightIn(min = 52.dp),
                Arrangement.Center, Alignment.CenterHorizontally,
            ) {
                AppIcon(t.icon, null, size = 24.dp, tint = if (on) p.accent else p.muted)
                Text(t.label, style = MaterialTheme.typography.labelSmall, color = if (on) p.accent else p.muted)
            }
        }
    }
}

@Composable
fun AppNav(c: AppContainer, s: AppSettings, nav: NavHostController = rememberNavController()) {
    val format = remember(s.grindTerms) { Format(c.catalog, s.grindTerms.ifEmpty { c.catalog.grindTerms }) }
    if (!s.onboarded) {
        OnboardingScreen(format) { machines, grinder ->
            c.scope.launch {
                grinder?.let { c.repository.save(it) }
                machines.forEach { c.repository.save(it) }
                c.settings.update { it.copy(onboarded = true) }
            }
        }
        return
    }
    val machines by remember { c.repository.machines }.collectAsStateWithLifecycle(null)
    val grinders by remember { c.repository.grinders }.collectAsStateWithLifecycle(emptyList())
    val beans by remember { c.repository.beans }.collectAsStateWithLifecycle(emptyList())
    val brews by remember { c.repository.brews }.collectAsStateWithLifecycle(emptyList())
    val list = machines ?: return // premier chargement
    val back: () -> Unit = { nav.popBackStack() }
    val tab: (Tab) -> Unit = { t -> nav.navigate(t.route) { popUpTo<Routes.Home> { saveState = true }; launchSingleTop = true; restoreState = true } }

    NavHost(nav, Routes.Home) {
        composable<Routes.Home> {
            Column {
                HomeScreen(
                    HomeUi(list, beans, brews),
                    HomeActions(
                        start = { m -> c.scope.launch { nav.navigate(Routes.BrewEdit(c.repository.startBrew(m).id)) { launchSingleTop = true } } },
                        open = { nav.navigate(Routes.BrewEdit(it)) },
                        discard = { id -> c.scope.launch { c.repository.deleteBrew(id) } },
                        addMachine = { nav.navigate(Routes.MachineTypes) },
                        settings = { nav.navigate(Routes.Settings) },
                    ),
                    Modifier.weight(1f),
                )
                TabBar(Tab.HOME, tab)
            }
        }
        composable<Routes.Beans> {
            Column {
                BeansScreen(beans, brews.filter { !it.isDraft }.groupingBy { it.beanId.orEmpty() }.eachCount(), format, System.currentTimeMillis(), { nav.navigate(Routes.BeanEdit(it)) }, Modifier.weight(1f), c.photos)
                TabBar(Tab.BEANS, tab)
            }
        }
        composable<Routes.BeanEdit> { e ->
            val id = e.toRoute<Routes.BeanEdit>().id
            val bean = remember(id) { beans.firstOrNull { it.id == id } ?: Bean(Repository.newId(), "") }
            BeanEditScreen(bean, id == null, format, { b -> c.scope.launch { c.repository.save(b) }; back() }, back, c.photos) { uri, done -> c.scope.launch { c.photos.import(uri)?.let(done) } }
        }
        composable<Routes.BrewEdit> { e ->
            val vm = viewModel { BrewViewModel(c, e.toRoute<Routes.BrewEdit>().id) }
            val ui by vm.ui.collectAsStateWithLifecycle()
            val timer by c.timer.state.collectAsState()
            ui?.let {
                BrewScreen(
                    it, timer, TimerActions(c.timer::toggle, c.timer::lap, c.timer::reset),
                    BrewActions(
                        back, vm::set, vm::step, vm::note, vm::bean, { n -> vm.quickBean(n) }, vm::grinder, { u -> vm.addPhoto(u) }, vm::removePhoto,
                        { vm.finish(back) }, { nav.navigate(Routes.TipsEdit(it.machine.id)) },
                    ),
                    c.photos,
                )
            }
        }
        composable<Routes.Settings> {
            SettingsScreen(
                s, list, grinders,
                SettingsActions(
                    back, { t -> c.scope.launch { c.settings.update { it.copy(theme = t) } } }, { nav.navigate(Routes.MachineEdit(it)) },
                    { nav.navigate(Routes.MachineTypes) }, { nav.navigate(Routes.GrinderEdit(it)) }, { nav.navigate(Routes.GrindTerms) }, { nav.navigate(Routes.Tolerances) },
                ),
            )
        }
        composable<Routes.MachineTypes> { MachineTypeScreen({ t -> nav.navigate(Routes.MachineEdit(type = t.id)) { popUpTo<Routes.MachineTypes> { inclusive = true } } }, back) }
        composable<Routes.MachineEdit> { e ->
            val r = e.toRoute<Routes.MachineEdit>()
            val machine = list.firstOrNull { it.id == r.id } ?: remember(r) { newMachine(c.catalog.type(r.type ?: c.catalog.machineTypes.first().id)) }
            MachineEditScreen(machine, r.id == null, grinders, format, { m -> c.scope.launch { c.repository.save(m) }; back() }, { m -> c.scope.launch { c.repository.save(m); nav.navigate(Routes.TipsEdit(m.id)) } }, back)
        }
        composable<Routes.TipsEdit> { e ->
            list.firstOrNull { it.id == e.toRoute<Routes.TipsEdit>().machineId }?.let { m ->
                TipsEditScreen(m, { tips -> c.scope.launch { c.repository.save(m.copy(tips = tips)) }; back() }, back)
            }
        }
        composable<Routes.GrinderEdit> { e ->
            val id = e.toRoute<Routes.GrinderEdit>().id
            val g = remember(id) { grinders.firstOrNull { it.id == id } ?: Grinder(Repository.newId(), "Mon moulin", numeric = true) }
            GrinderEditScreen(g, id == null, format, { new -> c.scope.launch { c.repository.save(new) }; back() }, back)
        }
        composable<Routes.GrindTerms> { GrindTermsScreen(s.grindTerms, { t -> c.scope.launch { c.settings.update { it.copy(grindTerms = t) } } }, back) }
        composable<Routes.Tolerances> { TolerancesScreen(s.tolerances, format, { t -> c.scope.launch { c.settings.update { it.copy(tolerances = t) } } }, back) }
    }
}

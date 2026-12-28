package io.github.kallly.coffeeanalyzer.ui.beans

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import io.github.kallly.coffeeanalyzer.core.Bean
import io.github.kallly.coffeeanalyzer.core.Brew
import io.github.kallly.coffeeanalyzer.core.Format
import io.github.kallly.coffeeanalyzer.core.Library
import io.github.kallly.coffeeanalyzer.core.Option
import io.github.kallly.coffeeanalyzer.core.Period
import io.github.kallly.coffeeanalyzer.core.Profile
import io.github.kallly.coffeeanalyzer.data.PhotoStore
import io.github.kallly.coffeeanalyzer.ui.brew.beanDetail
import io.github.kallly.coffeeanalyzer.ui.components.AppSheet
import io.github.kallly.coffeeanalyzer.ui.components.BottomBar
import io.github.kallly.coffeeanalyzer.ui.components.PeriodPanel
import io.github.kallly.coffeeanalyzer.ui.components.periodText
import io.github.kallly.coffeeanalyzer.ui.components.CardBox
import io.github.kallly.coffeeanalyzer.ui.components.ChipGroup
import io.github.kallly.coffeeanalyzer.ui.components.Hint
import io.github.kallly.coffeeanalyzer.ui.components.Icons
import io.github.kallly.coffeeanalyzer.ui.components.MenuRow
import io.github.kallly.coffeeanalyzer.ui.components.PrimaryButton
import io.github.kallly.coffeeanalyzer.ui.components.Radar
import io.github.kallly.coffeeanalyzer.ui.components.RadarBand
import io.github.kallly.coffeeanalyzer.ui.components.RadarLegend
import io.github.kallly.coffeeanalyzer.ui.components.RadarSeries
import io.github.kallly.coffeeanalyzer.ui.components.RoundButton
import io.github.kallly.coffeeanalyzer.ui.components.ScreenPadding
import io.github.kallly.coffeeanalyzer.ui.components.TileGap
import io.github.kallly.coffeeanalyzer.ui.components.TopBar
import io.github.kallly.coffeeanalyzer.ui.history.EmptyCard
import io.github.kallly.coffeeanalyzer.ui.history.FilterButton
import io.github.kallly.coffeeanalyzer.ui.history.RatingBadge
import io.github.kallly.coffeeanalyzer.ui.history.dayFormat
import io.github.kallly.coffeeanalyzer.ui.theme.LocalPalette
import java.util.Locale

/** Zone du goût habituel et trait du café le mieux noté. */
@Composable
fun ProfileRadar(profile: Profile, line: RadarSeries?) {
    val p = LocalPalette.current
    val band = if (profile.hasBand) RadarBand("Goût habituel", profile.axes.map { it.low }, profile.axes.map { it.high }, p.actual) else null
    val series = listOfNotNull(line)
    Radar(profile.axes.map { it.criterion.shortLabel }, series, band = band)
    RadarLegend(series, band)
}

/** Ce qui a été laissé hors de la zone, ou null. */
fun excludedText(profile: Profile): String? = listOfNotNull(
    profile.outliers.size.takeIf { profile.hasBand && it > 0 }?.let { if (it == 1) "1 café au goût très différent des autres laissé de côté" else "$it cafés au goût très différent des autres laissés de côté" },
    profile.strikes.takeIf { profile.hasBand && it > 0 }?.let { if (it == 1) "1 goût inhabituel ignoré" else "$it goûts inhabituels ignorés" },
    profile.mixed.size.takeIf { it > 0 }?.let { if (it == 1) "1 café avec lait ou sucre mis à part" else "$it cafés avec lait ou sucre mis à part" },
).joinToString(", ").ifEmpty { null }

/** Un paquet : à quoi il ressemble en tasse, et comment refaire le meilleur. */
@Composable
fun BeanDetailScreen(bean: Bean, brews: List<Brew>, lib: Library, now: Long, onBack: () -> Unit, onEdit: () -> Unit, onOpen: (String) -> Unit, onAgain: (Brew) -> Unit, photos: PhotoStore? = null) {
    val p = LocalPalette.current
    val all = brews.filter { it.beanId == bean.id && !it.isDraft }.sortedByDescending { it.startedAt }
    var dates by rememberSaveable { mutableStateOf(Period().encode()) }
    val period = Period.decode(dates)
    var sheet by remember { mutableStateOf(false) }
    val done = all.filter { period.accepts(it) }
    val machines = done.groupBy { it.machineId }.entries.sortedByDescending { it.value.size }.map { Option(it.key, lib.machineName(it.value.first())) }
    // Un expresso et un filtre n'ont pas le même goût : une cafetière à la fois.
    var picked by rememberSaveable { mutableStateOf<String?>(null) }
    val machine = picked?.takeIf { m -> machines.any { it.id == m } } ?: machines.firstOrNull()?.id
    val shown = done.filter { it.machineId == machine }
    val profile = remember(shown) { Profile(lib.catalog, shown) }
    val best = profile.best
    Column(Modifier.fillMaxSize().background(p.background)) {
        TopBar(bean.name, onBack, bean.roaster?.takeIf { it.isNotBlank() }) {
            if (all.isNotEmpty()) FilterButton(if (period.isAll) 0 else 1) { sheet = true }
            RoundButton(Icons.Edit, "Modifier la fiche", onEdit)
        }
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = ScreenPadding).padding(bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(TileGap)) {
            bean.photo?.let { AsyncImage(photos?.file(it), "Photo du paquet", Modifier.fillMaxWidth().height(180.dp).clip(RoundedCornerShape(16.dp)).background(p.chip), contentScale = ContentScale.Crop) }
            if (machines.size > 1) ChipGroup(machines, machine, { if (it != null) picked = it })
            if (!period.isAll) Hint(periodText(period))
            if (done.isEmpty() && all.isNotEmpty()) EmptyCard("Aucun café sur cette période", "Change le filtre pour en voir plus.")
            else if (done.isEmpty()) CardBox(Modifier.fillMaxWidth()) {
                Text("Pas encore préparé", style = MaterialTheme.typography.titleLarge)
                Hint("Son goût apparaîtra ici après ton premier café.", Modifier.padding(top = 4.dp))
            } else CardBox(Modifier.fillMaxWidth()) {
                fun names(l: List<Profile.Axis>) = l.take(3).joinToString(", ") { it.criterion.shortLabel.lowercase(Locale.FRENCH) }
                val rated = profile.axes.any { it.median != null }
                Text(
                    when {
                        !rated -> "Goût pas encore noté"
                        profile.strong.isNotEmpty() -> "Marqué : ${names(profile.strong)}"
                        profile.weak.isNotEmpty() -> "Plutôt léger"
                        else -> "Équilibré"
                    },
                    style = MaterialTheme.typography.titleLarge,
                )
                if (rated && profile.weak.isNotEmpty()) Hint("Discret : ${names(profile.weak)}")
                val size = profile.brews.size
                Hint("D'après " + if (size == 1) "1 café" else "$size cafés")
                if (rated) {
                    ProfileRadar(profile, best?.let { b -> RadarSeries("Le mieux noté, ${Format.number(b.number("rating")!!)}/10", profile.axes.map { b.number(it.criterion.id) }, p.actual) })
                    if (!profile.hasBand) Hint("La zone de goût habituel apparaît à partir de ${Profile.MIN_BAND} cafés notés.", Modifier.padding(top = 6.dp))
                    profile.luckier?.let { Hint("Un café noté ${Format.number(it.number("rating")!!)}/10 n'est pas retenu comme meilleur : son goût n'a rien à voir avec les autres.", Modifier.padding(top = 6.dp)) }
                }
                excludedText(profile)?.let { Hint("$it.", Modifier.padding(top = 6.dp)) }
            }
            if (profile.aromas.isNotEmpty()) CardBox(Modifier.fillMaxWidth()) {
                Text("Arômes trouvés", style = MaterialTheme.typography.titleLarge)
                Text(profile.aromas.take(5).joinToString(", ") { (a, n) -> "${a.label} ($n sur ${profile.aromasNoted})" }, Modifier.padding(top = 4.dp))
                bean.values["announced"]?.let { Hint("Annoncés : " + lib.format.value(lib.catalog.beanField("announced"), it), Modifier.padding(top = 4.dp)) }
            }
            beanDetail(bean, lib.format, now)?.let { d -> CardBox(Modifier.fillMaxWidth()) { MenuRow("Fiche du paquet", d, onEdit) } }
            if (shown.isNotEmpty()) CardBox(Modifier.fillMaxWidth()) {
                Text("Les cafés", style = MaterialTheme.typography.titleLarge)
                shown.forEach { b ->
                    val tag = when { b.id == best?.id -> "Le mieux noté"; b in profile.outliers -> "Très différent des autres"; b in profile.mixed -> "Avec lait ou sucre"; else -> null }
                    MenuRow(b.localTime.format(dayFormat).replaceFirstChar { it.uppercase() }, tag, { onOpen(b.id) }) { RatingBadge(b.number("rating")) }
                }
            }
        }
        if (best != null) BottomBar { Hint("Noté ${Format.number(best.number("rating")!!)}/10", Modifier.weight(1f)); PrimaryButton("Refaire le meilleur", { onAgain(best) }) }
    }
    if (sheet) AppSheet({ sheet = false }) { PeriodPanel(period, { dates = it.encode() }, { sheet = false }) }
}

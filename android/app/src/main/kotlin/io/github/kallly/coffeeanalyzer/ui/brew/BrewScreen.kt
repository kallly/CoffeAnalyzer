package io.github.kallly.coffeeanalyzer.ui.brew

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import io.github.kallly.coffeeanalyzer.core.Bean
import io.github.kallly.coffeeanalyzer.core.Derived
import io.github.kallly.coffeeanalyzer.core.FormField
import io.github.kallly.coffeeanalyzer.core.Format
import io.github.kallly.coffeeanalyzer.core.Origin
import io.github.kallly.coffeeanalyzer.core.Stage
import io.github.kallly.coffeeanalyzer.data.PhotoStore
import io.github.kallly.coffeeanalyzer.data.TimerState
import io.github.kallly.coffeeanalyzer.ui.components.AppIcon
import io.github.kallly.coffeeanalyzer.ui.components.AppSheet
import io.github.kallly.coffeeanalyzer.ui.components.AppTextField
import io.github.kallly.coffeeanalyzer.ui.components.AromaPicker
import io.github.kallly.coffeeanalyzer.ui.components.BottomBar
import io.github.kallly.coffeeanalyzer.ui.components.CardBox
import io.github.kallly.coffeeanalyzer.ui.components.ChipGroup
import io.github.kallly.coffeeanalyzer.ui.components.DefectPicker
import io.github.kallly.coffeeanalyzer.ui.components.Hint
import io.github.kallly.coffeeanalyzer.ui.components.Icons
import io.github.kallly.coffeeanalyzer.ui.components.LevelRow
import io.github.kallly.coffeeanalyzer.ui.components.MachineArt
import io.github.kallly.coffeeanalyzer.ui.components.MenuRow
import io.github.kallly.coffeeanalyzer.ui.components.PrimaryButton
import io.github.kallly.coffeeanalyzer.ui.components.QuietButton
import io.github.kallly.coffeeanalyzer.ui.components.RatingPicker
import io.github.kallly.coffeeanalyzer.ui.components.RatioGauge
import io.github.kallly.coffeeanalyzer.ui.components.RatioPanel
import io.github.kallly.coffeeanalyzer.ui.components.RoundButton
import io.github.kallly.coffeeanalyzer.ui.components.ScreenPadding
import io.github.kallly.coffeeanalyzer.ui.components.TileContext
import io.github.kallly.coffeeanalyzer.ui.components.TileGap
import io.github.kallly.coffeeanalyzer.ui.components.TileGrid
import io.github.kallly.coffeeanalyzer.ui.components.TipsPanel
import io.github.kallly.coffeeanalyzer.ui.components.TopBar
import io.github.kallly.coffeeanalyzer.ui.components.dashedBorder
import io.github.kallly.coffeeanalyzer.ui.theme.LocalPalette
import io.github.kallly.coffeeanalyzer.ui.theme.Radius
import io.github.kallly.coffeeanalyzer.ui.timer.TimerActions
import io.github.kallly.coffeeanalyzer.ui.timer.TimerButton
import io.github.kallly.coffeeanalyzer.ui.timer.TimerPanel
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/** Actions de l'écran ; valeurs par défaut inertes pour les captures. */
class BrewActions(
    val back: () -> Unit = {},
    val set: (String, String?) -> Unit = { _, _ -> },
    val step: (Int) -> Unit = {},
    val note: (String) -> Unit = {},
    val bean: (String?) -> Unit = {},
    val quickBean: (String) -> Unit = {},
    val grinder: (String?) -> Unit = {},
    val addPhoto: (Uri) -> Unit = {},
    val removePhoto: (String) -> Unit = {},
    val finish: () -> Unit = {},
    val editTips: () -> Unit = {},
)

private enum class Sheet { TIPS, TIMER, BEANS, RECAP, RATIO }

private val stageTitles = listOf("Préparation", "Pendant", "En tasse")

@Composable
fun BrewScreen(ui: BrewUi, timer: TimerState, timerActions: TimerActions, actions: BrewActions, photos: PhotoStore? = null) {
    var sheet by rememberSaveable { mutableStateOf<Sheet?>(null) }
    val stage = Stage.entries[ui.brew.step.coerceIn(0, 2)]
    val last = stage == Stage.CUP
    val anyMissing = ui.missing.isNotEmpty() || ui.missingTaste.isNotEmpty()
    Column(Modifier.fillMaxSize().background(LocalPalette.current.background).imePadding()) {
        TopBar(ui.machine.name, actions.back, ui.brew.finishedAt?.let { "Modification du café du ${shortDate(it)}" } ?: "Enregistré au fur et à mesure") {
            RoundButton(Icons.Tips, "Conseils de préparation", { sheet = Sheet.TIPS })
            TimerButton(timer) { sheet = Sheet.TIMER }
        }
        StageTabs(stage.ordinal, actions.step)
        val scroll = rememberScrollState()
        LaunchedEffect(stage) { scroll.scrollTo(0) }
        Column(Modifier.weight(1f).verticalScroll(scroll).padding(horizontal = ScreenPadding).padding(top = 10.dp, bottom = 20.dp), verticalArrangement = Arrangement.spacedBy(TileGap)) {
            val ctx = TileContext(
                ui.format, ui.catalog.taste, ui.grinder, ui.machine.heatMax, ui.previous?.values.orEmpty(), ui.brew.variedCriteria.toSet(),
                { if (timer.isEmpty) null else (timer.elapsed(System.currentTimeMillis()) / 1000).toInt() },
            )
            when (stage) {
                Stage.PREP -> PrepStage(ui, ctx, actions, { sheet = Sheet.RATIO }) { sheet = Sheet.BEANS }
                Stage.DURING -> DuringStage(ui, ctx, actions) { sheet = Sheet.RATIO }
                Stage.CUP -> CupStage(ui, ctx, actions, photos)
            }
        }
        BottomBar {
            Hint(footerText(ui, stage), Modifier.weight(1f))
            PrimaryButton(
                if (!last) "Continuer" else if (ui.brew.isDraft) "Terminer" else "Enregistrer",
                { if (!last) actions.step(stage.ordinal + 1) else if (anyMissing && ui.brew.isDraft) sheet = Sheet.RECAP else actions.finish() },
            )
        }
    }
    val close = { sheet = null }
    when (sheet) {
        Sheet.TIPS -> AppSheet(close) { TipsPanel(ui.machine.name, ui.tips) { sheet = null; actions.editTips() } }
        Sheet.TIMER -> AppSheet(close) { TimerPanel(timer, timerActions, ui.timerTargets) { f, s -> if (f.id == "bloom_time") actions.set("bloom", "yes"); actions.set(f.id, "$s") } }
        Sheet.BEANS -> AppSheet(close) { BeanPanel(ui.beans.filter { !it.archived }, ui.brew.beanId, ui.brew.startedAt, ui.format, { actions.bean(it); close() }) { actions.quickBean(it); close() } }
        Sheet.RATIO -> AppSheet(close) { RatioPanel(ui.type, ui.brew.values) }
        Sheet.RECAP -> AppSheet(close) { RecapPanel(ui, close) { sheet = null; actions.finish() } }
        null -> Unit
    }
}

private fun footerText(ui: BrewUi, stage: Stage): String {
    val empty = ui.fields(stage).count { it.id !in ui.brew.values } + if (stage == Stage.CUP) ui.missingTaste.size else 0
    return when (empty) { 0 -> "Tout est rempli"; 1 -> "1 case vide"; else -> "$empty cases vides" }
}

@Composable
private fun StageTabs(current: Int, onPick: (Int) -> Unit) {
    val p = LocalPalette.current
    Row(Modifier.fillMaxWidth().padding(horizontal = ScreenPadding), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        stageTitles.forEachIndexed { i, t ->
            Column(Modifier.weight(1f).clip(RoundedCornerShape(topStart = 8.dp, topEnd = 8.dp)).selectable(i == current, role = Role.Tab) { onPick(i) }.heightIn(min = 44.dp).padding(top = 6.dp)) {
                Text(t, Modifier.padding(horizontal = 2.dp), style = MaterialTheme.typography.labelMedium, color = if (i == current) p.ink else p.muted, maxLines = 1)
                Box(Modifier.padding(top = 7.dp).fillMaxWidth().height(4.dp).clip(RoundedCornerShape(2.dp)).background(if (i <= current) p.accent else p.line))
            }
        }
    }
}

@Composable
private fun PrepStage(ui: BrewUi, ctx: TileContext, actions: BrewActions, onRatio: () -> Unit, onPickBean: () -> Unit) {
    BeanCard(ui, onPickBean)
    if (ui.hasCarried) Legend(ui)
    val fields = ui.fields(Stage.PREP)
    val active = ui.grinders.filter { !it.archived }
    if (active.size > 1 && fields.any { it.id == "grind" }) ChipGroup(active.map { io.github.kallly.coffeeanalyzer.core.Option(it.id, it.name) }, ui.brew.grinderId, { if (it != null) actions.grinder(it) })
    TileGrid(fields.filterNot { it.spec.more }, ui.brew.values, ctx, actions.set)
    RatioCard(ui, null, onRatio)
    MoreSection(fields.filter { it.spec.more }, ui, ctx, actions)
}

@Composable
private fun BeanCard(ui: BrewUi, onClick: () -> Unit) {
    val p = LocalPalette.current
    val bean = ui.bean
    val carried = bean != null && ui.brew.beanOrigin == Origin.CARRIED
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(Radius.tile)).background(if (bean == null) p.background else if (carried) p.carriedCard else p.card)
            .then(if (bean == null) Modifier.dashedBorder(p.muted.copy(alpha = .55f), Radius.tile) else Modifier)
            .clickable(onClickLabel = "Choisir le café", onClick = onClick).padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        MachineArt(ui.type.illustration, if (carried) p.carried else p.accent, p.accent.copy(alpha = .22f), Modifier.width(46.dp))
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                Text("Café", style = MaterialTheme.typography.labelMedium, color = p.muted)
                if (carried) AppIcon(Icons.Carried, null, size = 14.dp, tint = p.carried)
            }
            Text(bean?.name ?: "Choisir un paquet", style = MaterialTheme.typography.titleLarge, color = if (carried) p.carried else p.ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (bean != null) beanDetail(bean, ui.format, ui.brew.startedAt)?.let { Hint(it) }
        }
        Text(if (bean == null) "Choisir" else "Changer", style = MaterialTheme.typography.labelLarge, color = p.accent)
    }
}

fun beanDetail(b: Bean, f: Format, at: Long): String? = listOfNotNull(
    b.values["roast"]?.let { v -> io.github.kallly.coffeeanalyzer.core.Catalog.default.beanField("roast").let { "Torréfaction ${f.value(it, v).lowercase(Locale.FRENCH)}" } },
    Derived.daysSince(b.values["roast_date"], at)?.let { if (it == 0) "du jour" else if (it == 1) "1 jour" else "$it jours" },
).joinToString(", ").ifEmpty { null }

@Composable
private fun Legend(ui: BrewUi) {
    val p = LocalPalette.current
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.padding(horizontal = 2.dp)) {
        AppIcon(Icons.Carried, null, size = 14.dp, tint = p.carried)
        Hint(ui.previous?.let { "Repris du ${shortDate(it.startedAt)}" } ?: "Repris")
        Box(Modifier.padding(start = 10.dp).size(12.dp).clip(RoundedCornerShape(3.dp)).background(p.ink)); Hint("Modifié")
        Box(Modifier.padding(start = 10.dp).size(12.dp).dashedBorder(p.muted, 3.dp)); Hint("Vide")
    }
}

fun shortDate(ms: Long): String = DateTimeFormatter.ofPattern("d MMM", Locale.FRENCH).format(Instant.ofEpochMilli(ms).atZone(ZoneId.systemDefault()))

/** Ratio en un coup d'œil ; un appui ouvre les repères. Absent si la cafetière ne demande pas la dose ou l'eau. */
@Composable
private fun RatioCard(ui: BrewUi, extra: String?, onClick: () -> Unit) {
    val asked = Stage.entries.flatMap { ui.fields(it) }.map { it.id }
    if (ui.type.ratios.isEmpty() || "dose" !in asked || ui.type.ratioWater !in asked) return
    val mark = Derived.ratioMark(ui.type, ui.brew.values)
    val per = if (ui.type.ratioWater == "yield") "en tasse" else "d'eau"
    CardBox(Modifier.fillMaxWidth(), onClick) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            RatioGauge(ui.type.ratios.size, mark)
            Column(Modifier.weight(1f)) {
                Text(mark?.let { "Ratio ${it.label.lowercase(Locale.FRENCH)}" } ?: "Quel ratio viser ?", style = MaterialTheme.typography.titleMedium)
                Hint(mark?.let { "1 g de café pour ${Format.number(it.value)} g $per" + extra?.let { e -> ", $e" }.orEmpty() } ?: ui.type.ratios.joinToString(", ") { it.label }.lowercase(Locale.FRENCH).replaceFirstChar { it.uppercase() })
            }
            AppIcon(Icons.Next, "Voir les repères de ratio", tint = LocalPalette.current.muted)
        }
    }
}

/** Réglages secondaires : résumés en une phrase quand ils sont repliés, pour les vérifier sans les ouvrir. */
@Composable
private fun MoreSection(fields: List<FormField>, ui: BrewUi, ctx: TileContext, actions: BrewActions) {
    if (fields.isEmpty()) return
    var open by rememberSaveable { mutableStateOf(false) }
    val filled = fields.filter { it.id in ui.brew.values }
    val empty = fields.size - filled.size
    CardBox(Modifier.fillMaxWidth()) {
        MenuRow(
            "Détails",
            (filled.map { "${it.label} : ${ui.format.value(it.criterion, ui.brew.values.getValue(it.id).value).lowercase(Locale.FRENCH)}" } +
                listOfNotNull(if (empty > 0) "$empty non renseigné" + (if (empty > 1) "s" else "") else null)).joinToString(" · "),
            { open = !open },
        ) { AppIcon(if (open) Icons.Up else Icons.Down, if (open) "Replier" else "Déplier", tint = LocalPalette.current.muted) }
    }
    if (open) TileGrid(fields, ui.brew.values, ctx, actions.set)
}

@Composable
private fun DuringStage(ui: BrewUi, ctx: TileContext, actions: BrewActions, onRatio: () -> Unit) {
    Hint("Laisse vide ce que tu n'as pas mesuré : l'analyse l'ignorera.", Modifier.padding(horizontal = 2.dp))
    TileGrid(ui.fields(Stage.DURING), ui.brew.values, ctx, actions.set)
    if (ui.type.ratioWater == "yield") RatioCard(ui, Derived.flow(ui.brew.values)?.let { "${Format.number(Math.round(it * 10) / 10.0)} g/s" }, onRatio)
}

@Composable
private fun CupStage(ui: BrewUi, ctx: TileContext, actions: BrewActions, photos: PhotoStore?) {
    val v = ui.brew.values
    val taste = ui.catalog.taste
    PhotoRow(ui.brew.photos, photos, actions.addPhoto, actions.removePhoto)
    TileGrid(ui.fields(Stage.CUP), v, ctx, actions.set)
    val radar = ui.catalog.radar.filter { ui.asks(it.id) }
    if (radar.isNotEmpty()) CardBox(Modifier.fillMaxWidth()) {
        Text("Intensités", style = MaterialTheme.typography.titleLarge)
        Hint("0 = absent, 5 = très fort", Modifier.padding(bottom = 8.dp))
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            radar.forEach { c -> LevelRow(c, v[c.id]?.value, { actions.set(c.id, it) }, showLabel = true) }
        }
    }
    if (ui.asks("aromas")) CardBox(Modifier.fillMaxWidth()) {
        Text("Arômes", Modifier.padding(bottom = 8.dp), style = MaterialTheme.typography.titleLarge)
        AromaPicker(v["aromas"]?.value, taste, { actions.set("aromas", it) })
    }
    if (ui.asks("defects")) CardBox(Modifier.fillMaxWidth()) {
        Text("Défauts", style = MaterialTheme.typography.titleLarge)
        Hint("Un appui : léger. Deux appuis : marqué.", Modifier.padding(bottom = 8.dp))
        DefectPicker(v["defects"]?.value, taste) { actions.set("defects", it) }
    }
    val rating = ui.asks("rating")
    if (rating || ui.asks("redo")) CardBox(Modifier.fillMaxWidth()) {
        if (rating) {
            Text("Note globale", style = MaterialTheme.typography.titleLarge)
            RatingPicker(v["rating"]?.value) { actions.set("rating", it) }
        }
        if (ui.asks("redo")) {
            val redo = ui.catalog.criterion("redo")
            Text(redo.label, Modifier.padding(top = if (rating) 12.dp else 0.dp, bottom = 6.dp), style = MaterialTheme.typography.titleSmall)
            ChipGroup(redo.choices, v["redo"]?.value, { actions.set("redo", it) })
        }
    }
    var note by rememberSaveable(ui.brew.id) { mutableStateOf(ui.brew.note) }
    AppTextField(note, { note = it; actions.note(it) }, "Notes", singleLine = false, minLines = 2, placeholder = "Ce qui n'entre dans aucune case")
}

@Composable
fun PhotoRow(names: List<String>, photos: PhotoStore?, onAdd: (Uri) -> Unit, onRemove: (String) -> Unit) {
    val p = LocalPalette.current
    var pending by rememberSaveable { mutableStateOf<String?>(null) }
    val camera = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { ok ->
        pending?.let { if (ok && photos != null) onAdd(Uri.parse(it)) }
        pending = null
    }
    val gallery = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { it?.let(onAdd) }
    LazyRow(horizontalArrangement = Arrangement.spacedBy(TileGap)) {
        items(names, key = { it }) { n ->
            Box(Modifier.size(104.dp).clip(RoundedCornerShape(Radius.tile)).background(p.chip)) {
                AsyncImage(photos?.file(n), "Photo du café", Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                RoundButton(Icons.Close, "Retirer la photo", { onRemove(n) }, Modifier.align(Alignment.TopEnd).padding(2.dp), size = 36.dp, container = p.card)
            }
        }
        item {
            PhotoButton("Photo", Icons.Camera) {
                photos?.let { val uri = it.uri(it.newCapture()); pending = uri.toString(); runCatching { camera.launch(uri) } }
            }
        }
        item { PhotoButton("Galerie", Icons.Gallery) { gallery.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) } }
    }
}

@Composable
private fun PhotoButton(label: String, icon: androidx.compose.ui.graphics.vector.ImageVector, onClick: () -> Unit) {
    val p = LocalPalette.current
    Column(
        Modifier.size(104.dp).clip(RoundedCornerShape(Radius.tile)).background(p.chip).clickable(role = Role.Button, onClick = onClick),
        verticalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterVertically), horizontalAlignment = Alignment.CenterHorizontally,
    ) { AppIcon(icon, null, size = 28.dp, tint = p.accent); Text(label, style = MaterialTheme.typography.labelMedium) }
}

@Composable
fun BeanPanel(beans: List<Bean>, selected: String?, at: Long, format: Format, onPick: (String) -> Unit, onCreate: (String) -> Unit) {
    var name by rememberSaveable { mutableStateOf("") }
    Column(Modifier.verticalScroll(rememberScrollState()).imePadding().padding(horizontal = 20.dp).padding(bottom = 20.dp)) {
        Text("Quel café ?", style = MaterialTheme.typography.headlineSmall)
        beans.forEach { b ->
            MenuRow(b.fullName, beanDetail(b, format, at), { onPick(b.id) }) { if (b.id == selected) AppIcon(Icons.Check, "Choisi", tint = LocalPalette.current.accent) }
        }
        Text("Nouveau paquet", Modifier.padding(top = 14.dp, bottom = 4.dp), style = MaterialTheme.typography.titleSmall)
        AppTextField(name, { name = it }, "Nom du café")
        Hint("Le reste de la fiche se complète quand tu veux dans « Mes cafés ».", Modifier.padding(vertical = 6.dp))
        PrimaryButton("Ajouter et choisir", { onCreate(name) }, Modifier.fillMaxWidth(), enabled = name.isNotBlank())
    }
}

@Composable
fun RecapPanel(ui: BrewUi, onComplete: () -> Unit, onFinish: () -> Unit) {
    Column(Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).padding(bottom = 20.dp)) {
        val technical = ui.missing.map { it.label }
        val taste = ui.missingTaste.map { it.shortLabel }
        val n = technical.size + taste.size
        Text(if (n == 1) "1 case reste vide" else "$n cases restent vides", style = MaterialTheme.typography.headlineSmall)
        Hint("Ce n'est pas un problème : elles seront ignorées par l'analyse, jamais devinées.", Modifier.padding(top = 4.dp, bottom = 12.dp))
        if (technical.isNotEmpty()) { Text("Préparation", style = MaterialTheme.typography.titleSmall); Hint(technical.joinToString(", "), Modifier.padding(bottom = 10.dp)) }
        if (taste.isNotEmpty()) { Text("Dégustation", style = MaterialTheme.typography.titleSmall); Hint(taste.joinToString(", "), Modifier.padding(bottom = 10.dp)) }
        PrimaryButton("Ajouter à l'historique", onFinish, Modifier.fillMaxWidth())
        QuietButton("Compléter", onComplete, Modifier.fillMaxWidth())
    }
}

package io.github.kallly.coffeeanalyzer.ui.beans

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import io.github.kallly.coffeeanalyzer.core.Bean
import io.github.kallly.coffeeanalyzer.core.Catalog
import io.github.kallly.coffeeanalyzer.core.Criterion
import io.github.kallly.coffeeanalyzer.core.Entry
import io.github.kallly.coffeeanalyzer.core.Field
import io.github.kallly.coffeeanalyzer.core.FormField
import io.github.kallly.coffeeanalyzer.core.Format
import io.github.kallly.coffeeanalyzer.core.ValueType
import io.github.kallly.coffeeanalyzer.data.PhotoStore
import io.github.kallly.coffeeanalyzer.ui.brew.PhotoRow
import io.github.kallly.coffeeanalyzer.ui.brew.beanDetail
import io.github.kallly.coffeeanalyzer.ui.components.AppIcon
import io.github.kallly.coffeeanalyzer.ui.components.AppTextField
import io.github.kallly.coffeeanalyzer.ui.components.AromaPicker
import io.github.kallly.coffeeanalyzer.ui.components.BottomBar
import io.github.kallly.coffeeanalyzer.ui.components.CardBox
import io.github.kallly.coffeeanalyzer.ui.components.Hint
import io.github.kallly.coffeeanalyzer.ui.components.Icons
import io.github.kallly.coffeeanalyzer.ui.components.PrimaryButton
import io.github.kallly.coffeeanalyzer.ui.components.QuietButton
import io.github.kallly.coffeeanalyzer.ui.components.RoundButton
import io.github.kallly.coffeeanalyzer.ui.components.ScreenPadding
import io.github.kallly.coffeeanalyzer.ui.components.SectionTitle
import io.github.kallly.coffeeanalyzer.ui.components.TileContext
import io.github.kallly.coffeeanalyzer.ui.components.TileFrame
import io.github.kallly.coffeeanalyzer.ui.components.TileGap
import io.github.kallly.coffeeanalyzer.ui.components.TileGrid
import io.github.kallly.coffeeanalyzer.ui.components.TopBar
import io.github.kallly.coffeeanalyzer.ui.components.ValueState
import io.github.kallly.coffeeanalyzer.ui.theme.LocalPalette
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

@Composable
fun BeansScreen(beans: List<Bean>, counts: Map<String, Int>, format: Format, now: Long, onOpen: (String?) -> Unit, modifier: Modifier = Modifier, photos: PhotoStore? = null) {
    val p = LocalPalette.current
    var showOld by remember { mutableStateOf(false) }
    val (old, current) = beans.partition { it.archived }
    Column(modifier.fillMaxSize().background(p.background)) {
        TopBar("Mes cafés") { RoundButton(Icons.Plus, "Ajouter un paquet", { onOpen(null) }) }
        Column(Modifier.verticalScroll(rememberScrollState()).padding(horizontal = ScreenPadding).padding(bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(TileGap)) {
            if (beans.isEmpty()) CardBox(Modifier.fillMaxWidth()) {
                Text("Aucun paquet pour l'instant", style = MaterialTheme.typography.titleLarge)
                Hint("Remplis la fiche une fois, puis choisis ton café en un appui.", Modifier.padding(vertical = 6.dp))
                PrimaryButton("Ajouter un paquet", { onOpen(null) })
            }
            current.forEach { BeanRow(it, counts[it.id] ?: 0, format, now, photos) { onOpen(it.id) } }
            if (old.isNotEmpty()) QuietButton(if (showOld) "Masquer les paquets terminés" else "Paquets terminés (${old.size})", { showOld = !showOld })
            if (showOld) old.forEach { BeanRow(it, counts[it.id] ?: 0, format, now, photos) { onOpen(it.id) } }
        }
    }
}

@Composable
private fun BeanRow(b: Bean, count: Int, f: Format, now: Long, photos: PhotoStore?, onClick: () -> Unit) {
    val p = LocalPalette.current
    val total = Catalog.default.bean.fields.size + 1
    val filled = b.values.size + if (b.roaster.isNullOrBlank()) 0 else 1
    CardBox(Modifier.fillMaxWidth(), onClick) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            if (b.photo != null && photos != null) AsyncImage(photos.file(b.photo!!), null, Modifier.size(52.dp).clip(RoundedCornerShape(12.dp)), contentScale = ContentScale.Crop)
            else Column(Modifier.size(52.dp).clip(RoundedCornerShape(12.dp)).background(p.chip), Arrangement.Center, Alignment.CenterHorizontally) { AppIcon(Icons.Bag, null, size = 26.dp, tint = p.accent) }
            Column(Modifier.weight(1f)) {
                Text(b.name, style = MaterialTheme.typography.titleLarge)
                listOfNotNull(b.roaster?.takeIf { it.isNotBlank() }, beanDetail(b, f, now)).takeIf { it.isNotEmpty() }?.let { Hint(it.joinToString(" · ")) }
                Hint((if (count == 0) "Pas encore utilisé" else if (count == 1) "1 café" else "$count cafés") + " · fiche remplie à ${filled * 100 / total} %")
            }
            AppIcon(Icons.Next, null, tint = p.muted)
        }
    }
}

/** Fiche paquet : seul le nom est demandé, tout le reste peut rester vide. */
@Composable
fun BeanEditScreen(initial: Bean, isNew: Boolean, format: Format, onSave: (Bean) -> Unit, onBack: () -> Unit, photos: PhotoStore? = null, onPhoto: (android.net.Uri, (String) -> Unit) -> Unit = { _, _ -> }) {
    val catalog = Catalog.default
    var bean by remember(initial.id) { mutableStateOf(initial) }
    fun set(id: String, v: String?) { bean = bean.copy(values = if (v.isNullOrBlank()) bean.values - id else bean.values + (id to v)) }
    Column(Modifier.fillMaxSize().background(LocalPalette.current.background).imePadding()) {
        TopBar(if (isNew) "Nouveau paquet" else "Fiche du paquet", onBack)
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = ScreenPadding).padding(bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(TileGap)) {
            AppTextField(bean.name, { bean = bean.copy(name = it) }, "Nom du café")
            AppTextField(bean.roaster.orEmpty(), { bean = bean.copy(roaster = it) }, "Torréfacteur")
            PhotoRow(listOfNotNull(bean.photo), photos, { uri -> onPhoto(uri) { bean = bean.copy(photo = it) } }) { bean = bean.copy(photo = null) }
            val ctx = TileContext(format, catalog.taste)
            catalog.bean.sections.forEach { section ->
                val fields = catalog.bean.fields.filter { it.section == section.id }
                SectionTitle(section.label)
                fields.filter { it.type == ValueType.TEXT }.forEach { c -> AppTextField(bean.values[c.id].orEmpty(), { set(c.id, it) }, c.label) }
                val dates = fields.filter { it.type == ValueType.DATE }
                if (dates.isNotEmpty()) Row(horizontalArrangement = Arrangement.spacedBy(TileGap)) { dates.forEach { c -> DateTile(c, bean.values[c.id], format, { set(c.id, it) }, Modifier.weight(1f)) } }
                val tiles = fields.filter { it.type in setOf(ValueType.CHOICE, ValueType.BOOL, ValueType.NUMBER) }
                TileGrid(tiles.map { FormField(it, Field(it.id)) }, bean.values.mapValues { Entry(it.value) }, ctx, ::set)
                fields.filter { it.type == ValueType.AROMAS }.forEach { c -> CardBox(Modifier.fillMaxWidth()) { Text(c.label, Modifier.padding(bottom = 8.dp), style = MaterialTheme.typography.titleMedium); AromaPicker(bean.values[c.id], catalog.taste, { set(c.id, it) }, allowNone = false) } }
            }
            if (!isNew) QuietButton(if (bean.archived) "Remettre en service" else "Paquet terminé", { onSave(bean.copy(archived = !bean.archived)) })
        }
        BottomBar { Hint(if (bean.name.isBlank()) "Seul le nom est nécessaire" else "", Modifier.weight(1f)); PrimaryButton("Enregistrer", { onSave(bean.copy(name = bean.name.trim())) }, enabled = bean.name.isNotBlank()) }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DateTile(c: Criterion, value: String?, f: Format, onChange: (String?) -> Unit, modifier: Modifier) {
    var open by remember { mutableStateOf(false) }
    val p = LocalPalette.current
    TileFrame(c.label, if (value == null) ValueState.EMPTY else ValueState.SET, modifier) {
        Text(
            value?.let { f.value(c, it) } ?: "Choisir", Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).clickable { open = true }.heightIn(min = 44.dp).padding(top = 10.dp),
            style = MaterialTheme.typography.titleMedium, color = if (value == null) p.accent else p.ink,
        )
    }
    if (open) {
        val start = value?.let { runCatching { LocalDate.parse(it) }.getOrNull() } ?: LocalDate.now()
        val state = rememberDatePickerState(start.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli())
        DatePickerDialog(
            { open = false },
            confirmButton = { QuietButton("Valider", { state.selectedDateMillis?.let { onChange(Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate().toString()) }; open = false }) },
            dismissButton = { QuietButton("Vider", { onChange(null); open = false }) },
        ) { DatePicker(state) }
    }
}

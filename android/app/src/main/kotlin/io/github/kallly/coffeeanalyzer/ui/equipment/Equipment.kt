package io.github.kallly.coffeeanalyzer.ui.equipment

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import io.github.kallly.coffeeanalyzer.core.Questions
import io.github.kallly.coffeeanalyzer.core.Catalog
import io.github.kallly.coffeeanalyzer.core.Criterion
import io.github.kallly.coffeeanalyzer.core.Entry
import io.github.kallly.coffeeanalyzer.core.Field
import io.github.kallly.coffeeanalyzer.core.FormField
import io.github.kallly.coffeeanalyzer.core.Format
import io.github.kallly.coffeeanalyzer.core.Grinder
import io.github.kallly.coffeeanalyzer.core.Machine
import io.github.kallly.coffeeanalyzer.core.MachineType
import io.github.kallly.coffeeanalyzer.core.Option
import io.github.kallly.coffeeanalyzer.core.ValueType
import io.github.kallly.coffeeanalyzer.data.Repository
import io.github.kallly.coffeeanalyzer.ui.components.AppIcon
import io.github.kallly.coffeeanalyzer.ui.components.AppTextField
import io.github.kallly.coffeeanalyzer.ui.components.BottomBar
import io.github.kallly.coffeeanalyzer.ui.components.CardBox
import io.github.kallly.coffeeanalyzer.ui.components.ChipGroup
import io.github.kallly.coffeeanalyzer.ui.components.FieldTile
import io.github.kallly.coffeeanalyzer.ui.components.GrindScale
import io.github.kallly.coffeeanalyzer.ui.components.Hint
import io.github.kallly.coffeeanalyzer.ui.components.Icons
import io.github.kallly.coffeeanalyzer.ui.components.MachineArt
import io.github.kallly.coffeeanalyzer.ui.components.MenuRow
import io.github.kallly.coffeeanalyzer.ui.components.PrimaryButton
import io.github.kallly.coffeeanalyzer.ui.components.QuietButton
import io.github.kallly.coffeeanalyzer.ui.components.ScreenPadding
import io.github.kallly.coffeeanalyzer.ui.components.SectionTitle
import io.github.kallly.coffeeanalyzer.ui.components.TileContext
import io.github.kallly.coffeeanalyzer.ui.components.TileGap
import io.github.kallly.coffeeanalyzer.ui.components.TipsText
import io.github.kallly.coffeeanalyzer.ui.components.TopBar
import io.github.kallly.coffeeanalyzer.ui.components.ValueState
import io.github.kallly.coffeeanalyzer.ui.theme.LocalPalette
import io.github.kallly.coffeeanalyzer.ui.theme.Radius
import kotlin.math.roundToInt

fun newMachine(type: MachineType) = Machine(
    Repository.newId(), type.id, type.label, type.capabilities.associate { it.id to it.options.first().id }, options = type.options.associate { it.id to it.start },
)

@Composable
internal fun Screen(title: String, onBack: (() -> Unit)?, footer: @Composable () -> Unit = {}, subtitle: String? = null, content: @Composable ColumnScope.() -> Unit) =
    Column(Modifier.fillMaxSize().background(LocalPalette.current.background).imePadding()) {
        TopBar(title, onBack, subtitle)
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = ScreenPadding).padding(bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(TileGap), content = content)
        footer()
    }

@Composable
fun NumberTile(label: String, value: Double, min: Double, max: Double, step: Double, format: Format, modifier: Modifier = Modifier, unit: String? = null, onChange: (Double) -> Unit) =
    FieldTile(
        FormField(Criterion(label, label, io.github.kallly.coffeeanalyzer.core.Role.SETTING, ValueType.NUMBER, unit = unit, step = step, min = min, max = max, start = value), Field(label)),
        Entry(Format.raw(value)), TileContext(format, Catalog.default.taste), { it?.toDoubleOrNull()?.let(onChange) }, modifier,
    )

/** Premier lancement : cafetières, moulin, capacités. Chaque étape peut être passée. */
@Composable
fun OnboardingScreen(format: Format, initialPage: Int = 0, initialPicked: List<String> = emptyList(), onDone: (List<Machine>, Grinder?) -> Unit) {
    val catalog = Catalog.default
    val p = LocalPalette.current
    var page by rememberSaveable { mutableIntStateOf(initialPage) }
    var machines by remember { mutableStateOf(initialPicked.map { newMachine(catalog.type(it)) }) }
    var grinder by remember { mutableStateOf(Grinder(Repository.newId(), "Mon moulin")) }
    val titles = listOf("Quelles cafetières as-tu ?", "Comment règles-tu la mouture ?", "Que peux-tu régler ?")
    val lastPage = if (machines.any { catalog.type(it.typeId).capabilities.isNotEmpty() }) 2 else 1
    Screen(
        titles[page], if (page > 0) ({ page-- }) else null, subtitle = "Modifiable à tout moment dans les réglages",
        footer = {
            BottomBar {
                QuietButton("Passer", { onDone(machines, grinder.takeIf { page > 0 }) })
                Box(Modifier.weight(1f))
                PrimaryButton(if (page == lastPage) "Commencer" else "Continuer", { if (page < lastPage) page++ else onDone(machines, grinder) }, enabled = page > 0 || machines.isNotEmpty())
            }
        },
    ) {
        when (page) {
            0 -> catalog.machineTypes.chunked(2).forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(TileGap)) {
                    row.forEach { t ->
                        val on = machines.any { it.typeId == t.id }
                        val shape = RoundedCornerShape(Radius.tile)
                        Column(
                            Modifier.weight(1f).clip(shape).background(p.card).then(if (on) Modifier.border(2.5.dp, p.accent, shape) else Modifier)
                                .toggleable(on, role = Role.Checkbox) { machines = if (on) machines.filterNot { it.typeId == t.id } else machines + newMachine(t) }.padding(14.dp),
                        ) {
                            MachineArt(t.illustration, p.ink, p.accent.copy(alpha = .28f), Modifier.width(88.dp).align(Alignment.CenterHorizontally).padding(vertical = 8.dp))
                            Row(verticalAlignment = Alignment.CenterVertically) { Text(t.label, Modifier.weight(1f), style = MaterialTheme.typography.titleLarge); if (on) AppIcon(Icons.Check, null, tint = p.accent) }
                        }
                    }
                }
            }
            1 -> GrinderForm(grinder, format) { grinder = it }
            else -> machines.forEach { m ->
                val t = catalog.type(m.typeId)
                CapabilityCard(m, t) { new -> machines = machines.map { if (it.id == new.id) new else it } }
            }
        }
    }
}

@Composable
private fun RadioRow(text: String, selected: Boolean, onClick: () -> Unit) {
    val p = LocalPalette.current
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).selectable(selected, role = Role.RadioButton, onClick = onClick).heightIn(min = 44.dp).padding(horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Box(Modifier.width(22.dp).heightIn(22.dp).border(2.dp, if (selected) p.accent else p.muted, RoundedCornerShape(11.dp)).padding(5.dp)) {
            if (selected) Box(Modifier.width(12.dp).heightIn(12.dp).clip(RoundedCornerShape(6.dp)).background(p.accent))
        }
        Text(text, style = MaterialTheme.typography.bodyLarge)
    }
}

@Composable
fun CapabilityCard(m: Machine, t: MachineType, onChange: (Machine) -> Unit) = CardBox(Modifier.fillMaxWidth()) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        MachineArt(t.illustration, LocalPalette.current.accent, LocalPalette.current.accent.copy(alpha = .22f), Modifier.width(34.dp))
        Text(m.name, style = MaterialTheme.typography.titleLarge)
    }
    t.capabilities.forEach { cap ->
        Text(cap.label, Modifier.padding(top = 14.dp, bottom = 2.dp), style = MaterialTheme.typography.titleSmall, color = LocalPalette.current.muted)
        cap.options.forEach { o -> RadioRow(o.label, (m.capabilities[cap.id] ?: cap.options.first().id) == o.id) { onChange(m.copy(capabilities = m.capabilities + (cap.id to o.id))) } }
    }
}

@Composable
fun GrinderForm(g: Grinder, format: Format, onChange: (Grinder) -> Unit) {
    CardBox(Modifier.fillMaxWidth()) {
        RadioRow("Avec des mots (fine, moyenne, grossière…)", !g.numeric) { onChange(g.copy(numeric = false)) }
        RadioRow("Avec les chiffres ou les clics de mon moulin", g.numeric) { onChange(g.copy(numeric = true)) }
    }
    if (!g.numeric) {
        CardBox(Modifier.fillMaxWidth()) {
            Text("Tu choisiras parmi ces termes", Modifier.padding(bottom = 6.dp), style = MaterialTheme.typography.titleSmall)
            (0 until Grinder.ZONES).forEach { Text(format.grindTerm(it), Modifier.padding(vertical = 3.dp)) }
        }
        return
    }
    fun range(n: Grinder) = onChange(n.copy(bounds = emptyList()))
    Row(horizontalArrangement = Arrangement.spacedBy(TileGap)) {
        NumberTile("Minimum", g.min, 0.0, g.max - 1, 1.0, format, Modifier.weight(1f)) { range(g.copy(min = it)) }
        NumberTile("Maximum", g.max, g.min + 1, 999.0, 1.0, format, Modifier.weight(1f)) { range(g.copy(max = it)) }
    }
    CardBox(Modifier.fillMaxWidth()) {
        Text("Le plus fin, c'est", Modifier.padding(bottom = 6.dp), style = MaterialTheme.typography.titleSmall)
        ChipGroup(listOf(Option("low", "Le petit chiffre (${Format.number(g.min)})"), Option("high", "Le grand (${Format.number(g.max)})")), if (g.fineIsLow) "low" else "high", { if (it != null) range(g.copy(fineIsLow = it == "low")) })
        Text("Précision", Modifier.padding(top = 12.dp, bottom = 6.dp), style = MaterialTheme.typography.titleSmall)
        ChipGroup(listOf(Option("1", "1"), Option("0.5", "0,5"), Option("0.1", "0,1")), Format.raw(g.step), { if (it != null) onChange(g.copy(step = it.toDouble())) })
    }
    CardBox(Modifier.fillMaxWidth()) {
        Text("Correspondance avec les termes", style = MaterialTheme.typography.titleSmall)
        Hint("Répartie également au départ. Ajuste la limite de chaque terme si besoin.", Modifier.padding(bottom = 6.dp))
        val e = g.edges()
        val sign = if (g.fineIsLow) 1 else -1
        (0 until Grinder.ZONES).forEach { z ->
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.heightIn(min = 46.dp)) {
                Text(format.grindTerm(z), Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
                Text("jusqu'à ", style = MaterialTheme.typography.bodySmall, color = LocalPalette.current.muted)
                if (z == Grinder.ZONES - 1) Text(Format.number(e.last()), Modifier.width(104.dp), style = MaterialTheme.typography.titleMedium, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
                else BoundStepper(Format.number(Math.round(e[z + 1] * 10) / 10.0), format.grindTerm(z)) { d ->
                    val inner = e.drop(1).dropLast(1).map { it.roundToInt().toDouble() }.toMutableList()
                    val v = inner[z] + d
                    val before = if (z == 0) e.first() else inner[z - 1]
                    val after = if (z == inner.lastIndex) e.last() else inner[z + 1]
                    if ((v - before) * sign > 0 && (after - v) * sign > 0) { inner[z] = v; onChange(g.copy(bounds = inner)) }
                }
            }
        }
        if (g.bounds.isNotEmpty()) QuietButton("Répartir également", { onChange(g.copy(bounds = emptyList())) })
    }
}

@Composable
private fun BoundStepper(text: String, label: String, onStep: (Int) -> Unit) = Row(verticalAlignment = Alignment.CenterVertically) {
    io.github.kallly.coffeeanalyzer.ui.components.RoundButton(Icons.Minus, "Baisser la limite de $label", { onStep(-1) }, size = 36.dp)
    Text(text, Modifier.width(44.dp), style = MaterialTheme.typography.titleMedium, textAlign = androidx.compose.ui.text.style.TextAlign.Center, maxLines = 1)
    io.github.kallly.coffeeanalyzer.ui.components.RoundButton(Icons.Plus, "Monter la limite de $label", { onStep(1) }, size = 36.dp)
}

@Composable
fun GrinderEditScreen(initial: Grinder, isNew: Boolean, format: Format, onSave: (Grinder) -> Unit, onBack: () -> Unit) {
    var g by remember(initial.id) { mutableStateOf(initial) }
    Screen(if (isNew) "Nouveau moulin" else initial.name, onBack, { BottomBar { Box(Modifier.weight(1f)); PrimaryButton("Enregistrer", { onSave(g) }, enabled = g.name.isNotBlank()) } }) {
        AppTextField(g.name, { g = g.copy(name = it) }, "Nom")
        GrinderForm(g, format) { g = it }
        if (g.numeric) CardBox(Modifier.fillMaxWidth()) {
            Text("Essaie : touche l'échelle", style = MaterialTheme.typography.titleSmall)
            var pos by remember { mutableStateOf(.5) }
            val v = g.fromPosition(pos)
            Text(Format.number(v), Modifier.align(Alignment.CenterHorizontally), style = MaterialTheme.typography.displaySmall)
            GrindScale(g.position(v), g.zone(v), format, ValueState.SET) { pos = it }
        }
        if (!isNew) QuietButton("Retirer ce moulin", { onSave(g.copy(archived = true)) }, danger = true, icon = Icons.Trash)
    }
}

@Composable
fun MachineEditScreen(initial: Machine, isNew: Boolean, grinders: List<Grinder>, format: Format, onSave: (Machine) -> Unit, onTips: (Machine) -> Unit, onBack: () -> Unit) {
    val catalog = Catalog.default
    val type = catalog.type(initial.typeId)
    var m by remember(initial.id) { mutableStateOf(initial) }
    var showCriteria by rememberSaveable { mutableStateOf(false) }
    val questions = remember { Questions(catalog) }
    Screen(if (isNew) "Nouvelle cafetière" else initial.name, onBack, { BottomBar { Box(Modifier.weight(1f)); PrimaryButton("Enregistrer", { onSave(m) }, enabled = m.name.isNotBlank()) } }, subtitle = type.label.takeIf { it != initial.name }) {
        AppTextField(m.name, { m = m.copy(name = it) }, "Nom")
        type.options.forEach { o -> NumberTile(o.label, (m.options[o.id] ?: o.start).toDouble(), o.min.toDouble(), o.max.toDouble(), 1.0, format, unit = o.unit) { v -> m = m.copy(options = m.options + (o.id to v.roundToInt())) } }
        if (type.allFields.any { it.criterionId == "heat" }) NumberTile("Niveau maximal de ta plaque", m.heatMax.toDouble(), 3.0, 20.0, 1.0, format) { m = m.copy(heatMax = it.roundToInt()) }
        val active = grinders.filter { !it.archived }
        if (active.size > 1) CardBox(Modifier.fillMaxWidth()) {
            Text("Moulin habituel", Modifier.padding(bottom = 6.dp), style = MaterialTheme.typography.titleSmall)
            ChipGroup(active.map { Option(it.id, it.name) }, m.grinderId, { m = m.copy(grinderId = it) })
        }
        if (type.capabilities.isNotEmpty()) { SectionTitle("Que peux-tu régler ou lire ?"); CapabilityCard(m, type) { m = it } }
        if (!isNew) CardBox(Modifier.fillMaxWidth()) { MenuRow("Conseils de préparation", if (m.tips == null) "Conseils d'origine" else "Personnalisés", { onTips(m) }) }
        CardBox(Modifier.fillMaxWidth()) {
            val hidden = questions.hiddenCount(listOf(m))
            MenuRow("Questions affichées", hiddenSummary(hidden), { showCriteria = !showCriteria }) { AppIcon(if (showCriteria) Icons.Up else Icons.Down, null) }
            if (showCriteria) {
                Hint("Pour cette cafetière seulement. Masquer n'efface pas ce qui a déjà été noté.", Modifier.padding(bottom = 4.dp))
                questions.list(listOf(m)).groupBy { it.part }.forEach { (part, l) ->
                    Text(part.label, Modifier.padding(top = 12.dp, bottom = 2.dp), style = MaterialTheme.typography.titleSmall)
                    l.forEach { q -> QuestionRow(q.label, null, questions.shown(m, q) == true) { on -> m = questions.show(m, q, on) } }
                }
            }
        }
        if (!isNew) {
            QuietButton("Retirer cette cafetière", { onSave(m.copy(archived = true)) }, danger = true, icon = Icons.Trash)
            Hint("Ses cafés restent dans l'historique.", Modifier.padding(start = 12.dp))
        }
    }
}

fun hiddenSummary(n: Int) = when (n) { 0 -> "Toutes"; 1 -> "1 masquée"; else -> "$n masquées" }

@Composable
private fun QuestionRow(label: String, detail: String?, on: Boolean, onChange: (Boolean) -> Unit) =
    Row(Modifier.fillMaxWidth().toggleable(on, role = Role.Switch, onValueChange = onChange).heightIn(min = 52.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Column(Modifier.weight(1f).padding(vertical = 4.dp)) {
            Text(label, style = MaterialTheme.typography.bodyLarge, color = if (on) LocalPalette.current.ink else LocalPalette.current.muted)
            detail?.let { Hint(it) }
        }
        Switch(on, null)
    }

/** Masquer une question sur toutes les cafetières d'un coup. */
@Composable
fun QuestionsScreen(machines: List<Machine>, onSave: (List<Machine>) -> Unit, onBack: () -> Unit) = Screen("Questions affichées", onBack) {
    val questions = remember { Questions(Catalog.default) }
    // État local : des appuis rapides ne dépendent pas de l'aller-retour vers le stockage.
    var now by remember { mutableStateOf(machines.filter { !it.archived }) }
    fun change(f: (Machine) -> Machine) { val new = now.map(f); onSave(new.filter { it !in now }); now = new }
    Hint("Enlève ce que tu ne veux pas noter. Une question masquée n'apparaît plus et reste vide, sans fausser l'analyse. Ce que tu as déjà noté est gardé.")
    if (now.isEmpty()) { Hint("Ajoute d'abord une cafetière."); return@Screen }
    questions.list(now).groupBy { it.part }.forEach { (part, l) ->
        SectionTitle(part.label)
        CardBox(Modifier.fillMaxWidth()) {
            l.forEach { q ->
                val state = now.mapNotNull { m -> questions.shown(m, q)?.let { m.name to it } }
                val off = state.filter { !it.second }
                QuestionRow(q.label, when {
                    off.isNotEmpty() && off.size < state.size -> "Masquée pour : ${off.joinToString(", ") { it.first }}"
                    state.size < now.size -> state.joinToString(", ") { it.first }
                    else -> null
                }, off.size < state.size) { on -> change { questions.show(it, q, on) } }
            }
        }
    }
    if (questions.hiddenCount(now) > 0) QuietButton("Tout réafficher", { change { it.copy(hidden = emptySet()) } })
    if (now.size > 1) Hint("Pour une seule cafetière, ouvre-la dans les réglages.")
}

@Composable
fun MachineTypeScreen(onPick: (MachineType) -> Unit, onBack: () -> Unit) = Screen("Ajouter une cafetière", onBack) {
    Catalog.default.machineTypes.forEach { t -> CardBox(Modifier.fillMaxWidth(), { onPick(t) }) { Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
        MachineArt(t.illustration, LocalPalette.current.ink, LocalPalette.current.accent.copy(alpha = .28f), Modifier.width(48.dp))
        Text(t.label, Modifier.weight(1f), style = MaterialTheme.typography.titleLarge); AppIcon(Icons.Plus, null)
    } } }
}

/** Éditeur simple : quatre boutons insèrent la mise en forme, l'aperçu montre le résultat. */
@Composable
fun TipsEditScreen(machine: Machine, onSave: (String?) -> Unit, onBack: () -> Unit, initialPreview: Boolean = false) {
    val original = Catalog.default.tips.getValue(machine.typeId)
    var text by remember { mutableStateOf(androidx.compose.ui.text.input.TextFieldValue(machine.tips ?: original)) }
    var preview by rememberSaveable { mutableStateOf(initialPreview) }
    // Un texte identique à l'original n'est pas figé : il suivra les mises à jour de l'appli.
    val save = { onSave(text.text.trim().takeIf { it != original.trim() }) }
    Screen("Conseils", onBack, { BottomBar { QuietButton(if (preview) "Modifier" else "Aperçu", { preview = !preview }); Box(Modifier.weight(1f)); PrimaryButton("Enregistrer", save) } }, subtitle = machine.name) {
        if (preview) { CardBox(Modifier.fillMaxWidth()) { TipsText(text.text) }; return@Screen }
        fun linePrefix(prefix: String) {
            val at = text.text.lastIndexOf('\n', (text.selection.min - 1).coerceAtLeast(0)).let { if (it < 0 || text.selection.min == 0) 0 else it + 1 }
            text = text.copy(text.text.replaceRange(at, at, prefix), androidx.compose.ui.text.TextRange(text.selection.min + prefix.length))
        }
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            io.github.kallly.coffeeanalyzer.ui.components.Chip("Titre", false, { linePrefix("## ") })
            io.github.kallly.coffeeanalyzer.ui.components.Chip("Point", false, { linePrefix("- ") })
            io.github.kallly.coffeeanalyzer.ui.components.Chip("Gras", false, {
                val s = text.selection
                text = text.copy(text.text.replaceRange(s.min, s.max, "**" + text.text.substring(s.min, s.max) + "**"), androidx.compose.ui.text.TextRange(s.max + 2))
            })
            io.github.kallly.coffeeanalyzer.ui.components.Chip("Encadré", false, { linePrefix("> ") })
        }
        androidx.compose.material3.OutlinedTextField(text, { text = it }, Modifier.fillMaxWidth().heightIn(min = 320.dp), textStyle = MaterialTheme.typography.bodyLarge, shape = RoundedCornerShape(Radius.chip))
        Hint("Tes modifications ne seront jamais remplacées par une mise à jour de l'appli.")
        if (text.text.trim() != original.trim()) QuietButton("Revenir aux conseils d'origine", { text = androidx.compose.ui.text.input.TextFieldValue(original) })
    }
}

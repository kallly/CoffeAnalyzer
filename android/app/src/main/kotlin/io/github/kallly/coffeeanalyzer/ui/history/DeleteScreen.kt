package io.github.kallly.coffeeanalyzer.ui.history

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.kallly.coffeeanalyzer.core.Brew
import io.github.kallly.coffeeanalyzer.core.Library
import io.github.kallly.coffeeanalyzer.ui.components.AppSheet
import io.github.kallly.coffeeanalyzer.ui.components.BottomBar
import io.github.kallly.coffeeanalyzer.ui.components.Hint
import io.github.kallly.coffeeanalyzer.ui.components.Icons
import io.github.kallly.coffeeanalyzer.ui.components.QuietButton
import io.github.kallly.coffeeanalyzer.ui.components.RoundButton
import io.github.kallly.coffeeanalyzer.ui.components.ScreenPadding
import io.github.kallly.coffeeanalyzer.ui.components.TopBar
import io.github.kallly.coffeeanalyzer.ui.theme.LocalPalette
import io.github.kallly.coffeeanalyzer.ui.theme.Radius

/** Suppression rapide : on marque, on se ravise si besoin, puis on valide. Rien n'est effacé avant la validation. */
@Composable
fun DeleteScreen(ui: HistoryUi, onBack: () -> Unit, onDelete: (List<Brew>) -> Unit, initial: Set<String> = emptySet()) {
    val p = LocalPalette.current
    var marked by remember { mutableStateOf(initial) }
    var filter by remember { mutableStateOf(HistoryFilter()) }
    var sheet by remember { mutableStateOf(false) }
    val done = ui.brews.filter { !it.isDraft }
    val shown = done.filter(filter::accepts)
    val hidden = marked.count { id -> shown.none { it.id == id } }
    Column(Modifier.fillMaxSize().background(p.background)) {
        TopBar("Supprimer des cafés", onBack) { FilterButton(filter.count) { sheet = true } }
        LazyColumn(Modifier.weight(1f), contentPadding = PaddingValues(start = ScreenPadding, end = ScreenPadding, bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            if (shown.isEmpty()) item { EmptyCard(if (filter.count > 0) "Aucun café avec ces filtres" else "Ton historique est vide", null) }
            else item {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Hint("Touche la corbeille pour marquer un café. Rien n'est supprimé avant la validation.", Modifier.weight(1f))
                    if (shown.any { it.id !in marked }) QuietButton(if (shown.size == 1) "Marquer" else "Marquer les ${shown.size}", { marked = marked + shown.map { it.id } })
                }
            }
            items(shown, key = { it.id }) { b -> DeleteRow(b, ui.lib, b.id in marked) { marked = if (b.id in marked) marked - b.id else marked + b.id } }
        }
        if (marked.isNotEmpty()) {
            if (hidden > 0) Hint(if (hidden == 1) "Dont 1 café marqué, masqué par le filtre." else "Dont $hidden cafés marqués, masqués par le filtre.", Modifier.padding(horizontal = ScreenPadding, vertical = 6.dp))
            BottomBar {
                QuietButton("Tout annuler", { marked = emptySet() }, Modifier.weight(1f))
                Button(
                    { onDelete(done.filter { it.id in marked }); marked = emptySet() }, Modifier.heightIn(min = 54.dp), shape = RoundedCornerShape(Radius.button),
                    colors = ButtonDefaults.buttonColors(p.danger, p.card),
                ) { Text(if (marked.size == 1) "Supprimer 1 café" else "Supprimer ${marked.size} cafés", style = MaterialTheme.typography.titleSmall) }
            }
        }
    }
    if (sheet) AppSheet({ sheet = false }) { FilterPanel(ui, filter, shown.size, { filter = it }) { sheet = false } }
}

@Composable
private fun DeleteRow(b: Brew, lib: Library, marked: Boolean, onToggle: () -> Unit) {
    val p = LocalPalette.current
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(if (marked) p.danger.copy(alpha = .14f) else p.card).padding(start = 14.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Column(Modifier.weight(1f)) {
            Text(lib.bean(b)?.name ?: "Café non précisé", style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis, textDecoration = if (marked) TextDecoration.LineThrough else null)
            Hint(if (marked) "Sera supprimé" else "${lib.machineName(b)}, ${b.localTime.format(dayFormat)}")
        }
        RatingBadge(b.number("rating"))
        RoundButton(if (marked) Icons.Undo else Icons.Trash, if (marked) "Garder ce café" else "Marquer pour suppression", onToggle, filled = false)
    }
}

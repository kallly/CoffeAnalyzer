package io.github.kallly.coffeeanalyzer.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.net.Uri
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import io.github.kallly.coffeeanalyzer.AppContainer
import io.github.kallly.coffeeanalyzer.core.Brew
import io.github.kallly.coffeeanalyzer.core.CsvExport
import io.github.kallly.coffeeanalyzer.data.Exporter
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.time.LocalDate

class FileActions(
    val csv: (CsvExport.Style) -> Unit,
    val backup: () -> Unit,
    val restore: () -> Unit,
    val zip: (List<Brew>) -> Unit,
    val share: (List<Brew>, Boolean) -> Unit,
    val copy: (List<Brew>) -> Unit,
)

/** Enregistrement par le sélecteur Android : la personne choisit l'emplacement, sans permission de stockage. */
@Composable
fun rememberFileActions(c: AppContainer): FileActions {
    val context = LocalContext.current
    // Conservés même si Android ferme l'appli pendant le choix du fichier.
    var style by rememberSaveable { mutableStateOf(CsvExport.Style.FRENCH) }
    var zipped by rememberSaveable { mutableStateOf(listOf<String>()) }
    fun run(done: String?, block: suspend () -> String?) = c.scope.launch {
        val message = runCatching { block() ?: done }.getOrElse { it.message?.takeIf { _ -> it is IllegalArgumentException } ?: "L'opération a échoué." }
        if (message != null) Toast.makeText(context, message, Toast.LENGTH_LONG).show()
    }
    fun save(uri: Uri?, block: suspend (java.io.OutputStream) -> Unit) { if (uri != null) run("Fichier enregistré") { block(Exporter.open(context, uri)); null } }
    val csv = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/csv")) { u -> save(u) { c.exporter.csv(it, style) } }
    val backup = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/zip")) { u -> save(u) { c.exporter.backup(it) } }
    val zip = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/zip")) { u -> save(u) { c.exporter.zip(it, c.repository.brews.first().filter { b -> b.id in zipped }) } }
    val restore = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { u ->
        if (u != null) run(null) {
            val n = c.exporter.restore(requireNotNull(context.contentResolver.openInputStream(u)))
            if (n == 0) "Rien à ajouter : tout était déjà là." else if (n == 1) "1 café restauré" else "$n cafés restaurés"
        }
    }
    val today = LocalDate.now()
    return remember(c) {
        FileActions(
            { style = it; csv.launch("cafes-$today.csv") }, { backup.launch("coffeeanalyzer-$today.zip") }, { restore.launch(arrayOf("application/zip", "application/octet-stream")) },
            { l -> zipped = l.map { it.id }; zip.launch("cafes-$today.zip") }, { l, p -> run(null) { context.startActivity(c.exporter.shareIntent(l, p)); null } },
            { l ->
                // Depuis Android 13, le téléphone confirme lui-même la copie.
                run(if (Build.VERSION.SDK_INT < 33) "Texte copié" else null) {
                    context.getSystemService(ClipboardManager::class.java).setPrimaryClip(ClipData.newPlainText("CoffeeAnalyzer", c.exporter.text(l)))
                    null
                }
            },
        )
    }
}

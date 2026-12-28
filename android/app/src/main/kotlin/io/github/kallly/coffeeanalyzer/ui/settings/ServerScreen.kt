package io.github.kallly.coffeeanalyzer.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import io.github.kallly.coffeeanalyzer.core.Option
import io.github.kallly.coffeeanalyzer.core.ServerAddress
import io.github.kallly.coffeeanalyzer.data.ServerConfig
import io.github.kallly.coffeeanalyzer.data.ServerException
import io.github.kallly.coffeeanalyzer.data.ServerStatus
import io.github.kallly.coffeeanalyzer.ui.components.AppTextField
import io.github.kallly.coffeeanalyzer.ui.components.CardBox
import io.github.kallly.coffeeanalyzer.ui.components.ChipGroup
import io.github.kallly.coffeeanalyzer.ui.components.Hint
import io.github.kallly.coffeeanalyzer.ui.components.PrimaryButton
import io.github.kallly.coffeeanalyzer.ui.components.QuietButton
import io.github.kallly.coffeeanalyzer.ui.equipment.Screen
import io.github.kallly.coffeeanalyzer.ui.theme.LocalPalette
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

class ServerActions(
    val back: () -> Unit = {},
    /** Lève [ServerException] si ça ne marche pas. */
    val test: suspend (ServerConfig) -> Unit = {},
    val save: (ServerConfig) -> Unit = {},
    val send: () -> Unit = {},
)

private val moment = DateTimeFormatter.ofPattern("d MMM, H 'h' mm", Locale.FRENCH)

fun serverSummary(c: ServerConfig, s: ServerStatus) = when {
    !c.enabled -> "Facultatif, pour des analyses plus poussées"
    s.busy -> "Envoi en cours…"
    s.error != null -> "En attente : ${s.error.replaceFirstChar { it.lowercase() }}"
    s.at != null -> "À jour, ${s.brews} café${if (s.brews > 1) "s" else ""}"
    else -> "Activé"
}

@Composable
fun ServerScreen(config: ServerConfig, status: ServerStatus, a: ServerActions, initialError: String? = null) = Screen("Serveur d'analyse", a.back) {
    val p = LocalPalette.current
    var host by rememberSaveable { mutableStateOf(config.address?.host.orEmpty()) }
    var port by rememberSaveable { mutableStateOf((config.address?.port ?: ServerAddress.PORT).toString()) }
    var https by rememberSaveable { mutableStateOf(config.address?.https ?: false) }
    var code by remember { mutableStateOf(config.code) }
    var show by remember { mutableStateOf(false) }
    var testing by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf(initialError) }
    val scope = rememberCoroutineScope()
    val address = ServerAddress.parse(host, port, https)
    val typed = ServerConfig(address, code.trim(), true)
    val changed = typed != config

    if (config.enabled) CardBox(Modifier.fillMaxWidth()) {
        Text(when { status.busy -> "Envoi en cours…"; status.error != null -> "Serveur en attente"; else -> "Serveur activé" }, style = MaterialTheme.typography.titleLarge)
        status.error?.let { Text(it, Modifier.padding(top = 2.dp)); Hint("Rien n'est perdu : l'envoi reprendra tout seul.") }
        status.at?.let { Hint("${status.brews} café${if (status.brews > 1) "s" else ""} sur le serveur, dernier envoi le ${Instant.ofEpochMilli(it).atZone(ZoneId.systemDefault()).format(moment)}.", Modifier.padding(top = 2.dp)) }
        Row(Modifier.padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            if (!status.busy) QuietButton("Envoyer maintenant", a.send)
            QuietButton("Désactiver", { a.save(config.copy(enabled = false)) }, danger = true)
        }
    } else Hint("Un petit programme à installer chez toi. Il cherche des recettes, trace des courbes et propose des essais à plusieurs changements. Sans lui, tout le reste marche pareil.")

    CardBox(Modifier.fillMaxWidth()) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            AppTextField(host, { host = it; error = null }, "Domaine ou IP", Modifier.weight(1f), placeholder = "192.168.1.20", keyboard = KeyboardType.Uri)
            AppTextField(port, { port = it.filter(Char::isDigit).take(5); error = null }, "Port", Modifier.width(96.dp), keyboard = KeyboardType.Number)
        }
        AppTextField(code, { code = it; error = null }, "Code d'accès", Modifier.padding(top = 8.dp), keyboard = KeyboardType.Password, hidden = !show, trailing = { QuietButton(if (show) "Cacher" else "Voir", { show = !show }) })
        Text("Connexion sécurisée (HTTPS)", Modifier.padding(top = 14.dp, bottom = 6.dp), style = MaterialTheme.typography.titleSmall)
        ChipGroup(listOf(Option("yes", "Oui"), Option("no", "Non")), if (address?.https ?: https) "yes" else "no", { if (it != null) { https = it == "yes"; host = host.substringAfter("://"); error = null } })
        if (address != null && !address.https) {
            if (address.local) Hint("Sans HTTPS, ton code circule en clair sur le réseau de la maison.", Modifier.padding(top = 8.dp))
            else Text("Attention : cette adresse passe par Internet. Sans HTTPS, ton code et tes cafés peuvent être lus en route.", Modifier.padding(top = 8.dp), color = p.danger)
        }
    }
    error?.let { e ->
        CardBox(Modifier.fillMaxWidth()) {
            Text("Ça n'a pas marché", style = MaterialTheme.typography.titleMedium, color = p.danger)
            Text(e, Modifier.padding(top = 2.dp))
            if (address != null && typed.code.isNotEmpty()) QuietButton("Enregistrer quand même", { a.save(typed); error = null })
        }
    }
    if (changed) PrimaryButton(
        if (testing) "Test en cours…" else "Tester et activer",
        {
            scope.launch {
                testing = true; error = null
                try { a.test(typed); a.save(typed) } catch (e: ServerException) { error = e.message } finally { testing = false }
            }
        },
        Modifier.fillMaxWidth().padding(top = 4.dp), enabled = address != null && typed.code.isNotEmpty() && !testing,
    )
    Hint("Envoyés : réglages, mesures, goûts, paquets et matériel. Jamais envoyés : tes notes écrites et tes photos.", Modifier.padding(top = 4.dp))
}

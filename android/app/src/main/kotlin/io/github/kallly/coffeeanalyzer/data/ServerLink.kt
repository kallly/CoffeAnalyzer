package io.github.kallly.coffeeanalyzer.data

import android.content.SharedPreferences
import androidx.core.content.edit
import io.github.kallly.coffeeanalyzer.core.Insights
import io.github.kallly.coffeeanalyzer.core.Perfect
import io.github.kallly.coffeeanalyzer.core.PerfectAsk
import io.github.kallly.coffeeanalyzer.core.RemoteIdeas
import io.github.kallly.coffeeanalyzer.core.Scope
import io.github.kallly.coffeeanalyzer.core.ServerAddress
import io.github.kallly.coffeeanalyzer.core.VariationAsk
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.KSerializer
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json
import java.io.IOException
import java.net.HttpURLConnection
import java.net.SocketTimeoutException
import java.net.URL
import javax.net.ssl.SSLException

/** Message prêt à afficher. */
class ServerException(message: String) : Exception(message)

/** Questions posées au serveur. Lève [ServerException]. */
interface Advisor {
    suspend fun insights(ask: Scope): Insights
    suspend fun perfect(ask: PerfectAsk): Perfect
    suspend fun variations(ask: VariationAsk): RemoteIdeas
}

data class ServerConfig(val address: ServerAddress? = null, val code: String = "", val enabled: Boolean = false)

data class ServerStatus(val busy: Boolean = false, /** Dernier envoi réussi. */ val at: Long? = null, val brews: Int = 0, val error: String? = null)

/**
 * Lien avec le serveur optionnel. Rien n'attend jamais sa réponse pour enregistrer un café :
 * à chaque occasion, on compare ce qu'il a avec ce que le téléphone a, et on envoie la différence.
 */
class ServerLink(private val prefs: SharedPreferences, private val vault: Vault, private val repo: Repository) : Advisor {
    private val json = Json { ignoreUnknownKeys = true }
    private val sending = Mutex()
    val config = MutableStateFlow(load())
    private val _status = MutableStateFlow(ServerStatus(at = prefs.getLong("at", 0).takeIf { it > 0 }, brews = prefs.getInt("brews", 0)))
    val status: StateFlow<ServerStatus> = _status

    private fun load(): ServerConfig {
        val host = prefs.getString("host", null) ?: return ServerConfig()
        val code = prefs.getString("code", null)?.let(vault::open)
        return ServerConfig(ServerAddress(host, prefs.getInt("port", ServerAddress.PORT), prefs.getBoolean("https", false)), code.orEmpty(), prefs.getBoolean("enabled", false) && code != null)
    }

    fun save(c: ServerConfig) {
        prefs.edit {
            clear()
            c.address?.let { putString("host", it.host); putInt("port", it.port); putBoolean("https", it.https) }
            if (c.code.isNotEmpty()) putString("code", vault.seal(c.code))
            putBoolean("enabled", c.enabled)
        }
        _status.value = ServerStatus()
        config.value = c
    }

    @OptIn(FlowPreview::class)
    fun start(scope: CoroutineScope) = scope.launch {
        combine(config, repo.changes) { c, _ -> c }.debounce(2000).collect { if (it.enabled) runCatching { sync() }.onFailure { e -> if (e !is ServerException) throw e } }
    }

    /** Vérifie l'adresse et le code sans rien envoyer. */
    suspend fun test(c: ServerConfig) { call(c, "status", null, Status.serializer(), QUICK) }

    /** Envoie ce qui manque au serveur. */
    suspend fun sync() = sending.withLock {
        val c = config.value
        if (!c.enabled) return@withLock
        _status.value = _status.value.copy(busy = true)
        try {
            val known = call(c, "manifest", null, Manifest.serializer(), QUICK).items
            repo.outgoing(known).chunked(BATCH).forEach { part ->
                call(c, "push", """{"items":${json.encodeToString(ListSerializer(SyncItem.serializer()), part)}}""", Pushed.serializer(), SLOW)
            }
            val brews = call(c, "status", null, Status.serializer(), QUICK).brews
            val at = System.currentTimeMillis()
            // Le réglage a pu changer pendant l'envoi.
            if (config.value == c) { prefs.edit { putLong("at", at); putInt("brews", brews) }; _status.value = ServerStatus(false, at, brews) }
        } catch (e: ServerException) {
            _status.value = _status.value.copy(busy = false, error = e.message)
            throw e
        } finally { _status.value = _status.value.copy(busy = false) }
    }

    private suspend fun <A, T> ask(path: String, s: KSerializer<A>, body: A, out: KSerializer<T>): T {
        sync()
        return call(config.value, path, json.encodeToString(s, body), out, SLOW)
    }
    override suspend fun insights(ask: Scope) = ask("insights", Scope.serializer(), ask, Insights.serializer())
    override suspend fun perfect(ask: PerfectAsk) = ask("perfect", PerfectAsk.serializer(), ask, Perfect.serializer())
    override suspend fun variations(ask: VariationAsk) = ask("variations", VariationAsk.serializer(), ask, RemoteIdeas.serializer())

    private suspend fun <T> call(c: ServerConfig, path: String, body: String?, out: KSerializer<T>, timeout: Int): T = withContext(Dispatchers.IO) {
        val address = c.address ?: throw ServerException("Aucune adresse de serveur.")
        var http: HttpURLConnection? = null
        try {
            http = (URL("${address.url}/api/$path").openConnection() as HttpURLConnection).apply {
                connectTimeout = CONNECT; readTimeout = timeout
                // Une redirection pourrait emmener le code d'accès ailleurs.
                instanceFollowRedirects = false
                setRequestProperty("Authorization", "Bearer ${c.code}")
                if (body != null) {
                    val b = body.encodeToByteArray()
                    requestMethod = "POST"; doOutput = true; setFixedLengthStreamingMode(b.size); setRequestProperty("Content-Type", "application/json")
                    outputStream.use { it.write(b) }
                }
            }
            when (val status = http.responseCode) {
                200 -> json.decodeFromString(out, http.inputStream.use { it.readBytes() }.decodeToString())
                401 -> throw ServerException("Le serveur refuse ce code d'accès.")
                429 -> throw ServerException("Trop d'essais avec un mauvais code. Réessaie dans une minute.")
                404 -> throw ServerException("Le serveur ne connaît pas cette demande. Vérifie l'adresse, ou mets le serveur à jour.")
                in 300..399 -> throw ServerException("L'adresse renvoie ailleurs. Essaie avec HTTPS.")
                else -> throw ServerException("Le serveur a un problème (erreur $status).")
            }
        } catch (e: SocketTimeoutException) { throw ServerException("Le serveur met trop de temps à répondre.") }
        catch (e: SSLException) { throw ServerException("Connexion sécurisée impossible. Vérifie le certificat, ou désactive HTTPS chez toi.") }
        catch (e: SerializationException) { throw ServerException("Réponse incomprise : ce n'est pas un serveur CoffeeAnalyzer, ou sa version est différente.") }
        catch (e: IOException) { throw ServerException("Serveur injoignable.") }
        finally { http?.disconnect() }
    }

    @Serializable private data class Status(val app: String, val api: Int, val brews: Int)
    @Serializable private data class Manifest(val items: Map<String, Long>)
    @Serializable private data class Pushed(val changed: Int)

    private companion object { const val BATCH = 200; const val CONNECT = 5_000; const val QUICK = 10_000; const val SLOW = 120_000 }
}

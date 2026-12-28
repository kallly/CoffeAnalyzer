package io.github.kallly.coffeeanalyzer

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import io.github.kallly.coffeeanalyzer.core.Insights
import io.github.kallly.coffeeanalyzer.core.Perfect
import io.github.kallly.coffeeanalyzer.core.PerfectAsk
import io.github.kallly.coffeeanalyzer.core.RemoteIdeas
import io.github.kallly.coffeeanalyzer.core.Scope
import io.github.kallly.coffeeanalyzer.core.ServerAddress
import io.github.kallly.coffeeanalyzer.core.VariationAsk
import io.github.kallly.coffeeanalyzer.data.CoffeeDatabase
import io.github.kallly.coffeeanalyzer.data.ServerConfig
import io.github.kallly.coffeeanalyzer.data.ServerException
import io.github.kallly.coffeeanalyzer.data.Vault
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.io.File
import java.net.ServerSocket
import kotlin.concurrent.thread

/** Le coffre du téléphone n'existe pas en test : simple inversion, pour vérifier que rien n'est écrit en clair. */
object TestVault : Vault {
    override fun seal(text: String) = text.reversed()
    override fun open(sealed: String) = sealed.reversed()
}

@RunWith(RobolectricTestRunner::class)
class ServerFlowTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val c = AppContainer(context, Room.inMemoryDatabaseBuilder(context, CoffeeDatabase::class.java).allowMainThreadQueries().build(), TestVault)
    private val seen = mutableListOf<Pair<String, String>>()
    private val socket = ServerSocket(0)

    @After fun close() = socket.close()

    /** Petit serveur HTTP : répond selon le chemin et garde ce qu'il reçoit. */
    private fun serve(reply: (String) -> Pair<Int, String>) = thread(isDaemon = true) {
        runCatching {
            while (true) socket.accept().use { s ->
                val input = s.getInputStream().bufferedReader(Charsets.ISO_8859_1) // un caractère = un octet
                val head = generateSequence { input.readLine() }.takeWhile { it.isNotEmpty() }.toList()
                val size = head.firstOrNull { it.startsWith("Content-Length", true) }?.substringAfter(':')?.trim()?.toInt() ?: 0
                val body = CharArray(size).also { var n = 0; while (n < size) n += input.read(it, n, size - n) }.concatToString().toByteArray(Charsets.ISO_8859_1).decodeToString()
                val path = head.first().split(' ')[1].removePrefix("/api/")
                seen += path to body
                val (code, text) = if (head.none { it == "Authorization: Bearer secret-1" }) 401 to "{}" else reply(path)
                s.getOutputStream().write("HTTP/1.1 $code X\r\nContent-Length: ${text.toByteArray().size}\r\nLocation: http://ailleurs.example/\r\nConnection: close\r\n\r\n$text".toByteArray())
            }
        }
    }
    private fun config(code: String = "secret-1") = ServerConfig(ServerAddress("127.0.0.1", socket.localPort, false), code, true)
    private fun error(block: suspend () -> Unit): String = try { runBlocking { block() }; "" } catch (e: ServerException) { e.message!! }
    private fun fill(brews: List<io.github.kallly.coffeeanalyzer.core.Brew> = Fixtures.simulated) = runBlocking {
        Fixtures.machines.forEach { c.repository.save(it) }; c.repository.save(Fixtures.grinder); Fixtures.beans.forEach { c.repository.save(it) }; brews.forEach { c.repository.save(it) }
    }

    @Test fun `seule la difference est envoyee, sans notes, photos ni brouillons`() {
        fill(listOf(Fixtures.sameA.copy(note = "note privée", photos = listOf("a.jpg")), Fixtures.sameB, Fixtures.chemexDraft))
        val known = mutableMapOf<String, Long>("brew/s2" to Long.MAX_VALUE)
        serve { p -> 200 to when (p) { "manifest" -> """{"items":{${known.entries.joinToString(",") { "\"${it.key}\":${it.value}" }}}}"""; "push" -> """{"changed":1}"""; else -> """{"app":"coffeeanalyzer","api":1,"brews":2}""" } }
        c.server.save(config())
        runBlocking { c.server.sync() }
        val sent = seen.single { it.first == "push" }.second
        assertTrue("\"id\":\"s1\"" in sent); assertFalse("\"id\":\"s2\"" in sent); assertFalse(Fixtures.chemexDraft.id + "\"" in sent)
        assertFalse("privée" in sent || "a.jpg" in sent)
        assertEquals(2, c.server.status.value.brews); assertNull(c.server.status.value.error); assertFalse(c.server.status.value.busy)
        // Supprimé après envoi : le serveur l'apprend. Jamais envoyé : on ne lui en parle pas.
        known["brew/s1"] = 1; seen.clear()
        runBlocking { c.repository.deleteBrew("s1"); c.repository.deleteBrew(Fixtures.chemexDraft.id); c.server.sync() }
        val gone = seen.single { it.first == "push" }.second
        assertTrue(Regex("\"id\":\"s1\",\"updatedAt\":\\d+,\"deleted\":true,\"data\":null").containsMatchIn(gone)); assertFalse(Fixtures.chemexDraft.id + "\"" in gone)
    }

    @Test fun `chaque panne a son message, et rien n'est perdu`() {
        fill(listOf(Fixtures.sameA))
        var reply = 200 to "<html>box internet</html>"
        serve { reply }
        assertTrue("code" in error { c.server.test(config("faux")) })
        assertTrue("pas un serveur CoffeeAnalyzer" in error { c.server.test(config()) })
        reply = 302 to ""; assertTrue("HTTPS" in error { c.server.test(config()) })
        reply = 500 to ""; assertTrue("500" in error { c.server.test(config()) })
        c.server.save(config()); socket.close()
        assertEquals("Serveur injoignable.", error { c.server.sync() })
        assertEquals("Serveur injoignable.", c.server.status.value.error); assertFalse(c.server.status.value.busy)
        runBlocking { assertNotNull(c.repository.brew("s1")) }
    }

    @Test fun `le code est chiffre et absent de la sauvegarde`() {
        c.server.save(config())
        val prefs = context.getSharedPreferences("secrets", Context.MODE_PRIVATE)
        assertNotEquals("secret-1", prefs.getString("code", null)); assertFalse(prefs.all.values.any { it == "secret-1" })
        val zip = java.io.ByteArrayOutputStream().also { runBlocking { c.exporter.backup(it) } }
        val data = java.util.zip.ZipInputStream(zip.toByteArray().inputStream()).use { it.nextEntry; it.readBytes().decodeToString() }
        assertFalse("127.0.0.1" in data)
    }

    /** Contre le vrai serveur, si COFFEE_SERVER et COFFEE_CODE sont fournis (CI, ou conteneur local). */
    @Test fun `appli et vrai serveur se comprennent`() {
        val url = System.getenv("COFFEE_SERVER").orEmpty()
        assumeTrue(url.isNotEmpty())
        fill()
        c.server.save(ServerConfig(ServerAddress.parse(url, "", false), System.getenv("COFFEE_CODE"), true))
        val ids = Fixtures.simulated.map { it.id }
        runBlocking {
            c.server.sync()
            assertTrue(c.server.status.value.brews >= ids.size)
            val i = c.server.insights(Scope("m2", ids))
            assertTrue(i.tastes.first { it.taste == "bitterness" }.let { it.valid && it.curves.first().factor == "grind" })
            val ask = PerfectAsk("m2", ids, Fixtures.profile, listOf("fruity", "floral"))
            val p = c.server.perfect(ask)
            assertTrue(p.recipes.isNotEmpty())
            val v = c.server.variations(VariationAsk("m2", ids, 2))
            assertTrue(v.ideas.all { it.changes.size == 2 })
            // Réponses gardées pour les images : `COFFEE_RECORD=1`.
            if (System.getenv("COFFEE_RECORD") != null) File("src/test/resources/server").apply { mkdirs() }.let { d ->
                val json = Json { prettyPrint = true }
                d.resolve("insights.json").writeText(json.encodeToString(Insights.serializer(), i)); d.resolve("perfect.json").writeText(json.encodeToString(Perfect.serializer(), p)); d.resolve("variations.json").writeText(json.encodeToString(RemoteIdeas.serializer(), v))
            }
        }
    }
}

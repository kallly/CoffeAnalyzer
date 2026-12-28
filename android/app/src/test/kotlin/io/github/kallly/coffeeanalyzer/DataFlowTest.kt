package io.github.kallly.coffeeanalyzer

import android.content.Context
import android.content.Intent
import android.database.sqlite.SQLiteDatabase
import android.net.Uri
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import io.github.kallly.coffeeanalyzer.core.BrewForm
import io.github.kallly.coffeeanalyzer.core.Catalog
import io.github.kallly.coffeeanalyzer.core.CsvExport
import io.github.kallly.coffeeanalyzer.data.Backup
import io.github.kallly.coffeeanalyzer.data.AppSettings
import io.github.kallly.coffeeanalyzer.data.CoffeeDatabase
import io.github.kallly.coffeeanalyzer.data.Exporter
import io.github.kallly.coffeeanalyzer.data.Repository
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

/** Fichiers qui entrent et sortent de l'appli, et mise à jour de la base. */
@RunWith(RobolectricTestRunner::class)
class DataFlowTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private fun memory() = Room.inMemoryDatabaseBuilder(context, CoffeeDatabase::class.java).allowMainThreadQueries().build()
    private val c = AppContainer(context, memory())

    /** Un autre téléphone : base vide. */
    private val otherRepo = Repository(memory().dao(), BrewForm(Catalog.default))
    private val other = Exporter(context, Catalog.default, otherRepo, c.settings, c.photos)

    private fun fill() = runBlocking {
        Fixtures.machines.forEach { c.repository.save(it) }; c.repository.save(Fixtures.grinder); Fixtures.beans.forEach { c.repository.save(it) }
        Fixtures.history.forEach { c.repository.save(it) }
        c.photos.file("tasse.jpg").writeText("photo")
    }

    private fun bytes(block: suspend (ByteArrayOutputStream) -> Unit) = ByteArrayOutputStream().also { runBlocking { block(it) } }.toByteArray()
    private fun entries(zip: ByteArray) = ZipInputStream(zip.inputStream()).use { z -> generateSequence { z.nextEntry }.associate { it.name to z.readBytes() } }
    private fun zipOf(vararg e: Pair<String, String>) = bytes { o -> ZipOutputStream(o).use { z -> e.forEach { (n, t) -> z.putNextEntry(ZipEntry(n)); z.write(t.toByteArray()); z.closeEntry() } } }

    @Test fun `une sauvegarde se restaure a l'identique, photo comprise, et sans doublon`() = runBlocking {
        fill()
        val file = bytes { c.exporter.backup(it) }
        c.photos.file("tasse.jpg").delete()
        assertEquals(Fixtures.history.size, other.restore(file.inputStream()))
        assertEquals(c.repository.brews.first(), otherRepo.brews.first())
        assertEquals(c.repository.beans.first().toSet(), otherRepo.beans.first().toSet())
        assertEquals("photo", c.photos.file("tasse.jpg").readText())
        assertEquals(0, other.restore(file.inputStream()))
    }

    @Test fun `restaurer n'ecrase pas un cafe modifie depuis`() = runBlocking {
        fill()
        val file = bytes { c.exporter.backup(it) }
        c.repository.save(Fixtures.sameA.copy(note = "Modifié depuis"))
        c.exporter.restore(file.inputStream())
        assertEquals("Modifié depuis", c.repository.brew("s1")!!.note)
        assertEquals(Fixtures.history.size, c.repository.brews.first().size)
    }

    @Test fun `un fichier etranger ou piege ne change rien`() = runBlocking {
        fill()
        val before = c.repository.brews.first()
        assertTrue(runCatching { c.exporter.restore(zipOf("autre.txt" to "x").inputStream()) }.exceptionOrNull() is IllegalArgumentException)
        val evil = Backup(1, emptyList(), emptyList(), emptyList(), listOf(Fixtures.sameA.copy(id = "evil", updatedAt = 1, photos = listOf("../../secret"))), AppSettings())
        c.exporter.restore(zipOf("data.json" to Json.encodeToString(Backup.serializer(), evil), "photos/../../pirate.jpg" to "x").inputStream())
        assertTrue(c.repository.brew("evil")!!.photos.isEmpty())
        assertFalse(File(context.filesDir.parentFile, "pirate.jpg").exists())
        val unknown = evil.copy(brews = listOf(Fixtures.sameA.copy(id = "u", typeId = "siphon", updatedAt = 1)))
        assertTrue(runCatching { c.exporter.restore(zipOf("data.json" to Json.encodeToString(Backup.serializer(), unknown)).inputStream()) }.isFailure)
        assertNull(c.repository.brew("u"))
        assertEquals(before.size + 1, c.repository.brews.first().size)
    }

    @Test fun `le csv contient chaque cafe termine, pas les brouillons`() {
        fill(); runBlocking { c.repository.save(Fixtures.chemexDraft) }
        val csv = bytes { c.exporter.csv(it, CsvExport.Style.FRENCH) }.decodeToString()
        assertTrue(csv.startsWith("\uFEFF"))
        assertEquals(Fixtures.history.size + 1, csv.trim().lines().size)
    }

    @Test fun `le zip et le partage contiennent texte et photos`() = runBlocking {
        fill()
        val z = entries(bytes { c.exporter.zip(it, listOf(Fixtures.sameA)) })
        assertEquals(setOf("cafes.txt", "photos/cafe-1-2026-12-18-photo-1.jpg"), z.keys)
        val chooser = c.exporter.shareIntent(listOf(Fixtures.sameA), true)
        @Suppress("DEPRECATION") val send = chooser.getParcelableExtra<Intent>(Intent.EXTRA_INTENT)!!
        assertTrue(send.getStringExtra(Intent.EXTRA_TEXT)!!.contains("Blend maison"))
        @Suppress("DEPRECATION") val uri = send.getParcelableArrayListExtra<Uri>(Intent.EXTRA_STREAM)!!.single()
        assertEquals("content", uri.scheme)
        assertTrue(send.flags and Intent.FLAG_GRANT_READ_URI_PERMISSION != 0)
    }

    @Test fun `la mise a jour de la base garde les cafes`() = runBlocking {
        val file = context.getDatabasePath("old.db").apply { parentFile!!.mkdirs() }
        val schema = Json.parseToJsonElement(File("schemas/io.github.kallly.coffeeanalyzer.data.CoffeeDatabase/1.json").readText()).jsonObject.getValue("database").jsonObject
        SQLiteDatabase.openOrCreateDatabase(file, null).use { db ->
            for (e in schema.getValue("entities").jsonArray.map { it.jsonObject }) {
                val table = e.getValue("tableName").jsonPrimitive.content
                (listOf(e) + e["indices"]?.jsonArray.orEmpty().map { it.jsonObject }).forEach { db.execSQL(it.getValue("createSql").jsonPrimitive.content.replace("\${TABLE_NAME}", table)) }
            }
            schema.getValue("setupQueries").jsonArray.forEach { db.execSQL(it.jsonPrimitive.content) }
            db.execSQL("INSERT INTO brew(id, machine_id, type_id, bean_origin, note, photos, started_at, finished_at, updated_at, step, varied_criteria, deleted) VALUES('v1','m','moka','ENTERED','avant','',5,6,7,2,'',0)")
            db.execSQL("INSERT INTO brew_value VALUES('v1','dose','16','ENTERED')")
            db.version = 1
        }
        val room = Room.databaseBuilder(context, CoffeeDatabase::class.java, "old.db").allowMainThreadQueries().build()
        val b = Repository(room.dao(), BrewForm(Catalog.default)).brews.first().single()
        assertEquals("avant", b.note); assertEquals("16", b.text("dose")); assertNull(b.zone); assertNull(b.tastedAt)
        room.close()
    }
}

package io.github.kallly.coffeeanalyzer.data

import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.net.Uri
import io.github.kallly.coffeeanalyzer.core.Bean
import io.github.kallly.coffeeanalyzer.core.Brew
import io.github.kallly.coffeeanalyzer.core.Catalog
import io.github.kallly.coffeeanalyzer.core.CsvExport
import io.github.kallly.coffeeanalyzer.core.Format
import io.github.kallly.coffeeanalyzer.core.Grinder
import io.github.kallly.coffeeanalyzer.core.Library
import io.github.kallly.coffeeanalyzer.core.Machine
import io.github.kallly.coffeeanalyzer.core.TextExport
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.File
import java.io.InputStream
import java.io.OutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

@Serializable
data class Backup(
    val version: Int = 1,
    val machines: List<Machine>,
    val grinders: List<Grinder>,
    val beans: List<Bean>,
    val brews: List<Brew>,
    val settings: AppSettings,
)

class Exporter(private val context: Context, private val catalog: Catalog, private val repo: Repository, private val settings: SettingsStore, private val photos: PhotoStore) {
    private val json = Json { ignoreUnknownKeys = true; prettyPrint = true }

    suspend fun library(): Library {
        val s = settings.flow.first()
        return Library(catalog, repo.machines.first(), repo.grinders.first(), repo.beans.first(), Format(catalog, s.grindTerms.ifEmpty { catalog.grindTerms }))
    }

    suspend fun csv(out: OutputStream, style: CsvExport.Style) = withContext(Dispatchers.IO) {
        val done = repo.brews.first().filterNot { it.isDraft }
        out.use { it.write(CsvExport(library()).export(done, style).toByteArray()) }
    }

    suspend fun text(brews: List<Brew>): String = withContext(Dispatchers.IO) { TextExport(library()).brews(brews) }

    /** Texte + photos vers une autre appli. Les photos passent par une copie temporaire, lisible par la seule appli choisie. */
    suspend fun shareIntent(brews: List<Brew>, withPhotos: Boolean): Intent = withContext(Dispatchers.IO) {
        val text = text(brews)
        val uris = if (withPhotos) photoFiles(brews).map { (name, file) -> photos.uri(File(shareDir(), name).also { file.copyTo(it, true) }) } else emptyList()
        val send = Intent(if (uris.isEmpty()) Intent.ACTION_SEND else Intent.ACTION_SEND_MULTIPLE).apply {
            type = if (uris.isEmpty()) "text/plain" else "image/jpeg"
            putExtra(Intent.EXTRA_TEXT, text)
            putExtra(Intent.EXTRA_SUBJECT, if (brews.size == 1) "Mon café" else "${brews.size} cafés")
            if (uris.isNotEmpty()) {
                putParcelableArrayListExtra(Intent.EXTRA_STREAM, ArrayList(uris))
                clipData = ClipData.newRawUri(null, uris.first()).also { c -> uris.drop(1).forEach { c.addItem(ClipData.Item(it)) } }
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
        }
        Intent.createChooser(send, null).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }

    /** Texte + photos dans un ZIP à télécharger. */
    suspend fun zip(out: OutputStream, brews: List<Brew>) = withContext(Dispatchers.IO) {
        ZipOutputStream(out.buffered()).use { z ->
            z.put("cafes.txt", text(brews).byteInputStream())
            photoFiles(brews).forEach { (name, file) -> z.put("photos/$name", file.inputStream()) }
        }
    }

    /** Noms parlants : date du café + numéro. */
    private fun photoFiles(brews: List<Brew>): List<Pair<String, File>> = brews.sortedBy { it.startedAt }.flatMapIndexed { n, b ->
        b.photos.map(photos::file).filter(File::exists).mapIndexed { i, f -> "cafe-${n + 1}-${b.localTime.toLocalDate()}-photo-${i + 1}.jpg" to f }
    }

    /** Les copies d'un ancien envoi sont effacées ; celles du jour restent, l'autre appli les lit peut-être encore. */
    private fun shareDir() = File(context.cacheDir, "share").apply {
        mkdirs()
        listFiles()?.filter { it.lastModified() < System.currentTimeMillis() - 86_400_000 }?.forEach { it.delete() }
    }

    suspend fun backup(out: OutputStream) = withContext(Dispatchers.IO) {
        val data = Backup(1, repo.machines.first(), repo.grinders.first(), repo.beans.first(), repo.brews.first(), settings.flow.first())
        ZipOutputStream(out.buffered()).use { z ->
            z.put(DATA, json.encodeToString(Backup.serializer(), data).byteInputStream())
            (data.brews.flatMap { it.photos } + data.beans.mapNotNull { it.photo }).distinct().map(photos::file).filter(File::exists)
                .forEach { z.put("photos/${it.name}", it.inputStream()) }
        }
    }

    /**
     * Fusionne une sauvegarde : ajoute ce qui manque, remplace ce qui est plus ancien, n'efface jamais rien.
     * Renvoie le nombre de cafés ajoutés ou mis à jour. Échoue sans rien changer si le fichier n'est pas une sauvegarde.
     */
    suspend fun restore(input: InputStream): Int = withContext(Dispatchers.IO) {
        var data: Backup? = null
        val temp = File(context.cacheDir, "restore").apply { deleteRecursively(); mkdirs() }
        try {
            ZipInputStream(input.buffered()).use { z ->
                generateSequence { z.nextEntry }.forEach { e ->
                    when {
                        e.name == DATA -> data = json.decodeFromString(Backup.serializer(), z.readBytes().decodeToString())
                        // Nom strict : un ZIP piégé ne peut pas écrire ailleurs.
                        PHOTO.matches(e.name) -> File(temp, e.name.removePrefix("photos/")).outputStream().use { z.copyTo(it) }
                    }
                }
            }
            val b = requireNotNull(data) { "Ce fichier n'est pas une sauvegarde CoffeeAnalyzer." }.safe()
            val changed = repo.merge(b)
            temp.listFiles()?.forEach { f -> photos.file(f.name).let { if (!it.exists()) f.copyTo(it) } }
            settings.update { now -> if (now.onboarded) now else b.settings.copy(onboarded = true) }
            changed
        } finally { temp.deleteRecursively() }
    }

    /** Vérifie avant d'écrire : types de cafetières connus, et noms de photos qui ne sortent pas du dossier. */
    private fun Backup.safe(): Backup {
        val known = catalog.machineTypes.map { it.id }.toSet()
        require(machines.all { it.typeId in known } && brews.all { it.typeId in known }) { "Cette sauvegarde vient d'une version plus récente. Mets l'appli à jour." }
        return copy(
            brews = brews.map { b -> b.copy(photos = b.photos.filter { PHOTO.matches("photos/$it") }) },
            beans = beans.map { b -> b.copy(photo = b.photo?.takeIf { PHOTO.matches("photos/$it") }) },
        )
    }

    private fun ZipOutputStream.put(name: String, from: InputStream) { putNextEntry(ZipEntry(name)); from.use { it.copyTo(this) }; closeEntry() }

    companion object {
        private const val DATA = "data.json"
        private val PHOTO = Regex("photos/[A-Za-z0-9-]+\\.jpg")
        fun open(context: Context, uri: Uri): OutputStream = requireNotNull(context.contentResolver.openOutputStream(uri, "wt"))
    }
}

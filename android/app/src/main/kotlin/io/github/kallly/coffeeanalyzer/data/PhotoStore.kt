package io.github.kallly.coffeeanalyzer.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.net.Uri
import androidx.core.content.FileProvider
import androidx.exifinterface.media.ExifInterface
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID
import kotlin.math.max

/** Photos privées de l'appli. Réencodées : taille réduite, et aucune donnée EXIF (donc pas de position GPS). */
class PhotoStore(private val context: Context) {
    private val dir = File(context.filesDir, "photos").apply { mkdirs() }

    fun file(name: String) = File(dir, name)

    fun uri(file: File): Uri = FileProvider.getUriForFile(context, "${context.packageName}.files", file)

    /** Fichier temporaire où l'appareil photo écrit. */
    fun newCapture() = File(dir, "capture-${UUID.randomUUID()}.tmp")

    /** Renvoie le nom du fichier enregistré, ou null si l'image est illisible. */
    suspend fun import(source: Uri): String? = withContext(Dispatchers.IO) {
        runCatching {
            val resolver = context.contentResolver
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            resolver.openInputStream(source)?.use { BitmapFactory.decodeStream(it, null, bounds) }
            val longest = max(bounds.outWidth, bounds.outHeight)
            if (longest <= 0) return@runCatching null
            var sample = 1
            while (longest / (sample * 2) >= MAX_SIDE) sample *= 2
            val decoded = resolver.openInputStream(source)?.use {
                BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = sample })
            } ?: return@runCatching null
            val rotation = resolver.openInputStream(source)?.use { ExifInterface(it).rotationDegrees } ?: 0
            val scale = (MAX_SIDE.toFloat() / max(decoded.width, decoded.height)).coerceAtMost(1f)
            val matrix = Matrix().apply { postScale(scale, scale); postRotate(rotation.toFloat()) }
            val out = Bitmap.createBitmap(decoded, 0, 0, decoded.width, decoded.height, matrix, true)
            val name = "${UUID.randomUUID()}.jpg"
            file(name).outputStream().use { out.compress(Bitmap.CompressFormat.JPEG, 86, it) }
            name
        }.getOrNull()
    }

    fun delete(name: String) { file(name).delete() }

    private companion object { const val MAX_SIDE = 1600 }
}

package org.opendiario.app.media

import android.content.ContentResolver
import android.content.Context
import android.net.Uri
import java.io.File
import java.util.UUID

object MediaFiles {
    fun mediaDir(context: Context): File =
        File(context.filesDir, "media").apply { mkdirs() }

    /** Copia um URI concedido pelo seletor de fotos para o armazenamento interno. */
    fun copyUriToInternal(context: Context, uri: Uri, extension: String): File? {
        val resolver: ContentResolver = context.contentResolver
        val safeExt = extension.lowercase().filter { it.isLetterOrDigit() }.ifBlank { "bin" }
        val target = File(mediaDir(context), "${UUID.randomUUID()}.$safeExt")
        return runCatching {
            resolver.openInputStream(uri)?.use { input ->
                target.outputStream().use { output -> input.copyTo(output) }
            } ?: return null
            target
        }.getOrNull()
    }

    fun newAudioFile(context: Context): File =
        File(mediaDir(context), "audio_${UUID.randomUUID()}.m4a")

    fun extensionOf(mimeType: String?): String = when (mimeType?.lowercase()) {
        "image/jpeg" -> "jpg"
        "image/png" -> "png"
        "image/webp" -> "webp"
        "video/mp4" -> "mp4"
        "audio/mp4", "audio/mpeg", "audio/aac" -> "m4a"
        else -> "bin"
    }
}

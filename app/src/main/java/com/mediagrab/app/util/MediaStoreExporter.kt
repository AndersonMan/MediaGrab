package com.mediagrab.app.util

import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.documentfile.provider.DocumentFile
import java.io.File

/**
 * Copie le fichier téléchargé (dossier privé de l'app) vers une destination
 * visible par l'utilisateur :
 *  - un dossier choisi via SAF (outputTreeUri), si défini ;
 *  - sinon les dossiers publics Musique/MediaGrab ou Films/MediaGrab.
 */
object MediaStoreExporter {

    fun export(
        context: Context,
        source: File,
        isAudio: Boolean,
        outputTreeUri: String? = null
    ): String? {
        if (!source.exists()) return null
        return runCatching {
            if (!outputTreeUri.isNullOrBlank()) {
                exportToTree(context, source, Uri.parse(outputTreeUri), isAudio)
            } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                exportViaMediaStore(context, source, isAudio)
            } else {
                exportLegacy(source, isAudio)
            }
        }.getOrNull()
    }

    private fun exportToTree(context: Context, source: File, tree: Uri, isAudio: Boolean): String {
        val dir = DocumentFile.fromTreeUri(context, tree)
            ?: error("Dossier de sortie invalide")
        val mime = if (isAudio) "audio/*" else "video/*"
        dir.findFile(source.name)?.delete()
        val doc = dir.createFile(mime, source.name)
            ?: error("Impossible de créer le fichier dans le dossier choisi")
        context.contentResolver.openOutputStream(doc.uri).use { out ->
            source.inputStream().use { input -> input.copyTo(out!!) }
        }
        return doc.uri.toString()
    }

    private fun exportViaMediaStore(context: Context, source: File, isAudio: Boolean): String {
        val resolver = context.contentResolver
        val collection = if (isAudio)
            MediaStore.Audio.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
        else
            MediaStore.Video.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)

        val relativeDir = if (isAudio) Environment.DIRECTORY_MUSIC else Environment.DIRECTORY_MOVIES

        val values = ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, source.name)
            put(MediaStore.MediaColumns.RELATIVE_PATH, "$relativeDir/MediaGrab")
            put(MediaStore.MediaColumns.IS_PENDING, 1)
        }

        val uri = resolver.insert(collection, values)
            ?: error("Impossible de créer l'entrée MediaStore")

        resolver.openOutputStream(uri).use { out ->
            source.inputStream().use { input -> input.copyTo(out!!) }
        }

        values.clear()
        values.put(MediaStore.MediaColumns.IS_PENDING, 0)
        resolver.update(uri, values, null, null)
        return uri.toString()
    }

    private fun exportLegacy(source: File, isAudio: Boolean): String {
        val publicDir = Environment.getExternalStoragePublicDirectory(
            if (isAudio) Environment.DIRECTORY_MUSIC else Environment.DIRECTORY_MOVIES
        )
        val dir = File(publicDir, "MediaGrab").apply { mkdirs() }
        val dest = File(dir, source.name)
        source.copyTo(dest, overwrite = true)
        return dest.absolutePath
    }
}

package com.mediagrab.app.download

import com.mediagrab.app.data.MediaFormat
import com.mediagrab.app.data.MediaInfo
import com.yausername.youtubedl_android.YoutubeDL
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Resout l'URL d'une page/d'un media en metadonnees exploitables grace a yt-dlp.
 * Fonctionne pour 1000+ sites supportes par yt-dlp.
 */
object MediaResolver {

    suspend fun resolve(url: String): Result<MediaInfo> = withContext(Dispatchers.IO) {
        runCatching {
            val info = YoutubeDL.getInstance().getInfo(url)

            val formats = info.formats
                ?.mapNotNull { f ->
                    val id = f.formatId ?: return@mapNotNull null
                    val hasVideo = f.vcodec != null && f.vcodec != "none"
                    val hasAudio = f.acodec != null && f.acodec != "none"
                    val audioOnly = hasAudio && !hasVideo
                    val height = f.height            // 0 si inconnu
                    val label = buildString {
                        when {
                            hasVideo && height > 0 -> append("${height}p")
                            audioOnly -> append("audio")
                            else -> append(id)
                        }
                        f.ext?.let { append(" ($it)") }
                    }
                    MediaFormat(
                        formatId = id,
                        ext = f.ext ?: "",
                        label = label,
                        isAudioOnly = audioOnly,
                        filesizeBytes = f.fileSize.takeIf { it > 0 }
                    )
                }
                ?.distinctBy { it.label }
                ?: emptyList()

            val duration = info.duration.toLong()

            MediaInfo(
                sourceUrl = url,
                title = info.title ?: "media",
                uploader = info.uploader,
                durationSeconds = duration.takeIf { it > 0 },
                thumbnailUrl = info.thumbnail,
                formats = formats
            )
        }
    }
}

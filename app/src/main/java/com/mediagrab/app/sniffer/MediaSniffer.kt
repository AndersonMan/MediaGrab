package com.mediagrab.app.sniffer

import android.webkit.WebResourceRequest

/**
 * Detecte les URLs de media interceptees pendant la navigation dans le WebView.
 * Repere les liens directs (mp4/mp3...) et les flux adaptatifs (HLS .m3u8 / DASH .mpd).
 */
class MediaSniffer(
    private val onDetected: (DetectedMedia) -> Unit
) {

    data class DetectedMedia(
        val url: String,
        val kindLabel: String
    )

    private val seen = mutableSetOf<String>()

    private val patterns = listOf(
        ".m3u8" to "Flux HLS",
        ".mpd" to "Flux DASH",
        ".mp4" to "Video MP4",
        ".webm" to "Video WebM",
        ".mkv" to "Video MKV",
        ".mov" to "Video MOV",
        ".mp3" to "Audio MP3",
        ".m4a" to "Audio M4A",
        ".aac" to "Audio AAC",
        ".ogg" to "Audio OGG",
        ".flac" to "Audio FLAC",
        ".wav" to "Audio WAV"
    )

    /** A appeler depuis WebViewClient.shouldInterceptRequest. */
    fun inspect(request: WebResourceRequest?) {
        val url = request?.url?.toString() ?: return
        val lower = url.lowercase()
        val match = patterns.firstOrNull { (ext, _) ->
            lower.contains(ext) || lower.contains("${ext.removePrefix(".")}?")
        } ?: return

        if (seen.add(url)) {
            onDetected(DetectedMedia(url, match.second))
        }
    }

    fun reset() = seen.clear()
}

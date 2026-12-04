package com.mediagrab.app.data

import kotlinx.serialization.Serializable

/** Type de sortie demande par l'utilisateur. */
enum class DownloadKind { VIDEO, AUDIO }

/** Etat d'un element dans la file / l'historique. */
enum class DownloadStatus { QUEUED, RUNNING, COMPLETED, FAILED, CANCELED }

/**
 * Un format disponible pour un media (resolution video ou debit audio),
 * tel que renvoye par yt-dlp.
 */
@Serializable
data class MediaFormat(
    val formatId: String,
    val ext: String,
    val label: String,       // ex: "1080p (mp4)" ou "audio 128k (m4a)"
    val isAudioOnly: Boolean,
    val filesizeBytes: Long? = null
)

/**
 * Metadonnees d'un media resolu avant telechargement.
 */
@Serializable
data class MediaInfo(
    val sourceUrl: String,
    val title: String,
    val uploader: String? = null,
    val durationSeconds: Long? = null,
    val thumbnailUrl: String? = null,
    val formats: List<MediaFormat> = emptyList()
)

/**
 * Un element de telechargement persistable (file d'attente + historique).
 */
@Serializable
data class DownloadItem(
    val id: String,
    val sourceUrl: String,
    val title: String,
    val kind: DownloadKind,
    val formatId: String? = null,     // null = meilleur format auto
    val outputFormat: String,         // mp4, mp3, m4a, webm...
    val thumbnailUrl: String? = null,
    var status: DownloadStatus = DownloadStatus.QUEUED,
    var progress: Float = 0f,         // 0..100
    var etaSeconds: Long = -1,
    var speedLabel: String = "",
    var filePath: String? = null,
    var errorMessage: String? = null,
    val createdAt: Long = System.currentTimeMillis()
)

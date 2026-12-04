package com.mediagrab.app.download

import android.app.Notification
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import com.mediagrab.app.MainActivity
import com.mediagrab.app.MediaGrabApp
import com.mediagrab.app.R
import com.mediagrab.app.data.DownloadItem
import com.mediagrab.app.data.DownloadKind
import com.mediagrab.app.data.DownloadRepository
import com.mediagrab.app.data.DownloadStatus
import com.mediagrab.app.data.SettingsRepository
import com.mediagrab.app.util.MediaStoreExporter
import com.yausername.youtubedl_android.YoutubeDL
import com.yausername.youtubedl_android.YoutubeDLRequest
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.io.File

/**
 * Service en premier plan qui traite la file d'attente un element a la fois.
 * Chaque telechargement s'appuie sur yt-dlp (progression temps reel) puis
 * exporte le fichier fini vers un dossier public.
 */
class DownloadService : Service() {

    companion object {
        const val ACTION_ENQUEUE = "enqueue"
        const val ACTION_CANCEL = "cancel"
        const val EXTRA_ITEM_ID = "item_id"
        private const val FG_NOTIF_ID = 1001

        fun enqueue(context: Context, itemId: String) {
            val intent = Intent(context, DownloadService::class.java).apply {
                action = ACTION_ENQUEUE
                putExtra(EXTRA_ITEM_ID, itemId)
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O)
                context.startForegroundService(intent)
            else
                context.startService(intent)
        }

        fun cancel(context: Context, itemId: String) {
            context.startService(Intent(context, DownloadService::class.java).apply {
                action = ACTION_CANCEL
                putExtra(EXTRA_ITEM_ID, itemId)
            })
        }
    }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val queueMutex = Mutex()
    @Volatile private var working = false

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_CANCEL -> intent.getStringExtra(EXTRA_ITEM_ID)?.let { id ->
                runCatching { YoutubeDL.getInstance().destroyProcessById(id) }
                DownloadRepository.update(id) { it.copy(status = DownloadStatus.CANCELED) }
            }
            else -> {
                startForeground(FG_NOTIF_ID, buildNotification("MediaGrab", "Preparation...", 0, true))
                scope.launch { drainQueue() }
            }
        }
        return START_STICKY
    }

    private suspend fun drainQueue() {
        queueMutex.withLock {
            if (working) return
            working = true
        }
        try {
            while (true) {
                val item = DownloadRepository.nextQueued() ?: break
                waitUntilEngineReady()
                processItem(item)
            }
        } finally {
            working = false
            stopForeground(STOP_FOREGROUND_REMOVE)
            stopSelf()
        }
    }

    private suspend fun waitUntilEngineReady() {
        var tries = 0
        while (!MediaGrabApp.ytdlReady && tries < 60) {
            kotlinx.coroutines.delay(500)
            tries++
        }
    }

    private fun processItem(item: DownloadItem) {
        val settings = SettingsRepository.current

        if (settings.wifiOnly && !isUnmeteredNetwork()) {
            DownloadRepository.update(item.id) {
                it.copy(
                    status = DownloadStatus.FAILED,
                    errorMessage = "Wi-Fi requis (voir Réglages)"
                )
            }
            return
        }

        DownloadRepository.update(item.id) {
            it.copy(status = DownloadStatus.RUNNING, progress = 0f)
        }

        val outDir = File(getExternalFilesDir(null), "Download").apply { mkdirs() }
        val base = sanitize(item.title).take(80) + "-" + item.id.take(6)
        val request = buildRequest(item, outDir, base, settings)

        val result = runCatching {
            YoutubeDL.getInstance().execute(request, item.id) { progress, eta, line ->
                DownloadRepository.update(item.id) {
                    it.copy(
                        progress = progress.coerceIn(0f, 100f),
                        etaSeconds = eta,
                        speedLabel = extractSpeed(line)
                    )
                }
                updateNotification(item.title, progress)
            }
        }

        result.fold(
            onSuccess = {
                val produced = outDir.listFiles { f -> f.name.startsWith(base) }
                    ?.maxByOrNull { it.length() }
                val exported = produced?.let {
                    MediaStoreExporter.export(
                        this, it, item.kind == DownloadKind.AUDIO, settings.outputTreeUri
                    )
                }
                DownloadRepository.update(item.id) {
                    it.copy(
                        status = DownloadStatus.COMPLETED,
                        progress = 100f,
                        filePath = exported ?: produced?.absolutePath
                    )
                }
            },
            onFailure = { err ->
                val current = DownloadRepository.get(item.id)
                if (current?.status != DownloadStatus.CANCELED) {
                    DownloadRepository.update(item.id) {
                        it.copy(status = DownloadStatus.FAILED, errorMessage = err.message)
                    }
                }
            }
        )
    }

    private fun buildRequest(
        item: DownloadItem,
        outDir: File,
        base: String,
        settings: com.mediagrab.app.data.AppSettings
    ): YoutubeDLRequest {
        return YoutubeDLRequest(item.sourceUrl).apply {
            addOption("-o", "${outDir.absolutePath}/$base.%(ext)s")
            addOption("--no-playlist")
            addOption("--no-mtime")
            addOption("--restrict-filenames")

            if (settings.resumeDownloads) addOption("--continue")

            // Téléchargement segmenté multi-thread via aria2c (plus rapide).
            if (settings.useAria2c) {
                addOption("--external-downloader", "aria2c")
                addOption("--external-downloader-args", "aria2c:-x16 -s16 -k1M")
            }

            // Sous-titres (vidéo uniquement).
            if (settings.downloadSubtitles && item.kind == DownloadKind.VIDEO) {
                addOption("--write-subs")
                addOption("--write-auto-subs")
                addOption("--sub-langs", settings.subtitleLangs)
                addOption("--embed-subs")
            }

            if (item.kind == DownloadKind.AUDIO) {
                addOption("-x")
                addOption("--audio-format", item.outputFormat)   // mp3, m4a, opus...
                addOption("--audio-quality", "0")
                if (item.formatId != null) addOption("-f", item.formatId)
            } else {
                val fmt = item.formatId?.let { "$it+bestaudio/$it" } ?: "bv*+ba/b"
                addOption("-f", fmt)
                addOption("--merge-output-format", item.outputFormat) // mp4 par defaut
            }
        }
    }

    // --- Notifications ---

    private fun updateNotification(title: String, progress: Float) {
        val notif = buildNotification(
            title,
            if (progress < 0) "Telechargement..." else "${progress.toInt()}%",
            progress.toInt(),
            progress < 0
        )
        startForeground(FG_NOTIF_ID, notif)
    }

    private fun buildNotification(
        title: String,
        text: String,
        progress: Int,
        indeterminate: Boolean
    ): Notification {
        val tapIntent = PendingIntent.getActivity(
            this, 0, Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        return NotificationCompat.Builder(this, MediaGrabApp.DOWNLOAD_CHANNEL_ID)
            .setContentTitle(title)
            .setContentText(text)
            .setSmallIcon(android.R.drawable.stat_sys_download)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setContentIntent(tapIntent)
            .setProgress(100, progress.coerceIn(0, 100), indeterminate)
            .build()
    }

    private fun isUnmeteredNetwork(): Boolean {
        val cm = getSystemService(ConnectivityManager::class.java) ?: return true
        val caps = cm.getNetworkCapabilities(cm.activeNetwork) ?: return false
        return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_METERED)
    }

    private fun sanitize(name: String): String =
        name.replace(Regex("[^a-zA-Z0-9-_ ]"), "_").trim()

    private fun extractSpeed(line: String): String {
        val match = Regex("at\\s+([0-9.]+\\s?[KMG]iB/s)").find(line)
        return match?.groupValues?.get(1) ?: ""
    }

    override fun onDestroy() {
        super.onDestroy()
        scope.cancel()
    }
}

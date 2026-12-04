package com.mediagrab.app

import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import android.os.Build
import com.mediagrab.app.data.DownloadRepository
import com.mediagrab.app.data.SettingsRepository
import com.yausername.aria2c.Aria2c
import com.yausername.ffmpeg.FFmpeg
import com.yausername.youtubedl_android.YoutubeDL
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class MediaGrabApp : Application() {

    companion object {
        const val DOWNLOAD_CHANNEL_ID = "download_progress"
        @Volatile var ytdlReady = false
            private set
    }

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onCreate() {
        super.onCreate()
        DownloadRepository.init(this)
        SettingsRepository.init(this)
        createNotificationChannel()

        // Initialisation du moteur yt-dlp + ffmpeg (I/O, donc hors du thread principal).
        appScope.launch {
            runCatching {
                YoutubeDL.getInstance().init(this@MediaGrabApp)
                FFmpeg.getInstance().init(this@MediaGrabApp)
                Aria2c.getInstance().init(this@MediaGrabApp)
                ytdlReady = true
            }
        }
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                DOWNLOAD_CHANNEL_ID,
                getString(R.string.channel_download_name),
                NotificationManager.IMPORTANCE_LOW
            ).apply { description = getString(R.string.channel_download_desc) }
            getSystemService(NotificationManager::class.java)
                .createNotificationChannel(channel)
        }
    }
}

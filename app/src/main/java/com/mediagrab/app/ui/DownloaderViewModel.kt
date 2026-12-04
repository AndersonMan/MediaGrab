package com.mediagrab.app.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.mediagrab.app.data.DownloadItem
import com.mediagrab.app.data.DownloadKind
import com.mediagrab.app.data.DownloadRepository
import com.mediagrab.app.data.AppSettings
import com.mediagrab.app.data.MediaInfo
import com.mediagrab.app.data.SettingsRepository
import com.mediagrab.app.download.DownloadService
import com.mediagrab.app.download.MediaResolver
import com.yausername.youtubedl_android.YoutubeDL
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.util.UUID

sealed interface ResolveState {
    data object Idle : ResolveState
    data object Loading : ResolveState
    data class Success(val info: MediaInfo) : ResolveState
    data class Error(val message: String) : ResolveState
}

class DownloaderViewModel(app: Application) : AndroidViewModel(app) {

    val items: StateFlow<List<DownloadItem>> = DownloadRepository.items
    val settings: StateFlow<AppSettings> = SettingsRepository.settings

    private val _updateMessage = MutableStateFlow<String?>(null)
    val updateMessage: StateFlow<String?> = _updateMessage.asStateFlow()

    fun updateSettings(transform: (AppSettings) -> AppSettings) =
        SettingsRepository.update(transform)

    /** Met à jour le binaire yt-dlp pour suivre les changements des sites. */
    fun updateYtDlp() {
        _updateMessage.value = "Mise à jour en cours…"
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    YoutubeDL.getInstance().updateYoutubeDL(getApplication<android.app.Application>())
                }
            }
            _updateMessage.value = result.fold(
                onSuccess = { "yt-dlp est à jour ✓" },
                onFailure = { "Échec de la mise à jour : ${it.message}" }
            )
        }
    }

    fun clearUpdateMessage() { _updateMessage.value = null }

    private val _resolveState = MutableStateFlow<ResolveState>(ResolveState.Idle)
    val resolveState: StateFlow<ResolveState> = _resolveState.asStateFlow()

    fun resolve(url: String) {
        val clean = url.trim()
        if (clean.isEmpty()) return
        _resolveState.value = ResolveState.Loading
        viewModelScope.launch {
            MediaResolver.resolve(clean).fold(
                onSuccess = { _resolveState.value = ResolveState.Success(it) },
                onFailure = {
                    _resolveState.value = ResolveState.Error(
                        it.message ?: "Media introuvable ou site non supporte"
                    )
                }
            )
        }
    }

    fun clearResolve() { _resolveState.value = ResolveState.Idle }

    /** Telechargement rapide sans resolution prealable (ex: lien direct du sniffer). */
    fun quickDownload(url: String, kind: DownloadKind, title: String = "media") {
        val s = SettingsRepository.current
        enqueue(
            DownloadItem(
                id = UUID.randomUUID().toString(),
                sourceUrl = url,
                title = title,
                kind = kind,
                formatId = null,
                outputFormat = if (kind == DownloadKind.AUDIO) s.defaultAudioFormat
                    else s.defaultVideoFormat
            )
        )
    }

    fun download(
        info: MediaInfo,
        kind: DownloadKind,
        formatId: String?,
        outputFormat: String
    ) {
        enqueue(
            DownloadItem(
                id = UUID.randomUUID().toString(),
                sourceUrl = info.sourceUrl,
                title = info.title,
                kind = kind,
                formatId = formatId,
                outputFormat = outputFormat,
                thumbnailUrl = info.thumbnailUrl
            )
        )
        clearResolve()
    }

    private fun enqueue(item: DownloadItem) {
        DownloadRepository.add(item)
        DownloadService.enqueue(getApplication<android.app.Application>(), item.id)
    }

    fun cancel(id: String) = DownloadService.cancel(getApplication<android.app.Application>(), id)
    fun remove(id: String) = DownloadRepository.remove(id)
    fun clearFinished() = DownloadRepository.clearFinished()
}

package com.mediagrab.app.data

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.json.Json
import java.io.File

/**
 * Source de verite unique pour la file d'attente et l'historique.
 * Expose un StateFlow observe par l'UI et persiste en JSON sur disque.
 *
 * Singleton volontairement simple (pas de base Room) pour rester lisible
 * et sans generation de code pour un debutant.
 */
object DownloadRepository {

    private val json = Json { ignoreUnknownKeys = true; prettyPrint = true }

    private val _items = MutableStateFlow<List<DownloadItem>>(emptyList())
    val items: StateFlow<List<DownloadItem>> = _items.asStateFlow()

    private lateinit var storeFile: File
    private var initialized = false

    @Synchronized
    fun init(context: Context) {
        if (initialized) return
        storeFile = File(context.filesDir, "downloads.json")
        if (storeFile.exists()) {
            runCatching {
                _items.value = json.decodeFromString(storeFile.readText())
            }
        }
        initialized = true
    }

    fun add(item: DownloadItem) {
        _items.value = listOf(item) + _items.value
        persist()
    }

    fun update(id: String, transform: (DownloadItem) -> DownloadItem) {
        _items.value = _items.value.map { if (it.id == id) transform(it) else it }
        persist()
    }

    fun get(id: String): DownloadItem? = _items.value.firstOrNull { it.id == id }

    fun nextQueued(): DownloadItem? =
        _items.value.lastOrNull { it.status == DownloadStatus.QUEUED }

    fun remove(id: String) {
        _items.value = _items.value.filterNot { it.id == id }
        persist()
    }

    fun clearFinished() {
        _items.value = _items.value.filterNot {
            it.status == DownloadStatus.COMPLETED ||
                it.status == DownloadStatus.FAILED ||
                it.status == DownloadStatus.CANCELED
        }
        persist()
    }

    private fun persist() {
        if (!initialized) return
        runCatching { storeFile.writeText(json.encodeToString(_items.value)) }
    }
}

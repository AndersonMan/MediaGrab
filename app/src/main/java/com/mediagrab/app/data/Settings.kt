package com.mediagrab.app.data

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

enum class ThemeMode { SYSTEM, LIGHT, DARK }

/** Préférences de l'application, persistées en JSON. */
@Serializable
data class AppSettings(
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val useAria2c: Boolean = true,          // téléchargement segmenté multi-thread
    val wifiOnly: Boolean = false,          // bloquer les téléchargements en données mobiles
    val resumeDownloads: Boolean = true,    // --continue
    val downloadSubtitles: Boolean = false, // --write-subs
    val subtitleLangs: String = "en",
    val defaultAudioFormat: String = "mp3",
    val defaultVideoFormat: String = "mp4",
    val outputTreeUri: String? = null       // dossier choisi via SAF (sinon MediaStore)
)

/** Source de vérité unique pour les réglages (StateFlow + SharedPreferences). */
object SettingsRepository {

    private const val PREFS = "mediagrab_settings"
    private const val KEY = "settings_json"

    private val json = Json { ignoreUnknownKeys = true }

    private val _settings = MutableStateFlow(AppSettings())
    val settings: StateFlow<AppSettings> = _settings.asStateFlow()

    private var prefs: android.content.SharedPreferences? = null

    fun init(context: Context) {
        if (prefs != null) return
        prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        prefs?.getString(KEY, null)?.let { raw ->
            runCatching { _settings.value = json.decodeFromString(raw) }
        }
    }

    val current: AppSettings get() = _settings.value

    fun update(transform: (AppSettings) -> AppSettings) {
        val updated = transform(_settings.value)
        _settings.value = updated
        runCatching {
            prefs?.edit()?.putString(KEY, json.encodeToString(updated))?.apply()
        }
    }
}

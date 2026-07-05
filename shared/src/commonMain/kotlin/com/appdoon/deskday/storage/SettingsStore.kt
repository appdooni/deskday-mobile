package com.appdoon.deskday.storage

import com.appdoon.deskday.core.AppSettings
import com.appdoon.deskday.platform.FileStore
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.serialization.json.Json

/**
 * Persists [AppSettings] as a single JSON file in the app's private data
 * directory, mirroring the macOS `settings.json`. Human-readable, and every
 * field decodes with a default so old files survive upgrades.
 */
class SettingsStore(private val files: FileStore, dataDirPath: String) {

    private val path = "$dataDirPath/settings.json"
    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
        prettyPrint = true
    }

    private val _settings = MutableStateFlow(load())
    val settings: StateFlow<AppSettings> = _settings

    val current: AppSettings get() = _settings.value

    private fun load(): AppSettings = try {
        files.readText(path)?.let { json.decodeFromString(AppSettings.serializer(), it) }
            ?: AppSettings()
    } catch (_: Exception) {
        AppSettings()
    }

    fun save(settings: AppSettings) {
        _settings.value = settings
        files.writeText(path, json.encodeToString(AppSettings.serializer(), settings))
    }

    fun update(transform: (AppSettings) -> AppSettings) {
        save(transform(_settings.value))
    }
}

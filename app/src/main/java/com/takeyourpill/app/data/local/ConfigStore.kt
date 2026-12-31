package com.takeyourpill.app.data.local

import com.takeyourpill.app.data.model.AppConfig
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File

class ConfigStore(
    private val configFile: File
) {
    private val json = Json {
        prettyPrint = true
        encodeDefaults = true
        ignoreUnknownKeys = true
    }

    private val _config = MutableStateFlow(readFromDisk())
    val config: StateFlow<AppConfig> = _config.asStateFlow()

    val current: AppConfig
        get() = _config.value

    private fun readFromDisk(): AppConfig {
        if (!configFile.exists()) {
            val defaults = AppConfig()
            writeToDisk(defaults)
            return defaults
        }
        return runCatching {
            val raw = configFile.readText(Charsets.UTF_8)
            json.decodeFromString<AppConfig>(raw).copy(sincronizacionNube = false)
        }.getOrElse {
            val defaults = AppConfig()
            writeToDisk(defaults)
            defaults
        }
    }

    private fun writeToDisk(value: AppConfig) {
        configFile.parentFile?.mkdirs()
        // MVP invariant: cloud sync is always disabled locally
        val sanitized = value.copy(sincronizacionNube = false)
        configFile.writeText(json.encodeToString(sanitized), Charsets.UTF_8)
    }

    @Synchronized
    fun update(transform: (AppConfig) -> AppConfig): AppConfig {
        val next = transform(_config.value).copy(sincronizacionNube = false)
        writeToDisk(next)
        _config.value = next
        return next
    }

    @Synchronized
    fun replace(newConfig: AppConfig): AppConfig {
        val sanitized = newConfig.copy(sincronizacionNube = false)
        writeToDisk(sanitized)
        _config.value = sanitized
        return sanitized
    }

    fun toPrettyJson(config: AppConfig = _config.value): String =
        json.encodeToString(config.copy(sincronizacionNube = false))

    fun parseJson(raw: String): AppConfig =
        json.decodeFromString<AppConfig>(raw).copy(sincronizacionNube = false)

    fun getFile(): File = configFile

    companion object {
        const val FILE_NAME = "config.json"
    }
}

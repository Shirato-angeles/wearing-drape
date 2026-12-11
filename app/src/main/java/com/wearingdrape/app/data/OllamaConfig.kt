package com.wearingdrape.app.data

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Configuración persistida del servidor Ollama local/LAN. */
data class OllamaConfig(
    val enabled: Boolean = true,
    val baseUrl: String = DEFAULT_BASE_URL,
    val modelName: String = DEFAULT_MODEL,
) {
    val normalizedBaseUrl: String
        get() = baseUrl.trim().trimEnd('/').ifEmpty { DEFAULT_BASE_URL }

    companion object {
        const val DEFAULT_BASE_URL = "http://10.0.2.2:11434"
        const val DEFAULT_MODEL = "llama3.2-vision"
    }
}

sealed interface OllamaConnectionResult {
    data class Connected(val models: List<String>) : OllamaConnectionResult
    data class Failed(val message: String) : OllamaConnectionResult
}

data class GarmentVisionSuggestion(
    val name: String,
    val generalKey: String?,
    val specific: String,
    val color: String,
    val fit: String,
    val notes: String,
)

sealed interface GarmentVisionResult {
    data class Ok(val suggestion: GarmentVisionSuggestion) : GarmentVisionResult
    data class Error(val message: String) : GarmentVisionResult
}

/** Persistencia ligera de preferencias de Ollama en SharedPreferences. */
class OllamaSettingsDataSource(context: Context) {

    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val _config = MutableStateFlow(readConfig())
    val config: StateFlow<OllamaConfig> = _config.asStateFlow()

    private fun readConfig(): OllamaConfig = OllamaConfig(
        enabled = prefs.getBoolean(KEY_ENABLED, true),
        baseUrl = prefs.getString(KEY_BASE_URL, OllamaConfig.DEFAULT_BASE_URL)
            ?: OllamaConfig.DEFAULT_BASE_URL,
        modelName = prefs.getString(KEY_MODEL_NAME, OllamaConfig.DEFAULT_MODEL)
            ?: OllamaConfig.DEFAULT_MODEL,
    )

    fun update(baseUrl: String, modelName: String, enabled: Boolean) {
        val cleanUrl = baseUrl.trim().trimEnd('/').ifEmpty { OllamaConfig.DEFAULT_BASE_URL }
        val cleanModel = modelName.trim().ifEmpty { OllamaConfig.DEFAULT_MODEL }
        prefs.edit()
            .putBoolean(KEY_ENABLED, enabled)
            .putString(KEY_BASE_URL, cleanUrl)
            .putString(KEY_MODEL_NAME, cleanModel)
            .apply()
        _config.value = OllamaConfig(
            enabled = enabled,
            baseUrl = cleanUrl,
            modelName = cleanModel,
        )
    }

    companion object {
        private const val PREFS_NAME = "wearing_drape_ollama_prefs"
        private const val KEY_ENABLED = "ollama_enabled"
        private const val KEY_BASE_URL = "ollama_base_url"
        private const val KEY_MODEL_NAME = "ollama_model_name"
    }
}

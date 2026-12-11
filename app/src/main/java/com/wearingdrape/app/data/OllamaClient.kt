package com.wearingdrape.app.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Base64
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.net.HttpURLConnection
import java.net.URL

/**
 * Cliente HTTP ligero para la API local de Ollama (`/api/tags` y `/api/chat`).
 * Usa `HttpURLConnection` + `org.json` estándar de Android (sin dependencias extra).
 */
class OllamaClient(
    private val context: Context,
    private val settings: OllamaSettingsDataSource,
) {

    fun currentConfig(): OllamaConfig = settings.config.value

    suspend fun listModels(baseUrl: String = currentConfig().normalizedBaseUrl): OllamaConnectionResult =
        withContext(Dispatchers.IO) {
            val cleanUrl = baseUrl.trim().trimEnd('/')
            if (!cleanUrl.startsWith("http://") && !cleanUrl.startsWith("https://")) {
                return@withContext OllamaConnectionResult.Failed(
                    "La URL debe empezar con http:// o https://",
                )
            }
            var conn: HttpURLConnection? = null
            try {
                conn = (URL("$cleanUrl/api/tags").openConnection() as HttpURLConnection).apply {
                    requestMethod = "GET"
                    connectTimeout = 5_000
                    readTimeout = 8_000
                }
                val code = conn.responseCode
                val body = readStream(if (code in 200..299) conn.inputStream else conn.errorStream)
                if (code !in 200..299) {
                    return@withContext OllamaConnectionResult.Failed(
                        "Ollama respondió HTTP $code: ${body.take(140)}",
                    )
                }
                val json = JSONObject(body)
                val modelsArr = json.optJSONArray("models") ?: JSONArray()
                val names = buildList {
                    for (i in 0 until modelsArr.length()) {
                        val name = modelsArr.optJSONObject(i)?.optString("name")?.trim().orEmpty()
                        if (name.isNotEmpty()) add(name)
                    }
                }
                OllamaConnectionResult.Connected(names)
            } catch (e: Exception) {
                OllamaConnectionResult.Failed(friendlyNetworkError(e))
            } finally {
                conn?.disconnect()
            }
        }

    suspend fun chatJson(
        systemPrompt: String,
        userPrompt: String,
        imageUri: Uri? = null,
        temperature: Double = 0.65,
    ): Result<JSONObject> = withContext(Dispatchers.IO) {
        val cfg = currentConfig()
        if (!cfg.enabled) {
            return@withContext Result.failure(IllegalStateException("Ollama está desactivado."))
        }
        val imageB64 = imageUri?.let { encodeUriToBase64Jpeg(it) }
        val firstTry = executeChat(
            config = cfg,
            systemPrompt = systemPrompt,
            userPrompt = userPrompt,
            imageBase64 = imageB64,
            temperature = temperature,
        )
        // Si el modelo instalado es solo de texto y rechazó `images`, reintenta sin imagen.
        if (firstTry.isFailure && imageB64 != null) {
            val msg = firstTry.exceptionOrNull()?.message.orEmpty().lowercase()
            if (msg.contains("vision") || msg.contains("image") || msg.contains("400") || msg.contains("multimodal")) {
                return@withContext executeChat(
                    config = cfg,
                    systemPrompt = systemPrompt,
                    userPrompt = userPrompt,
                    imageBase64 = null,
                    temperature = temperature,
                )
            }
        }
        firstTry
    }

    suspend fun analyzeGarmentPhoto(photoUri: Uri): GarmentVisionResult = withContext(Dispatchers.IO) {
        val cfg = currentConfig()
        if (!cfg.enabled) {
            return@withContext GarmentVisionResult.Error("Activa Ollama en Ajustes de Estudio IA para analizar fotos.")
        }
        val imageB64 = encodeUriToBase64Jpeg(photoUri)
            ?: return@withContext GarmentVisionResult.Error("No se pudo procesar la imagen seleccionada.")

        val colorGuide = colorOptions.joinToString(", ") { hex ->
            "$hex (${colorLabelByHex[hex] ?: hex})"
        }
        val specificsGuide = specificsByGeneral.entries.joinToString("; ") { (gen, list) ->
            "${gen.key}: ${list.joinToString("/")}"
        }
        val fitsGuide = fitsByGeneral.entries
            .filter { it.value.isNotEmpty() }
            .joinToString("; ") { (gen, list) ->
                "${gen.key}: ${list.joinToString("/")}"
            }

        val systemPrompt = """
            Eres un asistente de moda que clasifica una sola prenda en una foto y responde ÚNICAMENTE JSON válido.
            Valores permitidos:
            - generalKey: SUPERIOR | INFERIOR | CALZADO | ACCESORIO
            - specific por grupo: $specificsGuide
            - color: elige el hex más cercano de: $colorGuide
            - fit por grupo (opcional, "" si no aplica): $fitsGuide
        """.trimIndent()

        val userPrompt = """
            Analiza la prenda principal de esta foto y devuelve exactamente este JSON:
            {
              "name": "Nombre corto y descriptivo en español (máx 45 caracteres)",
              "generalKey": "SUPERIOR|INFERIOR|CALZADO|ACCESORIO",
              "specific": "uno de los valores exactos permitidos para ese generalKey",
              "color": "#RRGGBB exacto de la lista",
              "fit": "fit permitido o vacío",
              "notes": "observación breve de tela o estilo (máx 90 caracteres)"
            }
        """.trimIndent()

        val res = executeChat(
            config = cfg,
            systemPrompt = systemPrompt,
            userPrompt = userPrompt,
            imageBase64 = imageB64,
            temperature = 0.2,
        )

        res.fold(
            onSuccess = { json ->
                val rawGeneral = json.optString("generalKey").trim().uppercase()
                val general = GarmentGeneral.fromKey(rawGeneral) ?: GarmentGeneral.SUPERIOR
                val allowedSpecifics = specificsByGeneral[general].orEmpty()
                val rawSpecific = json.optString("specific").trim().lowercase()
                val matchedSpecific = allowedSpecifics.firstOrNull { it.equals(rawSpecific, ignoreCase = true) }
                    ?: allowedSpecifics.firstOrNull { rawSpecific.contains(it) || it.contains(rawSpecific) }
                    ?: allowedSpecifics.firstOrNull().orEmpty()

                val rawColor = json.optString("color").trim().uppercase()
                val matchedColor = colorOptions.firstOrNull { it.equals(rawColor, ignoreCase = true) }
                    ?: colorOptions.first()

                val allowedFits = fitsByGeneral[general].orEmpty()
                val rawFit = json.optString("fit").trim().lowercase()
                val matchedFit = if (allowedFits.isEmpty()) {
                    ""
                } else {
                    allowedFits.firstOrNull { it.equals(rawFit, ignoreCase = true) }.orEmpty()
                }

                val name = json.optString("name").trim().ifEmpty {
                    "${matchedSpecific.replaceFirstChar { it.uppercase() }} ${colorLabelByHex[matchedColor]?.lowercase().orEmpty()}".trim()
                }.take(60)

                val notes = json.optString("notes").trim().take(200)

                GarmentVisionResult.Ok(
                    GarmentVisionSuggestion(
                        name = name,
                        generalKey = general.key,
                        specific = matchedSpecific,
                        color = matchedColor,
                        fit = matchedFit,
                        notes = notes,
                    ),
                )
            },
            onFailure = { err ->
                val rawMsg = err.message.orEmpty()
                val friendly = if (
                    rawMsg.contains("vision", ignoreCase = true) ||
                    rawMsg.contains("image", ignoreCase = true) ||
                    rawMsg.contains("multimodal", ignoreCase = true)
                ) {
                    "El modelo '${cfg.modelName}' no soporta visión. Elige uno con visión (p. ej. qwen2.5vl, llama3.2-vision, gemma3 o llava)."
                } else {
                    rawMsg
                }
                GarmentVisionResult.Error(friendly)
            },
        )
    }

    private fun executeChat(
        config: OllamaConfig,
        systemPrompt: String,
        userPrompt: String,
        imageBase64: String?,
        temperature: Double,
    ): Result<JSONObject> {
        var conn: HttpURLConnection? = null
        return try {
            val payload = JSONObject().apply {
                put("model", config.modelName)
                put("stream", false)
                put("format", "json")
                put("options", JSONObject().apply { put("temperature", temperature) })
                put(
                    "messages",
                    JSONArray().apply {
                        put(
                            JSONObject().apply {
                                put("role", "system")
                                put("content", systemPrompt)
                            },
                        )
                        put(
                            JSONObject().apply {
                                put("role", "user")
                                put("content", userPrompt)
                                if (imageBase64 != null) {
                                    put("images", JSONArray().apply { put(imageBase64) })
                                }
                            },
                        )
                    },
                )
            }

            conn = (URL("${config.normalizedBaseUrl}/api/chat").openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = 6_000
                readTimeout = 60_000
                doOutput = true
                setRequestProperty("Content-Type", "application/json; charset=utf-8")
            }

            conn.outputStream.use { out ->
                out.write(payload.toString().toByteArray(Charsets.UTF_8))
            }

            val code = conn.responseCode
            val body = readStream(if (code in 200..299) conn.inputStream else conn.errorStream)
            if (code !in 200..299) {
                return Result.failure(IllegalStateException("Ollama HTTP $code: ${body.take(200)}"))
            }

            val root = JSONObject(body)
            val content = root.optJSONObject("message")?.optString("content").orEmpty()
            val parsed = parseJsonFromContent(content)
                ?: return Result.failure(IllegalStateException("Ollama no devolvió un JSON válido."))
            Result.success(parsed)
        } catch (e: Exception) {
            Result.failure(IllegalStateException(friendlyNetworkError(e), e))
        } finally {
            conn?.disconnect()
        }
    }

    private fun parseJsonFromContent(raw: String): JSONObject? {
        val cleaned = raw.trim()
            .removePrefix("```json")
            .removePrefix("```")
            .removeSuffix("```")
            .trim()
        runCatching { return JSONObject(cleaned) }
        val start = cleaned.indexOf('{')
        val end = cleaned.lastIndexOf('}')
        if (start >= 0 && end > start) {
            runCatching { return JSONObject(cleaned.substring(start, end + 1)) }
        }
        return null
    }

    private fun encodeUriToBase64Jpeg(uri: Uri): String? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        context.contentResolver.openInputStream(uri)?.use {
            BitmapFactory.decodeStream(it, null, bounds)
        }
        val maxSide = maxOf(bounds.outWidth, bounds.outHeight)
        if (maxSide <= 0) return null

        var sample = 1
        while (maxSide / sample > 768) sample *= 2

        val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sample }
        val bitmap = context.contentResolver.openInputStream(uri)?.use {
            BitmapFactory.decodeStream(it, null, decodeOpts)
        } ?: return null

        return try {
            val out = ByteArrayOutputStream()
            bitmap.compress(Bitmap.CompressFormat.JPEG, 82, out)
            Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP)
        } finally {
            bitmap.recycle()
        }
    }

    private fun readStream(stream: java.io.InputStream?): String =
        stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()

    private fun friendlyNetworkError(e: Exception): String {
        val msg = e.message.orEmpty()
        return when {
            msg.contains("ECONNREFUSED", ignoreCase = true) ||
                msg.contains("failed to connect", ignoreCase = true) ->
                "No se pudo conectar a Ollama. Verifica que esté encendido (en PC usa OLLAMA_HOST=0.0.0.0 si pruebas desde celular físico)."
            msg.contains("timeout", ignoreCase = true) ->
                "Ollama tardó demasiado en responder. Si el modelo se está cargando por primera vez, inténtalo de nuevo."
            else -> msg.ifBlank { "Error de red al conectar con Ollama." }
        }
    }
}

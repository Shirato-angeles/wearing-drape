package com.wearingdrape.app.data

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine

/** Outfit guardado hidratado con sus prendas actuales del closet (si aún existen). */
data class SavedOutfit(
    val id: Long,
    val title: String,
    val occasion: OutfitOccasion,
    val superior: Garment?,
    val inferior: Garment?,
    val calzado: Garment?,
    val accesorio: Garment?,
    val quickPhotoPath: String?,
    val quickGeneralKey: String?,
    val quickSpecific: String?,
    val quickColor: String?,
    val harmonyScore: Int,
    val aiExplanation: String,
    val aiStylingTip: String,
    val isFavorite: Boolean,
    val createdAt: Long,
)

/**
 * Único punto de entrada a Data para outfits y generación con IA (Constitución II).
 */
class OutfitRepository(
    private val outfitDao: OutfitDao,
    private val garmentDao: GarmentDao,
    private val photos: FilePhotoDataSource,
    private val aiDataSource: OutfitAiDataSource = LocalStylistEngine(),
    private val ollamaSettings: OllamaSettingsDataSource? = null,
    private val ollamaClient: OllamaClient? = null,
) {
    fun observeOllamaConfig(): StateFlow<OllamaConfig>? = ollamaSettings?.config

    fun updateOllamaConfig(baseUrl: String, modelName: String, enabled: Boolean) {
        ollamaSettings?.update(baseUrl, modelName, enabled)
    }

    suspend fun testOllamaConnection(baseUrl: String): OllamaConnectionResult {
        val client = ollamaClient
            ?: return OllamaConnectionResult.Failed("Cliente de Ollama no disponible.")
        return client.listModels(baseUrl)
    }
    fun observeOutfits(): Flow<List<SavedOutfit>> =
        combine(outfitDao.observeAll(), garmentDao.observeAll()) { outfits, garments ->
            val garmentMap = garments.associate { it.id to it.toGarment() }
            outfits.map { entity ->
                SavedOutfit(
                    id = entity.id,
                    title = entity.title,
                    occasion = OutfitOccasion.fromKey(entity.occasionKey),
                    superior = entity.superiorId?.let { garmentMap[it] },
                    inferior = entity.inferiorId?.let { garmentMap[it] },
                    calzado = entity.calzadoId?.let { garmentMap[it] },
                    accesorio = entity.accesorioId?.let { garmentMap[it] },
                    quickPhotoPath = entity.quickPhotoPath,
                    quickGeneralKey = entity.quickGeneralKey,
                    quickSpecific = entity.quickSpecific,
                    quickColor = entity.quickColor,
                    harmonyScore = entity.harmonyScore,
                    aiExplanation = entity.aiExplanation,
                    aiStylingTip = entity.aiStylingTip,
                    isFavorite = entity.isFavorite,
                    createdAt = entity.createdAt,
                )
            }
        }

    suspend fun generateOutfit(
        request: OutfitGenerationRequest,
        closet: List<Garment>,
    ): SuggestedOutfit = aiDataSource.suggestOutfit(request, closet)

    suspend fun saveSuggestion(suggestion: SuggestedOutfit): Long {
        var quickPhotoPath: String? = null
        val quick = suggestion.quickPiece
        if (quick != null) {
            val validation = photos.validate(quick.photoUri)
            if (validation is FilePhotoDataSource.Validation.Ok) {
                quickPhotoPath = photos.copy(
                    uri = quick.photoUri,
                    ext = validation.ext,
                    targetDir = FilePhotoDataSource.OUTFIT_QUICK_DIR,
                )
            }
        }
        return try {
            outfitDao.insert(
                OutfitEntity(
                    title = suggestion.title,
                    occasionKey = suggestion.occasion.key,
                    superiorId = suggestion.superior?.id,
                    inferiorId = suggestion.inferior?.id,
                    calzadoId = suggestion.calzado?.id,
                    accesorioId = suggestion.accesorio?.id,
                    quickPhotoPath = quickPhotoPath,
                    quickGeneralKey = quick?.generalKey,
                    quickSpecific = quick?.specific,
                    quickColor = quick?.color,
                    harmonyScore = suggestion.harmonyScore,
                    aiExplanation = suggestion.explanation,
                    aiStylingTip = suggestion.stylingTip,
                    isFavorite = false,
                    createdAt = System.currentTimeMillis(),
                ),
            )
        } catch (e: Exception) {
            quickPhotoPath?.let { photos.delete(it) }
            throw e
        }
    }

    suspend fun toggleFavorite(id: Long, currentFavorite: Boolean) {
        outfitDao.setFavorite(id, !currentFavorite)
    }

    suspend fun delete(id: Long) {
        val existing = outfitDao.getById(id) ?: return
        outfitDao.deleteById(id)
        existing.quickPhotoPath?.let { photos.delete(it) }
    }

    fun photoFile(relativePath: String?) = photos.resolve(relativePath)
}

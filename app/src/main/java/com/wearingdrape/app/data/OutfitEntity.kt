package com.wearingdrape.app.data

import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * Look / Outfit guardado por el usuario (tabla `outfits`).
 *
 * Almacena las referencias a las prendas del closet por slot
 * (`superiorId`, `inferiorId`, `calzadoId`, `accesorioId`) y opcionalmente
 * una foto rápida capturada en Estudio IA si no se guardó como prenda independiente.
 */
@Entity(tableName = "outfits")
data class OutfitEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val title: String,
    val occasionKey: String,
    val superiorId: Long? = null,
    val inferiorId: Long? = null,
    val calzadoId: Long? = null,
    val accesorioId: Long? = null,
    val quickPhotoPath: String? = null,
    val quickGeneralKey: String? = null,
    val quickSpecific: String? = null,
    val quickColor: String? = null,
    val harmonyScore: Int,
    val aiExplanation: String,
    val aiStylingTip: String,
    val isFavorite: Boolean = false,
    val createdAt: Long = System.currentTimeMillis(),
)

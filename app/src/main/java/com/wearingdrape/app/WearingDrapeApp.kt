package com.wearingdrape.app

import android.app.Application
import androidx.room.Room
import com.wearingdrape.app.data.AppDatabase
import com.wearingdrape.app.data.FilePhotoDataSource
import com.wearingdrape.app.data.GarmentRepository
import com.wearingdrape.app.data.LocalStylistEngine
import com.wearingdrape.app.data.OllamaClient
import com.wearingdrape.app.data.OllamaSettingsDataSource
import com.wearingdrape.app.data.OllamaStylistDataSource
import com.wearingdrape.app.data.OutfitRepository
import com.wearingdrape.app.data.StaticCatalogDataSource

/**
 * Holder manual del grafo Data (sin Hilt/Koin por YAGNI).
 * Expone los repositorios para la factory manual de ViewModels.
 */
class WearingDrapeApp : Application() {
    val database: AppDatabase by lazy {
        Room.databaseBuilder(this, AppDatabase::class.java, "wearing-drape.db")
            .addMigrations(AppDatabase.MIGRATION_1_2)
            .build()
    }

    private val photoDataSource: FilePhotoDataSource by lazy {
        FilePhotoDataSource(this)
    }

    private val ollamaSettings: OllamaSettingsDataSource by lazy {
        OllamaSettingsDataSource(this)
    }

    private val ollamaClient: OllamaClient by lazy {
        OllamaClient(this, ollamaSettings)
    }

    val garmentRepository: GarmentRepository by lazy {
        GarmentRepository(
            dao = database.garmentDao(),
            photos = photoDataSource,
            catalog = StaticCatalogDataSource(),
            ollamaClient = ollamaClient,
        )
    }

    val outfitRepository: OutfitRepository by lazy {
        OutfitRepository(
            outfitDao = database.outfitDao(),
            garmentDao = database.garmentDao(),
            photos = photoDataSource,
            aiDataSource = OllamaStylistDataSource(
                ollama = ollamaClient,
                fallback = LocalStylistEngine(),
            ),
            ollamaSettings = ollamaSettings,
            ollamaClient = ollamaClient,
        )
    }
}

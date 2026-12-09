package com.wearingdrape.app.data

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

/**
 * Base Room local.
 * v1: tabla `garments` (spec 001).
 * v2: tabla `outfits` para looks generados y guardados.
 */
@Database(
    entities = [GarmentEntity::class, OutfitEntity::class],
    version = 2,
    exportSchema = false,
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun garmentDao(): GarmentDao
    abstract fun outfitDao(): OutfitDao

    companion object {
        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `outfits` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `title` TEXT NOT NULL,
                        `occasionKey` TEXT NOT NULL,
                        `superiorId` INTEGER,
                        `inferiorId` INTEGER,
                        `calzadoId` INTEGER,
                        `accesorioId` INTEGER,
                        `quickPhotoPath` TEXT,
                        `quickGeneralKey` TEXT,
                        `quickSpecific` TEXT,
                        `quickColor` TEXT,
                        `harmonyScore` INTEGER NOT NULL,
                        `aiExplanation` TEXT NOT NULL,
                        `aiStylingTip` TEXT NOT NULL,
                        `isFavorite` INTEGER NOT NULL DEFAULT 0,
                        `createdAt` INTEGER NOT NULL
                    )
                    """.trimIndent(),
                )
            }
        }
    }
}

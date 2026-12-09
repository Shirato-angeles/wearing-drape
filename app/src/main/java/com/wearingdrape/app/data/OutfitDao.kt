package com.wearingdrape.app.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface OutfitDao {
    @Insert
    suspend fun insert(entity: OutfitEntity): Long

    @Query("SELECT * FROM outfits ORDER BY isFavorite DESC, createdAt DESC")
    fun observeAll(): Flow<List<OutfitEntity>>

    @Query("SELECT * FROM outfits WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): OutfitEntity?

    @Query("UPDATE outfits SET isFavorite = :favorite WHERE id = :id")
    suspend fun setFavorite(id: Long, favorite: Boolean)

    @Query("DELETE FROM outfits WHERE id = :id")
    suspend fun deleteById(id: Long)
}

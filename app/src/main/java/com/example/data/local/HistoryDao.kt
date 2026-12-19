package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface HistoryDao {

    @Query(
        """
        SELECT * FROM translation_history
        WHERE (:query = '' OR sourceText LIKE '%' || :query || '%' COLLATE NOCASE
               OR translatedText LIKE '%' || :query || '%' COLLATE NOCASE)
        ORDER BY timestamp DESC
        LIMIT 200
        """
    )
    fun searchHistory(query: String): Flow<List<TranslationHistoryItem>>

    @Query(
        """
        SELECT * FROM translation_history
        WHERE isFavorite = 1
          AND (:query = '' OR sourceText LIKE '%' || :query || '%' COLLATE NOCASE
               OR translatedText LIKE '%' || :query || '%' COLLATE NOCASE)
        ORDER BY timestamp DESC
        """
    )
    fun getFavorites(query: String): Flow<List<TranslationHistoryItem>>

    @Query(
        """
        SELECT * FROM translation_history
        WHERE sourceText = :sourceText AND direction = :direction
        LIMIT 1
        """
    )
    suspend fun findExisting(sourceText: String, direction: String): TranslationHistoryItem?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertHistory(item: TranslationHistoryItem): Long

    @Query("UPDATE translation_history SET isFavorite = :isFavorite WHERE id = :id")
    suspend fun updateFavorite(id: Long, isFavorite: Boolean)

    @Query("DELETE FROM translation_history WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM translation_history WHERE isFavorite = 0")
    suspend fun clearNonFavorites()

    @Query("DELETE FROM translation_history")
    suspend fun clearAll()
}

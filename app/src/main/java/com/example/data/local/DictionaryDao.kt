package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface DictionaryDao {

    @Query("SELECT COUNT(*) FROM dictionary_entries")
    suspend fun getEntryCount(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(entries: List<DictionaryEntry>)

    @Query(
        """
        SELECT * FROM dictionary_entries
        WHERE (:category = 'all' OR category = :category)
          AND (:query = '' OR french LIKE '%' || :query || '%' COLLATE NOCASE
               OR arabic LIKE '%' || :query || '%'
               OR synonymsFr LIKE '%' || :query || '%' COLLATE NOCASE
               OR synonymsAr LIKE '%' || :query || '%')
        ORDER BY id ASC
        LIMIT 250
        """
    )
    fun searchEntries(query: String, category: String): Flow<List<DictionaryEntry>>

    @Query(
        """
        SELECT * FROM dictionary_entries
        WHERE isFavorite = 1
          AND (:query = '' OR french LIKE '%' || :query || '%' COLLATE NOCASE
               OR arabic LIKE '%' || :query || '%')
        ORDER BY id DESC
        """
    )
    fun getFavoriteEntries(query: String): Flow<List<DictionaryEntry>>

    @Query(
        """
        SELECT * FROM dictionary_entries
        WHERE LOWER(TRIM(french)) = LOWER(TRIM(:term))
           OR TRIM(arabic) = TRIM(:term)
           OR french LIKE '%' || :term || '%' COLLATE NOCASE
           OR arabic LIKE '%' || :term || '%'
        ORDER BY
            CASE
                WHEN LOWER(TRIM(french)) = LOWER(TRIM(:term)) OR TRIM(arabic) = TRIM(:term) THEN 0
                WHEN LOWER(TRIM(french)) LIKE LOWER(TRIM(:term)) || '%' OR TRIM(arabic) LIKE TRIM(:term) || '%' THEN 1
                ELSE 2
            END
        LIMIT 6
        """
    )
    suspend fun findMatches(term: String): List<DictionaryEntry>

    @Query("UPDATE dictionary_entries SET isFavorite = :isFavorite WHERE id = :id")
    suspend fun updateFavorite(id: Long, isFavorite: Boolean)
}

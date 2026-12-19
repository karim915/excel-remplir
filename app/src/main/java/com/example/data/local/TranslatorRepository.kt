package com.example.data.local

import android.content.Context
import kotlinx.coroutines.flow.Flow

class TranslatorRepository(
    private val context: Context,
    private val database: TranslatorDatabase
) {
    private val dictionaryDao = database.dictionaryDao()
    private val historyDao = database.historyDao()

    suspend fun ensureDictionarySeeded(onProgress: ((Int) -> Unit)? = null): Int =
        DictionaryAssetSeeder.seedIfEmpty(context, database, onProgress)

    suspend fun getDictionaryCount(): Int = dictionaryDao.getEntryCount()

    fun searchDictionary(query: String, category: DictionaryCategory): Flow<List<DictionaryEntry>> =
        dictionaryDao.searchEntries(query.trim(), category.code)

    fun getFavoriteDictionaryEntries(query: String): Flow<List<DictionaryEntry>> =
        dictionaryDao.getFavoriteEntries(query.trim())

    suspend fun findDictionaryMatches(term: String): List<DictionaryEntry> {
        val cleaned = term.trim()
        if (cleaned.isEmpty()) return emptyList()
        return dictionaryDao.findMatches(cleaned)
    }

    suspend fun toggleDictionaryFavorite(id: Long, isFavorite: Boolean) =
        dictionaryDao.updateFavorite(id, isFavorite)

    fun searchHistory(query: String): Flow<List<TranslationHistoryItem>> =
        historyDao.searchHistory(query.trim())

    fun getFavoriteHistory(query: String): Flow<List<TranslationHistoryItem>> =
        historyDao.getFavorites(query.trim())

    suspend fun saveHistory(
        sourceText: String,
        translatedText: String,
        direction: TranslationDirection,
        sourceEngine: String
    ): TranslationHistoryItem {
        val cleanSource = sourceText.trim()
        val cleanTarget = translatedText.trim()
        val existing = historyDao.findExisting(cleanSource, direction.name)
        val item = TranslationHistoryItem(
            id = existing?.id ?: 0,
            sourceText = cleanSource,
            translatedText = cleanTarget,
            direction = direction.name,
            sourceEngine = sourceEngine,
            isFavorite = existing?.isFavorite ?: false,
            timestamp = System.currentTimeMillis()
        )
        val insertedId = historyDao.insertHistory(item)
        return item.copy(id = if (existing != null) existing.id else insertedId)
    }

    suspend fun toggleHistoryFavorite(id: Long, isFavorite: Boolean) =
        historyDao.updateFavorite(id, isFavorite)

    suspend fun deleteHistoryItem(id: Long) =
        historyDao.deleteById(id)

    suspend fun clearNonFavoriteHistory() =
        historyDao.clearNonFavorites()

    suspend fun clearAllHistory() =
        historyDao.clearAll()
}

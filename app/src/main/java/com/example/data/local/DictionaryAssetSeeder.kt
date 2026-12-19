package com.example.data.local

import android.content.Context
import android.util.JsonReader
import android.util.JsonToken
import android.util.Log
import androidx.room.withTransaction
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.InputStreamReader

private const val TAG = "DictionarySeeder"
private const val ASSET_FILE_NAME = "dictionary_data.json"
private const val BATCH_SIZE = 500

/**
 * Memory-safe streaming JSON importer using android.util.JsonReader.
 * Capable of seeding hundreds to 100,000+ entries on first launch without loading
 * the entire JSON file into memory.
 */
object DictionaryAssetSeeder {

    suspend fun seedIfEmpty(
        context: Context,
        database: TranslatorDatabase,
        onProgress: ((importedCount: Int) -> Unit)? = null
    ): Int = withContext(Dispatchers.IO) {
        val dao = database.dictionaryDao()
        val existingCount = dao.getEntryCount()
        if (existingCount > 0) {
            return@withContext existingCount
        }

        var imported = 0
        try {
            context.assets.open(ASSET_FILE_NAME).use { inputStream ->
                JsonReader(InputStreamReader(inputStream, Charsets.UTF_8)).use { reader ->
                    val batch = ArrayList<DictionaryEntry>(BATCH_SIZE)
                    reader.beginArray()
                    while (reader.hasNext()) {
                        val entry = readEntry(reader)
                        if (entry != null) {
                            batch.add(entry)
                            if (batch.size >= BATCH_SIZE) {
                                val toInsert = batch.toList()
                                batch.clear()
                                database.withTransaction { dao.insertAll(toInsert) }
                                imported += toInsert.size
                                onProgress?.invoke(imported)
                            }
                        }
                    }
                    reader.endArray()
                    if (batch.isNotEmpty()) {
                        database.withTransaction { dao.insertAll(batch) }
                        imported += batch.size
                        onProgress?.invoke(imported)
                    }
                }
            }
            Log.d(TAG, "Successfully seeded $imported dictionary entries from $ASSET_FILE_NAME")
        } catch (e: Exception) {
            Log.e(TAG, "Failed to seed dictionary from $ASSET_FILE_NAME", e)
        }
        return@withContext imported
    }

    private fun readEntry(reader: JsonReader): DictionaryEntry? {
        var french = ""
        var arabic = ""
        var category = "daily"
        var synonymsFr = ""
        var synonymsAr = ""
        var exampleFr = ""
        var exampleAr = ""

        reader.beginObject()
        while (reader.hasNext()) {
            when (reader.nextName()) {
                "french" -> french = readStringOrEmpty(reader)
                "arabic" -> arabic = readStringOrEmpty(reader)
                "category" -> category = readStringOrEmpty(reader).ifBlank { "daily" }
                "synonymsFr" -> synonymsFr = readStringOrEmpty(reader)
                "synonymsAr" -> synonymsAr = readStringOrEmpty(reader)
                "exampleFr" -> exampleFr = readStringOrEmpty(reader)
                "exampleAr" -> exampleAr = readStringOrEmpty(reader)
                else -> reader.skipValue()
            }
        }
        reader.endObject()

        return if (french.isNotBlank() && arabic.isNotBlank()) {
            DictionaryEntry(
                french = french.trim(),
                arabic = arabic.trim(),
                category = category.trim().lowercase(),
                synonymsFr = synonymsFr.trim(),
                synonymsAr = synonymsAr.trim(),
                exampleFr = exampleFr.trim(),
                exampleAr = exampleAr.trim()
            )
        } else {
            null
        }
    }

    private fun readStringOrEmpty(reader: JsonReader): String {
        return if (reader.peek() == JsonToken.NULL) {
            reader.nextNull()
            ""
        } else {
            reader.nextString()
        }
    }
}

package com.example

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.DictionaryAssetSeeder
import com.example.data.local.DictionaryCategory
import com.example.data.local.TranslationDirection
import com.example.data.local.TranslatorDatabase
import com.example.data.local.TranslatorRepository
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

    private lateinit var context: Context
    private lateinit var database: TranslatorDatabase
    private lateinit var repository: TranslatorRepository

    @Before
    fun setup() {
        context = ApplicationProvider.getApplicationContext()
        database = Room.inMemoryDatabaseBuilder(context, TranslatorDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        repository = TranslatorRepository(context, database)
    }

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun `app_name is Motarjim in Arabic`() {
        assertEquals("مترجمي", context.getString(R.string.app_name))
    }

    @Test
    fun `streaming seeder loads curated dictionary_data json into Room`() = runTest {
        val count = DictionaryAssetSeeder.seedIfEmpty(context, database)
        assertTrue("Expected at least 150 entries, got $count", count >= 150)

        // Calling again should be idempotent
        val secondCount = DictionaryAssetSeeder.seedIfEmpty(context, database)
        assertEquals(count, secondCount)
    }

    @Test
    fun `dictionary search and category filtering work accurately`() = runTest {
        repository.ensureDictionarySeeded()

        val frMatches = repository.findDictionaryMatches("bonjour")
        assertTrue(frMatches.isNotEmpty())
        assertTrue(frMatches.first().arabic.contains("صباح الخير"))

        val schoolEntries = repository.searchDictionary("", DictionaryCategory.SCHOOL).first()
        assertTrue(schoolEntries.isNotEmpty())
        assertTrue(schoolEntries.all { it.category == "school" })

        val firstEntry = schoolEntries.first()
        assertFalse(firstEntry.isFavorite)
        repository.toggleDictionaryFavorite(firstEntry.id, true)
        val favDict = repository.getFavoriteDictionaryEntries("").first()
        assertTrue(favDict.any { it.id == firstEntry.id })
    }

    @Test
    fun `history save favorite and clear non favorites work accurately`() = runTest {
        val saved1 = repository.saveHistory(
            sourceText = "merci beaucoup",
            translatedText = "شكراً جزيلاً",
            direction = TranslationDirection.FR_TO_AR,
            sourceEngine = "MLKIT"
        )
        val saved2 = repository.saveHistory(
            sourceText = "صباح الخير",
            translatedText = "bonjour",
            direction = TranslationDirection.AR_TO_FR,
            sourceEngine = "DICTIONARY"
        )

        repository.toggleHistoryFavorite(saved1.id, true)
        repository.clearNonFavoriteHistory()

        val remaining = repository.searchHistory("").first()
        assertEquals(1, remaining.size)
        assertEquals(saved1.id, remaining.first().id)
        assertFalse(remaining.any { it.id == saved2.id })
    }
}

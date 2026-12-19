package com.example.data.local

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

enum class TranslationDirection(
    val sourceLabelAr: String,
    val targetLabelAr: String,
    val sourceCode: String,
    val targetCode: String,
    val isSourceRtl: Boolean,
    val isTargetRtl: Boolean
) {
    FR_TO_AR(
        sourceLabelAr = "الفرنسية",
        targetLabelAr = "العربية",
        sourceCode = "fr",
        targetCode = "ar",
        isSourceRtl = false,
        isTargetRtl = true
    ),
    AR_TO_FR(
        sourceLabelAr = "العربية",
        targetLabelAr = "الفرنسية",
        sourceCode = "ar",
        targetCode = "fr",
        isSourceRtl = true,
        isTargetRtl = false
    );

    fun toggle(): TranslationDirection = if (this == FR_TO_AR) AR_TO_FR else FR_TO_AR
}

enum class DictionaryCategory(val code: String, val labelAr: String) {
    ALL("all", "الكل"),
    VERBS("verbs", "أفعال"),
    ADJECTIVES("adjectives", "صفات"),
    DAILY("daily", "عبارات يومية"),
    SCHOOL("school", "مدرسي"),
    ADMIN("admin", "إداري وعمل"),
    TECH("tech", "تقني");

    companion object {
        fun fromCode(code: String?): DictionaryCategory =
            entries.firstOrNull { it.code.equals(code, ignoreCase = true) } ?: DAILY
    }
}

@Entity(
    tableName = "dictionary_entries",
    indices = [
        Index(value = ["french"]),
        Index(value = ["arabic"]),
        Index(value = ["category"])
    ]
)
data class DictionaryEntry(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val french: String,
    val arabic: String,
    val category: String,
    val synonymsFr: String = "",
    val synonymsAr: String = "",
    val exampleFr: String = "",
    val exampleAr: String = "",
    val isFavorite: Boolean = false
)

@Entity(
    tableName = "translation_history",
    indices = [
        Index(value = ["sourceText"]),
        Index(value = ["timestamp"]),
        Index(value = ["isFavorite"])
    ]
)
data class TranslationHistoryItem(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val sourceText: String,
    val translatedText: String,
    val direction: String, // "FR_TO_AR" or "AR_TO_FR"
    val sourceEngine: String, // "MLKIT" or "DICTIONARY"
    val isFavorite: Boolean = false,
    val timestamp: Long = System.currentTimeMillis()
)

sealed interface ModelDownloadState {
    data object Checking : ModelDownloadState
    data object NotDownloaded : ModelDownloadState
    data object Downloading : ModelDownloadState
    data object Ready : ModelDownloadState
    data class Error(val message: String) : ModelDownloadState
}

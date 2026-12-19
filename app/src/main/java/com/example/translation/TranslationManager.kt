package com.example.translation

import android.util.Log
import com.example.data.local.TranslationDirection
import com.google.android.gms.tasks.Task
import com.google.mlkit.common.model.DownloadConditions
import com.google.mlkit.common.model.RemoteModelManager
import com.google.mlkit.nl.translate.TranslateLanguage
import com.google.mlkit.nl.translate.TranslateRemoteModel
import com.google.mlkit.nl.translate.Translation
import com.google.mlkit.nl.translate.Translator
import com.google.mlkit.nl.translate.TranslatorOptions
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

private const val TAG = "TranslationManager"

/**
 * Wraps Google ML Kit On-Device Translation for bidirectional French <-> Arabic.
 * Models are downloaded once (~30 MB each) and then translation runs 100% offline.
 */
class TranslationManager {

    private val modelManager: RemoteModelManager by lazy {
        RemoteModelManager.getInstance()
    }

    private val translatorLock = Any()

    @Volatile
    private var frToArTranslator: Translator? = null

    @Volatile
    private var arToFrTranslator: Translator? = null

    private fun translatorFor(direction: TranslationDirection): Translator =
        synchronized(translatorLock) {
            when (direction) {
                TranslationDirection.FR_TO_AR -> frToArTranslator ?: Translation.getClient(
                    TranslatorOptions.Builder()
                        .setSourceLanguage(TranslateLanguage.FRENCH)
                        .setTargetLanguage(TranslateLanguage.ARABIC)
                        .build()
                ).also { frToArTranslator = it }

                TranslationDirection.AR_TO_FR -> arToFrTranslator ?: Translation.getClient(
                    TranslatorOptions.Builder()
                        .setSourceLanguage(TranslateLanguage.ARABIC)
                        .setTargetLanguage(TranslateLanguage.FRENCH)
                        .build()
                ).also { arToFrTranslator = it }
            }
        }

    suspend fun areBothModelsDownloaded(): Boolean {
        return try {
            val downloaded = modelManager
                .getDownloadedModels(TranslateRemoteModel::class.java)
                .awaitResult()
            val codes = downloaded.map { it.language }.toSet()
            codes.contains(TranslateLanguage.FRENCH) && codes.contains(TranslateLanguage.ARABIC)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "Unable to query downloaded ML Kit models", e)
            false
        }
    }

    suspend fun downloadModels(wifiOnly: Boolean = false): Result<Unit> {
        return try {
            val builder = DownloadConditions.Builder()
            if (wifiOnly) {
                builder.requireWifi()
            }
            val conditions = builder.build()
            translatorFor(TranslationDirection.FR_TO_AR).downloadModelIfNeeded(conditions).awaitResult()
            translatorFor(TranslationDirection.AR_TO_FR).downloadModelIfNeeded(conditions).awaitResult()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Failed to download FR/AR ML Kit models", e)
            Result.failure(e)
        }
    }

    suspend fun translateOffline(
        text: String,
        direction: TranslationDirection
    ): Result<String> {
        val trimmed = text.trim()
        if (trimmed.isEmpty()) return Result.success("")
        return try {
            val translated = translatorFor(direction).translate(trimmed).awaitResult()
            Result.success(translated)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "ML Kit translation failed for direction=$direction", e)
            Result.failure(e)
        }
    }

    fun close() {
        val frToAr: Translator?
        val arToFr: Translator?
        synchronized(translatorLock) {
            frToAr = frToArTranslator
            arToFr = arToFrTranslator
            frToArTranslator = null
            arToFrTranslator = null
        }
        try {
            frToAr?.close()
        } catch (_: Exception) {
        }
        try {
            arToFr?.close()
        } catch (_: Exception) {
        }
    }
}

private suspend fun <T> Task<T>.awaitResult(): T = suspendCancellableCoroutine { continuation ->
    addOnSuccessListener { result ->
        if (continuation.isActive) {
            continuation.resume(result)
        }
    }
    addOnFailureListener { exception ->
        if (continuation.isActive) {
            continuation.resumeWithException(exception)
        }
    }
    addOnCanceledListener {
        if (continuation.isActive) {
            continuation.cancel()
        }
    }
}

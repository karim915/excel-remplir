package com.example.ai

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Log
import com.example.grades.StudentGrade
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.json.JSONObject

private const val TAG = "GradeSheetAiScanner"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded",
)

data class ExtractedStudentScore(
    val row: Int,
    val eval: Double?,
    val devoir: Double?,
    val examen: Double?
)

class GradeSheetAiScanner(private val context: Context) {

    private val extractionSchema = Schema.obj(
        properties = mapOf(
            "students" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "row" to Schema.integer(description = "Official Excel row number"),
                        "eval" to Schema.double(description = "Continuous evaluation grade out of 20", nullable = true),
                        "devoir" to Schema.double(description = "Devoir grade out of 20", nullable = true),
                        "examen" to Schema.double(description = "Exam grade out of 20", nullable = true)
                    ),
                    optionalProperties = listOf("eval", "devoir", "examen")
                ),
                description = "Matched student grades extracted from the sheet photo(s)"
            )
        )
    )

    private fun buildConfig(level: ThinkingLevel) = generationConfig {
        responseMimeType = "application/json"
        responseSchema = extractionSchema
        maxOutputTokens = 8192
        temperature = 0.1f
        thinkingConfig = thinkingConfig {
            thinkingLevel = level
        }
    }

    private val primaryModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-4-hydrogen",
            generationConfig = buildConfig(ThinkingLevel.LOW)
        )
    }

    private val fallbackModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = buildConfig(ThinkingLevel.MINIMAL)
        )
    }

    suspend fun scanGradeSheets(
        className: String,
        subject: String,
        students: List<StudentGrade>,
        imageUris: List<Uri>
    ): List<ExtractedStudentScore> {
        val bitmaps = withContext(Dispatchers.IO) {
            imageUris.mapNotNull { loadScaledBitmap(it) }
        }
        if (bitmaps.isEmpty()) {
            throw IllegalArgumentException("تعذر قراءة الصور المحددة.")
        }

        val studentListText = students.joinToString("\n") { st ->
            "row ${st.rowIndex}: ${st.nom} ${st.prenom}"
        }

        val promptText = """
You are an expert school grade entry assistant for subject "$subject", class "$className".
Below is the official student list with Excel row numbers:
$studentListText

Inspect the attached handwritten or printed grade sheet photo(s) (columns: Evaluation /20, Devoir /20, Examen /20).
Rules:
- Student names on paper may be in Arabic or French/Latin script and may appear in a different order than the list above. Match each student carefully by name/transliteration.
- Half-points are often written with a comma (e.g., 10,5 -> 10.5) or a small "5".
- If a grade is crossed out and corrected nearby, use the corrected grade.
- If a grade is "Ab", "/", absent, or blank, return null for that field.
- Return grades strictly within 0.0 to 20.0.
""".trimIndent()

        val prompt = content {
            text(promptText)
            bitmaps.forEach { bmp -> image(bmp) }
        }

        val jsonString = runWithFallback { model ->
            val buffer = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    buffer.append(delta)
                }
            }
            buffer.toString()
        }

        if (jsonString.isBlank()) {
            throw IllegalStateException("لم يُرجع الذكاء الاصطناعي أي بيانات.")
        }

        return parseStructuredJson(jsonString)
    }

    private fun parseStructuredJson(jsonString: String): List<ExtractedStudentScore> {
        val root = JSONObject(jsonString)
        val array = root.optJSONArray("students") ?: return emptyList()
        val results = mutableListOf<ExtractedStudentScore>()
        for (i in 0 until array.length()) {
            val obj = array.optJSONObject(i) ?: continue
            val row = obj.optInt("row", -1)
            if (row < 1) continue
            val eval = readNullableDouble(obj, "eval")
            val devoir = readNullableDouble(obj, "devoir")
            val examen = readNullableDouble(obj, "examen")
            results.add(ExtractedStudentScore(row = row, eval = eval, devoir = devoir, examen = examen))
        }
        return results
    }

    private fun readNullableDouble(obj: JSONObject, key: String): Double? {
        if (!obj.has(key) || obj.isNull(key)) return null
        val v = obj.optDouble(key, Double.NaN)
        return if (v.isNaN()) null else v.coerceIn(0.0, 20.0)
    }

    private suspend fun <T> runWithFallback(
        block: suspend (GenerativeModel) -> T
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primaryModel) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out after ${PRIMARY_TIMEOUT_MS}ms; falling back", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) {
                throw e
            }
            Log.w(TAG, "Primary model hit transient error; falling back", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallbackModel) }
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) {
            return true
        }
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { phrase -> phrase in message }
        }
        return false
    }

    private fun loadScaledBitmap(uri: Uri, maxDim: Int = 1600): Bitmap? {
        return try {
            val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            context.contentResolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, boundsOpts)
            }
            var sampleSize = 1
            val longest = maxOf(boundsOpts.outWidth, boundsOpts.outHeight)
            while (longest / sampleSize > maxDim) {
                sampleSize *= 2
            }
            val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
            context.contentResolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, decodeOpts)
            }
        } catch (e: Exception) {
            Log.e(TAG, "Failed to decode bitmap from URI: $uri", e)
            null
        }
    }
}

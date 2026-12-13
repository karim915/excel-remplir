package com.example.grades

import com.example.config.InterfaceLanguage
import com.example.config.TeacherSettings

enum class AppreciationTier {
    NONE,
    EXCELLENT,
    VERY_GOOD,
    GOOD,
    FAIR,
    PASS,
    BELOW,
    WEAK
}

data class AppreciationResult(
    val text: String,
    val tier: AppreciationTier
)

data class StudentGrade(
    val rowIndex: Int,
    val matricule: String,
    val nom: String,
    val prenom: String,
    val birthDate: String = "",
    val eval: Double? = null,
    val devoir: Double? = null,
    val examen: Double? = null,
    val appreciation: String = ""
) {
    val fullName: String
        get() = listOf(nom.trim(), prenom.trim()).filter { it.isNotEmpty() }.joinToString(" ")
}

data class ClassSheet(
    val sheetName: String,
    val banner: String,
    val students: List<StudentGrade>
)

data class ClassKpis(
    val totalStudents: Int,
    val gradedStudents: Int,
    val passRatePercent: Double?,
    val classAverage: Double?,
    val maxAverage: Double?
)

object GradeCalculator {

    fun computeAverage(
        eval: Double?,
        devoir: Double?,
        examen: Double?,
        settings: TeacherSettings
    ): Double? {
        if (eval == null || devoir == null || examen == null) return null
        val contWeightSum = settings.evaluationWeight + settings.devoirWeight
        val continuous = if (contWeightSum > 0.0) {
            (eval * settings.evaluationWeight + devoir * settings.devoirWeight) / contWeightSum
        } else {
            (eval + devoir) / 2.0
        }
        val examWeight = settings.examenWeight.coerceAtLeast(0.0)
        return (continuous + examWeight * examen) / (1.0 + examWeight)
    }

    fun getAppreciation(
        average: Double?,
        language: InterfaceLanguage = InterfaceLanguage.AR
    ): AppreciationResult {
        if (average == null) return AppreciationResult("", AppreciationTier.NONE)
        return when {
            average >= 18.0 -> AppreciationResult(
                when (language) {
                    InterfaceLanguage.AR -> "نتائج ممتازة"
                    InterfaceLanguage.FR -> "Excellents résultats"
                    InterfaceLanguage.EN -> "Excellent results"
                },
                AppreciationTier.EXCELLENT
            )
            average >= 16.0 -> AppreciationResult(
                when (language) {
                    InterfaceLanguage.AR -> "نتائج جيدة جدا"
                    InterfaceLanguage.FR -> "Très bons résultats"
                    InterfaceLanguage.EN -> "Very good results"
                },
                AppreciationTier.VERY_GOOD
            )
            average >= 14.0 -> AppreciationResult(
                when (language) {
                    InterfaceLanguage.AR -> "نتائج جيدة"
                    InterfaceLanguage.FR -> "Bons résultats"
                    InterfaceLanguage.EN -> "Good results"
                },
                AppreciationTier.GOOD
            )
            average >= 12.0 -> AppreciationResult(
                when (language) {
                    InterfaceLanguage.AR -> "نتائج حسنة"
                    InterfaceLanguage.FR -> "Assez bons résultats"
                    InterfaceLanguage.EN -> "Fairly good results"
                },
                AppreciationTier.FAIR
            )
            average >= 10.0 -> AppreciationResult(
                when (language) {
                    InterfaceLanguage.AR -> "نتائج مقبولة"
                    InterfaceLanguage.FR -> "Résultats passables"
                    InterfaceLanguage.EN -> "Passable results"
                },
                AppreciationTier.PASS
            )
            average >= 7.0 -> AppreciationResult(
                when (language) {
                    InterfaceLanguage.AR -> "دون المتوسط"
                    InterfaceLanguage.FR -> "Résultats insuffisants"
                    InterfaceLanguage.EN -> "Below average"
                },
                AppreciationTier.BELOW
            )
            else -> AppreciationResult(
                when (language) {
                    InterfaceLanguage.AR -> "نتائج ضعيفة"
                    InterfaceLanguage.FR -> "Résultats faibles"
                    InterfaceLanguage.EN -> "Weak results"
                },
                AppreciationTier.WEAK
            )
        }
    }

    fun computeKpis(students: List<StudentGrade>, settings: TeacherSettings): ClassKpis {
        val averages = students.mapNotNull { computeAverage(it.eval, it.devoir, it.examen, settings) }
        if (averages.isEmpty()) {
            return ClassKpis(
                totalStudents = students.size,
                gradedStudents = 0,
                passRatePercent = null,
                classAverage = null,
                maxAverage = null
            )
        }
        val passed = averages.count { it >= settings.passingThreshold }
        val passRate = (passed.toDouble() / averages.size.toDouble()) * 100.0
        val avg = averages.average()
        val max = averages.maxOrNull()
        return ClassKpis(
            totalStudents = students.size,
            gradedStudents = averages.size,
            passRatePercent = passRate,
            classAverage = avg,
            maxAverage = max
        )
    }

    fun parseGradeInput(raw: String?): Double? {
        if (raw.isNullOrBlank()) return null
        val normalized = raw.replace(',', '.').trim()
        val value = normalized.toDoubleOrNull() ?: return null
        return value.coerceIn(0.0, 20.0)
    }
}

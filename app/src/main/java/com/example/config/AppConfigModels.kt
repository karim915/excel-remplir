package com.example.config

import java.util.UUID

enum class FolderCategory(
    val code: String,
    val labelAr: String,
    val labelFr: String,
    val labelEn: String
) {
    GENERAL("general", "عام", "Général", "General"),
    LESSONS("lessons", "دروس", "Cours", "Lessons"),
    TESTS("tests", "فروض", "Devoirs", "Tests"),
    EXAMS("exams", "اختبارات", "Examens", "Exams"),
    GRADES("grades", "كشوف الرقمنة", "Relevés de notes", "Grade Sheets");

    fun label(lang: InterfaceLanguage): String = when (lang) {
        InterfaceLanguage.AR -> labelAr
        InterfaceLanguage.FR -> labelFr
        InterfaceLanguage.EN -> labelEn
    }

    companion object {
        fun fromCode(code: String?): FolderCategory =
            entries.firstOrNull { it.code.equals(code, ignoreCase = true) } ?: GENERAL
    }
}

enum class DuplicateBehavior(
    val code: String,
    val labelAr: String,
    val labelFr: String,
    val labelEn: String
) {
    RENAME("rename", "إعادة تسمية تلقائية (حفظ نسخة جديدة)", "Renommer automatiquement", "Auto-rename"),
    OVERWRITE("overwrite", "استبدال الملف الموجود", "Écraser l'existant", "Overwrite existing"),
    SKIP("skip", "تجاهل وعدم الكتابة فوقه", "Ignorer si existant", "Skip if exists");

    fun label(lang: InterfaceLanguage): String = when (lang) {
        InterfaceLanguage.AR -> labelAr
        InterfaceLanguage.FR -> labelFr
        InterfaceLanguage.EN -> labelEn
    }

    companion object {
        fun fromCode(code: String?): DuplicateBehavior =
            entries.firstOrNull { it.code.equals(code, ignoreCase = true) } ?: RENAME
    }
}

enum class ExportAppreciationMode(
    val code: String,
    val labelAr: String,
    val labelFr: String,
    val labelEn: String
) {
    FORMULA("formula", "صيغة Excel تلقائية", "Formule Excel automatique", "Excel auto formula"),
    TEXT("text", "نص ثابت للتقديرات", "Texte fixe", "Static text");

    fun label(lang: InterfaceLanguage): String = when (lang) {
        InterfaceLanguage.AR -> labelAr
        InterfaceLanguage.FR -> labelFr
        InterfaceLanguage.EN -> labelEn
    }

    companion object {
        fun fromCode(code: String?): ExportAppreciationMode =
            entries.firstOrNull { it.code.equals(code, ignoreCase = true) } ?: FORMULA
    }
}

enum class EducationLevel(
    val code: String,
    val labelAr: String,
    val labelFr: String,
    val labelEn: String
) {
    PRIMARY("primary", "التعليم الابتدائي", "Primaire", "Primary"),
    MIDDLE("middle", "التعليم المتوسط", "Moyen (CEM)", "Middle School"),
    HIGH("high", "التعليم الثانوي", "Secondaire (Lycée)", "High School"),
    UNIVERSITY("university", "التعليم العالي / التكوين", "Supérieur / Formation", "Higher Ed");

    fun label(lang: InterfaceLanguage): String = when (lang) {
        InterfaceLanguage.AR -> labelAr
        InterfaceLanguage.FR -> labelFr
        InterfaceLanguage.EN -> labelEn
    }

    companion object {
        fun fromCode(code: String?): EducationLevel =
            entries.firstOrNull { it.code.equals(code, ignoreCase = true) } ?: MIDDLE
    }
}

enum class InterfaceLanguage(val code: String, val displayName: String) {
    AR("ar", "العربية"),
    FR("fr", "Français"),
    EN("en", "English");

    companion object {
        fun fromCode(code: String?): InterfaceLanguage =
            entries.firstOrNull { it.code.equals(code, ignoreCase = true) } ?: AR
    }
}

data class TeacherFolder(
    val id: String = UUID.randomUUID().toString(),
    val label: String,
    val path: String,
    val uri: String? = null,
    val category: FolderCategory = FolderCategory.GENERAL,
    val enabled: Boolean = true,
    val isDefault: Boolean = false
)

data class TeacherSettings(
    val setupCompleted: Boolean = false,
    val teacherName: String = "",
    val subject: String = "اللغة الفرنسية",
    val educationLevel: EducationLevel = EducationLevel.MIDDLE,
    val academicYear: String = "2026-2027",
    val interfaceLanguage: InterfaceLanguage = InterfaceLanguage.AR,
    val duplicateFileBehavior: DuplicateBehavior = DuplicateBehavior.RENAME,
    val ignoreEmptyFiles: Boolean = true,
    val autoBackupConfig: Boolean = true,
    val autoBackupExports: Boolean = true,
    val exportAppreciationMode: ExportAppreciationMode = ExportAppreciationMode.FORMULA,
    val passingThreshold: Double = 10.0,
    val evaluationWeight: Double = 1.0,
    val devoirWeight: Double = 1.0,
    val examenWeight: Double = 2.0,
    val decimalPrecision: Int = 2,
    val confirmBeforeDelete: Boolean = true
)

data class TeacherConfig(
    val folders: List<TeacherFolder>,
    val settings: TeacherSettings
)

data class FolderValidationStatus(
    val folderId: String,
    val isAccessible: Boolean,
    val fileCount: Int = 0,
    val errorDetail: String? = null
)

data class WorkspaceFileItem(
    val name: String,
    val sizeBytes: Long,
    val lastModifiedMs: Long,
    val isDirectory: Boolean,
    val filePath: String? = null,
    val contentUri: String? = null,
    val folderId: String,
    val folderLabel: String
)

data class SaveOutcome(
    val folderLabel: String,
    val savedFileName: String?,
    val status: SaveStatus,
    val message: String
)

enum class SaveStatus {
    SAVED,
    SKIPPED,
    ERROR
}

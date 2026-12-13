package com.example.config

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.DocumentsContract
import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

private const val TAG = "ConfigRepository"
private const val CONFIG_FILE_NAME = "config.json"
private const val DEFAULT_WORKSPACE_DIR = "TeacherWorkspace"
private const val BACKUP_DIR = "backups"

class ConfigRepository(private val context: Context) {

    val configFile: File
        get() = File(context.filesDir, CONFIG_FILE_NAME)

    val defaultWorkspaceDir: File
        get() = File(context.filesDir, DEFAULT_WORKSPACE_DIR)

    private val backupDir: File
        get() = File(defaultWorkspaceDir, BACKUP_DIR)

    suspend fun loadOrInitializeConfig(): Pair<TeacherConfig, Boolean> = withContext(Dispatchers.IO) {
        ensureDefaultWorkspaceDirectories()

        if (!configFile.exists() || configFile.length() == 0L) {
            val defaultConfig = createDefaultConfig(setupCompleted = false)
            saveConfigInternal(defaultConfig, createBackup = false)
            return@withContext defaultConfig to true
        }

        return@withContext try {
            val raw = configFile.readText(Charsets.UTF_8).trim()
            if (raw.isEmpty()) {
                val defaultConfig = createDefaultConfig(setupCompleted = false)
                saveConfigInternal(defaultConfig, createBackup = false)
                defaultConfig to true
            } else {
                val parsed = parseConfigJson(raw)
                // Ensure there is always at least one safe fallback folder
                val normalized = if (parsed.folders.isEmpty()) {
                    parsed.copy(folders = listOf(createDefaultFolder()))
                } else {
                    parsed
                }
                if (normalized != parsed) {
                    saveConfigInternal(normalized, createBackup = false)
                }
                normalized to !normalized.settings.setupCompleted
            }
        } catch (e: Exception) {
            Log.e(TAG, "Failed to parse config.json, regenerating safe default", e)
            val fallback = createDefaultConfig(setupCompleted = false)
            saveConfigInternal(fallback, createBackup = false)
            fallback to true
        }
    }

    suspend fun saveConfig(config: TeacherConfig): TeacherConfig = withContext(Dispatchers.IO) {
        ensureDefaultWorkspaceDirectories()
        saveConfigInternal(config, createBackup = config.settings.autoBackupConfig)
        config
    }

    suspend fun exportConfigPrettyJson(config: TeacherConfig): String = withContext(Dispatchers.IO) {
        toJsonObject(config).toString(2)
    }

    suspend fun importConfigFromJson(rawJson: String): Result<TeacherConfig> = withContext(Dispatchers.IO) {
        try {
            val parsed = parseConfigJson(rawJson)
            val safeFolders = if (parsed.folders.isEmpty()) {
                listOf(createDefaultFolder())
            } else {
                parsed.folders
            }
            val updated = parsed.copy(
                folders = safeFolders,
                settings = parsed.settings.copy(setupCompleted = true)
            )
            saveConfigInternal(updated, createBackup = true)
            Result.success(updated)
        } catch (e: Exception) {
            Log.e(TAG, "Invalid imported config.json", e)
            Result.failure(e)
        }
    }

    suspend fun createLocalSubfolder(label: String, category: FolderCategory): TeacherFolder =
        withContext(Dispatchers.IO) {
            ensureDefaultWorkspaceDirectories()
            val sanitized = label.trim()
                .replace(Regex("[\\\\/:*?\"<>|]"), "_")
                .ifBlank { "folder_${System.currentTimeMillis()}" }
            val dir = File(defaultWorkspaceDir, sanitized)
            if (!dir.exists()) {
                dir.mkdirs()
            }
            TeacherFolder(
                id = UUID.randomUUID().toString(),
                label = label.trim().ifBlank { sanitized },
                path = dir.absolutePath,
                uri = null,
                category = category,
                enabled = true,
                isDefault = false
            )
        }

    fun registerSafFolder(treeUri: Uri, category: FolderCategory, customLabel: String? = null): TeacherFolder? {
        return try {
            val takeFlags = Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
            context.contentResolver.takePersistableUriPermission(treeUri, takeFlags)
            val docId = DocumentsContract.getTreeDocumentId(treeUri)
            val docUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, docId)
            val resolvedName = queryDisplayName(docUri) ?: docId.substringAfterLast(':').ifBlank { "مجلد خارجي" }
            TeacherFolder(
                id = UUID.randomUUID().toString(),
                label = customLabel?.takeIf { it.isNotBlank() } ?: resolvedName,
                path = docId,
                uri = treeUri.toString(),
                category = category,
                enabled = true,
                isDefault = false
            )
        } catch (e: Exception) {
            Log.e(TAG, "Failed to register SAF tree URI", e)
            null
        }
    }

    suspend fun validateFolder(folder: TeacherFolder, ignoreEmptyFiles: Boolean): FolderValidationStatus =
        withContext(Dispatchers.IO) {
            if (!folder.uri.isNullOrBlank()) {
                return@withContext validateSafFolder(folder, ignoreEmptyFiles)
            }
            return@withContext try {
                val dir = File(folder.path)
                if (!dir.exists()) {
                    FolderValidationStatus(folder.id, false, 0, "المجلد غير موجود على الجهاز")
                } else if (!dir.isDirectory) {
                    FolderValidationStatus(folder.id, false, 0, "المسار المحدد ليس مجلداً")
                } else if (!dir.canRead()) {
                    FolderValidationStatus(folder.id, false, 0, "لا توجد صلاحية لقراءة المجلد")
                } else {
                    val count = dir.listFiles()?.count { file ->
                        file.isFile && (!ignoreEmptyFiles || file.length() > 0L)
                    } ?: 0
                    FolderValidationStatus(folder.id, true, count, null)
                }
            } catch (e: SecurityException) {
                FolderValidationStatus(folder.id, false, 0, "صلاحية الوصول مرفوضة")
            } catch (e: Exception) {
                FolderValidationStatus(folder.id, false, 0, e.localizedMessage ?: "خطأ غير متوقع")
            }
        }

    suspend fun listFilesInEnabledFolders(
        folders: List<TeacherFolder>,
        ignoreEmptyFiles: Boolean
    ): List<WorkspaceFileItem> = withContext(Dispatchers.IO) {
        val result = mutableListOf<WorkspaceFileItem>()
        for (folder in folders.filter { it.enabled }) {
            if (!folder.uri.isNullOrBlank()) {
                result.addAll(listSafFolderFiles(folder, ignoreEmptyFiles))
            } else {
                try {
                    val dir = File(folder.path)
                    if (dir.exists() && dir.isDirectory && dir.canRead()) {
                        val children = dir.listFiles().orEmpty()
                            .filter { it.isFile && (!ignoreEmptyFiles || it.length() > 0L) }
                            .sortedByDescending { it.lastModified() }
                        for (f in children) {
                            result.add(
                                WorkspaceFileItem(
                                    name = f.name,
                                    sizeBytes = f.length(),
                                    lastModifiedMs = f.lastModified(),
                                    isDirectory = false,
                                    filePath = f.absolutePath,
                                    contentUri = null,
                                    folderId = folder.id,
                                    folderLabel = folder.label
                                )
                            )
                        }
                    }
                } catch (e: Exception) {
                    Log.w(TAG, "Skipping inaccessible folder ${folder.path}", e)
                }
            }
        }
        result
    }

    suspend fun saveFileToEnabledFolders(
        config: TeacherConfig,
        desiredFileName: String,
        mimeType: String,
        bytes: ByteArray,
        targetFolderId: String? = null
    ): List<SaveOutcome> = withContext(Dispatchers.IO) {
        val targets = if (targetFolderId != null) {
            config.folders.filter { it.id == targetFolderId && it.enabled }
        } else {
            config.folders.filter { it.enabled }
        }

        if (targets.isEmpty()) {
            return@withContext listOf(
                SaveOutcome("عام", null, SaveStatus.ERROR, "لا يوجد أي مجلد مفعّل للحفظ.")
            )
        }

        val outcomes = mutableListOf<SaveOutcome>()
        for (folder in targets) {
            val outcome = if (!folder.uri.isNullOrBlank()) {
                saveToSafFolder(folder, desiredFileName, mimeType, bytes, config.settings.duplicateFileBehavior)
            } else {
                saveToLocalFolder(folder, desiredFileName, bytes, config.settings.duplicateFileBehavior)
            }
            outcomes.add(outcome)
        }

        if (config.settings.autoBackupExports && outcomes.any { it.status == SaveStatus.SAVED }) {
            try {
                if (!backupDir.exists()) backupDir.mkdirs()
                val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
                val backupName = "${desiredFileName.substringBeforeLast('.')}_$stamp.${desiredFileName.substringAfterLast('.', "xlsx")}"
                File(backupDir, backupName).writeBytes(bytes)
            } catch (e: Exception) {
                Log.w(TAG, "Auto-backup export failed", e)
            }
        }

        outcomes
    }

    suspend fun readFileBytes(item: WorkspaceFileItem): ByteArray? = withContext(Dispatchers.IO) {
        return@withContext try {
            when {
                !item.contentUri.isNullOrBlank() -> {
                    context.contentResolver.openInputStream(Uri.parse(item.contentUri))?.use { it.readBytes() }
                }
                !item.filePath.isNullOrBlank() -> {
                    val file = File(item.filePath)
                    if (file.exists() && file.canRead()) file.readBytes() else null
                }
                else -> null
            }
        } catch (e: Exception) {
            Log.e(TAG, "Failed to read file bytes for ${item.name}", e)
            null
        }
    }

    suspend fun deleteFile(item: WorkspaceFileItem): Boolean = withContext(Dispatchers.IO) {
        return@withContext try {
            when {
                !item.contentUri.isNullOrBlank() -> {
                    DocumentsContract.deleteDocument(context.contentResolver, Uri.parse(item.contentUri))
                }
                !item.filePath.isNullOrBlank() -> {
                    val file = File(item.filePath)
                    file.exists() && file.delete()
                }
                else -> false
            }
        } catch (e: Exception) {
            Log.e(TAG, "Failed to delete ${item.name}", e)
            false
        }
    }

    private fun ensureDefaultWorkspaceDirectories() {
        if (!defaultWorkspaceDir.exists()) {
            defaultWorkspaceDir.mkdirs()
        }
        listOf("دروس", "فروض_واختبارات", "كشوف_النقاط", BACKUP_DIR).forEach { sub ->
            val subDir = File(defaultWorkspaceDir, sub)
            if (!subDir.exists()) subDir.mkdirs()
        }
    }

    private fun createDefaultFolder(): TeacherFolder = TeacherFolder(
        id = "default_workspace",
        label = "مجلد العمل الافتراضي",
        path = defaultWorkspaceDir.absolutePath,
        uri = null,
        category = FolderCategory.GENERAL,
        enabled = true,
        isDefault = true
    )

    private fun createDefaultConfig(setupCompleted: Boolean): TeacherConfig {
        val gradesDir = File(defaultWorkspaceDir, "كشوف_النقاط")
        val lessonsDir = File(defaultWorkspaceDir, "دروس")
        return TeacherConfig(
            folders = listOf(
                createDefaultFolder(),
                TeacherFolder(
                    id = "default_grades",
                    label = "كشوف الرقمنة والنقاط",
                    path = gradesDir.absolutePath,
                    uri = null,
                    category = FolderCategory.GRADES,
                    enabled = true,
                    isDefault = false
                ),
                TeacherFolder(
                    id = "default_lessons",
                    label = "الدروس والمذكرات",
                    path = lessonsDir.absolutePath,
                    uri = null,
                    category = FolderCategory.LESSONS,
                    enabled = true,
                    isDefault = false
                )
            ),
            settings = TeacherSettings(setupCompleted = setupCompleted)
        )
    }

    private fun saveConfigInternal(config: TeacherConfig, createBackup: Boolean) {
        val jsonText = toJsonObject(config).toString(2)
        configFile.writeText(jsonText, Charsets.UTF_8)
        if (createBackup) {
            try {
                if (!backupDir.exists()) backupDir.mkdirs()
                val backupFile = File(backupDir, "config_backup.json")
                backupFile.writeText(jsonText, Charsets.UTF_8)
            } catch (e: Exception) {
                Log.w(TAG, "Failed to write config backup", e)
            }
        }
    }

    private fun parseConfigJson(raw: String): TeacherConfig {
        val root = JSONObject(raw)
        val foldersArr = root.optJSONArray("folders") ?: JSONArray()
        val folders = mutableListOf<TeacherFolder>()

        for (i in 0 until foldersArr.length()) {
            val obj = foldersArr.optJSONObject(i) ?: continue
            val path = obj.optString("path", "").trim()
            val uri = obj.optString("uri", "").trim().takeIf { it.isNotEmpty() && it != "null" }
            if (path.isEmpty() && uri == null) continue
            val id = obj.optString("id", "").ifBlank { UUID.randomUUID().toString() }
            val label = obj.optString("label", "").ifBlank {
                path.substringAfterLast('/').substringAfterLast('\\').ifBlank { "مجلد ${i + 1}" }
            }
            val category = FolderCategory.fromCode(obj.optString("category", "general"))
            val enabled = if (obj.has("enabled")) obj.optBoolean("enabled", true) else true
            val isDefault = obj.optBoolean("isDefault", false)
            folders.add(
                TeacherFolder(
                    id = id,
                    label = label,
                    path = path,
                    uri = uri,
                    category = category,
                    enabled = enabled,
                    isDefault = isDefault
                )
            )
        }

        val sObj = root.optJSONObject("settings") ?: JSONObject()
        val settings = TeacherSettings(
            setupCompleted = sObj.optBoolean("setupCompleted", false),
            teacherName = sObj.optString("teacherName", ""),
            subject = sObj.optString("subject", "اللغة الفرنسية").ifBlank { "اللغة الفرنسية" },
            educationLevel = EducationLevel.fromCode(sObj.optString("educationLevel", "middle")),
            academicYear = sObj.optString("academicYear", "2026-2027").ifBlank { "2026-2027" },
            interfaceLanguage = InterfaceLanguage.fromCode(sObj.optString("interfaceLanguage", "ar")),
            duplicateFileBehavior = DuplicateBehavior.fromCode(sObj.optString("duplicateFileBehavior", "rename")),
            ignoreEmptyFiles = sObj.optBoolean("ignoreEmptyFiles", true),
            autoBackupConfig = sObj.optBoolean("autoBackupConfig", true),
            autoBackupExports = sObj.optBoolean("autoBackupExports", true),
            exportAppreciationMode = ExportAppreciationMode.fromCode(sObj.optString("exportAppreciationMode", "formula")),
            passingThreshold = sObj.optDouble("passingThreshold", 10.0).coerceIn(0.0, 20.0),
            evaluationWeight = sObj.optDouble("evaluationWeight", 1.0).coerceAtLeast(0.0),
            devoirWeight = sObj.optDouble("devoirWeight", 1.0).coerceAtLeast(0.0),
            examenWeight = sObj.optDouble("examenWeight", 2.0).coerceAtLeast(0.0),
            decimalPrecision = sObj.optInt("decimalPrecision", 2).coerceIn(0, 3),
            confirmBeforeDelete = sObj.optBoolean("confirmBeforeDelete", true)
        )

        return TeacherConfig(folders = folders, settings = settings)
    }

    private fun toJsonObject(config: TeacherConfig): JSONObject {
        val root = JSONObject()
        val foldersArray = JSONArray()
        for (folder in config.folders) {
            foldersArray.put(
                JSONObject().apply {
                    put("id", folder.id)
                    put("label", folder.label)
                    put("path", folder.path)
                    put("uri", folder.uri ?: JSONObject.NULL)
                    put("category", folder.category.code)
                    put("enabled", folder.enabled)
                    put("isDefault", folder.isDefault)
                }
            )
        }
        root.put("folders", foldersArray)

        val s = config.settings
        val settingsObj = JSONObject().apply {
            put("setupCompleted", s.setupCompleted)
            put("teacherName", s.teacherName)
            put("subject", s.subject)
            put("educationLevel", s.educationLevel.code)
            put("academicYear", s.academicYear)
            put("interfaceLanguage", s.interfaceLanguage.code)
            put("duplicateFileBehavior", s.duplicateFileBehavior.code)
            put("ignoreEmptyFiles", s.ignoreEmptyFiles)
            put("autoBackupConfig", s.autoBackupConfig)
            put("autoBackupExports", s.autoBackupExports)
            put("exportAppreciationMode", s.exportAppreciationMode.code)
            put("passingThreshold", s.passingThreshold)
            put("evaluationWeight", s.evaluationWeight)
            put("devoirWeight", s.devoirWeight)
            put("examenWeight", s.examenWeight)
            put("decimalPrecision", s.decimalPrecision)
            put("confirmBeforeDelete", s.confirmBeforeDelete)
        }
        root.put("settings", settingsObj)
        return root
    }

    private fun validateSafFolder(folder: TeacherFolder, ignoreEmptyFiles: Boolean): FolderValidationStatus {
        return try {
            val treeUri = Uri.parse(folder.uri)
            val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(
                treeUri,
                DocumentsContract.getTreeDocumentId(treeUri)
            )
            var count = 0
            context.contentResolver.query(
                childrenUri,
                arrayOf(
                    DocumentsContract.Document.COLUMN_MIME_TYPE,
                    DocumentsContract.Document.COLUMN_SIZE
                ),
                null,
                null,
                null
            )?.use { cursor ->
                while (cursor.moveToNext()) {
                    val mime = cursor.getString(0).orEmpty()
                    val size = cursor.getLong(1)
                    if (mime != DocumentsContract.Document.MIME_TYPE_DIR) {
                        if (!ignoreEmptyFiles || size > 0L) count++
                    }
                }
            } ?: return FolderValidationStatus(folder.id, false, 0, "تعذر الوصول إلى المجلد المحدد")
            FolderValidationStatus(folder.id, true, count, null)
        } catch (e: SecurityException) {
            FolderValidationStatus(folder.id, false, 0, "انتهت صلاحية الوصول، أعد اختيار المجلد")
        } catch (e: Exception) {
            FolderValidationStatus(folder.id, false, 0, "المجلد غير متاح حالياً")
        }
    }

    private fun listSafFolderFiles(folder: TeacherFolder, ignoreEmptyFiles: Boolean): List<WorkspaceFileItem> {
        val items = mutableListOf<WorkspaceFileItem>()
        try {
            val treeUri = Uri.parse(folder.uri)
            val docId = DocumentsContract.getTreeDocumentId(treeUri)
            val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, docId)
            context.contentResolver.query(
                childrenUri,
                arrayOf(
                    DocumentsContract.Document.COLUMN_DOCUMENT_ID,
                    DocumentsContract.Document.COLUMN_DISPLAY_NAME,
                    DocumentsContract.Document.COLUMN_SIZE,
                    DocumentsContract.Document.COLUMN_LAST_MODIFIED,
                    DocumentsContract.Document.COLUMN_MIME_TYPE
                ),
                null,
                null,
                null
            )?.use { cursor ->
                while (cursor.moveToNext()) {
                    val childDocId = cursor.getString(0) ?: continue
                    val name = cursor.getString(1) ?: "file"
                    val size = cursor.getLong(2)
                    val modified = cursor.getLong(3)
                    val mime = cursor.getString(4).orEmpty()
                    if (mime == DocumentsContract.Document.MIME_TYPE_DIR) continue
                    if (ignoreEmptyFiles && size <= 0L) continue
                    val childUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, childDocId)
                    items.add(
                        WorkspaceFileItem(
                            name = name,
                            sizeBytes = size,
                            lastModifiedMs = modified,
                            isDirectory = false,
                            filePath = null,
                            contentUri = childUri.toString(),
                            folderId = folder.id,
                            folderLabel = folder.label
                        )
                    )
                }
            }
        } catch (e: Exception) {
            Log.w(TAG, "Unable to list SAF folder ${folder.label}", e)
        }
        return items
    }

    private fun saveToLocalFolder(
        folder: TeacherFolder,
        desiredFileName: String,
        bytes: ByteArray,
        duplicateBehavior: DuplicateBehavior
    ): SaveOutcome {
        return try {
            val dir = File(folder.path)
            if (!dir.exists() && !dir.mkdirs()) {
                return SaveOutcome(folder.label, null, SaveStatus.ERROR, "تعذر إنشاء المجلد: ${folder.label}")
            }
            if (!dir.canWrite()) {
                return SaveOutcome(folder.label, null, SaveStatus.ERROR, "لا توجد صلاحية كتابة في: ${folder.label}")
            }

            var target = File(dir, desiredFileName)
            if (target.exists()) {
                when (duplicateBehavior) {
                    DuplicateBehavior.SKIP -> {
                        return SaveOutcome(
                            folder.label,
                            target.name,
                            SaveStatus.SKIPPED,
                            "تم تخطي ${target.name} لأنه موجود مسبقاً"
                        )
                    }
                    DuplicateBehavior.RENAME -> {
                        val base = desiredFileName.substringBeforeLast('.')
                        val ext = desiredFileName.substringAfterLast('.', "")
                        var counter = 1
                        while (target.exists()) {
                            val candidate = if (ext.isNotEmpty()) "${base}_$counter.$ext" else "${base}_$counter"
                            target = File(dir, candidate)
                            counter++
                        }
                    }
                    DuplicateBehavior.OVERWRITE -> { /* Keep target */ }
                }
            }
            target.writeBytes(bytes)
            SaveOutcome(folder.label, target.name, SaveStatus.SAVED, "تم الحفظ باسم ${target.name}")
        } catch (e: Exception) {
            SaveOutcome(folder.label, null, SaveStatus.ERROR, e.localizedMessage ?: "فشل الحفظ")
        }
    }

    private fun saveToSafFolder(
        folder: TeacherFolder,
        desiredFileName: String,
        mimeType: String,
        bytes: ByteArray,
        duplicateBehavior: DuplicateBehavior
    ): SaveOutcome {
        return try {
            val treeUri = Uri.parse(folder.uri)
            val treeDocId = DocumentsContract.getTreeDocumentId(treeUri)
            val parentDocUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, treeDocId)
            val existing = findSafChildByName(treeUri, treeDocId, desiredFileName)

            var finalName = desiredFileName
            if (existing != null) {
                when (duplicateBehavior) {
                    DuplicateBehavior.SKIP -> {
                        return SaveOutcome(
                            folder.label,
                            desiredFileName,
                            SaveStatus.SKIPPED,
                            "تم تخطي $desiredFileName لأنه موجود مسبقاً"
                        )
                    }
                    DuplicateBehavior.OVERWRITE -> {
                        context.contentResolver.openOutputStream(existing, "wt")?.use { out ->
                            out.write(bytes)
                        }
                        return SaveOutcome(folder.label, desiredFileName, SaveStatus.SAVED, "تم تحديث $desiredFileName")
                    }
                    DuplicateBehavior.RENAME -> {
                        val base = desiredFileName.substringBeforeLast('.')
                        val ext = desiredFileName.substringAfterLast('.', "")
                        var counter = 1
                        while (findSafChildByName(treeUri, treeDocId, finalName) != null) {
                            finalName = if (ext.isNotEmpty()) "${base}_$counter.$ext" else "${base}_$counter"
                            counter++
                        }
                    }
                }
            }

            val createdUri = DocumentsContract.createDocument(
                context.contentResolver,
                parentDocUri,
                mimeType,
                finalName
            ) ?: return SaveOutcome(folder.label, null, SaveStatus.ERROR, "تعذر إنشاء الملف في ${folder.label}")

            context.contentResolver.openOutputStream(createdUri)?.use { out ->
                out.write(bytes)
            }
            SaveOutcome(folder.label, finalName, SaveStatus.SAVED, "تم الحفظ باسم $finalName")
        } catch (e: Exception) {
            SaveOutcome(folder.label, null, SaveStatus.ERROR, e.localizedMessage ?: "فشل الحفظ في المجلد الخارجي")
        }
    }

    private fun findSafChildByName(treeUri: Uri, treeDocId: String, name: String): Uri? {
        val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, treeDocId)
        context.contentResolver.query(
            childrenUri,
            arrayOf(
                DocumentsContract.Document.COLUMN_DOCUMENT_ID,
                DocumentsContract.Document.COLUMN_DISPLAY_NAME
            ),
            null,
            null,
            null
        )?.use { cursor ->
            while (cursor.moveToNext()) {
                val childId = cursor.getString(0) ?: continue
                val displayName = cursor.getString(1) ?: continue
                if (displayName == name) {
                    return DocumentsContract.buildDocumentUriUsingTree(treeUri, childId)
                }
            }
        }
        return null
    }

    private fun queryDisplayName(uri: Uri): String? {
        return try {
            context.contentResolver.query(
                uri,
                arrayOf(DocumentsContract.Document.COLUMN_DISPLAY_NAME),
                null,
                null,
                null
            )?.use { cursor ->
                if (cursor.moveToFirst()) cursor.getString(0) else null
            }
        } catch (_: Exception) {
            null
        }
    }
}

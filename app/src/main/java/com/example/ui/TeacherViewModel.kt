package com.example.ui

import android.app.Application
import android.net.Uri
import android.provider.OpenableColumns
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.ai.GradeSheetAiScanner
import com.example.config.ConfigRepository
import com.example.config.DuplicateBehavior
import com.example.config.EducationLevel
import com.example.config.ExportAppreciationMode
import com.example.config.FolderCategory
import com.example.config.FolderValidationStatus
import com.example.config.InterfaceLanguage
import com.example.config.SaveStatus
import com.example.config.TeacherConfig
import com.example.config.TeacherFolder
import com.example.config.TeacherSettings
import com.example.config.WorkspaceFileItem
import com.example.grades.ClassKpis
import com.example.grades.ClassSheet
import com.example.grades.ExcelWorkbookManager
import com.example.grades.GradeCalculator
import com.example.grades.LoadedWorkbook
import com.example.grades.StudentGrade
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.UUID

private const val TAG = "TeacherViewModel"

sealed interface AiScanState {
    data object Idle : AiScanState
    data object Scanning : AiScanState
    data class Success(val matchedCount: Int) : AiScanState
    data class Error(val message: String) : AiScanState
}

data class TeacherUiState(
    val isLoadingConfig: Boolean = true,
    val showSetupWizard: Boolean = false,
    val config: TeacherConfig = TeacherConfig(emptyList(), TeacherSettings()),
    val folderStatuses: Map<String, FolderValidationStatus> = emptyMap(),
    val workspaceFiles: List<WorkspaceFileItem> = emptyList(),
    val loadedWorkbook: LoadedWorkbook? = null,
    val activeSheetName: String = "",
    val selectedImageUris: List<Uri> = emptyList(),
    val aiScanState: AiScanState = AiScanState.Idle,
    val toastMessage: String? = null,
    val toastIsError: Boolean = false,
    val configJsonPreview: String = ""
) {
    val activeSheet: ClassSheet?
        get() = loadedWorkbook?.sheets?.firstOrNull { it.sheetName == activeSheetName }
            ?: loadedWorkbook?.sheets?.firstOrNull()

    val activeKpis: ClassKpis
        get() = GradeCalculator.computeKpis(
            students = activeSheet?.students.orEmpty(),
            settings = config.settings
        )
}

class TeacherViewModel(application: Application) : AndroidViewModel(application) {

    private val configRepository = ConfigRepository(application.applicationContext)
    private val aiScanner = GradeSheetAiScanner(application.applicationContext)

    private val _uiState = MutableStateFlow(TeacherUiState())
    val uiState: StateFlow<TeacherUiState> = _uiState.asStateFlow()

    init {
        initializeConfig()
    }

    private fun initializeConfig() {
        viewModelScope.launch {
            val (loadedConfig, needsWizard) = configRepository.loadOrInitializeConfig()
            val preview = configRepository.exportConfigPrettyJson(loadedConfig)
            _uiState.update {
                it.copy(
                    isLoadingConfig = false,
                    showSetupWizard = needsWizard,
                    config = loadedConfig,
                    configJsonPreview = preview
                )
            }
            refreshFolderValidationAndFiles()
        }
    }

    fun clearToast() {
        _uiState.update { it.copy(toastMessage = null, toastIsError = false) }
    }

    private fun showToast(message: String, isError: Boolean = false) {
        _uiState.update { it.copy(toastMessage = message, toastIsError = isError) }
    }

    fun openSetupWizard() {
        _uiState.update { it.copy(showSetupWizard = true) }
    }

    fun completeSetupWizard(updatedSettings: TeacherSettings) {
        viewModelScope.launch {
            val finalSettings = updatedSettings.copy(setupCompleted = true)
            val updatedConfig = _uiState.value.config.copy(settings = finalSettings)
            saveAndApplyConfig(updatedConfig)
            _uiState.update { it.copy(showSetupWizard = false) }
            showToast("تم حفظ الإعدادات وتجهيز مساحة العمل بنجاح.")
        }
    }

    fun updateSettings(transform: (TeacherSettings) -> TeacherSettings) {
        viewModelScope.launch {
            val current = _uiState.value.config
            val nextSettings = transform(current.settings)
            val nextConfig = current.copy(settings = nextSettings)
            saveAndApplyConfig(nextConfig)
            recalculateAllAppreciations(nextSettings)
            refreshFolderValidationAndFiles()
        }
    }

    private suspend fun saveAndApplyConfig(newConfig: TeacherConfig) {
        val saved = configRepository.saveConfig(newConfig)
        val preview = configRepository.exportConfigPrettyJson(saved)
        _uiState.update { it.copy(config = saved, configJsonPreview = preview) }
    }

    fun refreshFolderValidationAndFiles() {
        viewModelScope.launch {
            val cfg = _uiState.value.config
            val statuses = mutableMapOf<String, FolderValidationStatus>()
            for (folder in cfg.folders) {
                statuses[folder.id] = configRepository.validateFolder(
                    folder = folder,
                    ignoreEmptyFiles = cfg.settings.ignoreEmptyFiles
                )
            }
            val files = configRepository.listFilesInEnabledFolders(
                folders = cfg.folders,
                ignoreEmptyFiles = cfg.settings.ignoreEmptyFiles
            )
            _uiState.update {
                it.copy(folderStatuses = statuses, workspaceFiles = files)
            }
        }
    }

    fun addSafFolder(treeUri: Uri, category: FolderCategory, customLabel: String?) {
        viewModelScope.launch {
            val folder = configRepository.registerSafFolder(treeUri, category, customLabel)
            if (folder == null) {
                showToast("تعذر ربط المجلد المحدد. تأكد من منح الصلاحية.", isError = true)
                return@launch
            }
            val current = _uiState.value.config
            val updated = current.copy(folders = current.folders + folder)
            saveAndApplyConfig(updated)
            refreshFolderValidationAndFiles()
            showToast("تمت إضافة المجلد «${folder.label}» بنجاح.")
        }
    }

    fun createLocalFolder(label: String, category: FolderCategory) {
        if (label.isBlank()) {
            showToast("يرجى إدخال اسم للمجلد.", isError = true)
            return
        }
        viewModelScope.launch {
            val folder = configRepository.createLocalSubfolder(label, category)
            val current = _uiState.value.config
            val updated = current.copy(folders = current.folders + folder)
            saveAndApplyConfig(updated)
            refreshFolderValidationAndFiles()
            showToast("تم إنشاء المجلد «${folder.label}».")
        }
    }

    fun toggleFolderEnabled(folderId: String, enabled: Boolean) {
        viewModelScope.launch {
            val current = _uiState.value.config
            val updatedFolders = current.folders.map {
                if (it.id == folderId) it.copy(enabled = enabled) else it
            }
            saveAndApplyConfig(current.copy(folders = updatedFolders))
            refreshFolderValidationAndFiles()
        }
    }

    fun updateFolderInfo(folderId: String, label: String, category: FolderCategory) {
        viewModelScope.launch {
            val current = _uiState.value.config
            val updatedFolders = current.folders.map {
                if (it.id == folderId) it.copy(label = label.trim().ifBlank { it.label }, category = category)
                else it
            }
            saveAndApplyConfig(current.copy(folders = updatedFolders))
            refreshFolderValidationAndFiles()
            showToast("تم تحديث بيانات المجلد.")
        }
    }

    fun removeFolder(folderId: String) {
        viewModelScope.launch {
            val current = _uiState.value.config
            val target = current.folders.firstOrNull { it.id == folderId } ?: return@launch
            if (target.isDefault) {
                showToast("لا يمكن حذف المجلد الافتراضي الآمن؛ يمكنك تعطيله فقط.", isError = true)
                return@launch
            }
            val remaining = current.folders.filterNot { it.id == folderId }
            saveAndApplyConfig(current.copy(folders = remaining))
            refreshFolderValidationAndFiles()
            showToast("تمت إزالة المجلد من القائمة.")
        }
    }

    fun deleteWorkspaceFile(item: WorkspaceFileItem) {
        viewModelScope.launch {
            val ok = configRepository.deleteFile(item)
            if (ok) {
                refreshFolderValidationAndFiles()
                showToast("تم حذف الملف ${item.name}.")
            } else {
                showToast("تعذر حذف الملف ${item.name}.", isError = true)
            }
        }
    }

    fun importConfigJson(rawJson: String) {
        viewModelScope.launch {
            val result = configRepository.importConfigFromJson(rawJson)
            result.onSuccess { newCfg ->
                val preview = configRepository.exportConfigPrettyJson(newCfg)
                _uiState.update { it.copy(config = newCfg, configJsonPreview = preview) }
                refreshFolderValidationAndFiles()
                showToast("تم استيراد ملف الإعدادات بنجاح.")
            }.onFailure {
                showToast("صيغة JSON غير صالحة.", isError = true)
            }
        }
    }

    // --- Gradebook & Excel operations ---

    fun loadDemoClass() {
        val demo = ExcelWorkbookManager.createDemoWorkbook(_uiState.value.config.settings)
        _uiState.update {
            it.copy(
                loadedWorkbook = demo,
                activeSheetName = demo.sheets.first().sheetName,
                aiScanState = AiScanState.Idle
            )
        }
        showToast("تم تحميل المثال التجريبي بنجاح.")
    }

    fun loadXlsxFromUri(uri: Uri) {
        viewModelScope.launch {
            try {
                val resolver = getApplication<Application>().contentResolver
                val name = resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
                    ?.use { c -> if (c.moveToFirst()) c.getString(0) else null }
                    ?: "كشف_النقاط.xlsx"
                val bytes = resolver.openInputStream(uri)?.use { it.readBytes() }
                    ?: throw IllegalStateException("تعذر فتح الملف المحدد.")
                val loaded = ExcelWorkbookManager.parseXlsx(name, bytes, _uiState.value.config.settings)
                _uiState.update {
                    it.copy(
                        loadedWorkbook = loaded,
                        activeSheetName = loaded.sheets.first().sheetName,
                        aiScanState = AiScanState.Idle
                    )
                }
                showToast("تم تحميل ${loaded.sheets.size} أقسام من $name.")
            } catch (e: Exception) {
                Log.e(TAG, "Failed to load xlsx from URI", e)
                showToast(e.localizedMessage ?: "تعذر قراءة ملف الإكسل.", isError = true)
            }
        }
    }

    fun loadXlsxFromWorkspaceFile(item: WorkspaceFileItem) {
        viewModelScope.launch {
            try {
                val bytes = configRepository.readFileBytes(item)
                    ?: throw IllegalStateException("تعذر قراءة الملف ${item.name}")
                val loaded = ExcelWorkbookManager.parseXlsx(item.name, bytes, _uiState.value.config.settings)
                _uiState.update {
                    it.copy(
                        loadedWorkbook = loaded,
                        activeSheetName = loaded.sheets.first().sheetName,
                        aiScanState = AiScanState.Idle
                    )
                }
                showToast("تم فتح ${item.name}.")
            } catch (e: Exception) {
                Log.e(TAG, "Failed to open workspace xlsx", e)
                showToast(e.localizedMessage ?: "تعذر فتح ملف الإكسل.", isError = true)
            }
        }
    }

    fun selectSheet(sheetName: String) {
        _uiState.update { it.copy(activeSheetName = sheetName) }
    }

    fun createManualClass(className: String) {
        val cleanName = className.trim().ifBlank { "قسم جديد" }
        val settings = _uiState.value.config.settings
        val banner = "وثيقة حجز النقاط — الفوج التربوي: $cleanName — مادة: ${settings.subject}"
        val newSheet = ClassSheet(
            sheetName = cleanName,
            banner = banner,
            students = listOf(
                StudentGrade(
                    rowIndex = 9,
                    matricule = "1001",
                    nom = "تلميذ",
                    prenom = "أول"
                )
            )
        )
        val currentWb = _uiState.value.loadedWorkbook
        val updatedWb = if (currentWb == null) {
            LoadedWorkbook(fileName = "${cleanName}.xlsx", sheets = listOf(newSheet))
        } else {
            currentWb.copy(sheets = currentWb.sheets + newSheet)
        }
        _uiState.update {
            it.copy(loadedWorkbook = updatedWb, activeSheetName = cleanName)
        }
        showToast("تم إنشاء القسم «$cleanName».")
    }

    fun addStudentToActiveClass(nom: String, prenom: String, matricule: String) {
        val wb = _uiState.value.loadedWorkbook ?: run {
            createManualClass("القسم 1")
            _uiState.value.loadedWorkbook ?: return
        }
        val sheet = _uiState.value.activeSheet ?: return
        val nextRow = (sheet.students.maxOfOrNull { it.rowIndex } ?: 8) + 1
        val newStudent = StudentGrade(
            rowIndex = nextRow,
            matricule = matricule.trim().ifBlank { nextRow.toString() },
            nom = nom.trim(),
            prenom = prenom.trim()
        )
        val updatedSheets = wb.sheets.map { s ->
            if (s.sheetName == sheet.sheetName) s.copy(students = s.students + newStudent) else s
        }
        _uiState.update { it.copy(loadedWorkbook = wb.copy(sheets = updatedSheets)) }
        showToast("تمت إضافة التلميذ ${newStudent.fullName}.")
    }

    fun updateStudentGrade(rowIndex: Int, field: String, rawValue: String) {
        val wb = _uiState.value.loadedWorkbook ?: return
        val sheet = _uiState.value.activeSheet ?: return
        val settings = _uiState.value.config.settings
        val parsed = GradeCalculator.parseGradeInput(rawValue)

        val updatedSheets = wb.sheets.map { s ->
            if (s.sheetName != sheet.sheetName) s
            else {
                val updatedStudents = s.students.map { st ->
                    if (st.rowIndex != rowIndex) st
                    else {
                        val next = when (field) {
                            "eval" -> st.copy(eval = parsed)
                            "devoir" -> st.copy(devoir = parsed)
                            "examen" -> st.copy(examen = parsed)
                            else -> st
                        }
                        val avg = GradeCalculator.computeAverage(next.eval, next.devoir, next.examen, settings)
                        val obs = GradeCalculator.getAppreciation(avg, settings.interfaceLanguage).text
                        next.copy(appreciation = obs)
                    }
                }
                s.copy(students = updatedStudents)
            }
        }
        _uiState.update { it.copy(loadedWorkbook = wb.copy(sheets = updatedSheets)) }
    }

    fun applyAppreciationsToActive() {
        val wb = _uiState.value.loadedWorkbook ?: return
        val sheet = _uiState.value.activeSheet ?: return
        val settings = _uiState.value.config.settings
        val updatedSheets = wb.sheets.map { s ->
            if (s.sheetName != sheet.sheetName) s
            else {
                s.copy(
                    students = s.students.map { st ->
                        val avg = GradeCalculator.computeAverage(st.eval, st.devoir, st.examen, settings)
                        st.copy(appreciation = GradeCalculator.getAppreciation(avg, settings.interfaceLanguage).text)
                    }
                )
            }
        }
        _uiState.update { it.copy(loadedWorkbook = wb.copy(sheets = updatedSheets)) }
        showToast("تم تحديث التقديرات لجميع التلاميذ.")
    }

    fun clearActiveGrades() {
        val wb = _uiState.value.loadedWorkbook ?: return
        val sheet = _uiState.value.activeSheet ?: return
        val updatedSheets = wb.sheets.map { s ->
            if (s.sheetName != sheet.sheetName) s
            else {
                s.copy(
                    students = s.students.map { st ->
                        st.copy(eval = null, devoir = null, examen = null, appreciation = "")
                    }
                )
            }
        }
        _uiState.update { it.copy(loadedWorkbook = wb.copy(sheets = updatedSheets)) }
        showToast("تم مسح نقاط القسم الحالي.")
    }

    private fun recalculateAllAppreciations(settings: TeacherSettings) {
        val wb = _uiState.value.loadedWorkbook ?: return
        val updatedSheets = wb.sheets.map { s ->
            s.copy(
                students = s.students.map { st ->
                    val avg = GradeCalculator.computeAverage(st.eval, st.devoir, st.examen, settings)
                    st.copy(appreciation = GradeCalculator.getAppreciation(avg, settings.interfaceLanguage).text)
                }
            )
        }
        _uiState.update { it.copy(loadedWorkbook = wb.copy(sheets = updatedSheets)) }
    }

    fun exportWorkbookToEnabledFolders(targetFolderId: String? = null) {
        val wb = _uiState.value.loadedWorkbook ?: run {
            showToast("لا يوجد كشف نقاط محمّل للتصدير.", isError = true)
            return
        }
        viewModelScope.launch {
            try {
                val cfg = _uiState.value.config
                val bytes = ExcelWorkbookManager.exportXlsx(wb, wb.sheets, cfg.settings)
                val baseName = wb.fileName.removeSuffix(".xlsx").removeSuffix(".XLSX")
                val outName = "${baseName}_مملوء.xlsx"
                val outcomes = configRepository.saveFileToEnabledFolders(
                    config = cfg,
                    desiredFileName = outName,
                    mimeType = "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
                    bytes = bytes,
                    targetFolderId = targetFolderId
                )
                refreshFolderValidationAndFiles()
                val savedCount = outcomes.count { it.status == SaveStatus.SAVED }
                val skippedCount = outcomes.count { it.status == SaveStatus.SKIPPED }
                val summary = when {
                    savedCount > 0 -> "تم حفظ الملف في $savedCount مجلدات مفعّلة."
                    skippedCount > 0 -> "تم تخطي الحفظ لأن الملف موجود مسبقاً (حسب إعداداتك)."
                    else -> outcomes.firstOrNull()?.message ?: "تعذر حفظ الملف."
                }
                showToast(summary, isError = savedCount == 0 && skippedCount == 0)
            } catch (e: Exception) {
                Log.e(TAG, "Export failed", e)
                showToast("حدث خطأ أثناء تصدير ملف الإكسل.", isError = true)
            }
        }
    }

    fun buildExportPackage(): Pair<String, ByteArray>? {
        val wb = _uiState.value.loadedWorkbook ?: return null
        val bytes = ExcelWorkbookManager.exportXlsx(wb, wb.sheets, _uiState.value.config.settings)
        val outName = "${wb.fileName.removeSuffix(".xlsx")}_مملوء.xlsx"
        return outName to bytes
    }

    // --- AI Grade Sheet Scanner ---

    fun addScannedImages(uris: List<Uri>) {
        if (uris.isEmpty()) return
        _uiState.update { state ->
            val combined = (state.selectedImageUris + uris).distinct()
            state.copy(selectedImageUris = combined, aiScanState = AiScanState.Idle)
        }
    }

    fun removeScannedImage(uri: Uri) {
        _uiState.update { state ->
            state.copy(selectedImageUris = state.selectedImageUris.filterNot { it == uri })
        }
    }

    fun clearScannedImages() {
        _uiState.update { it.copy(selectedImageUris = emptyList(), aiScanState = AiScanState.Idle) }
    }

    fun scanImagesWithAi() {
        val wb = _uiState.value.loadedWorkbook
        val sheet = _uiState.value.activeSheet
        val uris = _uiState.value.selectedImageUris
        if (wb == null || sheet == null || sheet.students.isEmpty()) {
            showToast("يرجى تحميل قسم يحتوي على قائمة تلاميذ أولاً.", isError = true)
            return
        }
        if (uris.isEmpty()) {
            showToast("يرجى اختيار صورة أو التقاط صورة لكشف النقاط أولاً.", isError = true)
            return
        }

        viewModelScope.launch {
            _uiState.update { it.copy(aiScanState = AiScanState.Scanning) }
            try {
                val settings = _uiState.value.config.settings
                val extracted = aiScanner.scanGradeSheets(
                    className = sheet.sheetName,
                    subject = settings.subject,
                    students = sheet.students,
                    imageUris = uris
                )
                val byRow = extracted.associateBy { it.row }
                var matchedCount = 0
                val updatedSheets = wb.sheets.map { s ->
                    if (s.sheetName != sheet.sheetName) s
                    else {
                        s.copy(
                            students = s.students.map { st ->
                                val hit = byRow[st.rowIndex]
                                if (hit != null) {
                                    matchedCount++
                                    val avg = GradeCalculator.computeAverage(
                                        hit.eval, hit.devoir, hit.examen, settings
                                    )
                                    st.copy(
                                        eval = hit.eval,
                                        devoir = hit.devoir,
                                        examen = hit.examen,
                                        appreciation = GradeCalculator.getAppreciation(
                                            avg, settings.interfaceLanguage
                                        ).text
                                    )
                                } else {
                                    st
                                }
                            }
                        )
                    }
                }
                _uiState.update {
                    it.copy(
                        loadedWorkbook = wb.copy(sheets = updatedSheets),
                        aiScanState = AiScanState.Success(matchedCount)
                    )
                }
                showToast("تم استخراج ومطابقة نقاط $matchedCount تلميذ بنجاح.")
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "AI scan timed out", e)
                _uiState.update {
                    it.copy(aiScanState = AiScanState.Error("انتهت مهلة الاتصال بالذكاء الاصطناعي. تحقق من الإنترنت وحاول مجدداً."))
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "AI scan failed", e)
                _uiState.update {
                    it.copy(
                        aiScanState = AiScanState.Error(
                            e.localizedMessage ?: "تعذر تحليل الصور. تأكد من وضوح الصورة والاتصال بالإنترنت."
                        )
                    )
                }
            }
        }
    }
}

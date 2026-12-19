package com.example.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.DictionaryCategory
import com.example.data.local.DictionaryEntry
import com.example.data.local.ModelDownloadState
import com.example.data.local.TranslationDirection
import com.example.data.local.TranslationHistoryItem
import com.example.data.local.TranslatorDatabase
import com.example.data.local.TranslatorRepository
import com.example.translation.TextToSpeechManager
import com.example.translation.TranslationManager
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class LibrarySubTab { DICTIONARY, HISTORY }

data class TranslatorUiState(
    val direction: TranslationDirection = TranslationDirection.FR_TO_AR,
    val sourceText: String = "",
    val translatedText: String = "",
    val translationEngineLabel: String = "", // "MLKIT" or "DICTIONARY"
    val isTranslating: Boolean = false,
    val currentHistoryId: Long? = null,
    val isCurrentFavorite: Boolean = false,
    val dictionaryMatches: List<DictionaryEntry> = emptyList(),
    val modelState: ModelDownloadState = ModelDownloadState.Checking,
    val wifiOnlyDownload: Boolean = false,
    val totalDictionaryCount: Int = 0,
    val isSeedingDictionary: Boolean = false,
    val seedingProgressCount: Int = 0,
    val librarySubTab: LibrarySubTab = LibrarySubTab.DICTIONARY,
    val librarySearchQuery: String = "",
    val selectedCategory: DictionaryCategory = DictionaryCategory.ALL,
    val favoritesSearchQuery: String = "",
    val snackbarMessage: String? = null
)

@OptIn(FlowPreview::class, ExperimentalCoroutinesApi::class)
class TranslatorViewModel(application: Application) : AndroidViewModel(application) {

    private val database = TranslatorDatabase.getInstance(application.applicationContext)
    private val repository = TranslatorRepository(application.applicationContext, database)
    private val translationManager = TranslationManager()
    private val ttsManager = TextToSpeechManager(application.applicationContext)

    private val _uiState = MutableStateFlow(TranslatorUiState())
    val uiState: StateFlow<TranslatorUiState> = _uiState.asStateFlow()

    val isSpeaking: StateFlow<Boolean> = ttsManager.isSpeaking

    private val libraryQueryFlow = MutableStateFlow("")
    private val libraryCategoryFlow = MutableStateFlow(DictionaryCategory.ALL)
    private val favoritesQueryFlow = MutableStateFlow("")

    val dictionaryEntries: StateFlow<List<DictionaryEntry>> =
        combine(
            libraryQueryFlow.debounce(150),
            libraryCategoryFlow
        ) { query, category -> query to category }
            .flatMapLatest { (query, category) ->
                repository.searchDictionary(query, category)
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val historyItems: StateFlow<List<TranslationHistoryItem>> =
        libraryQueryFlow.debounce(150)
            .flatMapLatest { query ->
                repository.searchHistory(query)
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val favoriteHistoryItems: StateFlow<List<TranslationHistoryItem>> =
        favoritesQueryFlow.debounce(150)
            .flatMapLatest { query ->
                repository.getFavoriteHistory(query)
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val favoriteDictionaryEntries: StateFlow<List<DictionaryEntry>> =
        favoritesQueryFlow.debounce(150)
            .flatMapLatest { query ->
                repository.getFavoriteDictionaryEntries(query)
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private var debounceTranslationJob: Job? = null

    init {
        initializeDatabaseAndModels()
    }

    private fun initializeDatabaseAndModels() {
        viewModelScope.launch {
            val existing = repository.getDictionaryCount()
            if (existing == 0) {
                _uiState.update { it.copy(isSeedingDictionary = true, seedingProgressCount = 0) }
            }
            val total = repository.ensureDictionarySeeded { count ->
                _uiState.update { it.copy(seedingProgressCount = count) }
            }
            _uiState.update {
                it.copy(
                    isSeedingDictionary = false,
                    totalDictionaryCount = total
                )
            }
        }
        checkModelsStatus()
    }

    fun checkModelsStatus() {
        viewModelScope.launch {
            _uiState.update { it.copy(modelState = ModelDownloadState.Checking) }
            val ready = translationManager.areBothModelsDownloaded()
            _uiState.update {
                it.copy(
                    modelState = if (ready) ModelDownloadState.Ready else ModelDownloadState.NotDownloaded
                )
            }
        }
    }

    fun toggleWifiOnlyDownload(enabled: Boolean) {
        _uiState.update { it.copy(wifiOnlyDownload = enabled) }
    }

    fun downloadOfflineModels() {
        if (_uiState.value.modelState is ModelDownloadState.Downloading) return
        viewModelScope.launch {
            _uiState.update { it.copy(modelState = ModelDownloadState.Downloading) }
            val result = translationManager.downloadModels(wifiOnly = _uiState.value.wifiOnlyDownload)
            result.onSuccess {
                _uiState.update {
                    it.copy(
                        modelState = ModelDownloadState.Ready,
                        snackbarMessage = "تم تحميل نموذجي الفرنسية والعربية بنجاح! التطبيق جاهز 100% بدون إنترنت."
                    )
                }
                if (_uiState.value.sourceText.isNotBlank()) {
                    executeTranslation(saveToHistory = false)
                }
            }.onFailure { err ->
                _uiState.update {
                    it.copy(
                        modelState = ModelDownloadState.Error(
                            err.localizedMessage ?: "تعذر تحميل النماذج. تحقق من الاتصال بالإنترنت وأعد المحاولة."
                        )
                    )
                }
            }
        }
    }

    fun onSourceTextChange(newText: String) {
        _uiState.update {
            it.copy(
                sourceText = newText,
                isCurrentFavorite = false,
                currentHistoryId = null
            )
        }
        debounceTranslationJob?.cancel()
        if (newText.isBlank()) {
            _uiState.update {
                it.copy(
                    translatedText = "",
                    translationEngineLabel = "",
                    dictionaryMatches = emptyList(),
                    isTranslating = false
                )
            }
            return
        }
        debounceTranslationJob = viewModelScope.launch {
            delay(350)
            executeTranslation(saveToHistory = false)
        }
    }

    fun swapDirection() {
        debounceTranslationJob?.cancel()
        _uiState.update { current ->
            val nextDirection = current.direction.toggle()
            val carryText = current.translatedText.takeIf { it.isNotBlank() } ?: current.sourceText
            current.copy(
                direction = nextDirection,
                sourceText = carryText,
                translatedText = "",
                translationEngineLabel = "",
                currentHistoryId = null,
                isCurrentFavorite = false
            )
        }
        if (_uiState.value.sourceText.isNotBlank()) {
            debounceTranslationJob = viewModelScope.launch {
                executeTranslation(saveToHistory = false)
            }
        }
    }

    fun clearSourceText() {
        debounceTranslationJob?.cancel()
        ttsManager.stop()
        _uiState.update {
            it.copy(
                sourceText = "",
                translatedText = "",
                translationEngineLabel = "",
                dictionaryMatches = emptyList(),
                isTranslating = false,
                currentHistoryId = null,
                isCurrentFavorite = false
            )
        }
    }

    fun translateNow() {
        debounceTranslationJob?.cancel()
        if (_uiState.value.sourceText.isBlank()) {
            showSnackbar("أدخل كلمة أو جملة للترجمة أولاً.")
            return
        }
        viewModelScope.launch {
            executeTranslation(saveToHistory = true)
        }
    }

    private suspend fun executeTranslation(saveToHistory: Boolean) {
        val state = _uiState.value
        val input = state.sourceText.trim()
        if (input.isEmpty()) return

        _uiState.update { it.copy(isTranslating = true) }

        // Always query the instant local dictionary first for related words, synonyms, and examples
        val matches = repository.findDictionaryMatches(input)
        val exactMatch = matches.firstOrNull { entry ->
            when (state.direction) {
                TranslationDirection.FR_TO_AR -> entry.french.equals(input, ignoreCase = true)
                TranslationDirection.AR_TO_FR -> entry.arabic.split("/").any { part ->
                    part.trim() == input
                } || entry.arabic.trim() == input
            }
        }

        var outputText = ""
        var engineUsed = ""

        if (state.modelState is ModelDownloadState.Ready) {
            val mlResult = translationManager.translateOffline(input, state.direction)
            mlResult.onSuccess { translated ->
                outputText = translated
                engineUsed = "MLKIT"
            }.onFailure {
                // Graceful fallback to local dictionary if ML Kit fails unexpectedly
                if (exactMatch != null) {
                    outputText = if (state.direction == TranslationDirection.FR_TO_AR) {
                        exactMatch.arabic
                    } else {
                        exactMatch.french
                    }
                    engineUsed = "DICTIONARY"
                }
            }
        } else {
            // Instant offline dictionary response even before downloading ML Kit models
            if (exactMatch != null) {
                outputText = if (state.direction == TranslationDirection.FR_TO_AR) {
                    exactMatch.arabic
                } else {
                    exactMatch.french
                }
                engineUsed = "DICTIONARY"
            } else if (matches.isNotEmpty()) {
                val top = matches.first()
                outputText = if (state.direction == TranslationDirection.FR_TO_AR) {
                    top.arabic
                } else {
                    top.french
                }
                engineUsed = "DICTIONARY"
            }
        }

        var historyId = state.currentHistoryId
        var isFav = state.isCurrentFavorite
        if (saveToHistory && outputText.isNotBlank()) {
            val saved = repository.saveHistory(
                sourceText = input,
                translatedText = outputText,
                direction = state.direction,
                sourceEngine = engineUsed.ifBlank { "DICTIONARY" }
            )
            historyId = saved.id
            isFav = saved.isFavorite
        }

        _uiState.update {
            it.copy(
                translatedText = outputText,
                translationEngineLabel = engineUsed,
                dictionaryMatches = matches,
                isTranslating = false,
                currentHistoryId = historyId,
                isCurrentFavorite = isFav
            )
        }
    }

    fun toggleCurrentTranslationFavorite() {
        val state = _uiState.value
        if (state.sourceText.isBlank() || state.translatedText.isBlank()) return
        viewModelScope.launch {
            val existingId = state.currentHistoryId
            if (existingId != null) {
                val nextFav = !state.isCurrentFavorite
                repository.toggleHistoryFavorite(existingId, nextFav)
                _uiState.update {
                    it.copy(
                        isCurrentFavorite = nextFav,
                        snackbarMessage = if (nextFav) "تمت الإضافة إلى المفضلة." else "تمت الإزالة من المفضلة."
                    )
                }
            } else {
                val saved = repository.saveHistory(
                    sourceText = state.sourceText,
                    translatedText = state.translatedText,
                    direction = state.direction,
                    sourceEngine = state.translationEngineLabel.ifBlank { "DICTIONARY" }
                )
                repository.toggleHistoryFavorite(saved.id, true)
                _uiState.update {
                    it.copy(
                        currentHistoryId = saved.id,
                        isCurrentFavorite = true,
                        snackbarMessage = "تم الحفظ في المفضلة."
                    )
                }
            }
        }
    }

    fun loadDictionaryEntryIntoTranslator(entry: DictionaryEntry) {
        debounceTranslationJob?.cancel()
        _uiState.update {
            it.copy(
                direction = TranslationDirection.FR_TO_AR,
                sourceText = entry.french,
                translatedText = entry.arabic,
                translationEngineLabel = "DICTIONARY",
                dictionaryMatches = listOf(entry),
                currentHistoryId = null,
                isCurrentFavorite = false
            )
        }
    }

    fun loadHistoryIntoTranslator(item: TranslationHistoryItem) {
        debounceTranslationJob?.cancel()
        val dir = if (item.direction == TranslationDirection.AR_TO_FR.name) {
            TranslationDirection.AR_TO_FR
        } else {
            TranslationDirection.FR_TO_AR
        }
        _uiState.update {
            it.copy(
                direction = dir,
                sourceText = item.sourceText,
                translatedText = item.translatedText,
                translationEngineLabel = item.sourceEngine,
                currentHistoryId = item.id,
                isCurrentFavorite = item.isFavorite
            )
        }
    }

    fun setLibrarySubTab(tab: LibrarySubTab) {
        _uiState.update { it.copy(librarySubTab = tab) }
    }

    fun setLibrarySearchQuery(query: String) {
        _uiState.update { it.copy(librarySearchQuery = query) }
        libraryQueryFlow.value = query
    }

    fun setSelectedCategory(category: DictionaryCategory) {
        _uiState.update { it.copy(selectedCategory = category) }
        libraryCategoryFlow.value = category
    }

    fun setFavoritesSearchQuery(query: String) {
        _uiState.update { it.copy(favoritesSearchQuery = query) }
        favoritesQueryFlow.value = query
    }

    fun toggleDictionaryFavorite(entry: DictionaryEntry) {
        viewModelScope.launch {
            repository.toggleDictionaryFavorite(entry.id, !entry.isFavorite)
        }
    }

    fun toggleHistoryFavorite(item: TranslationHistoryItem) {
        viewModelScope.launch {
            repository.toggleHistoryFavorite(item.id, !item.isFavorite)
            if (_uiState.value.currentHistoryId == item.id) {
                _uiState.update { it.copy(isCurrentFavorite = !item.isFavorite) }
            }
        }
    }

    fun deleteHistoryItem(item: TranslationHistoryItem) {
        viewModelScope.launch {
            repository.deleteHistoryItem(item.id)
            if (_uiState.value.currentHistoryId == item.id) {
                _uiState.update { it.copy(currentHistoryId = null, isCurrentFavorite = false) }
            }
        }
    }

    fun clearHistory(keepFavorites: Boolean = true) {
        viewModelScope.launch {
            if (keepFavorites) {
                repository.clearNonFavoriteHistory()
                showSnackbar("تم مسح السجل مع الاحتفاظ بالمفضلة.")
            } else {
                repository.clearAllHistory()
                showSnackbar("تم مسح السجل بالكامل.")
            }
        }
    }

    fun speakText(text: String, languageCode: String) {
        val error = ttsManager.speak(text, languageCode)
        if (error != null) {
            showSnackbar(error)
        }
    }

    fun stopSpeaking() {
        ttsManager.stop()
    }

    fun showSnackbar(message: String) {
        _uiState.update { it.copy(snackbarMessage = message) }
    }

    fun clearSnackbar() {
        _uiState.update { it.copy(snackbarMessage = null) }
    }

    override fun onCleared() {
        super.onCleared()
        translationManager.close()
        ttsManager.shutdown()
    }
}

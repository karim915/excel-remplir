package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Translate
import androidx.compose.material.icons.outlined.MenuBook
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material.icons.outlined.Translate
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.ui.TranslatorViewModel
import com.example.ui.screens.DictionaryHistoryScreen
import com.example.ui.screens.FavoritesScreen
import com.example.ui.screens.TranslateScreen
import com.example.ui.theme.MotarjimTheme

enum class MotarjimTab(
    val route: String,
    val labelAr: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
) {
    TRANSLATE("translate", "الترجمة", Icons.Filled.Translate, Icons.Outlined.Translate),
    LIBRARY("library", "القاموس والسجل", Icons.Filled.MenuBook, Icons.Outlined.MenuBook),
    FAVORITES("favorites", "المفضلة", Icons.Filled.Star, Icons.Outlined.StarOutline)
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            MotarjimTheme {
                MotarjimApp()
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MotarjimApp(
    viewModel: TranslatorViewModel = viewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val dictionaryEntries by viewModel.dictionaryEntries.collectAsStateWithLifecycle()
    val historyItems by viewModel.historyItems.collectAsStateWithLifecycle()
    val favoriteHistory by viewModel.favoriteHistoryItems.collectAsStateWithLifecycle()
    val favoriteDictionary by viewModel.favoriteDictionaryEntries.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }
    var currentTab by rememberSaveable { mutableStateOf(MotarjimTab.TRANSLATE) }

    LaunchedEffect(uiState.snackbarMessage) {
        val message = uiState.snackbarMessage
        if (!message.isNullOrBlank()) {
            snackbarHostState.showSnackbar(message)
            viewModel.clearSnackbar()
        }
    }

    BackHandler(enabled = currentTab != MotarjimTab.TRANSLATE) {
        currentTab = MotarjimTab.TRANSLATE
    }

    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val useRail = maxWidth >= 600.dp

            Scaffold(
                contentWindowInsets = WindowInsets.safeDrawing,
                snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
                topBar = {
                    CenterAlignedTopAppBar(
                        title = {
                            Text(
                                text = "مترجمي • فرنسي ⇄ عربي",
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold
                            )
                        },
                        colors = TopAppBarDefaults.centerAlignedTopAppBarColors(
                            containerColor = MaterialTheme.colorScheme.background
                        )
                    )
                },
                bottomBar = {
                    if (!useRail) {
                        NavigationBar {
                            MotarjimTab.entries.forEach { tab ->
                                val selected = currentTab == tab
                                NavigationBarItem(
                                    selected = selected,
                                    onClick = { currentTab = tab },
                                    icon = {
                                        Icon(
                                            imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                            contentDescription = tab.labelAr
                                        )
                                    },
                                    label = { Text(tab.labelAr) },
                                    modifier = Modifier.testTag("nav_${tab.route}")
                                )
                            }
                        }
                    }
                }
            ) { innerPadding ->
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                ) {
                    if (useRail) {
                        NavigationRail(modifier = Modifier.fillMaxHeight()) {
                            MotarjimTab.entries.forEach { tab ->
                                val selected = currentTab == tab
                                NavigationRailItem(
                                    selected = selected,
                                    onClick = { currentTab = tab },
                                    icon = {
                                        Icon(
                                            imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                            contentDescription = tab.labelAr
                                        )
                                    },
                                    label = { Text(tab.labelAr) },
                                    modifier = Modifier.testTag("nav_${tab.route}")
                                )
                            }
                        }
                    }

                    Box(modifier = Modifier.weight(1f).fillMaxSize()) {
                        when (currentTab) {
                            MotarjimTab.TRANSLATE -> TranslateScreen(
                                uiState = uiState,
                                onSourceTextChange = viewModel::onSourceTextChange,
                                onSwapDirection = viewModel::swapDirection,
                                onClearText = viewModel::clearSourceText,
                                onTranslateNow = viewModel::translateNow,
                                onDownloadModels = viewModel::downloadOfflineModels,
                                onToggleFavorite = viewModel::toggleCurrentTranslationFavorite,
                                onToggleDictionaryFavorite = viewModel::toggleDictionaryFavorite,
                                onSelectDictionaryEntry = viewModel::loadDictionaryEntryIntoTranslator,
                                onSpeak = viewModel::speakText,
                                onNotify = viewModel::showSnackbar
                            )

                            MotarjimTab.LIBRARY -> DictionaryHistoryScreen(
                                uiState = uiState,
                                dictionaryEntries = dictionaryEntries,
                                historyItems = historyItems,
                                onSelectSubTab = viewModel::setLibrarySubTab,
                                onSearchQueryChange = viewModel::setLibrarySearchQuery,
                                onSelectCategory = viewModel::setSelectedCategory,
                                onToggleDictionaryFavorite = viewModel::toggleDictionaryFavorite,
                                onOpenDictionaryEntry = { entry ->
                                    viewModel.loadDictionaryEntryIntoTranslator(entry)
                                    currentTab = MotarjimTab.TRANSLATE
                                },
                                onToggleHistoryFavorite = viewModel::toggleHistoryFavorite,
                                onDeleteHistoryItem = viewModel::deleteHistoryItem,
                                onClearHistory = viewModel::clearHistory,
                                onOpenHistoryItem = { item ->
                                    viewModel.loadHistoryIntoTranslator(item)
                                    currentTab = MotarjimTab.TRANSLATE
                                },
                                onSpeak = viewModel::speakText,
                                onNotify = viewModel::showSnackbar
                            )

                            MotarjimTab.FAVORITES -> FavoritesScreen(
                                uiState = uiState,
                                favoriteHistory = favoriteHistory,
                                favoriteDictionary = favoriteDictionary,
                                onSearchQueryChange = viewModel::setFavoritesSearchQuery,
                                onToggleHistoryFavorite = viewModel::toggleHistoryFavorite,
                                onToggleDictionaryFavorite = viewModel::toggleDictionaryFavorite,
                                onOpenHistoryItem = { item ->
                                    viewModel.loadHistoryIntoTranslator(item)
                                    currentTab = MotarjimTab.TRANSLATE
                                },
                                onOpenDictionaryEntry = { entry ->
                                    viewModel.loadDictionaryEntryIntoTranslator(entry)
                                    currentTab = MotarjimTab.TRANSLATE
                                },
                                onSpeak = viewModel::speakText,
                                onNotify = viewModel::showSnackbar
                            )
                        }
                    }
                }
            }
        }
    }
}

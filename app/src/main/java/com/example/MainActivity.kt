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
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.TableChart
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.TableChart
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.ai.configureAppCheck
import com.example.config.InterfaceLanguage
import com.example.ui.AppStrings
import com.example.ui.TeacherViewModel
import com.example.ui.screens.AiScannerScreen
import com.example.ui.screens.FoldersScreen
import com.example.ui.screens.GradesScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.SetupWizardScreen
import com.example.ui.theme.TeacherAssistantTheme

enum class AppDestination(
    val route: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
) {
    GRADES("grades", Icons.Filled.TableChart, Icons.Outlined.TableChart),
    SCANNER("scanner", Icons.Filled.AutoAwesome, Icons.Outlined.AutoAwesome),
    FOLDERS("folders", Icons.Filled.Folder, Icons.Outlined.Folder),
    SETTINGS("settings", Icons.Filled.Settings, Icons.Outlined.Settings)
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Configure Firebase App Check with launch intent before rendering UI or ViewModels.
        configureAppCheck(this, intent)

        enableEdgeToEdge()
        setContent {
            TeacherAssistantTheme {
                TeacherAssistantRoot()
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TeacherAssistantRoot(
    viewModel: TeacherViewModel = viewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val lang = uiState.config.settings.interfaceLanguage
    val layoutDir = if (lang == InterfaceLanguage.AR) LayoutDirection.Rtl else LayoutDirection.Ltr
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }

    var currentTab by rememberSaveable { mutableStateOf(AppDestination.GRADES) }

    LaunchedEffect(uiState.toastMessage) {
        val msg = uiState.toastMessage
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            viewModel.clearToast()
        }
    }

    CompositionLocalProvider(LocalLayoutDirection provides layoutDir) {
        if (uiState.isLoadingConfig) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
            return@CompositionLocalProvider
        }

        if (uiState.showSetupWizard) {
            SetupWizardScreen(
                initialSettings = uiState.config.settings,
                folders = uiState.config.folders,
                onPickSafFolder = viewModel::addSafFolder,
                onCreateLocalFolder = viewModel::createLocalFolder,
                onToggleFolder = viewModel::toggleFolderEnabled,
                onFinish = viewModel::completeSetupWizard
            )
            return@CompositionLocalProvider
        }

        BackHandler(enabled = currentTab != AppDestination.GRADES) {
            currentTab = AppDestination.GRADES
        }

        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val useRail = maxWidth >= 600.dp

            Scaffold(
                contentWindowInsets = WindowInsets.safeDrawing,
                snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
                topBar = {
                    CenterAlignedTopAppBar(
                        title = {
                            Text(
                                text = AppStrings.appTitle(lang),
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
                            AppDestination.entries.forEach { dest ->
                                val label = destinationLabel(dest, lang)
                                val selected = currentTab == dest
                                NavigationBarItem(
                                    selected = selected,
                                    onClick = { currentTab = dest },
                                    icon = {
                                        Icon(
                                            imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                            contentDescription = label
                                        )
                                    },
                                    label = { Text(label) },
                                    modifier = Modifier.testTag("nav_${dest.route}")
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
                            AppDestination.entries.forEach { dest ->
                                val label = destinationLabel(dest, lang)
                                val selected = currentTab == dest
                                NavigationRailItem(
                                    selected = selected,
                                    onClick = { currentTab = dest },
                                    icon = {
                                        Icon(
                                            imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                            contentDescription = label
                                        )
                                    },
                                    label = { Text(label) },
                                    modifier = Modifier.testTag("nav_${dest.route}")
                                )
                            }
                        }
                    }

                    Box(modifier = Modifier.weight(1f).fillMaxSize()) {
                        when (currentTab) {
                            AppDestination.GRADES -> GradesScreen(
                                uiState = uiState,
                                onLoadXlsxUri = viewModel::loadXlsxFromUri,
                                onLoadDemo = viewModel::loadDemoClass,
                                onSelectSheet = viewModel::selectSheet,
                                onCreateClass = viewModel::createManualClass,
                                onAddStudent = viewModel::addStudentToActiveClass,
                                onUpdateGrade = viewModel::updateStudentGrade,
                                onApplyAppreciations = viewModel::applyAppreciationsToActive,
                                onClearGrades = viewModel::clearActiveGrades,
                                onExportToFolders = { viewModel.exportWorkbookToEnabledFolders() },
                                onExportToSafDocument = { targetUri ->
                                    val pkg = viewModel.buildExportPackage()
                                    if (pkg != null) {
                                        context.contentResolver.openOutputStream(targetUri)?.use { out ->
                                            out.write(pkg.second)
                                        }
                                    }
                                },
                                onNavigateToScanner = { currentTab = AppDestination.SCANNER }
                            )

                            AppDestination.SCANNER -> AiScannerScreen(
                                uiState = uiState,
                                onAddImages = viewModel::addScannedImages,
                                onRemoveImage = viewModel::removeScannedImage,
                                onClearImages = viewModel::clearScannedImages,
                                onScanWithAi = viewModel::scanImagesWithAi,
                                onViewGradesAfterScan = { currentTab = AppDestination.GRADES }
                            )

                            AppDestination.FOLDERS -> FoldersScreen(
                                uiState = uiState,
                                onAddSafFolder = viewModel::addSafFolder,
                                onCreateLocalFolder = viewModel::createLocalFolder,
                                onToggleFolderEnabled = viewModel::toggleFolderEnabled,
                                onUpdateFolderInfo = viewModel::updateFolderInfo,
                                onRemoveFolder = viewModel::removeFolder,
                                onRefreshFolders = viewModel::refreshFolderValidationAndFiles,
                                onOpenWorkspaceExcel = { item ->
                                    viewModel.loadXlsxFromWorkspaceFile(item)
                                    currentTab = AppDestination.GRADES
                                },
                                onDeleteWorkspaceFile = viewModel::deleteWorkspaceFile
                            )

                            AppDestination.SETTINGS -> SettingsScreen(
                                uiState = uiState,
                                onUpdateSettings = viewModel::updateSettings,
                                onRerunSetupWizard = viewModel::openSetupWizard,
                                onImportConfigJson = viewModel::importConfigJson
                            )
                        }
                    }
                }
            }
        }
    }
}

private fun destinationLabel(dest: AppDestination, lang: InterfaceLanguage): String = when (dest) {
    AppDestination.GRADES -> AppStrings.navGrades(lang)
    AppDestination.SCANNER -> AppStrings.navScanner(lang)
    AppDestination.FOLDERS -> AppStrings.navFolders(lang)
    AppDestination.SETTINGS -> AppStrings.navSettings(lang)
}

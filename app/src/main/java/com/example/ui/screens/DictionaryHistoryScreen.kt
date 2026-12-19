package com.example.ui.screens

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import com.example.data.local.DictionaryCategory
import com.example.data.local.DictionaryEntry
import com.example.data.local.TranslationHistoryItem
import com.example.ui.LibrarySubTab
import com.example.ui.TranslatorUiState
import com.example.ui.components.DictionaryEntryCard
import com.example.ui.components.HistoryItemCard
import com.example.ui.components.shareTranslationText

@Composable
fun DictionaryHistoryScreen(
    uiState: TranslatorUiState,
    dictionaryEntries: List<DictionaryEntry>,
    historyItems: List<TranslationHistoryItem>,
    onSelectSubTab: (LibrarySubTab) -> Unit,
    onSearchQueryChange: (String) -> Unit,
    onSelectCategory: (DictionaryCategory) -> Unit,
    onToggleDictionaryFavorite: (DictionaryEntry) -> Unit,
    onOpenDictionaryEntry: (DictionaryEntry) -> Unit,
    onToggleHistoryFavorite: (TranslationHistoryItem) -> Unit,
    onDeleteHistoryItem: (TranslationHistoryItem) -> Unit,
    onClearHistory: (Boolean) -> Unit,
    onOpenHistoryItem: (TranslationHistoryItem) -> Unit,
    onSpeak: (String, String) -> Unit,
    onNotify: (String) -> Unit
) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    var showClearDialog by remember { mutableStateOf(false) }

    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 820.dp)
                .fillMaxSize()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Segmented Switcher: Dictionary vs History
            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                SegmentedButton(
                    selected = uiState.librarySubTab == LibrarySubTab.DICTIONARY,
                    onClick = { onSelectSubTab(LibrarySubTab.DICTIONARY) },
                    shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2),
                    icon = { Icon(Icons.Filled.MenuBook, contentDescription = null) },
                    modifier = Modifier.testTag("tab_dictionary_segment")
                ) {
                    Text("القاموس (${uiState.totalDictionaryCount})")
                }
                SegmentedButton(
                    selected = uiState.librarySubTab == LibrarySubTab.HISTORY,
                    onClick = { onSelectSubTab(LibrarySubTab.HISTORY) },
                    shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2),
                    icon = { Icon(Icons.Filled.History, contentDescription = null) },
                    modifier = Modifier.testTag("tab_history_segment")
                ) {
                    Text("السجل (${historyItems.size})")
                }
            }

            // Instant Search Bar
            OutlinedTextField(
                value = uiState.librarySearchQuery,
                onValueChange = onSearchQueryChange,
                placeholder = {
                    Text(
                        if (uiState.librarySubTab == LibrarySubTab.DICTIONARY) {
                            "ابحث بالفرنسية أو العربية أو المرادفات..."
                        } else {
                            "ابحث في سجل الترجمات السابقة..."
                        }
                    )
                },
                leadingIcon = { Icon(Icons.Filled.Search, contentDescription = "بحث") },
                trailingIcon = {
                    if (uiState.librarySearchQuery.isNotEmpty()) {
                        IconButton(onClick = { onSearchQueryChange("") }) {
                            Icon(Icons.Filled.Clear, contentDescription = "مسح البحث")
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("library_search_input")
            )

            // Category Chips (Dictionary) or Clear Action (History)
            if (uiState.librarySubTab == LibrarySubTab.DICTIONARY) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    DictionaryCategory.entries.forEach { category ->
                        FilterChip(
                            selected = uiState.selectedCategory == category,
                            onClick = { onSelectCategory(category) },
                            label = { Text(category.labelAr) },
                            modifier = Modifier.testTag("cat_${category.code}")
                        )
                    }
                }
            } else if (historyItems.isNotEmpty()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    TextButton(
                        onClick = { showClearDialog = true },
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("clear_history_button")
                    ) {
                        Icon(
                            Icons.Filled.DeleteSweep,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.error
                        )
                        Spacer(Modifier.width(6.dp))
                        Text("مسح السجل", color = MaterialTheme.colorScheme.error)
                    }
                }
            }

            // Results List
            LazyColumn(
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (uiState.librarySubTab == LibrarySubTab.DICTIONARY) {
                    if (dictionaryEntries.isEmpty()) {
                        item {
                            EmptyStateBlock(
                                icon = Icons.Filled.MenuBook,
                                title = "لا توجد نتائج مطابقة",
                                subtitle = "جرّب البحث بكلمة فرنسية أو عربية أخرى أو غيّر التصنيف."
                            )
                        }
                    } else {
                        items(dictionaryEntries, key = { "dict_${it.id}" }) { entry ->
                            DictionaryEntryCard(
                                entry = entry,
                                onSpeakFrench = { onSpeak(it, "fr") },
                                onSpeakArabic = { onSpeak(it, "ar") },
                                onCopy = {
                                    clipboard.setText(AnnotatedString(it))
                                    onNotify("تم النسخ.")
                                },
                                onToggleFavorite = onToggleDictionaryFavorite,
                                onClick = { onOpenDictionaryEntry(entry) }
                            )
                        }
                    }
                } else {
                    if (historyItems.isEmpty()) {
                        item {
                            EmptyStateBlock(
                                icon = Icons.Filled.History,
                                title = "سجل الترجمات فارغ",
                                subtitle = "عند الضغط على زر «ترجمة» ستُحفظ ترجماتك هنا للرجوع إليها في أي وقت بدون إنترنت."
                            )
                        }
                    } else {
                        items(historyItems, key = { "hist_${it.id}" }) { item ->
                            HistoryItemCard(
                                item = item,
                                onSpeak = onSpeak,
                                onCopy = {
                                    clipboard.setText(AnnotatedString(it))
                                    onNotify("تم النسخ.")
                                },
                                onShare = { src, dst -> shareTranslationText(context, src, dst) },
                                onToggleFavorite = onToggleHistoryFavorite,
                                onDelete = onDeleteHistoryItem,
                                onClick = { onOpenHistoryItem(item) }
                            )
                        }
                    }
                }
            }
        }
    }

    if (showClearDialog) {
        AlertDialog(
            onDismissRequest = { showClearDialog = false },
            title = { Text("مسح سجل الترجمات") },
            text = { Text("هل ترغب في مسح السجل مع الاحتفاظ بالعناصر المحفوظة في المفضلة؟") },
            confirmButton = {
                Button(
                    onClick = {
                        onClearHistory(true)
                        showClearDialog = false
                    }
                ) {
                    Text("مسح غير المفضلة")
                }
            },
            dismissButton = {
                Row {
                    TextButton(
                        onClick = {
                            onClearHistory(false)
                            showClearDialog = false
                        }
                    ) {
                        Text("مسح الكل", color = MaterialTheme.colorScheme.error)
                    }
                    TextButton(onClick = { showClearDialog = false }) {
                        Text("إلغاء")
                    }
                }
            }
        )
    }
}

@Composable
internal fun EmptyStateBlock(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    subtitle: String
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 48.dp, horizontal = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            modifier = Modifier.size(56.dp),
            tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.6f)
        )
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface
        )
        Text(
            text = subtitle,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

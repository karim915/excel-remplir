package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.local.DictionaryEntry
import com.example.data.local.TranslationHistoryItem
import com.example.ui.TranslatorUiState
import com.example.ui.components.DictionaryEntryCard
import com.example.ui.components.HistoryItemCard
import com.example.ui.components.shareTranslationText

@Composable
fun FavoritesScreen(
    uiState: TranslatorUiState,
    favoriteHistory: List<TranslationHistoryItem>,
    favoriteDictionary: List<DictionaryEntry>,
    onSearchQueryChange: (String) -> Unit,
    onToggleHistoryFavorite: (TranslationHistoryItem) -> Unit,
    onToggleDictionaryFavorite: (DictionaryEntry) -> Unit,
    onOpenHistoryItem: (TranslationHistoryItem) -> Unit,
    onOpenDictionaryEntry: (DictionaryEntry) -> Unit,
    onSpeak: (String, String) -> Unit,
    onNotify: (String) -> Unit
) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val totalCount = favoriteHistory.size + favoriteDictionary.size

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
            OutlinedTextField(
                value = uiState.favoritesSearchQuery,
                onValueChange = onSearchQueryChange,
                placeholder = { Text("ابحث في الكلمات والجمل المفضلة...") },
                leadingIcon = { Icon(Icons.Filled.Search, contentDescription = "بحث") },
                trailingIcon = {
                    if (uiState.favoritesSearchQuery.isNotEmpty()) {
                        IconButton(onClick = { onSearchQueryChange("") }) {
                            Icon(Icons.Filled.Clear, contentDescription = "مسح البحث")
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("favorites_search_input")
            )

            LazyColumn(
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (totalCount == 0) {
                    item {
                        EmptyStateBlock(
                            icon = Icons.Filled.Star,
                            title = "لا توجد عناصر في المفضلة بعد",
                            subtitle = "اضغط على أيقونة النجمة بجانب أي ترجمة أو كلمة في القاموس لحفظها والوصول إليها بسرعة."
                        )
                    }
                } else {
                    if (favoriteHistory.isNotEmpty()) {
                        item {
                            Text(
                                text = "ترجمات محفوظة (${favoriteHistory.size})",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        items(favoriteHistory, key = { "fav_hist_${it.id}" }) { item ->
                            HistoryItemCard(
                                item = item,
                                onSpeak = onSpeak,
                                onCopy = {
                                    clipboard.setText(AnnotatedString(it))
                                    onNotify("تم النسخ.")
                                },
                                onShare = { src, dst -> shareTranslationText(context, src, dst) },
                                onToggleFavorite = onToggleHistoryFavorite,
                                onClick = { onOpenHistoryItem(item) }
                            )
                        }
                    }

                    if (favoriteDictionary.isNotEmpty()) {
                        item {
                            Text(
                                text = "كلمات القاموس المفضلة (${favoriteDictionary.size})",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.secondary,
                                modifier = Modifier.padding(top = 6.dp)
                            )
                        }
                        items(favoriteDictionary, key = { "fav_dict_${it.id}" }) { entry ->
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
                }
            }
        }
    }
}

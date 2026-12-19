package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.Translate
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.example.data.local.DictionaryEntry
import com.example.data.local.ModelDownloadState
import com.example.data.local.TranslationDirection
import com.example.ui.TranslatorUiState
import com.example.ui.components.DictionaryEntryCard
import com.example.ui.components.OfflineModelStatusBanner
import com.example.ui.components.shareTranslationText
import com.example.ui.theme.CairoFontFamily
import com.example.ui.theme.InterFontFamily
import com.example.ui.theme.StarActiveColor

@Composable
fun TranslateScreen(
    uiState: TranslatorUiState,
    onSourceTextChange: (String) -> Unit,
    onSwapDirection: () -> Unit,
    onClearText: () -> Unit,
    onTranslateNow: () -> Unit,
    onDownloadModels: () -> Unit,
    onToggleFavorite: () -> Unit,
    onToggleDictionaryFavorite: (DictionaryEntry) -> Unit,
    onSelectDictionaryEntry: (DictionaryEntry) -> Unit,
    onSpeak: (String, String) -> Unit,
    onNotify: (String) -> Unit
) {
    val context = LocalContext.current
    val clipboardManager = LocalClipboardManager.current
    val dir = uiState.direction

    var swapSpinCount by remember { mutableStateOf(0) }
    val swapRotation by animateFloatAsState(
        targetValue = swapSpinCount * 180f,
        label = "swap_arrow_rotation"
    )

    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .widthIn(max = 780.dp)
                .fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // 1. Offline ML Kit Model Status Banner
            item {
                OfflineModelStatusBanner(
                    modelState = uiState.modelState,
                    dictionaryCount = uiState.totalDictionaryCount,
                    isSeeding = uiState.isSeedingDictionary,
                    seedingCount = uiState.seedingProgressCount,
                    onDownloadClick = onDownloadModels,
                    onRetryClick = onDownloadModels
                )
            }

            // 2. Language Direction Selector Bar
            item {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)),
                    shadowElevation = 1.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = dir.sourceLabelAr,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier
                                .weight(1f)
                                .padding(horizontal = 12.dp)
                        )

                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.primaryContainer
                        ) {
                            IconButton(
                                onClick = {
                                    swapSpinCount += 1
                                    onSwapDirection()
                                },
                                modifier = Modifier
                                    .size(48.dp)
                                    .testTag("swap_direction_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.SwapHoriz,
                                    contentDescription = "تبديل اتجاه الترجمة",
                                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.rotate(swapRotation)
                                )
                            }
                        }

                        Text(
                            text = dir.targetLabelAr,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.secondary,
                            modifier = Modifier
                                .weight(1f)
                                .padding(horizontal = 12.dp),
                            textAlign = androidx.compose.ui.text.style.TextAlign.End
                        )
                    }
                }
            }

            // 3. Input Card (auto RTL for Arabic, LTR for French)
            item {
                Card(
                    shape = RoundedCornerShape(22.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.2.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)),
                    elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "النص الأصلي (${dir.sourceLabelAr})",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                IconButton(
                                    onClick = {
                                        val clipText = clipboardManager.getText()?.text
                                        if (!clipText.isNullOrBlank()) {
                                            onSourceTextChange(clipText)
                                        } else {
                                            onNotify("الحافظة فارغة.")
                                        }
                                    },
                                    modifier = Modifier.testTag("paste_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.ContentPaste,
                                        contentDescription = "لصق من الحافظة",
                                        tint = MaterialTheme.colorScheme.primary
                                    )
                                }
                                if (uiState.sourceText.isNotBlank()) {
                                    IconButton(
                                        onClick = { onSpeak(uiState.sourceText, dir.sourceCode) },
                                        modifier = Modifier.testTag("speak_source_button")
                                    ) {
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Filled.VolumeUp,
                                            contentDescription = "نطق النص الأصلي",
                                            tint = MaterialTheme.colorScheme.secondary
                                        )
                                    }
                                    IconButton(
                                        onClick = onClearText,
                                        modifier = Modifier.testTag("clear_source_button")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.Clear,
                                            contentDescription = "مسح النص",
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        }

                        val sourceLayoutDir = if (dir.isSourceRtl) LayoutDirection.Rtl else LayoutDirection.Ltr
                        val sourceFont = if (dir.isSourceRtl) CairoFontFamily else InterFontFamily

                        CompositionLocalProvider(LocalLayoutDirection provides sourceLayoutDir) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 110.dp)
                                    .background(
                                        MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
                                        RoundedCornerShape(14.dp)
                                    )
                                    .padding(14.dp)
                            ) {
                                if (uiState.sourceText.isEmpty()) {
                                    Text(
                                        text = if (dir == TranslationDirection.FR_TO_AR) {
                                            "Tapez un mot, une phrase ou un paragraphe..."
                                        } else {
                                            "اكتب كلمة أو جملة أو فقرة قصيرة هنا..."
                                        },
                                        style = MaterialTheme.typography.bodyLarge.copy(fontFamily = sourceFont),
                                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
                                    )
                                }
                                BasicTextField(
                                    value = uiState.sourceText,
                                    onValueChange = onSourceTextChange,
                                    textStyle = MaterialTheme.typography.bodyLarge.copy(
                                        fontFamily = sourceFont,
                                        color = MaterialTheme.colorScheme.onSurface
                                    ),
                                    cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 82.dp)
                                        .testTag("source_text_input")
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "${uiState.sourceText.length} حرف • ترجمة تلقائية فورية",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Button(
                                onClick = onTranslateNow,
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("translate_button")
                            ) {
                                if (uiState.isTranslating) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(18.dp),
                                        strokeWidth = 2.dp,
                                        color = MaterialTheme.colorScheme.onPrimary
                                    )
                                } else {
                                    Icon(Icons.Filled.Translate, contentDescription = null)
                                }
                                Spacer(Modifier.width(6.dp))
                                Text("ترجمة")
                            }
                        }
                    }
                }
            }

            // 4. Translation Result Card
            item {
                AnimatedVisibility(
                    visible = uiState.translatedText.isNotBlank() || uiState.sourceText.isNotBlank()
                ) {
                    Card(
                        shape = RoundedCornerShape(22.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.42f)
                        ),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.25f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "الترجمة (${dir.targetLabelAr})",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.secondary
                                )
                                if (uiState.translationEngineLabel.isNotBlank()) {
                                    Surface(
                                        shape = RoundedCornerShape(50),
                                        color = MaterialTheme.colorScheme.surface
                                    ) {
                                        Text(
                                            text = if (uiState.translationEngineLabel == "MLKIT") {
                                                "ML Kit بدون إنترنت"
                                            } else {
                                                "القاموس المحلي"
                                            },
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp)
                                        )
                                    }
                                }
                            }

                            val targetLayoutDir = if (dir.isTargetRtl) LayoutDirection.Rtl else LayoutDirection.Ltr
                            val targetFont = if (dir.isTargetRtl) CairoFontFamily else InterFontFamily

                            CompositionLocalProvider(LocalLayoutDirection provides targetLayoutDir) {
                                if (uiState.translatedText.isNotBlank()) {
                                    Text(
                                        text = uiState.translatedText,
                                        style = MaterialTheme.typography.headlineSmall.copy(
                                            fontFamily = targetFont,
                                            fontWeight = FontWeight.Bold
                                        ),
                                        color = MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("translated_output_text")
                                    )
                                } else if (!uiState.isTranslating) {
                                    val hint = if (uiState.modelState is ModelDownloadState.Ready) {
                                        "جاري تجهيز الترجمة..."
                                    } else {
                                        "لم يُعثر على تطابق مباشر في القاموس المحلي. حمّل نموذج ML Kit لترجمة أي جملة فوراً بدون إنترنت."
                                    }
                                    Text(
                                        text = hint,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }

                            if (uiState.translatedText.isNotBlank()) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceEvenly,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    ActionChipButton(
                                        icon = Icons.Filled.ContentCopy,
                                        label = "نسخ",
                                        testTag = "copy_translation_button",
                                        onClick = {
                                            clipboardManager.setText(AnnotatedString(uiState.translatedText))
                                            onNotify("تم نسخ الترجمة.")
                                        }
                                    )
                                    ActionChipButton(
                                        icon = Icons.Filled.Share,
                                        label = "مشاركة",
                                        testTag = "share_translation_button",
                                        onClick = {
                                            shareTranslationText(
                                                context,
                                                uiState.sourceText,
                                                uiState.translatedText
                                            )
                                        }
                                    )
                                    ActionChipButton(
                                        icon = Icons.AutoMirrored.Filled.VolumeUp,
                                        label = "نطق",
                                        testTag = "speak_translation_button",
                                        onClick = {
                                            onSpeak(uiState.translatedText, dir.targetCode)
                                        }
                                    )
                                    ActionChipButton(
                                        icon = if (uiState.isCurrentFavorite) Icons.Filled.Star else Icons.Outlined.StarOutline,
                                        label = "مفضلة",
                                        tint = if (uiState.isCurrentFavorite) StarActiveColor else MaterialTheme.colorScheme.primary,
                                        testTag = "favorite_translation_button",
                                        onClick = onToggleFavorite
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // 5. Instant Dictionary Suggestions & Examples
            if (uiState.dictionaryMatches.isNotEmpty()) {
                item {
                    Text(
                        text = "نتائج القاموس المحلي والأمثلة (${uiState.dictionaryMatches.size})",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                items(uiState.dictionaryMatches, key = { "match_${it.id}" }) { entry ->
                    DictionaryEntryCard(
                        entry = entry,
                        onSpeakFrench = { onSpeak(it, "fr") },
                        onSpeakArabic = { onSpeak(it, "ar") },
                        onCopy = {
                            clipboardManager.setText(AnnotatedString(it))
                            onNotify("تم النسخ.")
                        },
                        onToggleFavorite = onToggleDictionaryFavorite,
                        onClick = { onSelectDictionaryEntry(entry) }
                    )
                }
            } else if (uiState.sourceText.isBlank()) {
                item {
                    Card(
                        shape = RoundedCornerShape(20.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                        ),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(18.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "أمثلة سريعة للتجربة",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                            val samples = if (dir == TranslationDirection.FR_TO_AR) {
                                listOf("bonjour", "comprendre", "le bulletin scolaire", "hors ligne")
                            } else {
                                listOf("صباح الخير", "المدرسة", "التوقيع", "بدون إنترنت")
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                samples.take(2).forEach { word ->
                                    TextButton(
                                        onClick = { onSourceTextChange(word) },
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Text(word, maxLines = 1)
                                    }
                                }
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                samples.drop(2).forEach { word ->
                                    TextButton(
                                        onClick = { onSourceTextChange(word) },
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Text(word, maxLines = 1)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ActionChipButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    testTag: String,
    tint: androidx.compose.ui.graphics.Color = MaterialTheme.colorScheme.primary,
    onClick: () -> Unit
) {
    TextButton(
        onClick = onClick,
        modifier = Modifier
            .heightIn(min = 48.dp)
            .testTag(testTag)
    ) {
        Icon(imageVector = icon, contentDescription = label, tint = tint, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(4.dp))
        Text(text = label, style = MaterialTheme.typography.labelMedium, color = tint)
    }
}

package com.example.ui.components

import android.content.Context
import android.content.Intent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.example.data.local.DictionaryCategory
import com.example.data.local.DictionaryEntry
import com.example.data.local.ModelDownloadState
import com.example.data.local.TranslationDirection
import com.example.data.local.TranslationHistoryItem
import com.example.ui.theme.InterFontFamily
import com.example.ui.theme.ReadyGreenBg
import com.example.ui.theme.ReadyGreenText
import com.example.ui.theme.StarActiveColor
import com.example.ui.theme.WarningAmberBg
import com.example.ui.theme.WarningAmberText

fun shareTranslationText(context: Context, source: String, target: String) {
    val body = "$source\n\n$target"
    val sendIntent = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_TEXT, body)
    }
    context.startActivity(Intent.createChooser(sendIntent, "مشاركة الترجمة"))
}

@Composable
fun OfflineModelStatusBanner(
    modelState: ModelDownloadState,
    dictionaryCount: Int,
    isSeeding: Boolean,
    seedingCount: Int,
    onDownloadClick: () -> Unit,
    onRetryClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val (bg, contentColor) = when (modelState) {
        is ModelDownloadState.Ready -> ReadyGreenBg to ReadyGreenText
        is ModelDownloadState.Error -> MaterialTheme.colorScheme.errorContainer to MaterialTheme.colorScheme.onErrorContainer
        is ModelDownloadState.Downloading, is ModelDownloadState.Checking ->
            MaterialTheme.colorScheme.primaryContainer to MaterialTheme.colorScheme.onPrimaryContainer
        is ModelDownloadState.NotDownloaded -> WarningAmberBg to WarningAmberText
    }

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = bg,
        border = BorderStroke(1.dp, contentColor.copy(alpha = 0.16f))
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                when (modelState) {
                    is ModelDownloadState.Ready -> Icon(
                        imageVector = Icons.Filled.CheckCircle,
                        contentDescription = "النموذج جاهز",
                        tint = contentColor,
                        modifier = Modifier.size(22.dp)
                    )
                    is ModelDownloadState.Downloading, is ModelDownloadState.Checking ->
                        CircularProgressIndicator(
                            modifier = Modifier.size(20.dp),
                            strokeWidth = 2.2.dp,
                            color = contentColor
                        )
                    is ModelDownloadState.Error -> Icon(
                        imageVector = Icons.Filled.ErrorOutline,
                        contentDescription = "خطأ",
                        tint = contentColor,
                        modifier = Modifier.size(22.dp)
                    )
                    is ModelDownloadState.NotDownloaded -> Icon(
                        imageVector = Icons.Filled.CloudDownload,
                        contentDescription = "تحميل النموذج",
                        tint = contentColor,
                        modifier = Modifier.size(22.dp)
                    )
                }

                Column(modifier = Modifier.weight(1f)) {
                    val title = when (modelState) {
                        is ModelDownloadState.Ready -> "نموذجا FR / AR جاهزان 100% بدون إنترنت"
                        is ModelDownloadState.Checking -> "جاري التحقق من نماذج الترجمة المحلية..."
                        is ModelDownloadState.Downloading -> "جاري تحميل نموذجي الفرنسية والعربية (مرة واحدة)..."
                        is ModelDownloadState.NotDownloaded -> "القاموس المحلي يعمل فوراً ($dictionaryCount مدخلاً)"
                        is ModelDownloadState.Error -> "تعذر تحميل نموذج الترجمة"
                    }
                    Text(
                        text = title,
                        style = MaterialTheme.typography.labelLarge,
                        color = contentColor
                    )

                    val subtitle = when (modelState) {
                        is ModelDownloadState.Ready -> "القاموس المدمج جاهز بـ $dictionaryCount كلمة وعبارة"
                        is ModelDownloadState.NotDownloaded -> "لترجمة الجمل الطويلة بدون إنترنت، حمّل حزمة ML Kit مرة واحدة."
                        is ModelDownloadState.Error -> modelState.message
                        is ModelDownloadState.Downloading -> "يرجى إبقاء التطبيق مفتوحاً لبضع ثوانٍ حتى يكتمل التنزيل."
                        is ModelDownloadState.Checking -> "لحظة واحدة من فضلك..."
                    }
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = contentColor.copy(alpha = 0.9f),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                when (modelState) {
                    is ModelDownloadState.NotDownloaded -> {
                        Button(
                            onClick = onDownloadClick,
                            modifier = Modifier.testTag("download_models_button")
                        ) {
                            Text("تحميل", style = MaterialTheme.typography.labelMedium)
                        }
                    }
                    is ModelDownloadState.Error -> {
                        TextButton(
                            onClick = onRetryClick,
                            modifier = Modifier.testTag("retry_download_button")
                        ) {
                            Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("إعادة")
                        }
                    }
                    else -> Unit
                }
            }

            if (isSeeding) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(14.dp),
                        strokeWidth = 2.dp,
                        color = contentColor
                    )
                    Text(
                        text = "جاري تهيئة القاموس المحلي... ($seedingCount مدخل)",
                        style = MaterialTheme.typography.labelSmall,
                        color = contentColor
                    )
                }
            }
        }
    }
}

@Composable
fun DictionaryEntryCard(
    entry: DictionaryEntry,
    onSpeakFrench: (String) -> Unit,
    onSpeakArabic: (String) -> Unit,
    onCopy: (String) -> Unit,
    onToggleFavorite: (DictionaryEntry) -> Unit,
    onClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val categoryLabel = DictionaryCategory.fromCode(entry.category).labelAr

    Card(
        modifier = modifier
            .fillMaxWidth()
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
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
                Surface(
                    shape = RoundedCornerShape(50),
                    color = MaterialTheme.colorScheme.secondaryContainer
                ) {
                    Text(
                        text = categoryLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp)
                    )
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = { onSpeakFrench(entry.french) }) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.VolumeUp,
                            contentDescription = "نطق الفرنسية",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    IconButton(onClick = { onCopy("${entry.french} — ${entry.arabic}") }) {
                        Icon(
                            imageVector = Icons.Filled.ContentCopy,
                            contentDescription = "نسخ",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    IconButton(
                        onClick = { onToggleFavorite(entry) },
                        modifier = Modifier.testTag("dict_fav_${entry.id}")
                    ) {
                        Icon(
                            imageVector = if (entry.isFavorite) Icons.Filled.Star else Icons.Outlined.StarOutline,
                            contentDescription = "المفضلة",
                            tint = if (entry.isFavorite) StarActiveColor else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
            }

            // French primary word (LTR)
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                Text(
                    text = entry.french,
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontFamily = InterFontFamily,
                        fontWeight = FontWeight.Bold
                    ),
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.fillMaxWidth()
                )
            }

            // Arabic meaning (RTL)
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = entry.arabic,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(onClick = { onSpeakArabic(entry.arabic) }) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.VolumeUp,
                            contentDescription = "نطق العربية",
                            tint = MaterialTheme.colorScheme.secondary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }

            if (entry.synonymsFr.isNotBlank() || entry.synonymsAr.isNotBlank()) {
                HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f))
                if (entry.synonymsFr.isNotBlank()) {
                    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                        Text(
                            text = "Syn: ${entry.synonymsFr}",
                            style = MaterialTheme.typography.bodySmall.copy(fontFamily = InterFontFamily),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
                if (entry.synonymsAr.isNotBlank()) {
                    Text(
                        text = "مرادفات: ${entry.synonymsAr}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            if (entry.exampleFr.isNotBlank() || entry.exampleAr.isNotBlank()) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        if (entry.exampleFr.isNotBlank()) {
                            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                                Text(
                                    text = entry.exampleFr,
                                    style = MaterialTheme.typography.bodySmall.copy(
                                        fontFamily = InterFontFamily,
                                        fontStyle = FontStyle.Italic
                                    ),
                                    color = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        }
                        if (entry.exampleAr.isNotBlank()) {
                            Text(
                                text = entry.exampleAr,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun HistoryItemCard(
    item: TranslationHistoryItem,
    onSpeak: (String, String) -> Unit,
    onCopy: (String) -> Unit,
    onShare: (String, String) -> Unit,
    onToggleFavorite: (TranslationHistoryItem) -> Unit,
    onDelete: ((TranslationHistoryItem) -> Unit)? = null,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val direction = if (item.direction == TranslationDirection.AR_TO_FR.name) {
        TranslationDirection.AR_TO_FR
    } else {
        TranslationDirection.FR_TO_AR
    }

    Card(
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.4f))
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
                Surface(
                    shape = RoundedCornerShape(50),
                    color = MaterialTheme.colorScheme.primaryContainer
                ) {
                    Text(
                        text = "${direction.sourceLabelAr} → ${direction.targetLabelAr}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp)
                    )
                }

                Text(
                    text = if (item.sourceEngine == "MLKIT") "ML Kit" else "القاموس المحلي",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.secondary
                )
            }

            CompositionLocalProvider(
                LocalLayoutDirection provides if (direction.isSourceRtl) LayoutDirection.Rtl else LayoutDirection.Ltr
            ) {
                Text(
                    text = item.sourceText,
                    style = MaterialTheme.typography.bodyMedium.copy(
                        fontFamily = if (direction.isSourceRtl) MaterialTheme.typography.bodyMedium.fontFamily else InterFontFamily
                    ),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.fillMaxWidth()
                )
            }

            CompositionLocalProvider(
                LocalLayoutDirection provides if (direction.isTargetRtl) LayoutDirection.Rtl else LayoutDirection.Ltr
            ) {
                Text(
                    text = item.translatedText,
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontFamily = if (direction.isTargetRtl) MaterialTheme.typography.titleMedium.fontFamily else InterFontFamily
                    ),
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 4,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.fillMaxWidth()
                )
            }

            Spacer(modifier = Modifier.height(2.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = { onSpeak(item.translatedText, direction.targetCode) }) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.VolumeUp,
                        contentDescription = "نطق الترجمة",
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
                IconButton(onClick = { onCopy(item.translatedText) }) {
                    Icon(
                        imageVector = Icons.Filled.ContentCopy,
                        contentDescription = "نسخ الترجمة",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(onClick = { onShare(item.sourceText, item.translatedText) }) {
                    Icon(
                        imageVector = Icons.Filled.Share,
                        contentDescription = "مشاركة",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(onClick = { onToggleFavorite(item) }) {
                    Icon(
                        imageVector = if (item.isFavorite) Icons.Filled.Star else Icons.Outlined.StarOutline,
                        contentDescription = "المفضلة",
                        tint = if (item.isFavorite) StarActiveColor else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (onDelete != null) {
                    IconButton(onClick = { onDelete(item) }) {
                        Icon(
                            imageVector = Icons.Filled.Delete,
                            contentDescription = "حذف من السجل",
                            tint = MaterialTheme.colorScheme.error
                        )
                    }
                }
            }
        }
    }
}

package com.example.ui.screens

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.config.DuplicateBehavior
import com.example.config.EducationLevel
import com.example.config.ExportAppreciationMode
import com.example.config.InterfaceLanguage
import com.example.config.TeacherSettings
import com.example.ui.TeacherUiState

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    uiState: TeacherUiState,
    onUpdateSettings: ((TeacherSettings) -> TeacherSettings) -> Unit,
    onRerunSetupWizard: () -> Unit,
    onImportConfigJson: (String) -> Unit
) {
    val s = uiState.config.settings
    val lang = s.interfaceLanguage
    val clipboard = LocalClipboardManager.current

    var showConfigJsonDialog by remember { mutableStateOf(false) }
    var showImportJsonDialog by remember { mutableStateOf(false) }
    var importedJsonInput by remember { mutableStateOf("") }

    var teacherName by remember(s.teacherName) { mutableStateOf(s.teacherName) }
    var subject by remember(s.subject) { mutableStateOf(s.subject) }
    var academicYear by remember(s.academicYear) { mutableStateOf(s.academicYear) }
    var passingText by remember(s.passingThreshold) { mutableStateOf(s.passingThreshold.toString()) }

    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .widthIn(max = 840.dp)
                .fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                Text(
                    text = "إعدادات الأستاذ والبرنامج",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
            }

            // Teacher Profile Card
            item {
                SettingsSectionCard(title = "معلومات الأستاذ والمادة") {
                    OutlinedTextField(
                        value = teacherName,
                        onValueChange = {
                            teacherName = it
                            onUpdateSettings { prev -> prev.copy(teacherName = it) }
                        },
                        label = { Text("اسم الأستاذ") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("settings_teacher_name_input")
                    )
                    OutlinedTextField(
                        value = subject,
                        onValueChange = {
                            subject = it
                            onUpdateSettings { prev -> prev.copy(subject = it) }
                        },
                        label = { Text("المادة الدراسية") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("settings_subject_input")
                    )
                    OutlinedTextField(
                        value = academicYear,
                        onValueChange = {
                            academicYear = it
                            onUpdateSettings { prev -> prev.copy(academicYear = it) }
                        },
                        label = { Text("السنة الدراسية") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    Text("الطور التعليمي", style = MaterialTheme.typography.labelLarge)
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        EducationLevel.entries.forEach { level ->
                            FilterChip(
                                selected = s.educationLevel == level,
                                onClick = {
                                    onUpdateSettings { prev -> prev.copy(educationLevel = level) }
                                },
                                label = { Text(level.label(lang)) }
                            )
                        }
                    }

                    Text("لغة الواجهة والتقديرات", style = MaterialTheme.typography.labelLarge)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        InterfaceLanguage.entries.forEach { l ->
                            FilterChip(
                                selected = s.interfaceLanguage == l,
                                onClick = {
                                    onUpdateSettings { prev -> prev.copy(interfaceLanguage = l) }
                                },
                                label = { Text(l.displayName) },
                                modifier = Modifier.testTag("settings_lang_${l.code}")
                            )
                        }
                    }
                }
            }

            // Grading Formula & Thresholds
            item {
                SettingsSectionCard(title = "حساب المعدل والتقديرات") {
                    OutlinedTextField(
                        value = passingText,
                        onValueChange = { raw ->
                            passingText = raw
                            raw.replace(',', '.').toDoubleOrNull()?.let { v ->
                                onUpdateSettings { prev ->
                                    prev.copy(passingThreshold = v.coerceIn(0.0, 20.0))
                                }
                            }
                        },
                        label = { Text("عتبة النجاح (الافتراضية 10.0)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    Text("معاملات الحساب (الافتراضي: التقويم 1، الفرض 1، الاختبار 2)", style = MaterialTheme.typography.labelLarge)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        WeightPresetChip(
                            label = "المتوسط الرسمي (1-1-2)",
                            selected = s.evaluationWeight == 1.0 && s.devoirWeight == 1.0 && s.examenWeight == 2.0,
                            onClick = {
                                onUpdateSettings { prev ->
                                    prev.copy(evaluationWeight = 1.0, devoirWeight = 1.0, examenWeight = 2.0)
                                }
                            }
                        )
                        WeightPresetChip(
                            label = "متساوي (1-1-1)",
                            selected = s.evaluationWeight == 1.0 && s.devoirWeight == 1.0 && s.examenWeight == 1.0,
                            onClick = {
                                onUpdateSettings { prev ->
                                    prev.copy(evaluationWeight = 1.0, devoirWeight = 1.0, examenWeight = 1.0)
                                }
                            }
                        )
                    }

                    Text("طريقة تصدير التقديرات في Excel", style = MaterialTheme.typography.labelLarge)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ExportAppreciationMode.entries.forEach { mode ->
                            FilterChip(
                                selected = s.exportAppreciationMode == mode,
                                onClick = {
                                    onUpdateSettings { prev -> prev.copy(exportAppreciationMode = mode) }
                                },
                                label = { Text(mode.label(lang)) }
                            )
                        }
                    }
                }
            }

            // File Behavior & Backup
            item {
                SettingsSectionCard(title = "الملفات والنسخ الاحتياطي") {
                    Text("التعامل مع الملفات المكررة عند التصدير", style = MaterialTheme.typography.labelLarge)
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        DuplicateBehavior.entries.forEach { behavior ->
                            FilterChip(
                                selected = s.duplicateFileBehavior == behavior,
                                onClick = {
                                    onUpdateSettings { prev -> prev.copy(duplicateFileBehavior = behavior) }
                                },
                                label = { Text(behavior.label(lang)) },
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }

                    SettingsSwitchRow(
                        title = "تجاهل الملفات الفارغة (0 بايت)",
                        subtitle = "استبعاد الملفات التالفة أو الفارغة عند فحص المجلدات",
                        checked = s.ignoreEmptyFiles,
                        onCheckedChange = { v -> onUpdateSettings { it.copy(ignoreEmptyFiles = v) } }
                    )

                    SettingsSwitchRow(
                        title = "نسخ احتياطي تلقائي لملف الإعدادات",
                        subtitle = "حفظ نسخة احتياطية في مجلد backups عند كل تعديل",
                        checked = s.autoBackupConfig,
                        onCheckedChange = { v -> onUpdateSettings { it.copy(autoBackupConfig = v) } }
                    )

                    SettingsSwitchRow(
                        title = "نسخ احتياطي تلقائي لكشوف النقاط",
                        subtitle = "حفظ نسخة مؤرخة تلقائياً عند كل عملية تصدير",
                        checked = s.autoBackupExports,
                        onCheckedChange = { v -> onUpdateSettings { it.copy(autoBackupExports = v) } }
                    )

                    SettingsSwitchRow(
                        title = "تأكيد قبل حذف الملفات",
                        subtitle = "إظهار رسالة تأكيد قبل حذف أي ملف من المجلدات",
                        checked = s.confirmBeforeDelete,
                        onCheckedChange = { v -> onUpdateSettings { it.copy(confirmBeforeDelete = v) } }
                    )
                }
            }

            // Transparency & Wizard Tools
            item {
                SettingsSectionCard(title = "أدوات التهيئة وملف config.json") {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedButton(
                            onClick = onRerunSetupWizard,
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("rerun_wizard_button")
                        ) {
                            Icon(Icons.Filled.RestartAlt, contentDescription = null)
                            Spacer(Modifier.width(6.dp))
                            Text("إعادة معالج التهيئة")
                        }
                        Button(
                            onClick = { showConfigJsonDialog = true },
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("view_config_json_button")
                        ) {
                            Icon(Icons.Filled.Code, contentDescription = null)
                            Spacer(Modifier.width(6.dp))
                            Text("عرض config.json")
                        }
                    }
                }
            }
        }
    }

    if (showConfigJsonDialog) {
        AlertDialog(
            onDismissRequest = { showConfigJsonDialog = false },
            title = { Text("ملف الإعدادات التلقائي (config.json)") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "يتم توليد هذا الملف وتحديثه تلقائياً دون أي تدخل يدوي.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Card(
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.surfaceVariant
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 280.dp)
                    ) {
                        Text(
                            text = uiState.configJsonPreview,
                            style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                            modifier = Modifier
                                .padding(10.dp)
                                .horizontalScroll(rememberScrollState())
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        clipboard.setText(AnnotatedString(uiState.configJsonPreview))
                        showConfigJsonDialog = false
                    }
                ) {
                    Icon(Icons.Filled.ContentCopy, contentDescription = null)
                    Spacer(Modifier.width(6.dp))
                    Text("نسخ")
                }
            },
            dismissButton = {
                Row {
                    TextButton(
                        onClick = {
                            showConfigJsonDialog = false
                            importedJsonInput = uiState.configJsonPreview
                            showImportJsonDialog = true
                        }
                    ) {
                        Text("استيراد JSON")
                    }
                    TextButton(onClick = { showConfigJsonDialog = false }) {
                        Text("إغلاق")
                    }
                }
            }
        )
    }

    if (showImportJsonDialog) {
        AlertDialog(
            onDismissRequest = { showImportJsonDialog = false },
            title = { Text("استيراد ملف config.json") },
            text = {
                OutlinedTextField(
                    value = importedJsonInput,
                    onValueChange = { importedJsonInput = it },
                    label = { Text("الصق محتوى JSON هنا") },
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 180.dp, max = 300.dp)
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onImportConfigJson(importedJsonInput)
                        showImportJsonDialog = false
                    }
                ) {
                    Text("استيراد وحفظ")
                }
            },
            dismissButton = {
                TextButton(onClick = { showImportJsonDialog = false }) { Text("إلغاء") }
            }
        )
    }
}

@Composable
private fun SettingsSectionCard(
    title: String,
    content: @Composable () -> Unit
) {
    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary
            )
            content()
        }
    }
}

@Composable
private fun SettingsSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall)
            Text(
                subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
private fun WeightPresetChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    FilterChip(
        selected = selected,
        onClick = onClick,
        label = { Text(label) }
    )
}

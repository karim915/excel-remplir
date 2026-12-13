package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CreateNewFolder
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.config.DuplicateBehavior
import com.example.config.EducationLevel
import com.example.config.ExportAppreciationMode
import com.example.config.FolderCategory
import com.example.config.InterfaceLanguage
import com.example.config.TeacherFolder
import com.example.config.TeacherSettings
import com.example.ui.AppStrings

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SetupWizardScreen(
    initialSettings: TeacherSettings,
    folders: List<TeacherFolder>,
    onPickSafFolder: (Uri, FolderCategory, String?) -> Unit,
    onCreateLocalFolder: (String, FolderCategory) -> Unit,
    onToggleFolder: (String, Boolean) -> Unit,
    onFinish: (TeacherSettings) -> Unit
) {
    var step by remember { mutableIntStateOf(0) }
    var draftSettings by remember(initialSettings) { mutableStateOf(initialSettings) }
    var showCreateLocalDialog by remember { mutableStateOf(false) }
    var newLocalFolderName by remember { mutableStateOf("") }
    var newFolderCategory by remember { mutableStateOf(FolderCategory.GRADES) }
    var pendingSafCategory by remember { mutableStateOf(FolderCategory.GENERAL) }

    val safLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree()
    ) { uri ->
        if (uri != null) {
            onPickSafFolder(uri, pendingSafCategory, null)
        }
    }

    BackHandler(enabled = step > 0) {
        step -= 1
    }

    val lang = draftSettings.interfaceLanguage

    Scaffold { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .padding(innerPadding),
            contentAlignment = Alignment.TopCenter
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = 640.dp)
                    .fillMaxSize()
                    .padding(horizontal = 20.dp, vertical = 16.dp)
            ) {
                // Hero Gradient Banner
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(24.dp))
                        .background(
                            Brush.linearGradient(
                                colors = listOf(
                                    MaterialTheme.colorScheme.primary,
                                    MaterialTheme.colorScheme.secondary
                                )
                            )
                        )
                        .padding(20.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.16f),
                                modifier = Modifier.size(48.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Filled.School,
                                        contentDescription = AppStrings.wizardTitle(lang),
                                        tint = MaterialTheme.colorScheme.onPrimary
                                    )
                                }
                            }
                            Column {
                                Text(
                                    text = AppStrings.wizardTitle(lang),
                                    style = MaterialTheme.typography.titleLarge,
                                    color = MaterialTheme.colorScheme.onPrimary
                                )
                                Text(
                                    text = AppStrings.wizardSubtitle(lang),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.88f)
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(4.dp))
                        LinearProgressIndicator(
                            progress = { (step + 1) / 3f },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                                .clip(RoundedCornerShape(50)),
                            color = MaterialTheme.colorScheme.tertiaryContainer,
                            trackColor = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.25f)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                // Step Content
                AnimatedContent(
                    targetState = step,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    label = "wizard_step"
                ) { currentStep ->
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        when (currentStep) {
                            0 -> {
                                Text(
                                    text = AppStrings.wizardStepProfile(lang),
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                OutlinedTextField(
                                    value = draftSettings.teacherName,
                                    onValueChange = { draftSettings = draftSettings.copy(teacherName = it) },
                                    label = { Text("اسم الأستاذ (اختياري)") },
                                    placeholder = { Text("مثال: أ. كريم بكادور") },
                                    singleLine = true,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("wizard_teacher_name_input")
                                )

                                OutlinedTextField(
                                    value = draftSettings.subject,
                                    onValueChange = { draftSettings = draftSettings.copy(subject = it) },
                                    label = { Text("المادة الدراسية") },
                                    singleLine = true,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("wizard_subject_input")
                                )

                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    listOf(
                                        "اللغة العربية",
                                        "اللغة الفرنسية",
                                        "الرياضيات",
                                        "اللغة الإنجليزية",
                                        "العلوم الطبيعية",
                                        "الفيزياء",
                                        "التاريخ والجغرافيا"
                                    ).forEach { subj ->
                                        FilterChip(
                                            selected = draftSettings.subject == subj,
                                            onClick = { draftSettings = draftSettings.copy(subject = subj) },
                                            label = { Text(subj) }
                                        )
                                    }
                                }

                                Text(
                                    text = "الطور التعليمي",
                                    style = MaterialTheme.typography.labelLarge
                                )
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    EducationLevel.entries.forEach { level ->
                                        FilterChip(
                                            selected = draftSettings.educationLevel == level,
                                            onClick = { draftSettings = draftSettings.copy(educationLevel = level) },
                                            label = { Text(level.label(lang)) },
                                            modifier = Modifier.testTag("wizard_level_${level.code}")
                                        )
                                    }
                                }

                                OutlinedTextField(
                                    value = draftSettings.academicYear,
                                    onValueChange = { draftSettings = draftSettings.copy(academicYear = it) },
                                    label = { Text("السنة الدراسية") },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth()
                                )

                                Text(
                                    text = "لغة الواجهة والتقديرات",
                                    style = MaterialTheme.typography.labelLarge
                                )
                                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    InterfaceLanguage.entries.forEach { l ->
                                        FilterChip(
                                            selected = draftSettings.interfaceLanguage == l,
                                            onClick = { draftSettings = draftSettings.copy(interfaceLanguage = l) },
                                            label = { Text(l.displayName) },
                                            modifier = Modifier.testTag("wizard_lang_${l.code}")
                                        )
                                    }
                                }
                            }

                            1 -> {
                                Text(
                                    text = AppStrings.wizardStepFolders(lang),
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Card(
                                    colors = CardDefaults.cardColors(
                                        containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f)
                                    ),
                                    shape = RoundedCornerShape(16.dp)
                                ) {
                                    Text(
                                        text = "تم إنشاء مجلد عمل افتراضي آمن تلقائياً على جهازك (دون الحاجة لمسارات ثابتة أو ملفات JSON معقدة). يمكنك أيضاً ربط أي مجلد من هاتفك أو بطاقة الذاكرة.",
                                        style = MaterialTheme.typography.bodyMedium,
                                        modifier = Modifier.padding(14.dp)
                                    )
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Button(
                                        onClick = {
                                            pendingSafCategory = FolderCategory.GRADES
                                            safLauncher.launch(null)
                                        },
                                        modifier = Modifier
                                            .weight(1f)
                                            .heightIn(min = 48.dp)
                                            .testTag("wizard_add_saf_folder_button")
                                    ) {
                                        Icon(Icons.Filled.FolderOpen, contentDescription = null)
                                        Spacer(Modifier.width(6.dp))
                                        Text("اختيار مجلد من الجهاز")
                                    }
                                    OutlinedButton(
                                        onClick = { showCreateLocalDialog = true },
                                        modifier = Modifier
                                            .weight(1f)
                                            .heightIn(min = 48.dp)
                                            .testTag("wizard_create_local_folder_button")
                                    ) {
                                        Icon(Icons.Filled.CreateNewFolder, contentDescription = null)
                                        Spacer(Modifier.width(6.dp))
                                        Text("مجلد داخلي جديد")
                                    }
                                }

                                folders.forEach { folder ->
                                    Card(
                                        shape = RoundedCornerShape(16.dp),
                                        colors = CardDefaults.cardColors(
                                            containerColor = MaterialTheme.colorScheme.surface
                                        ),
                                        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(14.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = folder.label,
                                                    style = MaterialTheme.typography.titleSmall,
                                                    fontWeight = FontWeight.Bold
                                                )
                                                Text(
                                                    text = "${folder.category.label(lang)} • ${if (folder.uri != null) "مجلد خارجي (SAF)" else "مساحة التطبيق الآمنة"}",
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                            Switch(
                                                checked = folder.enabled,
                                                onCheckedChange = { onToggleFolder(folder.id, it) },
                                                modifier = Modifier.testTag("wizard_toggle_folder_${folder.id}")
                                            )
                                        }
                                    }
                                }
                            }

                            2 -> {
                                Text(
                                    text = AppStrings.wizardStepPrefs(lang),
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.primary
                                )

                                Card(
                                    shape = RoundedCornerShape(16.dp),
                                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(
                                        modifier = Modifier.padding(16.dp),
                                        verticalArrangement = Arrangement.spacedBy(12.dp)
                                    ) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Icon(
                                                Icons.Filled.Tune,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.primary
                                            )
                                            Spacer(Modifier.width(8.dp))
                                            Text(
                                                "سلوك التعامل مع الملفات المكررة",
                                                style = MaterialTheme.typography.titleSmall
                                            )
                                        }
                                        DuplicateBehavior.entries.forEach { behavior ->
                                            FilterChip(
                                                selected = draftSettings.duplicateFileBehavior == behavior,
                                                onClick = {
                                                    draftSettings = draftSettings.copy(duplicateFileBehavior = behavior)
                                                },
                                                label = { Text(behavior.label(lang)) },
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .testTag("wizard_dup_${behavior.code}")
                                            )
                                        }
                                    }
                                }

                                Card(
                                    shape = RoundedCornerShape(16.dp),
                                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(
                                        modifier = Modifier.padding(16.dp),
                                        verticalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        WizardSwitchRow(
                                            title = "تجاهل الملفات الفارغة",
                                            subtitle = "عدم عرض أو قراءة الملفات ذات الحجم 0 بايت",
                                            checked = draftSettings.ignoreEmptyFiles,
                                            onCheckedChange = {
                                                draftSettings = draftSettings.copy(ignoreEmptyFiles = it)
                                            }
                                        )
                                        WizardSwitchRow(
                                            title = "نسخ احتياطي تلقائي",
                                            subtitle = "حفظ نسخة احتياطية من ملف الإعدادات وكشوف النقاط",
                                            checked = draftSettings.autoBackupConfig && draftSettings.autoBackupExports,
                                            onCheckedChange = {
                                                draftSettings = draftSettings.copy(
                                                    autoBackupConfig = it,
                                                    autoBackupExports = it
                                                )
                                            }
                                        )
                                        Text(
                                            text = "طريقة إدراج التقديرات في Excel",
                                            style = MaterialTheme.typography.labelLarge
                                        )
                                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            ExportAppreciationMode.entries.forEach { mode ->
                                                FilterChip(
                                                    selected = draftSettings.exportAppreciationMode == mode,
                                                    onClick = {
                                                        draftSettings = draftSettings.copy(exportAppreciationMode = mode)
                                                    },
                                                    label = { Text(mode.label(lang)) }
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                // Bottom Navigation Buttons
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (step > 0) {
                        OutlinedButton(
                            onClick = { step -= 1 },
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("wizard_back_button")
                        ) {
                            Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = null)
                            Spacer(Modifier.width(6.dp))
                            Text(AppStrings.back(lang))
                        }
                    } else {
                        Spacer(Modifier.width(1.dp))
                    }

                    if (step < 2) {
                        Button(
                            onClick = { step += 1 },
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("wizard_next_button")
                        ) {
                            Text(AppStrings.next(lang))
                            Spacer(Modifier.width(6.dp))
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = null)
                        }
                    } else {
                        Button(
                            onClick = { onFinish(draftSettings) },
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("wizard_finish_button")
                        ) {
                            Icon(Icons.Filled.Check, contentDescription = null)
                            Spacer(Modifier.width(6.dp))
                            Text(AppStrings.finishSetup(lang))
                        }
                    }
                }
            }
        }
    }

    if (showCreateLocalDialog) {
        AlertDialog(
            onDismissRequest = { showCreateLocalDialog = false },
            title = { Text("إنشاء مجلد عمل جديد") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = newLocalFolderName,
                        onValueChange = { newLocalFolderName = it },
                        label = { Text("اسم المجلد (مثال: فروض الفصل الثاني)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        FolderCategory.entries.forEach { cat ->
                            FilterChip(
                                selected = newFolderCategory == cat,
                                onClick = { newFolderCategory = cat },
                                label = { Text(cat.label(lang)) }
                            )
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onCreateLocalFolder(newLocalFolderName, newFolderCategory)
                        newLocalFolderName = ""
                        showCreateLocalDialog = false
                    }
                ) {
                    Text("إنشاء")
                }
            },
            dismissButton = {
                TextButton(onClick = { showCreateLocalDialog = false }) {
                    Text("إلغاء")
                }
            }
        )
    }
}

@Composable
private fun WizardSwitchRow(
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

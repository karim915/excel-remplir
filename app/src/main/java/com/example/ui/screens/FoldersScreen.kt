package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CreateNewFolder
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.config.FolderCategory
import com.example.config.TeacherFolder
import com.example.config.WorkspaceFileItem
import com.example.ui.TeacherUiState

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun FoldersScreen(
    uiState: TeacherUiState,
    onAddSafFolder: (Uri, FolderCategory, String?) -> Unit,
    onCreateLocalFolder: (String, FolderCategory) -> Unit,
    onToggleFolderEnabled: (String, Boolean) -> Unit,
    onUpdateFolderInfo: (String, String, FolderCategory) -> Unit,
    onRemoveFolder: (String) -> Unit,
    onRefreshFolders: () -> Unit,
    onOpenWorkspaceExcel: (WorkspaceFileItem) -> Unit,
    onDeleteWorkspaceFile: (WorkspaceFileItem) -> Unit
) {
    val lang = uiState.config.settings.interfaceLanguage
    val confirmDelete = uiState.config.settings.confirmBeforeDelete

    var showCreateDialog by remember { mutableStateOf(false) }
    var newLabel by remember { mutableStateOf("") }
    var newCategory by remember { mutableStateOf(FolderCategory.GRADES) }

    var showSafCategoryDialog by remember { mutableStateOf(false) }
    var safLabel by remember { mutableStateOf("") }
    var safCategory by remember { mutableStateOf(FolderCategory.GENERAL) }

    var editingFolder by remember { mutableStateOf<TeacherFolder?>(null) }
    var editLabel by remember { mutableStateOf("") }
    var editCategory by remember { mutableStateOf(FolderCategory.GENERAL) }

    var pendingDeleteFile by remember { mutableStateOf<WorkspaceFileItem?>(null) }

    val safLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree()
    ) { uri ->
        if (uri != null) {
            onAddSafFolder(uri, safCategory, safLabel.takeIf { it.isNotBlank() })
            safLabel = ""
        }
    }

    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .widthIn(max = 840.dp)
                .fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "إدارة مجلدات العمل (${uiState.config.folders.size})",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "تحقق تلقائي من وجود المسار قبل القراءة والكتابة لمنع الأعطال",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(
                        onClick = onRefreshFolders,
                        modifier = Modifier.testTag("refresh_folders_button")
                    ) {
                        Icon(Icons.Filled.Refresh, contentDescription = "تحديث حالة المجلدات")
                    }
                }
            }

            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Button(
                        onClick = { showSafCategoryDialog = true },
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("add_saf_folder_button")
                    ) {
                        Icon(Icons.Filled.FolderOpen, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text("إضافة مجلد من الجهاز")
                    }
                    OutlinedButton(
                        onClick = { showCreateDialog = true },
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("create_local_folder_button")
                    ) {
                        Icon(Icons.Filled.CreateNewFolder, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text("مجلد داخلي جديد")
                    }
                }
            }

            items(uiState.config.folders, key = { it.id }) { folder ->
                val status = uiState.folderStatuses[folder.id]
                val isAccessible = status?.isAccessible ?: true

                Card(
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = if (folder.enabled) {
                            MaterialTheme.colorScheme.surface
                        } else {
                            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                        }
                    ),
                    elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("folder_card_${folder.id}")
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Folder,
                                contentDescription = null,
                                tint = if (folder.enabled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(28.dp)
                            )
                            Spacer(Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = folder.label,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = folder.category.label(lang),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                            Switch(
                                checked = folder.enabled,
                                onCheckedChange = { onToggleFolderEnabled(folder.id, it) },
                                modifier = Modifier.testTag("folder_switch_${folder.id}")
                            )
                        }

                        Text(
                            text = if (folder.uri != null) "مجلد خارجي: ${folder.path}" else folder.path,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = if (isAccessible) {
                                    MaterialTheme.colorScheme.secondaryContainer
                                } else {
                                    MaterialTheme.colorScheme.errorContainer
                                }
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(
                                        imageVector = if (isAccessible) Icons.Filled.CheckCircle else Icons.Filled.Warning,
                                        contentDescription = null,
                                        modifier = Modifier.size(14.dp),
                                        tint = if (isAccessible) {
                                            MaterialTheme.colorScheme.secondary
                                        } else {
                                            MaterialTheme.colorScheme.error
                                        }
                                    )
                                    Text(
                                        text = if (isAccessible) {
                                            "متاح • ${status?.fileCount ?: 0} ملف"
                                        } else {
                                            status?.errorDetail ?: "المسار غير متاح"
                                        },
                                        style = MaterialTheme.typography.labelSmall
                                    )
                                }
                            }

                            Row {
                                IconButton(
                                    onClick = {
                                        editingFolder = folder
                                        editLabel = folder.label
                                        editCategory = folder.category
                                    },
                                    modifier = Modifier.testTag("edit_folder_${folder.id}")
                                ) {
                                    Icon(Icons.Filled.Edit, contentDescription = "تعديل المجلد")
                                }
                                if (!folder.isDefault) {
                                    IconButton(
                                        onClick = { onRemoveFolder(folder.id) },
                                        modifier = Modifier.testTag("delete_folder_${folder.id}")
                                    ) {
                                        Icon(
                                            Icons.Filled.Delete,
                                            contentDescription = "إزالة المجلد",
                                            tint = MaterialTheme.colorScheme.error
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            item {
                Text(
                    text = "الملفات المتاحة في المجلدات المفعّلة (${uiState.workspaceFiles.size})",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(top = 8.dp)
                )
            }

            if (uiState.workspaceFiles.isEmpty()) {
                item {
                    Card(
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
                        ),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "لا توجد ملفات حالياً في المجلدات المفعّلة. عند تصدير أي كشف Excel سيتم حفظه هنا تلقائياً.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(16.dp)
                        )
                    }
                }
            } else {
                items(uiState.workspaceFiles, key = { "${it.folderId}_${it.name}_${it.filePath ?: it.contentUri}" }) { file ->
                    Card(
                        shape = RoundedCornerShape(14.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Description,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Spacer(Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = file.name,
                                    style = MaterialTheme.typography.titleSmall,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${file.folderLabel} • ${formatBytes(file.sizeBytes)}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            if (file.name.endsWith(".xlsx", ignoreCase = true)) {
                                TextButton(
                                    onClick = { onOpenWorkspaceExcel(file) },
                                    modifier = Modifier.testTag("open_workspace_file_${file.name}")
                                ) {
                                    Text("فتح")
                                }
                            }
                            IconButton(
                                onClick = {
                                    if (confirmDelete) {
                                        pendingDeleteFile = file
                                    } else {
                                        onDeleteWorkspaceFile(file)
                                    }
                                }
                            ) {
                                Icon(
                                    Icons.Filled.Delete,
                                    contentDescription = "حذف الملف",
                                    tint = MaterialTheme.colorScheme.error
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showCreateDialog) {
        AlertDialog(
            onDismissRequest = { showCreateDialog = false },
            title = { Text("إنشاء مجلد داخلي") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = newLabel,
                        onValueChange = { newLabel = it },
                        label = { Text("اسم المجلد (مثال: اختبارات السنة الثانية)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        FolderCategory.entries.forEach { cat ->
                            FilterChip(
                                selected = newCategory == cat,
                                onClick = { newCategory = cat },
                                label = { Text(cat.label(lang)) }
                            )
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onCreateLocalFolder(newLabel, newCategory)
                        newLabel = ""
                        showCreateDialog = false
                    }
                ) {
                    Text("إنشاء")
                }
            },
            dismissButton = {
                TextButton(onClick = { showCreateDialog = false }) { Text("إلغاء") }
            }
        )
    }

    if (showSafCategoryDialog) {
        AlertDialog(
            onDismissRequest = { showSafCategoryDialog = false },
            title = { Text("تخصيص المجلد قبل الاختيار") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = safLabel,
                        onValueChange = { safLabel = it },
                        label = { Text("تسمية مخصصة (اختياري)") },
                        placeholder = { Text("مثال: دروس / فروض / اختبارات") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        FolderCategory.entries.forEach { cat ->
                            FilterChip(
                                selected = safCategory == cat,
                                onClick = { safCategory = cat },
                                label = { Text(cat.label(lang)) }
                            )
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        showSafCategoryDialog = false
                        safLauncher.launch(null)
                    }
                ) {
                    Text("متابعة لاختيار المجلد")
                }
            },
            dismissButton = {
                TextButton(onClick = { showSafCategoryDialog = false }) { Text("إلغاء") }
            }
        )
    }

    editingFolder?.let { target ->
        AlertDialog(
            onDismissRequest = { editingFolder = null },
            title = { Text("تعديل المجلد") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = editLabel,
                        onValueChange = { editLabel = it },
                        label = { Text("تسمية المجلد") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        FolderCategory.entries.forEach { cat ->
                            FilterChip(
                                selected = editCategory == cat,
                                onClick = { editCategory = cat },
                                label = { Text(cat.label(lang)) }
                            )
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onUpdateFolderInfo(target.id, editLabel, editCategory)
                        editingFolder = null
                    }
                ) {
                    Text("حفظ")
                }
            },
            dismissButton = {
                TextButton(onClick = { editingFolder = null }) { Text("إلغاء") }
            }
        )
    }

    pendingDeleteFile?.let { file ->
        AlertDialog(
            onDismissRequest = { pendingDeleteFile = null },
            title = { Text("تأكيد الحذف") },
            text = { Text("هل تريد بالتأكيد حذف الملف «${file.name}»؟") },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteWorkspaceFile(file)
                        pendingDeleteFile = null
                    }
                ) {
                    Text("حذف")
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDeleteFile = null }) { Text("إلغاء") }
            }
        )
    }
}

private fun formatBytes(bytes: Long): String {
    if (bytes < 1024) return "$bytes B"
    val kb = bytes / 1024.0
    if (kb < 1024) return String.format("%.1f KB", kb)
    return String.format("%.1f MB", kb / 1024.0)
}

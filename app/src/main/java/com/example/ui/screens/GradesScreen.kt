package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.FileOpen
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.TableChart
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.grades.AppreciationTier
import com.example.grades.GradeCalculator
import com.example.grades.StudentGrade
import com.example.ui.TeacherUiState
import com.example.ui.theme.GradeBelowBg
import com.example.ui.theme.GradeBelowText
import com.example.ui.theme.GradeExcellentBg
import com.example.ui.theme.GradeExcellentText
import com.example.ui.theme.GradeGoodBg
import com.example.ui.theme.GradeGoodText
import com.example.ui.theme.GradePassBg
import com.example.ui.theme.GradePassText
import com.example.ui.theme.GradeWeakBg
import com.example.ui.theme.GradeWeakText
import com.example.ui.theme.InterFontFamily
import java.util.Locale

@Composable
fun GradesScreen(
    uiState: TeacherUiState,
    onLoadXlsxUri: (Uri) -> Unit,
    onLoadDemo: () -> Unit,
    onSelectSheet: (String) -> Unit,
    onCreateClass: (String) -> Unit,
    onAddStudent: (String, String, String) -> Unit,
    onUpdateGrade: (Int, String, String) -> Unit,
    onApplyAppreciations: () -> Unit,
    onClearGrades: () -> Unit,
    onExportToFolders: () -> Unit,
    onExportToSafDocument: (Uri) -> Unit,
    onNavigateToScanner: () -> Unit
) {
    val settings = uiState.config.settings
    val lang = settings.interfaceLanguage
    val workbook = uiState.loadedWorkbook
    val activeSheet = uiState.activeSheet
    val kpis = uiState.activeKpis

    var showAddStudentDialog by remember { mutableStateOf(false) }
    var showCreateClassDialog by remember { mutableStateOf(false) }
    var studentNom by remember { mutableStateOf("") }
    var studentPrenom by remember { mutableStateOf("") }
    var studentMatricule by remember { mutableStateOf("") }
    var newClassName by remember { mutableStateOf("") }

    val openXlsxLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) onLoadXlsxUri(uri)
    }

    val createXlsxLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument(
            "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"
        )
    ) { uri ->
        if (uri != null) onExportToSafDocument(uri)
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
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Hero Header Card
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(22.dp))
                        .background(
                            Brush.linearGradient(
                                listOf(
                                    MaterialTheme.colorScheme.primary,
                                    MaterialTheme.colorScheme.secondary
                                )
                            )
                        )
                        .padding(18.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        val teacherHeader = buildString {
                            if (settings.teacherName.isNotBlank()) {
                                append(settings.teacherName)
                                append(" • ")
                            }
                            append(settings.subject)
                            append(" (${settings.educationLevel.label(lang)})")
                        }
                        Text(
                            text = teacherHeader,
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onPrimary
                        )
                        Text(
                            text = activeSheet?.banner ?: "السنة الدراسية ${settings.academicYear} — جاهز لحجز النقاط والتقديرات",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.88f),
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )

                        // Quick Action Row
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Button(
                                onClick = {
                                    openXlsxLauncher.launch(
                                        arrayOf(
                                            "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
                                            "application/octet-stream"
                                        )
                                    )
                                },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = MaterialTheme.colorScheme.onPrimary,
                                    contentColor = MaterialTheme.colorScheme.primary
                                ),
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("load_excel_button")
                            ) {
                                Icon(Icons.Filled.FileOpen, contentDescription = null)
                                Spacer(Modifier.width(6.dp))
                                Text("فتح ملف Excel")
                            }

                            OutlinedButton(
                                onClick = onLoadDemo,
                                colors = ButtonDefaults.outlinedButtonColors(
                                    contentColor = MaterialTheme.colorScheme.onPrimary
                                ),
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("load_demo_button")
                            ) {
                                Icon(Icons.Filled.PlayArrow, contentDescription = null)
                                Spacer(Modifier.width(4.dp))
                                Text("مثال تجريبي")
                            }

                            OutlinedButton(
                                onClick = { showCreateClassDialog = true },
                                colors = ButtonDefaults.outlinedButtonColors(
                                    contentColor = MaterialTheme.colorScheme.onPrimary
                                ),
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("create_class_button")
                            ) {
                                Icon(Icons.Filled.Add, contentDescription = null)
                                Spacer(Modifier.width(4.dp))
                                Text("قسم جديد")
                            }
                        }
                    }
                }
            }

            // KPI Summary Grid
            item {
                val precision = settings.decimalPrecision
                val fmt = "%.${precision}f"
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    KpiCard(
                        title = "التلاميذ",
                        value = kpis.totalStudents.toString(),
                        modifier = Modifier.weight(1f)
                    )
                    KpiCard(
                        title = "نسبة النجاح",
                        value = kpis.passRatePercent?.let { String.format(Locale.US, "%.1f%%", it) } ?: "—",
                        modifier = Modifier.weight(1f)
                    )
                    KpiCard(
                        title = "معدل القسم",
                        value = kpis.classAverage?.let { String.format(Locale.US, fmt, it) } ?: "—",
                        modifier = Modifier.weight(1f)
                    )
                    KpiCard(
                        title = "أعلى معدل",
                        value = kpis.maxAverage?.let { String.format(Locale.US, fmt, it) } ?: "—",
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            // Sheet Switcher & Toolbar if workbook loaded
            if (workbook != null) {
                if (workbook.sheets.size > 1) {
                    item {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            workbook.sheets.forEach { sheet ->
                                FilterChip(
                                    selected = sheet.sheetName == activeSheet?.sheetName,
                                    onClick = { onSelectSheet(sheet.sheetName) },
                                    label = { Text("${sheet.sheetName} (${sheet.students.size})") },
                                    modifier = Modifier.testTag("sheet_chip_${sheet.sheetName}")
                                )
                            }
                        }
                    }
                }

                item {
                    Card(
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Button(
                                    onClick = onNavigateToScanner,
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .testTag("go_to_ai_scan_button")
                                ) {
                                    Icon(Icons.Filled.AutoAwesome, contentDescription = null)
                                    Spacer(Modifier.width(6.dp))
                                    Text("مسح الورقة بالذكاء الاصطناعي")
                                }

                                OutlinedButton(
                                    onClick = { showAddStudentDialog = true },
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .testTag("add_student_button")
                                ) {
                                    Icon(Icons.Filled.PersonAdd, contentDescription = null)
                                    Spacer(Modifier.width(6.dp))
                                    Text("إضافة تلميذ")
                                }

                                OutlinedButton(
                                    onClick = onApplyAppreciations,
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .testTag("apply_appreciations_button")
                                ) {
                                    Icon(Icons.Filled.Refresh, contentDescription = null)
                                    Spacer(Modifier.width(6.dp))
                                    Text("تحديث التقديرات")
                                }
                            }

                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Button(
                                    onClick = onExportToFolders,
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = MaterialTheme.colorScheme.secondary
                                    ),
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .testTag("export_to_folders_button")
                                ) {
                                    Icon(Icons.Filled.Save, contentDescription = null)
                                    Spacer(Modifier.width(6.dp))
                                    Text("حفظ Excel في المجلدات المفعّلة")
                                }

                                OutlinedButton(
                                    onClick = {
                                        val suggested = "${workbook.fileName.removeSuffix(".xlsx")}_مملوء.xlsx"
                                        createXlsxLauncher.launch(suggested)
                                    },
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .testTag("export_save_as_button")
                                ) {
                                    Icon(Icons.Filled.Download, contentDescription = null)
                                    Spacer(Modifier.width(6.dp))
                                    Text("حفظ باسم...")
                                }

                                TextButton(
                                    onClick = onClearGrades,
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .testTag("clear_grades_button")
                                ) {
                                    Icon(
                                        Icons.Filled.DeleteSweep,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.error
                                    )
                                    Spacer(Modifier.width(4.dp))
                                    Text("مسح النقاط", color = MaterialTheme.colorScheme.error)
                                }
                            }
                        }
                    }
                }
            }

            // Student List or Empty State
            val students = activeSheet?.students.orEmpty()
            if (students.isEmpty()) {
                item {
                    Card(
                        shape = RoundedCornerShape(20.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
                        ),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(28.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.TableChart,
                                contentDescription = "جدول النقاط فارغ",
                                modifier = Modifier.size(56.dp),
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = "لم يتم تحميل كشف نقاط بعد",
                                style = MaterialTheme.typography.titleMedium
                            )
                            Text(
                                text = "افتح ملف Excel للرقمنة من جهازك أو من تبويب المجلدات، أو اضغط على «مثال تجريبي» للتجربة الفورية.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            } else {
                itemsIndexed(students, key = { _, st -> st.rowIndex }) { index, student ->
                    StudentGradeCard(
                        index = index + 1,
                        student = student,
                        uiState = uiState,
                        onUpdateGrade = onUpdateGrade
                    )
                }
            }
        }
    }

    if (showAddStudentDialog) {
        AlertDialog(
            onDismissRequest = { showAddStudentDialog = false },
            title = { Text("إضافة تلميذ جديد") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = studentNom,
                        onValueChange = { studentNom = it },
                        label = { Text("اللقب") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = studentPrenom,
                        onValueChange = { studentPrenom = it },
                        label = { Text("الاسم") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = studentMatricule,
                        onValueChange = { studentMatricule = it },
                        label = { Text("رقم التعريف (اختياري)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (studentNom.isNotBlank() || studentPrenom.isNotBlank()) {
                            onAddStudent(studentNom, studentPrenom, studentMatricule)
                            studentNom = ""
                            studentPrenom = ""
                            studentMatricule = ""
                            showAddStudentDialog = false
                        }
                    }
                ) {
                    Text("إضافة")
                }
            },
            dismissButton = {
                TextButton(onClick = { showAddStudentDialog = false }) {
                    Text("إلغاء")
                }
            }
        )
    }

    if (showCreateClassDialog) {
        AlertDialog(
            onDismissRequest = { showCreateClassDialog = false },
            title = { Text("إنشاء قسم جديد") },
            text = {
                OutlinedTextField(
                    value = newClassName,
                    onValueChange = { newClassName = it },
                    label = { Text("اسم القسم / الفوج التربوي") },
                    placeholder = { Text("مثال: 2 متوسط 3") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onCreateClass(newClassName)
                        newClassName = ""
                        showCreateClassDialog = false
                    }
                ) {
                    Text("إنشاء")
                }
            },
            dismissButton = {
                TextButton(onClick = { showCreateClassDialog = false }) {
                    Text("إلغاء")
                }
            }
        )
    }
}

@Composable
private fun KpiCard(
    title: String,
    value: String,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier,
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium.copy(fontFamily = InterFontFamily),
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun StudentGradeCard(
    index: Int,
    student: StudentGrade,
    uiState: TeacherUiState,
    onUpdateGrade: (Int, String, String) -> Unit
) {
    val settings = uiState.config.settings
    val avg = GradeCalculator.computeAverage(student.eval, student.devoir, student.examen, settings)
    val app = GradeCalculator.getAppreciation(avg, settings.interfaceLanguage)

    var evalText by remember(student.rowIndex, student.eval) {
        mutableStateOf(student.eval?.let { formatNum(it) } ?: "")
    }
    var devoirText by remember(student.rowIndex, student.devoir) {
        mutableStateOf(student.devoir?.let { formatNum(it) } ?: "")
    }
    var examenText by remember(student.rowIndex, student.examen) {
        mutableStateOf(student.examen?.let { formatNum(it) } ?: "")
    }

    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("student_card_${student.rowIndex}")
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
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = MaterialTheme.colorScheme.primaryContainer
                    ) {
                        Text(
                            text = index.toString(),
                            style = MaterialTheme.typography.labelMedium.copy(fontFamily = InterFontFamily),
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                    Column {
                        Text(
                            text = student.fullName,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        if (student.matricule.isNotBlank()) {
                            Text(
                                text = student.matricule,
                                style = MaterialTheme.typography.labelSmall.copy(fontFamily = InterFontFamily),
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                // Average & Appreciation Badge
                Column(horizontalAlignment = Alignment.End) {
                    val precision = settings.decimalPrecision
                    val avgLabel = avg?.let { String.format(Locale.US, "%.${precision}f", it) } ?: "—"
                    Text(
                        text = "$avgLabel / 20",
                        style = MaterialTheme.typography.titleSmall.copy(fontFamily = InterFontFamily),
                        fontWeight = FontWeight.ExtraBold,
                        color = if (avg != null && avg >= settings.passingThreshold) {
                            MaterialTheme.colorScheme.secondary
                        } else if (avg != null) {
                            MaterialTheme.colorScheme.error
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        }
                    )
                    if (student.appreciation.isNotBlank()) {
                        val (bg, fg) = appreciationColors(app.tier)
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = bg
                        ) {
                            Text(
                                text = student.appreciation,
                                style = MaterialTheme.typography.labelSmall,
                                color = fg,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp)
                            )
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                GradeField(
                    label = "التقويم",
                    value = evalText,
                    onValueChange = {
                        evalText = it
                        onUpdateGrade(student.rowIndex, "eval", it)
                    },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("eval_input_${student.rowIndex}")
                )
                GradeField(
                    label = "الفرض",
                    value = devoirText,
                    onValueChange = {
                        devoirText = it
                        onUpdateGrade(student.rowIndex, "devoir", it)
                    },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("devoir_input_${student.rowIndex}")
                )
                GradeField(
                    label = "الاختبار",
                    value = examenText,
                    onValueChange = {
                        examenText = it
                        onUpdateGrade(student.rowIndex, "examen", it)
                    },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("examen_input_${student.rowIndex}")
                )
            }
        }
    }
}

@Composable
private fun GradeField(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label, maxLines = 1, overflow = TextOverflow.Ellipsis) },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
        textStyle = MaterialTheme.typography.bodyMedium.copy(fontFamily = InterFontFamily),
        modifier = modifier
    )
}

private fun formatNum(value: Double): String =
    if (value % 1.0 == 0.0) value.toInt().toString() else value.toString()

@Composable
private fun appreciationColors(tier: AppreciationTier): Pair<androidx.compose.ui.graphics.Color, androidx.compose.ui.graphics.Color> {
    return when (tier) {
        AppreciationTier.EXCELLENT, AppreciationTier.VERY_GOOD -> GradeExcellentBg to GradeExcellentText
        AppreciationTier.GOOD, AppreciationTier.FAIR -> GradeGoodBg to GradeGoodText
        AppreciationTier.PASS -> GradePassBg to GradePassText
        AppreciationTier.BELOW -> GradeBelowBg to GradeBelowText
        AppreciationTier.WEAK -> GradeWeakBg to GradeWeakText
        AppreciationTier.NONE -> MaterialTheme.colorScheme.surfaceVariant to MaterialTheme.colorScheme.onSurfaceVariant
    }
}

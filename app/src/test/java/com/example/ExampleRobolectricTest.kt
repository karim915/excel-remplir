package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.config.ConfigRepository
import com.example.config.DuplicateBehavior
import com.example.config.FolderCategory
import com.example.config.SaveStatus
import com.example.config.TeacherFolder
import com.example.config.TeacherSettings
import com.example.grades.ExcelWorkbookManager
import com.example.grades.GradeCalculator
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

    @Test
    fun `app_name matches Arabic title`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        assertEquals("مساعد الأستاذ", context.getString(R.string.app_name))
    }

    @Test
    fun `config repository auto initializes safe workspace and config json`() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val repo = ConfigRepository(context)
        repo.configFile.delete()

        val (config, needsWizard) = repo.loadOrInitializeConfig()
        assertTrue(needsWizard)
        assertTrue(repo.configFile.exists())
        assertTrue(config.folders.isNotEmpty())
        assertTrue(File(config.folders.first().path).exists())
        assertFalse(repo.configFile.readText().contains("E:/page de moi"))
    }

    @Test
    fun `folder validation handles missing path safely without crashing`() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val repo = ConfigRepository(context)
        val missing = TeacherFolder(
            id = "missing",
            label = "مفقود",
            path = "/non/existent/path/12345",
            category = FolderCategory.GENERAL,
            enabled = true
        )
        val status = repo.validateFolder(missing, ignoreEmptyFiles = true)
        assertFalse(status.isAccessible)
        assertNotNull(status.errorDetail)
    }

    @Test
    fun `duplicate behavior rename and skip work as configured`() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val repo = ConfigRepository(context)
        val (baseConfig, _) = repo.loadOrInitializeConfig()
        val onlyDefault = baseConfig.copy(
            folders = listOf(baseConfig.folders.first().copy(enabled = true)),
            settings = baseConfig.settings.copy(duplicateFileBehavior = DuplicateBehavior.RENAME)
        )

        val firstSave = repo.saveFileToEnabledFolders(
            config = onlyDefault,
            desiredFileName = "test_grades.xlsx",
            mimeType = "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
            bytes = byteArrayOf(1, 2, 3)
        )
        assertEquals(SaveStatus.SAVED, firstSave.first().status)

        val secondSave = repo.saveFileToEnabledFolders(
            config = onlyDefault,
            desiredFileName = "test_grades.xlsx",
            mimeType = "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
            bytes = byteArrayOf(1, 2, 3)
        )
        assertEquals("test_grades_1.xlsx", secondSave.first().savedFileName)

        val skipConfig = onlyDefault.copy(
            settings = onlyDefault.settings.copy(duplicateFileBehavior = DuplicateBehavior.SKIP)
        )
        val skippedSave = repo.saveFileToEnabledFolders(
            config = skipConfig,
            desiredFileName = "test_grades.xlsx",
            mimeType = "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
            bytes = byteArrayOf(1, 2, 3)
        )
        assertEquals(SaveStatus.SKIPPED, skippedSave.first().status)
    }

    @Test
    fun `grade calculator and xlsx roundtrip work accurately`() {
        val settings = TeacherSettings()
        val avg = GradeCalculator.computeAverage(16.0, 13.5, 14.0, settings)
        assertNotNull(avg)
        assertEquals(14.25, avg!!, 0.001)
        assertEquals("نتائج جيدة", GradeCalculator.getAppreciation(avg).text)

        val demo = ExcelWorkbookManager.createDemoWorkbook(settings)
        val bytes = ExcelWorkbookManager.exportXlsx(demo, demo.sheets, settings)
        val reparsed = ExcelWorkbookManager.parseXlsx("demo.xlsx", bytes, settings)
        assertEquals(demo.sheets.first().students.size, reparsed.sheets.first().students.size)
        assertEquals("بكرو", reparsed.sheets.first().students.first().nom)
        assertEquals(16.0, reparsed.sheets.first().students.first().eval!!, 0.001)
    }
}

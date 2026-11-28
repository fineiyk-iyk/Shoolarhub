package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.data.repository.PreferencesRepository
import com.example.data.repository.ThemeMode
import com.example.domain.ReminderScheduler
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

    @Test
    fun appMetadataAndFirestoreDatabaseIdConfigured() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        assertEquals("ScholarHub", context.getString(R.string.app_name))
        val dbId = context.getString(R.string.firestore_database_id)
        assertTrue("Expected provisioned Firestore database ID", dbId.startsWith("ai-studio-android-"))
    }

    @Test
    fun preferencesRepositoryPersistsThemeAndCalculatorState() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val repo = PreferencesRepository(context)
        repo.setThemeMode(ThemeMode.DARK)
        repo.updateReminderToggle("exam7d", false)
        repo.saveCalculatorState(42.5, false, listOf("2+2 = 4"))

        val prefs = repo.preferences.first()
        assertEquals(ThemeMode.DARK, prefs.themeMode)
        assertFalse(prefs.examReminder7d)
        assertEquals(42.5, prefs.calculatorMemory, 1e-6)
        assertFalse(prefs.calculatorDegreeMode)
        assertEquals(listOf("2+2 = 4"), prefs.calculatorHistory)
    }

    @Test
    fun reminderSchedulerRegistersExamAlarms() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val futureEpoch = System.currentTimeMillis() + 10L * 24L * 60L * 60L * 1000L
        ReminderScheduler.scheduleExamReminders(
            context = context,
            examId = "exam_csc201",
            courseCode = "CSC201",
            examEpochMillis = futureEpoch,
            location = "Faculty Hall A",
            enable7d = true,
            enable3d = true,
            enable1d = true,
            enable1h = true
        )
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as android.app.AlarmManager
        val shadowAlarm = Shadows.shadowOf(alarmManager)
        assertEquals(4, shadowAlarm.scheduledAlarms.size)
    }
}

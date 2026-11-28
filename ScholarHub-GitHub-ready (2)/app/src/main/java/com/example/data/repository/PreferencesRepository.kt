package com.example.data.repository

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.scholarDataStore by preferencesDataStore(name = "scholarhub_prefs")

enum class ThemeMode {
    SYSTEM,
    LIGHT,
    DARK;

    companion object {
        fun fromRaw(raw: String?): ThemeMode =
            entries.firstOrNull { it.name == raw } ?: SYSTEM
    }
}

data class UserPreferences(
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val lectureReminders: Boolean = true,
    val examReminders: Boolean = true,
    val examReminder7d: Boolean = true,
    val examReminder3d: Boolean = true,
    val examReminder1d: Boolean = true,
    val examReminder1h: Boolean = true,
    val assignmentReminders: Boolean = true,
    val readingReminders: Boolean = true,
    val paymentReminders: Boolean = true,
    val calculatorMemory: Double = 0.0,
    val calculatorDegreeMode: Boolean = true,
    val calculatorHistory: List<String> = emptyList()
)

class PreferencesRepository(private val context: Context) {

    private object Keys {
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val LECTURE_REMINDERS = booleanPreferencesKey("lecture_reminders")
        val EXAM_REMINDERS = booleanPreferencesKey("exam_reminders")
        val EXAM_7D = booleanPreferencesKey("exam_7d")
        val EXAM_3D = booleanPreferencesKey("exam_3d")
        val EXAM_1D = booleanPreferencesKey("exam_1d")
        val EXAM_1H = booleanPreferencesKey("exam_1h")
        val ASSIGNMENT_REMINDERS = booleanPreferencesKey("assignment_reminders")
        val READING_REMINDERS = booleanPreferencesKey("reading_reminders")
        val PAYMENT_REMINDERS = booleanPreferencesKey("payment_reminders")
        val CALC_MEMORY = doublePreferencesKey("calc_memory")
        val CALC_DEGREE = booleanPreferencesKey("calc_degree")
        val CALC_HISTORY = stringPreferencesKey("calc_history")
    }

    val preferences: Flow<UserPreferences> = context.scholarDataStore.data.map { prefs ->
        val rawHistory = prefs[Keys.CALC_HISTORY].orEmpty()
        val history = if (rawHistory.isBlank()) emptyList() else rawHistory.split("\n").filter { it.isNotBlank() }
        UserPreferences(
            themeMode = ThemeMode.fromRaw(prefs[Keys.THEME_MODE]),
            lectureReminders = prefs[Keys.LECTURE_REMINDERS] ?: true,
            examReminders = prefs[Keys.EXAM_REMINDERS] ?: true,
            examReminder7d = prefs[Keys.EXAM_7D] ?: true,
            examReminder3d = prefs[Keys.EXAM_3D] ?: true,
            examReminder1d = prefs[Keys.EXAM_1D] ?: true,
            examReminder1h = prefs[Keys.EXAM_1H] ?: true,
            assignmentReminders = prefs[Keys.ASSIGNMENT_REMINDERS] ?: true,
            readingReminders = prefs[Keys.READING_REMINDERS] ?: true,
            paymentReminders = prefs[Keys.PAYMENT_REMINDERS] ?: true,
            calculatorMemory = prefs[Keys.CALC_MEMORY] ?: 0.0,
            calculatorDegreeMode = prefs[Keys.CALC_DEGREE] ?: true,
            calculatorHistory = history
        )
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        context.scholarDataStore.edit { it[Keys.THEME_MODE] = mode.name }
    }

    suspend fun updateReminderToggle(key: String, enabled: Boolean) {
        context.scholarDataStore.edit { prefs ->
            when (key) {
                "lecture" -> prefs[Keys.LECTURE_REMINDERS] = enabled
                "exam" -> prefs[Keys.EXAM_REMINDERS] = enabled
                "exam7d" -> prefs[Keys.EXAM_7D] = enabled
                "exam3d" -> prefs[Keys.EXAM_3D] = enabled
                "exam1d" -> prefs[Keys.EXAM_1D] = enabled
                "exam1h" -> prefs[Keys.EXAM_1H] = enabled
                "assignment" -> prefs[Keys.ASSIGNMENT_REMINDERS] = enabled
                "reading" -> prefs[Keys.READING_REMINDERS] = enabled
                "payment" -> prefs[Keys.PAYMENT_REMINDERS] = enabled
            }
        }
    }

    suspend fun saveCalculatorState(memory: Double, degreeMode: Boolean, history: List<String>) {
        context.scholarDataStore.edit { prefs ->
            prefs[Keys.CALC_MEMORY] = memory
            prefs[Keys.CALC_DEGREE] = degreeMode
            prefs[Keys.CALC_HISTORY] = history.take(25).joinToString("\n")
        }
    }
}

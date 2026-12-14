package com.example.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.model.AdaptationSensitivity
import com.example.model.ThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.d4yloDataStore: DataStore<Preferences> by preferencesDataStore(name = "d4ylo_preferences")

data class D4yloPreferences(
    val hasCompletedOnboarding: Boolean = false,
    val globalAutoAdaptEnabled: Boolean = true,
    val quietHoursEnabled: Boolean = true,
    val quietStartMinute: Int = 22 * 60 + 30, // 22:30
    val quietEndMinute: Int = 7 * 60,         // 07:00
    val notificationSoundEnabled: Boolean = true,
    val notificationVibrationEnabled: Boolean = true,
    val smartCompactStyleEnabled: Boolean = true,
    val snoozeDurationMinutes: Int = 15,
    val themeMode: ThemeMode = ThemeMode.DARK,
    val adaptationSensitivity: AdaptationSensitivity = AdaptationSensitivity.BALANCED
)

class D4yloPreferencesRepository(private val context: Context) {

    private object Keys {
        val HAS_COMPLETED_ONBOARDING = booleanPreferencesKey("has_completed_onboarding")
        val GLOBAL_AUTO_ADAPT = booleanPreferencesKey("global_auto_adapt_enabled")
        val QUIET_HOURS_ENABLED = booleanPreferencesKey("quiet_hours_enabled")
        val QUIET_START_MINUTE = intPreferencesKey("quiet_start_minute")
        val QUIET_END_MINUTE = intPreferencesKey("quiet_end_minute")
        val SOUND_ENABLED = booleanPreferencesKey("notification_sound_enabled")
        val VIBRATION_ENABLED = booleanPreferencesKey("notification_vibration_enabled")
        val SMART_COMPACT_STYLE = booleanPreferencesKey("smart_compact_style_enabled")
        val SNOOZE_DURATION = intPreferencesKey("snooze_duration_minutes")
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val ADAPTATION_SENSITIVITY = stringPreferencesKey("adaptation_sensitivity")
    }

    val preferencesFlow: Flow<D4yloPreferences> = context.d4yloDataStore.data.map { prefs ->
        D4yloPreferences(
            hasCompletedOnboarding = prefs[Keys.HAS_COMPLETED_ONBOARDING] ?: false,
            globalAutoAdaptEnabled = prefs[Keys.GLOBAL_AUTO_ADAPT] ?: true,
            quietHoursEnabled = prefs[Keys.QUIET_HOURS_ENABLED] ?: true,
            quietStartMinute = prefs[Keys.QUIET_START_MINUTE] ?: (22 * 60 + 30),
            quietEndMinute = prefs[Keys.QUIET_END_MINUTE] ?: (7 * 60),
            notificationSoundEnabled = prefs[Keys.SOUND_ENABLED] ?: true,
            notificationVibrationEnabled = prefs[Keys.VIBRATION_ENABLED] ?: true,
            smartCompactStyleEnabled = prefs[Keys.SMART_COMPACT_STYLE] ?: true,
            snoozeDurationMinutes = prefs[Keys.SNOOZE_DURATION] ?: 15,
            themeMode = ThemeMode.fromName(prefs[Keys.THEME_MODE] ?: ThemeMode.DARK.name),
            adaptationSensitivity = AdaptationSensitivity.fromName(
                prefs[Keys.ADAPTATION_SENSITIVITY] ?: AdaptationSensitivity.BALANCED.name
            )
        )
    }

    suspend fun getPreferencesOnce(): D4yloPreferences = preferencesFlow.first()

    suspend fun setOnboardingCompleted(completed: Boolean) {
        context.d4yloDataStore.edit { it[Keys.HAS_COMPLETED_ONBOARDING] = completed }
    }

    suspend fun setGlobalAutoAdapt(enabled: Boolean) {
        context.d4yloDataStore.edit { it[Keys.GLOBAL_AUTO_ADAPT] = enabled }
    }

    suspend fun setQuietHoursEnabled(enabled: Boolean) {
        context.d4yloDataStore.edit { it[Keys.QUIET_HOURS_ENABLED] = enabled }
    }

    suspend fun setQuietHoursWindow(startMinute: Int, endMinute: Int) {
        context.d4yloDataStore.edit {
            it[Keys.QUIET_START_MINUTE] = ((startMinute % 1440) + 1440) % 1440
            it[Keys.QUIET_END_MINUTE] = ((endMinute % 1440) + 1440) % 1440
        }
    }

    suspend fun setNotificationSound(enabled: Boolean) {
        context.d4yloDataStore.edit { it[Keys.SOUND_ENABLED] = enabled }
    }

    suspend fun setNotificationVibration(enabled: Boolean) {
        context.d4yloDataStore.edit { it[Keys.VIBRATION_ENABLED] = enabled }
    }

    suspend fun setSmartCompactStyle(enabled: Boolean) {
        context.d4yloDataStore.edit { it[Keys.SMART_COMPACT_STYLE] = enabled }
    }

    suspend fun setSnoozeDuration(minutes: Int) {
        context.d4yloDataStore.edit { it[Keys.SNOOZE_DURATION] = minutes.coerceIn(5, 60) }
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        context.d4yloDataStore.edit { it[Keys.THEME_MODE] = mode.name }
    }

    suspend fun setAdaptationSensitivity(sensitivity: AdaptationSensitivity) {
        context.d4yloDataStore.edit { it[Keys.ADAPTATION_SENSITIVITY] = sensitivity.name }
    }
}

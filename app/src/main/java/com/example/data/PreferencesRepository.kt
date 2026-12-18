package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "vizor_prefs")

data class UserPreferences(
    val darkTheme: Boolean = true,
    val soundEnabled: Boolean = true,
    val hapticEnabled: Boolean = true,
    val coachEnabled: Boolean = true,
    val kvkkCloudConsent: Boolean = false,
    val kvkkBannerShown: Boolean = false,
    val streakCount: Int = 1,
    val totalXp: Int = 0,
    val lastPracticeDay: String = "",
    val selectedGrid: String = "thirds"
)

class PreferencesRepository(private val context: Context) {
    private object Keys {
        val DARK_THEME = booleanPreferencesKey("dark_theme")
        val SOUND_ENABLED = booleanPreferencesKey("sound_enabled")
        val HAPTIC_ENABLED = booleanPreferencesKey("haptic_enabled")
        val COACH_ENABLED = booleanPreferencesKey("coach_enabled")
        val KVKK_CLOUD_CONSENT = booleanPreferencesKey("kvkk_cloud_consent")
        val KVKK_BANNER_SHOWN = booleanPreferencesKey("kvkk_banner_shown")
        val STREAK_COUNT = intPreferencesKey("streak_count")
        val TOTAL_XP = intPreferencesKey("total_xp")
        val LAST_PRACTICE_DAY = stringPreferencesKey("last_practice_day")
        val SELECTED_GRID = stringPreferencesKey("selected_grid")
    }

    val preferencesFlow: Flow<UserPreferences> = context.dataStore.data.map { prefs ->
        UserPreferences(
            darkTheme = prefs[Keys.DARK_THEME] ?: true,
            soundEnabled = prefs[Keys.SOUND_ENABLED] ?: true,
            hapticEnabled = prefs[Keys.HAPTIC_ENABLED] ?: true,
            coachEnabled = prefs[Keys.COACH_ENABLED] ?: true,
            kvkkCloudConsent = prefs[Keys.KVKK_CLOUD_CONSENT] ?: false,
            kvkkBannerShown = prefs[Keys.KVKK_BANNER_SHOWN] ?: false,
            streakCount = prefs[Keys.STREAK_COUNT] ?: 1,
            totalXp = prefs[Keys.TOTAL_XP] ?: 0,
            lastPracticeDay = prefs[Keys.LAST_PRACTICE_DAY] ?: "",
            selectedGrid = prefs[Keys.SELECTED_GRID] ?: "thirds"
        )
    }

    suspend fun setDarkTheme(enabled: Boolean) {
        context.dataStore.edit { it[Keys.DARK_THEME] = enabled }
    }

    suspend fun setSoundEnabled(enabled: Boolean) {
        context.dataStore.edit { it[Keys.SOUND_ENABLED] = enabled }
    }

    suspend fun setHapticEnabled(enabled: Boolean) {
        context.dataStore.edit { it[Keys.HAPTIC_ENABLED] = enabled }
    }

    suspend fun setCoachEnabled(enabled: Boolean) {
        context.dataStore.edit { it[Keys.COACH_ENABLED] = enabled }
    }

    suspend fun setKvkkConsent(consent: Boolean) {
        context.dataStore.edit {
            it[Keys.KVKK_CLOUD_CONSENT] = consent
            it[Keys.KVKK_BANNER_SHOWN] = true
        }
    }

    suspend fun setSelectedGrid(grid: String) {
        context.dataStore.edit { it[Keys.SELECTED_GRID] = grid }
    }

    suspend fun recordPracticeActivity(xpEarned: Int) {
        val formatter = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        val today = formatter.format(Date())
        val yesterday = formatter.format(Date(System.currentTimeMillis() - 86_400_000L))
        context.dataStore.edit { prefs ->
            val last = prefs[Keys.LAST_PRACTICE_DAY] ?: ""
            val currentStreak = prefs[Keys.STREAK_COUNT] ?: 0
            val nextStreak = when (last) {
                today -> currentStreak.coerceAtLeast(1)
                yesterday -> currentStreak + 1
                else -> 1
            }
            prefs[Keys.STREAK_COUNT] = nextStreak
            prefs[Keys.LAST_PRACTICE_DAY] = today
            prefs[Keys.TOTAL_XP] = (prefs[Keys.TOTAL_XP] ?: 0) + xpEarned
        }
    }
}

package com.sparklog.app.data.local

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.sparklog.app.data.model.AiProviderProfile
import com.sparklog.app.data.model.AppThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

private val Context.sparkSettingsDataStore by preferencesDataStore(name = "sparklog_settings")

data class SparkAppSettings(
    val aiProfiles: List<AiProviderProfile> = emptyList(),
    val activeAiProfileId: String? = null,
    val autoAnalyzeOnCardChange: Boolean = true,
    val themeMode: AppThemeMode = AppThemeMode.SYSTEM,
    val reminderEnabled: Boolean = false,
    val weeklyReviewReminder: Boolean = true,
    val staleDaysThreshold: Int = 7,
    val samplesSeededOnce: Boolean = false
) {
    val activeProfile: AiProviderProfile?
        get() = aiProfiles.firstOrNull { it.id == activeAiProfileId } ?: aiProfiles.firstOrNull()
}

class SettingsStore(private val context: Context) {

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    private object Keys {
        val AI_PROFILES = stringPreferencesKey("ai_profiles_json")
        val ACTIVE_AI_PROFILE_ID = stringPreferencesKey("active_ai_profile_id")
        val AUTO_ANALYZE_ON_CARD_CHANGE = booleanPreferencesKey("auto_analyze_on_card_change")
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val REMINDER_ENABLED = booleanPreferencesKey("reminder_enabled")
        val WEEKLY_REVIEW_REMINDER = booleanPreferencesKey("weekly_review_reminder")
        val STALE_DAYS_THRESHOLD = intPreferencesKey("stale_days_threshold")
        val SAMPLES_SEEDED_ONCE = booleanPreferencesKey("samples_seeded_once")
    }

    val settingsFlow: Flow<SparkAppSettings> = context.sparkSettingsDataStore.data.map { prefs ->
        val profilesJson = prefs[Keys.AI_PROFILES].orEmpty()
        val profiles = if (profilesJson.isBlank()) {
            emptyList()
        } else {
            runCatching { json.decodeFromString<List<AiProviderProfile>>(profilesJson) }
                .getOrDefault(emptyList())
        }
        val themeMode = prefs[Keys.THEME_MODE]
            ?.let { raw -> AppThemeMode.entries.firstOrNull { it.name == raw } }
            ?: AppThemeMode.SYSTEM

        SparkAppSettings(
            aiProfiles = profiles,
            activeAiProfileId = prefs[Keys.ACTIVE_AI_PROFILE_ID],
            autoAnalyzeOnCardChange = prefs[Keys.AUTO_ANALYZE_ON_CARD_CHANGE] ?: true,
            themeMode = themeMode,
            reminderEnabled = prefs[Keys.REMINDER_ENABLED] ?: false,
            weeklyReviewReminder = prefs[Keys.WEEKLY_REVIEW_REMINDER] ?: true,
            staleDaysThreshold = (prefs[Keys.STALE_DAYS_THRESHOLD] ?: 7).coerceIn(3, 30),
            samplesSeededOnce = prefs[Keys.SAMPLES_SEEDED_ONCE] ?: false
        )
    }

    suspend fun getSettings(): SparkAppSettings = settingsFlow.first()

    suspend fun markSamplesSeeded() {
        context.sparkSettingsDataStore.edit { prefs ->
            prefs[Keys.SAMPLES_SEEDED_ONCE] = true
        }
    }

    suspend fun setThemeMode(mode: AppThemeMode) {
        context.sparkSettingsDataStore.edit { prefs ->
            prefs[Keys.THEME_MODE] = mode.name
        }
    }

    suspend fun saveAiProfile(profile: AiProviderProfile, setActive: Boolean = true) {
        context.sparkSettingsDataStore.edit { prefs ->
            val current = decodeProfiles(prefs[Keys.AI_PROFILES])
            val updated = current.filterNot { it.id == profile.id } + profile
            prefs[Keys.AI_PROFILES] = json.encodeToString(updated)
            if (setActive || prefs[Keys.ACTIVE_AI_PROFILE_ID].isNullOrBlank()) {
                prefs[Keys.ACTIVE_AI_PROFILE_ID] = profile.id
            }
        }
    }

    suspend fun deleteAiProfile(profileId: String) {
        context.sparkSettingsDataStore.edit { prefs ->
            val updated = decodeProfiles(prefs[Keys.AI_PROFILES]).filterNot { it.id == profileId }
            prefs[Keys.AI_PROFILES] = json.encodeToString(updated)
            if (prefs[Keys.ACTIVE_AI_PROFILE_ID] == profileId) {
                val nextId = updated.firstOrNull()?.id
                if (nextId != null) {
                    prefs[Keys.ACTIVE_AI_PROFILE_ID] = nextId
                } else {
                    prefs.remove(Keys.ACTIVE_AI_PROFILE_ID)
                }
            }
        }
    }

    suspend fun setActiveAiProfile(profileId: String) {
        context.sparkSettingsDataStore.edit { prefs ->
            prefs[Keys.ACTIVE_AI_PROFILE_ID] = profileId
        }
    }

    suspend fun setAutoAnalyzeOnCardChange(enabled: Boolean) {
        context.sparkSettingsDataStore.edit { prefs ->
            prefs[Keys.AUTO_ANALYZE_ON_CARD_CHANGE] = enabled
        }
    }

    suspend fun updateReminderSettings(
        enabled: Boolean,
        weeklyReview: Boolean,
        staleDaysThreshold: Int
    ) {
        context.sparkSettingsDataStore.edit { prefs ->
            prefs[Keys.REMINDER_ENABLED] = enabled
            prefs[Keys.WEEKLY_REVIEW_REMINDER] = weeklyReview
            prefs[Keys.STALE_DAYS_THRESHOLD] = staleDaysThreshold.coerceIn(3, 30)
        }
    }

    private fun decodeProfiles(raw: String?): List<AiProviderProfile> {
        if (raw.isNullOrBlank()) return emptyList()
        return runCatching { json.decodeFromString<List<AiProviderProfile>>(raw) }
            .getOrDefault(emptyList())
    }
}

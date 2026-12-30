package com.cublink.dompetku.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "dompetku_settings")

data class UserSettings(
    val userName: String = "",
    val userEmail: String = "",
    val userPhotoUrl: String = "",
    val isSignedIn: Boolean = false,
    val isGuestMode: Boolean = false,
    val geminiApiKey: String = "",
    val selectedAiModel: String = "gemini-2.5-flash",
    val alarmEnabled: Boolean = false,
    val alarmHour: Int = 20,
    val alarmMinute: Int = 0,
    val monthlyBudget: Long = 0L,
    val googleWebClientId: String = "",
    val lightTheme: Boolean = false,
    val quickIcons: List<String> = List(4) { "" },
    val quickColors: List<Long> = List(4) { 0L }
)

object AvailableAiModels {
    val presets = listOf(
        "gemini-2.5-flash" to "Gemini 2.5 Flash (Cepat & Akurat)",
        "gemini-2.5-flash-lite" to "Gemini 2.5 Flash-Lite (Paling Ringan & Hemat Kuota)",
        "gemini-2.0-flash" to "Gemini 2.0 Flash (Stabil)",
        "gemini-1.5-flash" to "Gemini 1.5 Flash (Alternatif Gratis)"
    )
}

class SettingsDataStore(private val context: Context) {

    private object Keys {
        val USER_NAME = stringPreferencesKey("user_name")
        val USER_EMAIL = stringPreferencesKey("user_email")
        val USER_PHOTO_URL = stringPreferencesKey("user_photo_url")
        val IS_SIGNED_IN = booleanPreferencesKey("is_signed_in")
        val IS_GUEST_MODE = booleanPreferencesKey("is_guest_mode")
        val GEMINI_API_KEY = stringPreferencesKey("gemini_api_key")
        val SELECTED_AI_MODEL = stringPreferencesKey("selected_ai_model")
        val ALARM_ENABLED = booleanPreferencesKey("alarm_enabled")
        val ALARM_HOUR = intPreferencesKey("alarm_hour")
        val ALARM_MINUTE = intPreferencesKey("alarm_minute")
        val MONTHLY_BUDGET = longPreferencesKey("monthly_budget")
        val GOOGLE_WEB_CLIENT_ID = stringPreferencesKey("google_web_client_id")
        val LIGHT_THEME = booleanPreferencesKey("light_theme")
        fun quickIcon(i: Int) = stringPreferencesKey("quick_icon_$i")
        fun quickColor(i: Int) = longPreferencesKey("quick_color_$i")
    }

    val settingsFlow: Flow<UserSettings> = context.dataStore.data.map { prefs ->
        UserSettings(
            userName = prefs[Keys.USER_NAME] ?: "",
            userEmail = prefs[Keys.USER_EMAIL] ?: "",
            userPhotoUrl = prefs[Keys.USER_PHOTO_URL] ?: "",
            isSignedIn = prefs[Keys.IS_SIGNED_IN] ?: false,
            isGuestMode = prefs[Keys.IS_GUEST_MODE] ?: false,
            geminiApiKey = prefs[Keys.GEMINI_API_KEY] ?: "",
            selectedAiModel = prefs[Keys.SELECTED_AI_MODEL] ?: "gemini-2.5-flash",
            alarmEnabled = prefs[Keys.ALARM_ENABLED] ?: false,
            alarmHour = prefs[Keys.ALARM_HOUR] ?: 20,
            alarmMinute = prefs[Keys.ALARM_MINUTE] ?: 0,
            monthlyBudget = prefs[Keys.MONTHLY_BUDGET] ?: 0L,
            googleWebClientId = prefs[Keys.GOOGLE_WEB_CLIENT_ID] ?: "",
            lightTheme = prefs[Keys.LIGHT_THEME] ?: false,
            quickIcons = List(4) { i -> prefs[Keys.quickIcon(i)] ?: "" },
            quickColors = List(4) { i -> prefs[Keys.quickColor(i)] ?: 0L }
        )
    }

    suspend fun saveGoogleUser(name: String, email: String, photoUrl: String) {
        context.dataStore.edit {
            it[Keys.USER_NAME] = name
            it[Keys.USER_EMAIL] = email
            it[Keys.USER_PHOTO_URL] = photoUrl
            it[Keys.IS_SIGNED_IN] = true
            it[Keys.IS_GUEST_MODE] = false
        }
    }

    suspend fun enterGuestMode() {
        context.dataStore.edit {
            it[Keys.USER_NAME] = "Pengguna Dompetku"
            it[Keys.USER_EMAIL] = "Mode Lokal (Offline)"
            it[Keys.USER_PHOTO_URL] = ""
            it[Keys.IS_SIGNED_IN] = true
            it[Keys.IS_GUEST_MODE] = true
        }
    }

    suspend fun signOut() {
        context.dataStore.edit {
            it[Keys.IS_SIGNED_IN] = false
            it[Keys.IS_GUEST_MODE] = false
            it[Keys.USER_NAME] = ""
            it[Keys.USER_EMAIL] = ""
            it[Keys.USER_PHOTO_URL] = ""
        }
    }

    suspend fun saveAiConfig(apiKey: String, model: String) {
        context.dataStore.edit {
            it[Keys.GEMINI_API_KEY] = apiKey.trim()
            it[Keys.SELECTED_AI_MODEL] = model.trim().ifEmpty { "gemini-2.5-flash" }
        }
    }

    suspend fun saveLightTheme(light: Boolean) {
        context.dataStore.edit { it[Keys.LIGHT_THEME] = light }
    }

    suspend fun saveQuickIcon(index: Int, emoji: String, color: Long) {
        context.dataStore.edit {
            it[Keys.quickIcon(index)] = emoji
            it[Keys.quickColor(index)] = color
        }
    }

    suspend fun saveAlarmConfig(enabled: Boolean, hour: Int, minute: Int) {
        context.dataStore.edit {
            it[Keys.ALARM_ENABLED] = enabled
            it[Keys.ALARM_HOUR] = hour
            it[Keys.ALARM_MINUTE] = minute
        }
    }

    suspend fun saveMonthlyBudget(amount: Long) {
        context.dataStore.edit {
            it[Keys.MONTHLY_BUDGET] = amount.coerceAtLeast(0L)
        }
    }

    suspend fun saveGoogleWebClientId(clientId: String) {
        context.dataStore.edit {
            it[Keys.GOOGLE_WEB_CLIENT_ID] = clientId.trim()
        }
    }
}

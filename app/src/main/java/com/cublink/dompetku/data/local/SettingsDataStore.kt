package com.cublink.dompetku.data.local

import com.cublink.dompetku.util.BudgetPlan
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
    val selectedAiModel: String = "gemini-3.5-flash-lite",
    val alarmEnabled: Boolean = false,
    val alarmHour: Int = 20,
    val alarmMinute: Int = 0,
    val monthlyBudget: Long = 0L,
    val budgetPlan: BudgetPlan = BudgetPlan(),
    val googleWebClientId: String = "",
    val lightTheme: Boolean = false,
    val logoEmoji: String = "",
    val logoColor: Long = 0L,
    val logoPhoto: String = ""
)

object AvailableAiModels {
    val presets = listOf(
        "gemini-3.5-flash-lite" to "Gemini 3.5 Flash-Lite (hemat kuota)",
        "gemini-3.6-flash" to "Gemini 3.6 Flash (seimbang)",
        "gemini-3.8-flash" to "Gemini 3.8 Flash (lebih pintar)",
        "gemini-3.1-pro-preview" to "Gemini 3.1 Pro Preview (mungkin berbayar)"
    )
}

class SettingsDataStore(private val context: Context) {

    private fun spans(text: String?): List<Pair<Long, Long>> =
        text.orEmpty().split(",").mapNotNull {
            val start = it.substringBefore(':').toLongOrNull() ?: 0L
            val end = it.substringAfter(':', "").toLongOrNull() ?: 0L
            if (start > 0L && end > start) start to end else null
        }

    private fun idSet(text: String?): Set<Long> =
        text.orEmpty().split(",").mapNotNull { it.toLongOrNull() }.toSet()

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
        val PLAN_INCOME = longPreferencesKey("plan_income")
        val PLAN_SAVINGS = intPreferencesKey("plan_savings_percent")
        val PLAN_INSTALLMENT = longPreferencesKey("plan_installment")
        val PLAN_EMERGENCY = intPreferencesKey("plan_emergency_percent")
        val PLAN_DEBT = intPreferencesKey("plan_debt_percent")
        val PLAN_REQUIRED = stringPreferencesKey("plan_required_categories")
        val PLAN_BUSINESS = stringPreferencesKey("plan_business_categories")
        val PLAN_PERIOD_START = longPreferencesKey("plan_period_start")
        val PLAN_PERIOD_END = longPreferencesKey("plan_period_end")
        val PLAN_PAYDAY = intPreferencesKey("plan_payday")
        val PLAN_CORRECTIONS = stringPreferencesKey("plan_corrections")
        val GOOGLE_WEB_CLIENT_ID = stringPreferencesKey("google_web_client_id")
        val LIGHT_THEME = booleanPreferencesKey("light_theme")
        val LOGO_EMOJI = stringPreferencesKey("logo_emoji")
        val LOGO_COLOR = longPreferencesKey("logo_color")
        val LOGO_PHOTO = stringPreferencesKey("logo_photo")
    }

    val settingsFlow: Flow<UserSettings> = context.dataStore.data.map { prefs ->
        UserSettings(
            userName = prefs[Keys.USER_NAME] ?: "",
            userEmail = prefs[Keys.USER_EMAIL] ?: "",
            userPhotoUrl = prefs[Keys.USER_PHOTO_URL] ?: "",
            isSignedIn = prefs[Keys.IS_SIGNED_IN] ?: false,
            isGuestMode = prefs[Keys.IS_GUEST_MODE] ?: false,
            geminiApiKey = prefs[Keys.GEMINI_API_KEY] ?: "",
            selectedAiModel = prefs[Keys.SELECTED_AI_MODEL]
                ?.takeUnless { it in setOf("gemini-2.5-flash", "gemini-2.0-flash", "gemini-1.5-flash") }
                ?: "gemini-3.5-flash-lite",
            alarmEnabled = prefs[Keys.ALARM_ENABLED] ?: false,
            alarmHour = prefs[Keys.ALARM_HOUR] ?: 20,
            alarmMinute = prefs[Keys.ALARM_MINUTE] ?: 0,
            monthlyBudget = prefs[Keys.MONTHLY_BUDGET] ?: 0L,
            budgetPlan = BudgetPlan(
                fixedIncome = prefs[Keys.PLAN_INCOME] ?: 0L,
                savingsPercent = prefs[Keys.PLAN_SAVINGS] ?: 20,
                installment = prefs[Keys.PLAN_INSTALLMENT] ?: 0L,
                emergencyPercent = prefs[Keys.PLAN_EMERGENCY] ?: 40,
                debtPercent = prefs[Keys.PLAN_DEBT] ?: 30,
                requiredCategories = idSet(prefs[Keys.PLAN_REQUIRED]),
                businessCategories = idSet(prefs[Keys.PLAN_BUSINESS]),
                payday = prefs[Keys.PLAN_PAYDAY] ?: 25,
                corrections = spans(prefs[Keys.PLAN_CORRECTIONS]).ifEmpty {
                    // Koreksi dari versi 3.3 yang hanya menyimpan satu periode
                    spans("${prefs[Keys.PLAN_PERIOD_START] ?: 0L}:${prefs[Keys.PLAN_PERIOD_END] ?: 0L}")
                }
            ),
            googleWebClientId = prefs[Keys.GOOGLE_WEB_CLIENT_ID] ?: "",
            lightTheme = prefs[Keys.LIGHT_THEME] ?: false,
            logoEmoji = prefs[Keys.LOGO_EMOJI] ?: "",
            logoColor = prefs[Keys.LOGO_COLOR] ?: 0L,
            logoPhoto = prefs[Keys.LOGO_PHOTO] ?: ""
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
            it[Keys.SELECTED_AI_MODEL] = model.trim().ifEmpty { "gemini-3.5-flash-lite" }
        }
    }

    suspend fun saveLightTheme(light: Boolean) {
        context.dataStore.edit { it[Keys.LIGHT_THEME] = light }
    }

    suspend fun saveLogo(emoji: String, color: Long, photo: String) {
        context.dataStore.edit {
            it[Keys.LOGO_EMOJI] = emoji
            it[Keys.LOGO_COLOR] = color
            it[Keys.LOGO_PHOTO] = photo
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

    suspend fun saveBudgetPlan(plan: BudgetPlan) {
        context.dataStore.edit {
            it[Keys.PLAN_INCOME] = plan.fixedIncome.coerceAtLeast(0L)
            it[Keys.PLAN_SAVINGS] = plan.savingsPercent.coerceIn(0, 100)
            it[Keys.PLAN_INSTALLMENT] = plan.installment.coerceAtLeast(0L)
            it[Keys.PLAN_EMERGENCY] = plan.emergencyPercent.coerceIn(0, 100)
            it[Keys.PLAN_DEBT] = plan.debtPercent.coerceIn(0, 100)
            it[Keys.PLAN_REQUIRED] = plan.requiredCategories.joinToString(",")
            it[Keys.PLAN_BUSINESS] = plan.businessCategories.joinToString(",")
            it[Keys.PLAN_PAYDAY] = plan.payday.coerceIn(1, 31)
            it[Keys.PLAN_CORRECTIONS] = plan.corrections.joinToString(",") { span -> "${span.first}:${span.second}" }
            it.remove(Keys.PLAN_PERIOD_START)
            it.remove(Keys.PLAN_PERIOD_END)
        }
    }

    suspend fun saveGoogleWebClientId(clientId: String) {
        context.dataStore.edit {
            it[Keys.GOOGLE_WEB_CLIENT_ID] = clientId.trim()
        }
    }
}

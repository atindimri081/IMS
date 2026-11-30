package com.ims.mobile.data.local.datastore

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

enum class AppThemeMode(val storageValue: String, val displayName: String) {
    LIGHT("light", "Light"),
    DARK("dark", "Dark"),
    SYSTEM("system", "System Default");

    companion object {
        fun fromStorageValue(value: String?): AppThemeMode {
            return entries.firstOrNull { it.storageValue == value } ?: SYSTEM
        }
    }
}

enum class AppThemePalette(val storageValue: String, val displayName: String, val hexSummary: String) {
    MIDNIGHT_TEAL("midnight_teal", "Midnight Teal", "[0B132B, 1C2541, 3A506B, 5BC0BE]"),
    ROSE_BLUSH("rose_blush", "Rose Blush", "[CB7087, EDBECA, FFD6DC, FFF1E4]"),
    PLUM_SAGE("plum_sage", "Plum Sage", "[774D78, AF8EB1, B7D0CC, F1E3C4]");

    companion object {
        fun fromStorageValue(value: String?): AppThemePalette {
            return entries.firstOrNull { it.storageValue == value } ?: MIDNIGHT_TEAL
        }
    }
}

@Singleton
class PreferencesManager @Inject constructor(
    private val dataStore: DataStore<Preferences>
) {
    companion object {
        val KEY_BUSINESS_NAME = stringPreferencesKey("business_name")
        val KEY_CURRENCY_SYMBOL = stringPreferencesKey("currency_symbol")
        val KEY_FIRST_LAUNCH_TIME = longPreferencesKey("first_launch_time")
        val KEY_LAST_BACKUP_TIME = longPreferencesKey("last_backup_time")
        val KEY_APP_THEME = stringPreferencesKey("app_theme")
        val KEY_THEME_PALETTE = stringPreferencesKey("theme_palette")
        val KEY_AUTH_TOKEN = stringPreferencesKey("auth_token")
        val KEY_AUTH_USERNAME = stringPreferencesKey("auth_username")
        val KEY_AUTH_USER_NAME = stringPreferencesKey("auth_user_name")
        val KEY_AUTH_USER_ROLE = stringPreferencesKey("auth_user_role")
    }

    val authToken: Flow<String?> = dataStore.data.map { preferences ->
        preferences[KEY_AUTH_TOKEN]
    }

    val authUsername: Flow<String?> = dataStore.data.map { preferences ->
        preferences[KEY_AUTH_USERNAME]
    }

    val authUserName: Flow<String?> = dataStore.data.map { preferences ->
        preferences[KEY_AUTH_USER_NAME]
    }

    val authUserRole: Flow<String?> = dataStore.data.map { preferences ->
        preferences[KEY_AUTH_USER_ROLE] ?: "USER"
    }

    val isLoggedIn: Flow<Boolean> = dataStore.data.map { preferences ->
        !preferences[KEY_AUTH_USERNAME].isNullOrBlank()
    }

    val businessName: Flow<String> = dataStore.data.map { preferences ->
        preferences[KEY_BUSINESS_NAME] ?: "My Business"
    }

    val currencySymbol: Flow<String> = dataStore.data.map { preferences ->
        preferences[KEY_CURRENCY_SYMBOL] ?: "₹"
    }

    val firstLaunchTime: Flow<Long> = dataStore.data.map { preferences ->
        preferences[KEY_FIRST_LAUNCH_TIME] ?: 0L
    }

    val appThemeMode: Flow<AppThemeMode> = dataStore.data.map { preferences ->
        AppThemeMode.fromStorageValue(preferences[KEY_APP_THEME])
    }

    val appThemePalette: Flow<AppThemePalette> = dataStore.data.map { preferences ->
        AppThemePalette.fromStorageValue(preferences[KEY_THEME_PALETTE])
    }

    suspend fun initializeFirstLaunchIfNeeded() {
        dataStore.edit { preferences ->
            if (preferences[KEY_FIRST_LAUNCH_TIME] == null) {
                preferences[KEY_FIRST_LAUNCH_TIME] = System.currentTimeMillis()
                preferences[KEY_BUSINESS_NAME] = "My Business"
                preferences[KEY_CURRENCY_SYMBOL] = "₹"
                preferences[KEY_APP_THEME] = AppThemeMode.SYSTEM.storageValue
            }
        }
    }

    suspend fun setBusinessName(name: String) {
        dataStore.edit { preferences ->
            preferences[KEY_BUSINESS_NAME] = name
        }
    }

    suspend fun setAppThemeMode(themeMode: AppThemeMode) {
        dataStore.edit { preferences ->
            preferences[KEY_APP_THEME] = themeMode.storageValue
        }
    }

    suspend fun setAppThemePalette(palette: AppThemePalette) {
        dataStore.edit { preferences ->
            preferences[KEY_THEME_PALETTE] = palette.storageValue
        }
    }

    suspend fun saveAuthSession(token: String, username: String, name: String, role: String) {
        dataStore.edit { preferences ->
            preferences[KEY_AUTH_TOKEN] = token
            preferences[KEY_AUTH_USERNAME] = username
            preferences[KEY_AUTH_USER_NAME] = name
            preferences[KEY_AUTH_USER_ROLE] = role
        }
    }

    suspend fun clearAuthSession() {
        dataStore.edit { preferences ->
            preferences.remove(KEY_AUTH_TOKEN)
            preferences.remove(KEY_AUTH_USERNAME)
            preferences.remove(KEY_AUTH_USER_NAME)
            preferences.remove(KEY_AUTH_USER_ROLE)
        }
    }
}

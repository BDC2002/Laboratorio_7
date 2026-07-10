package com.illareklab.demodata.data.session

import android.annotation.SuppressLint
import android.content.Context
import android.provider.Settings
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.illareklab.demodata.data.remote.NetworkConstants
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.sessionDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "fleet_session"
)

class SessionManager(private val context: Context) {

    private companion object {
        val KEY_IS_LOGGED_IN  = booleanPreferencesKey("is_logged_in")
        val KEY_USERNAME      = stringPreferencesKey("username")
        val KEY_ACCESS_TOKEN  = stringPreferencesKey("access_token")
        val KEY_REFRESH_TOKEN = stringPreferencesKey("refresh_token")
        val KEY_DARK_MODE     = booleanPreferencesKey("dark_mode")
        val KEY_PROJECT_SLUG  = stringPreferencesKey("project_slug")
    }

    val isLoggedIn: Flow<Boolean> = context.sessionDataStore.data
        .map { prefs -> prefs[KEY_IS_LOGGED_IN] ?: false }

    val currentUsername: Flow<String?> = context.sessionDataStore.data
        .map { prefs -> prefs[KEY_USERNAME] }

    val accessToken: Flow<String?> = context.sessionDataStore.data
        .map { prefs -> prefs[KEY_ACCESS_TOKEN] }

    val refreshToken: Flow<String?> = context.sessionDataStore.data
        .map { prefs -> prefs[KEY_REFRESH_TOKEN] }

    val isDarkMode: Flow<Boolean?> = context.sessionDataStore.data
        .map { prefs -> prefs[KEY_DARK_MODE] }

    val projectSlug: Flow<String?> = context.sessionDataStore.data
        .map { prefs -> prefs[KEY_PROJECT_SLUG] ?: NetworkConstants.PROJECT_SLUG }

    @SuppressLint("HardwareIds")
    fun getDeviceId(): String {
        return Settings.Secure.getString(
            context.contentResolver,
            Settings.Secure.ANDROID_ID
        ) ?: "unknown_device"
    }

    suspend fun login(username: String, access: String, refresh: String) {
        context.sessionDataStore.edit { prefs ->
            prefs[KEY_IS_LOGGED_IN]  = true
            prefs[KEY_USERNAME]      = username
            prefs[KEY_ACCESS_TOKEN]  = access
            prefs[KEY_REFRESH_TOKEN] = refresh
        }
    }

    suspend fun updateTokens(access: String, refresh: String) {
        context.sessionDataStore.edit { prefs ->
            prefs[KEY_ACCESS_TOKEN]  = access
            prefs[KEY_REFRESH_TOKEN] = refresh
        }
    }

    suspend fun setProjectSlug(slug: String) {
        context.sessionDataStore.edit { prefs ->
            prefs[KEY_PROJECT_SLUG] = slug
        }
    }

    suspend fun setDarkMode(enabled: Boolean) {
        context.sessionDataStore.edit { prefs -> prefs[KEY_DARK_MODE] = enabled }
    }

    suspend fun logout() {
        context.sessionDataStore.edit { prefs ->
            val currentTheme = prefs[KEY_DARK_MODE]
            val currentSlug  = prefs[KEY_PROJECT_SLUG]
            prefs.clear()
            if (currentTheme != null) prefs[KEY_DARK_MODE]    = currentTheme
            if (currentSlug  != null) prefs[KEY_PROJECT_SLUG] = currentSlug
        }
    }
}
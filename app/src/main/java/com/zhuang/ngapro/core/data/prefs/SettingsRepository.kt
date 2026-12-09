package com.zhuang.ngapro.core.data.prefs

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.zhuang.ngapro.core.data.model.AppSettings
import com.zhuang.ngapro.core.data.model.ThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "nga_pro_settings")

class SettingsRepository(private val context: Context) {

    private object Keys {
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val DOMAIN = stringPreferencesKey("domain")
        val FONT_SIZE = intPreferencesKey("font_size")
        val SHOW_IMAGES = booleanPreferencesKey("show_images")
        val SHOW_SIGNATURE = booleanPreferencesKey("show_signature")
        val DEFAULT_START_COMMUNITY = booleanPreferencesKey("default_start_community")
        val AI_BASE_URL = stringPreferencesKey("ai_base_url")
        val AI_API_KEY = stringPreferencesKey("ai_api_key")
        val AI_MODEL = stringPreferencesKey("ai_model")
        val ACTIVE_UID = stringPreferencesKey("active_uid")
        val ACTIVE_CID = stringPreferencesKey("active_cid")
        val ACTIVE_USERNAME = stringPreferencesKey("active_username")
    }

    val settingsFlow: Flow<AppSettings> = context.dataStore.data.map { p ->
        AppSettings(
            themeMode = runCatching {
                ThemeMode.valueOf(p[Keys.THEME_MODE] ?: ThemeMode.PARCHMENT.name)
            }.getOrDefault(ThemeMode.PARCHMENT),
            domain = p[Keys.DOMAIN] ?: "https://bbs.nga.cn",
            fontSizeSp = p[Keys.FONT_SIZE] ?: 16,
            showImages = p[Keys.SHOW_IMAGES] ?: true,
            showSignature = p[Keys.SHOW_SIGNATURE] ?: false,
            defaultStartCommunity = p[Keys.DEFAULT_START_COMMUNITY] ?: true,
            aiBaseUrl = p[Keys.AI_BASE_URL] ?: "https://api.deepseek.com/v1",
            aiApiKey = p[Keys.AI_API_KEY] ?: "",
            aiModel = p[Keys.AI_MODEL] ?: "deepseek-chat",
            activeUid = p[Keys.ACTIVE_UID] ?: "",
            activeCid = p[Keys.ACTIVE_CID] ?: "",
            activeUsername = p[Keys.ACTIVE_USERNAME] ?: ""
        )
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        context.dataStore.edit { it[Keys.THEME_MODE] = mode.name }
    }

    suspend fun setDomain(domain: String) {
        context.dataStore.edit { it[Keys.DOMAIN] = domain }
    }

    suspend fun setFontSize(sp: Int) {
        context.dataStore.edit { it[Keys.FONT_SIZE] = sp.coerceIn(13, 22) }
    }

    suspend fun setShowImages(show: Boolean) {
        context.dataStore.edit { it[Keys.SHOW_IMAGES] = show }
    }

    suspend fun setShowSignature(show: Boolean) {
        context.dataStore.edit { it[Keys.SHOW_SIGNATURE] = show }
    }

    suspend fun setDefaultStartCommunity(startCommunity: Boolean) {
        context.dataStore.edit { it[Keys.DEFAULT_START_COMMUNITY] = startCommunity }
    }

    suspend fun setAiConfig(baseUrl: String, apiKey: String, model: String) {
        context.dataStore.edit {
            it[Keys.AI_BASE_URL] = baseUrl.trim()
            it[Keys.AI_API_KEY] = apiKey.trim()
            it[Keys.AI_MODEL] = model.trim()
        }
    }

    suspend fun setActiveAccount(uid: String, cid: String, username: String) {
        context.dataStore.edit {
            it[Keys.ACTIVE_UID] = uid.trim()
            it[Keys.ACTIVE_CID] = cid.trim()
            it[Keys.ACTIVE_USERNAME] = username.trim()
        }
    }

    suspend fun clearActiveAccount() {
        context.dataStore.edit {
            it.remove(Keys.ACTIVE_UID)
            it.remove(Keys.ACTIVE_CID)
            it.remove(Keys.ACTIVE_USERNAME)
        }
    }
}

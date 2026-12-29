package com.example.core.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.core.common.AppLanguage
import com.example.core.common.AppLanguageMode
import com.example.core.designsystem.ThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.util.Locale

private val Context.momentaPrefs: DataStore<Preferences> by preferencesDataStore(name = "momenta_prefs")

class MomentaPreferences(private val context: Context) {
    private val keyLanguageMode = stringPreferencesKey("app_language_mode")
    private val keyLegacyLanguage = stringPreferencesKey("app_language")
    private val keyThemeMode = stringPreferencesKey("app_theme_mode")

    // Automatic update preferences (battery-safe cooldown + cached manifest + Wi-Fi default)
    private val keyUpdateAllowMobileData = booleanPreferencesKey("update_allow_mobile_data")
    private val keyUpdateLastCheckEpochMs = longPreferencesKey("update_last_check_epoch_ms")
    private val keyUpdateCachedManifestJson = stringPreferencesKey("update_cached_manifest_json")
    private val keyUpdateCachedEtag = stringPreferencesKey("update_cached_etag")
    private val keyUpdateDismissedVersion = intPreferencesKey("update_dismissed_version_code")
    private val keyNotifPermissionPrompted = booleanPreferencesKey("notif_permission_prompted")

    val languageMode: Flow<AppLanguageMode> = context.momentaPrefs.data.map { prefs ->
        val rawMode = prefs[keyLanguageMode]
        if (rawMode != null) {
            AppLanguageMode.fromCode(rawMode)
        } else {
            // Preserve legacy manual choice if present; otherwise default to AUTO device locale.
            when (prefs[keyLegacyLanguage]?.uppercase(Locale.ROOT)) {
                "AR_EG" -> AppLanguageMode.AR_EG
                "AR" -> AppLanguageMode.AR
                "EN" -> AppLanguageMode.EN
                else -> AppLanguageMode.AUTO
            }
        }
    }

    val language: Flow<AppLanguage> = languageMode.map { mode ->
        mode.resolve(Locale.getDefault())
    }

    val themeMode: Flow<ThemeMode> = context.momentaPrefs.data.map { prefs ->
        ThemeMode.fromCode(prefs[keyThemeMode])
    }

    val updateAllowMobileData: Flow<Boolean> = context.momentaPrefs.data.map { prefs ->
        prefs[keyUpdateAllowMobileData] ?: false
    }

    val updateLastCheckEpochMs: Flow<Long> = context.momentaPrefs.data.map { prefs ->
        prefs[keyUpdateLastCheckEpochMs] ?: 0L
    }

    val updateCachedManifestJson: Flow<String?> = context.momentaPrefs.data.map { prefs ->
        prefs[keyUpdateCachedManifestJson]
    }

    val updateDismissedVersionCode: Flow<Int> = context.momentaPrefs.data.map { prefs ->
        prefs[keyUpdateDismissedVersion] ?: 0
    }

    val notifPermissionPrompted: Flow<Boolean> = context.momentaPrefs.data.map { prefs ->
        prefs[keyNotifPermissionPrompted] ?: false
    }

    suspend fun getUpdateCachedEtag(): String? = context.momentaPrefs.data.first()[keyUpdateCachedEtag]

    suspend fun setUpdateAllowMobileData(allow: Boolean) {
        context.momentaPrefs.edit { it[keyUpdateAllowMobileData] = allow }
    }

    suspend fun setUpdateCheckResult(epochMs: Long, manifestJson: String?, etag: String?) {
        context.momentaPrefs.edit { prefs ->
            prefs[keyUpdateLastCheckEpochMs] = epochMs
            if (!manifestJson.isNullOrBlank()) {
                prefs[keyUpdateCachedManifestJson] = manifestJson
            }
            if (!etag.isNullOrBlank()) {
                prefs[keyUpdateCachedEtag] = etag
            }
        }
    }

    suspend fun setUpdateDismissedVersionCode(versionCode: Int) {
        context.momentaPrefs.edit { it[keyUpdateDismissedVersion] = versionCode }
    }

    suspend fun setNotifPermissionPrompted(prompted: Boolean) {
        context.momentaPrefs.edit { it[keyNotifPermissionPrompted] = prompted }
    }

    suspend fun setLanguageMode(mode: AppLanguageMode) {
        context.momentaPrefs.edit { prefs ->
            prefs[keyLanguageMode] = mode.code
            if (mode == AppLanguageMode.AUTO) {
                prefs.remove(keyLegacyLanguage)
            } else {
                prefs[keyLegacyLanguage] = mode.code
            }
        }
    }

    suspend fun setLanguage(language: AppLanguage) {
        val mode = when (language) {
            AppLanguage.AR_EG -> AppLanguageMode.AR_EG
            AppLanguage.AR -> AppLanguageMode.AR
            AppLanguage.EN -> AppLanguageMode.EN
        }
        setLanguageMode(mode)
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        context.momentaPrefs.edit { prefs ->
            prefs[keyThemeMode] = mode.code
        }
    }

    suspend fun getPublishedE2eeBundleKey(userId: String): String? {
        if (userId.isBlank()) return null
        val key = stringPreferencesKey("e2ee_published_sig_${sanitizePrefKey(userId)}")
        return context.momentaPrefs.data.first()[key]
    }

    suspend fun setPublishedE2eeBundleKey(userId: String, signature: String) {
        if (userId.isBlank()) return
        val key = stringPreferencesKey("e2ee_published_sig_${sanitizePrefKey(userId)}")
        context.momentaPrefs.edit { prefs ->
            prefs[key] = signature
        }
    }

    fun observeChatWallpaper(userId: String, conversationId: String): Flow<String?> {
        if (userId.isBlank() || conversationId.isBlank()) {
            return kotlinx.coroutines.flow.flowOf(null)
        }
        val key = stringPreferencesKey("chat_bg_${sanitizePrefKey(userId)}_${sanitizePrefKey(conversationId)}")
        return context.momentaPrefs.data.map { prefs -> prefs[key]?.takeIf { it.isNotBlank() } }
    }

    suspend fun setChatWallpaper(userId: String, conversationId: String, filePath: String?) {
        if (userId.isBlank() || conversationId.isBlank()) return
        val key = stringPreferencesKey("chat_bg_${sanitizePrefKey(userId)}_${sanitizePrefKey(conversationId)}")
        context.momentaPrefs.edit { prefs ->
            if (filePath.isNullOrBlank()) {
                prefs.remove(key)
            } else {
                prefs[key] = filePath
            }
        }
    }

    private val keyAppIcon = stringPreferencesKey("selected_app_icon")
    private val keyChatBubbleShape = stringPreferencesKey("chat_bubble_shape")
    private val keyChatBubbleTheme = stringPreferencesKey("chat_bubble_theme")
    private val keyChatWallpaperPreset = stringPreferencesKey("chat_wallpaper_preset")

    val selectedAppIcon: Flow<AppIconOption> = context.momentaPrefs.data.map { prefs ->
        AppIconOption.fromCode(prefs[keyAppIcon])
    }

    suspend fun setSelectedAppIcon(option: AppIconOption) {
        context.momentaPrefs.edit { prefs ->
            prefs[keyAppIcon] = option.code
        }
    }

    val chatAppearance: Flow<ChatAppearanceSettings> = context.momentaPrefs.data.map { prefs ->
        ChatAppearanceSettings(
            bubbleShape = ChatBubbleShape.fromCode(prefs[keyChatBubbleShape]),
            bubbleTheme = ChatBubbleTheme.fromCode(prefs[keyChatBubbleTheme]),
            wallpaperPreset = ChatWallpaperPreset.fromCode(prefs[keyChatWallpaperPreset])
        )
    }

    suspend fun setChatBubbleShape(shape: ChatBubbleShape) {
        context.momentaPrefs.edit { it[keyChatBubbleShape] = shape.code }
    }

    suspend fun setChatBubbleTheme(theme: ChatBubbleTheme) {
        context.momentaPrefs.edit { it[keyChatBubbleTheme] = theme.code }
    }

    suspend fun setChatWallpaperPreset(preset: ChatWallpaperPreset) {
        context.momentaPrefs.edit { it[keyChatWallpaperPreset] = preset.code }
    }

    private fun chatOrgKey(userId: String) =
        stringPreferencesKey("chat_org_json_${sanitizePrefKey(userId)}")

    fun observeChatOrganization(userId: String): Flow<ChatOrganizationState> {
        if (userId.isBlank()) return kotlinx.coroutines.flow.flowOf(ChatOrganizationState())
        val key = chatOrgKey(userId)
        return context.momentaPrefs.data.map { prefs ->
            ChatOrganizationState.fromJsonString(prefs[key])
        }
    }

    suspend fun updateChatOrganization(
        userId: String,
        transform: (ChatOrganizationState) -> ChatOrganizationState
    ) {
        if (userId.isBlank()) return
        val key = chatOrgKey(userId)
        context.momentaPrefs.edit { prefs ->
            val current = ChatOrganizationState.fromJsonString(prefs[key])
            val next = transform(current)
            prefs[key] = next.toJsonString()
        }
    }

    private fun sanitizePrefKey(raw: String): String =
        raw.replace(Regex("[^a-zA-Z0-9_-]"), "_").take(80)
}

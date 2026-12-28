package com.example.core.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.core.common.AppLanguage
import com.example.core.common.AppLanguageMode
import com.example.core.designsystem.ThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.util.Locale

private val Context.momentaPrefs: DataStore<Preferences> by preferencesDataStore(name = "momenta_prefs")

class MomentaPreferences(private val context: Context) {
    private val keyLanguageMode = stringPreferencesKey("app_language_mode")
    private val keyLegacyLanguage = stringPreferencesKey("app_language")
    private val keyThemeMode = stringPreferencesKey("app_theme_mode")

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
}

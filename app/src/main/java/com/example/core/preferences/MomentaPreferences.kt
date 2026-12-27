package com.example.core.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.core.common.AppLanguage
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.momentaPrefs: DataStore<Preferences> by preferencesDataStore(name = "momenta_prefs")

class MomentaPreferences(private val context: Context) {
    private val keyLanguage = stringPreferencesKey("app_language")

    val language: Flow<AppLanguage> = context.momentaPrefs.data.map { prefs ->
        AppLanguage.fromCode(prefs[keyLanguage])
    }

    suspend fun setLanguage(language: AppLanguage) {
        context.momentaPrefs.edit { prefs ->
            prefs[keyLanguage] = language.code
        }
    }
}

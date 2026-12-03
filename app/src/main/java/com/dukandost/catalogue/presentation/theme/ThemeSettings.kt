package com.dukandost.catalogue.presentation.theme

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map

private val Context.themePreferences by preferencesDataStore(name = "display_settings")

enum class AppThemeMode { SYSTEM, LIGHT, DARK }

@Singleton
class ThemeSettings @Inject constructor(@ApplicationContext private val context: Context) {
    private val modeKey = stringPreferencesKey("theme_mode")

    val mode: Flow<AppThemeMode> = context.themePreferences.data
        .catch { if (it is IOException) emit(androidx.datastore.preferences.core.emptyPreferences()) else throw it }
        .map { preferences ->
            preferences[modeKey]?.let { value -> AppThemeMode.entries.firstOrNull { it.name == value } }
                ?: AppThemeMode.SYSTEM
        }

    suspend fun setMode(mode: AppThemeMode) {
        context.themePreferences.edit { it[modeKey] = mode.name }
    }
}

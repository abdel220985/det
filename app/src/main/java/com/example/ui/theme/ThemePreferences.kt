package com.example.ui.theme

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import java.io.IOException

private val Context.editorialThemeDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "editorial_theme_prefs"
)

enum class ReadingScale(
    val label: String,
    val description: String,
    val multiplier: Float
) {
    STANDARD("Standard", "Ausgewogene Buchdruck-Größe", 1.0f),
    LARGE("Groß", "Erhöhter Lesekomfort (+18 %)", 1.18f)
}

data class EditorialThemeSettings(
    val darkModeEnabled: Boolean = false,
    val readingScale: ReadingScale = ReadingScale.STANDARD
)

class ThemePreferencesRepository(private val context: Context) {

    private object Keys {
        val DARK_MODE = booleanPreferencesKey("editorial_dark_mode")
        val LARGE_FONT = booleanPreferencesKey("editorial_large_font")
    }

    val settings: Flow<EditorialThemeSettings> = context.applicationContext.editorialThemeDataStore.data
        .catch { exception ->
            if (exception is IOException) {
                emit(androidx.datastore.preferences.core.emptyPreferences())
            } else {
                throw exception
            }
        }
        .map { prefs ->
            EditorialThemeSettings(
                darkModeEnabled = prefs[Keys.DARK_MODE] ?: false,
                readingScale = if (prefs[Keys.LARGE_FONT] == true) {
                    ReadingScale.LARGE
                } else {
                    ReadingScale.STANDARD
                }
            )
        }

    suspend fun setDarkMode(enabled: Boolean) {
        context.applicationContext.editorialThemeDataStore.edit { prefs ->
            prefs[Keys.DARK_MODE] = enabled
        }
    }

    suspend fun setReadingScale(scale: ReadingScale) {
        context.applicationContext.editorialThemeDataStore.edit { prefs ->
            prefs[Keys.LARGE_FONT] = (scale == ReadingScale.LARGE)
        }
    }
}

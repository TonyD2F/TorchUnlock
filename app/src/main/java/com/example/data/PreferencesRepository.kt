package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import java.io.IOException

private val Context.torchPreferencesDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "torch_unlock_prefs"
)

class PreferencesRepository(private val context: Context) {

    private object Keys {
        val HAS_COMPLETED_ONBOARDING = booleanPreferencesKey("has_completed_onboarding")
        val LAST_BRIGHTNESS_LEVEL = intPreferencesKey("last_brightness_level")
        val LAST_STROBE_HZ = intPreferencesKey("last_strobe_hz")
        val LAST_MODE = stringPreferencesKey("last_mode")
    }

    val preferencesFlow: Flow<UserPreferences> = context.torchPreferencesDataStore.data
        .catch { exception ->
            if (exception is IOException) {
                emit(androidx.datastore.preferences.core.emptyPreferences())
            } else {
                throw exception
            }
        }
        .map { prefs ->
            val modeName = prefs[Keys.LAST_MODE]
            val parsedMode = TorchMode.entries.firstOrNull { it.name == modeName } ?: TorchMode.STEADY
            UserPreferences(
                hasCompletedOnboarding = prefs[Keys.HAS_COMPLETED_ONBOARDING] ?: false,
                lastBrightnessLevel = (prefs[Keys.LAST_BRIGHTNESS_LEVEL] ?: 1).coerceAtLeast(1),
                lastStrobeHz = (prefs[Keys.LAST_STROBE_HZ] ?: 6).coerceIn(1, 15),
                lastMode = parsedMode
            )
        }

    suspend fun setOnboardingCompleted(completed: Boolean) {
        context.torchPreferencesDataStore.edit { prefs ->
            prefs[Keys.HAS_COMPLETED_ONBOARDING] = completed
        }
    }

    suspend fun setLastBrightnessLevel(level: Int) {
        context.torchPreferencesDataStore.edit { prefs ->
            prefs[Keys.LAST_BRIGHTNESS_LEVEL] = level.coerceAtLeast(1)
        }
    }

    suspend fun setLastStrobeHz(hz: Int) {
        context.torchPreferencesDataStore.edit { prefs ->
            prefs[Keys.LAST_STROBE_HZ] = hz.coerceIn(1, 15)
        }
    }

    suspend fun setLastMode(mode: TorchMode) {
        context.torchPreferencesDataStore.edit { prefs ->
            prefs[Keys.LAST_MODE] = mode.name
        }
    }
}

package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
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
        val HOLD_TO_LIGHT = booleanPreferencesKey("hold_to_light_enabled")
        val LAUNCH_WITH_TORCH_ON = booleanPreferencesKey("launch_with_torch_on")
        val VOLUME_KEY_TOGGLE = booleanPreferencesKey("volume_key_toggle_enabled")
        val KEEP_SCREEN_ON_BEACONS = booleanPreferencesKey("keep_screen_on_beacons")
        val AUTO_DIM_UI = booleanPreferencesKey("auto_dim_ui_enabled")
        val HAPTICS_ENABLED = booleanPreferencesKey("haptics_enabled")
        val AUTO_OFF_MINUTES = intPreferencesKey("auto_off_minutes")
        val CUSTOM_MORSE_TEXT = stringPreferencesKey("custom_morse_text")
        val MORSE_LOOP_ENABLED = booleanPreferencesKey("morse_loop_enabled")
    }

    val preferencesFlow: Flow<UserPreferences> = context.torchPreferencesDataStore.data
        .catch { exception ->
            if (exception is IOException) {
                emit(emptyPreferences())
            } else {
                throw exception
            }
        }
        .map { prefs ->
            val modeName = prefs[Keys.LAST_MODE]
            val parsedMode = TorchMode.entries.firstOrNull { it.name == modeName } ?: TorchMode.STEADY
            val savedTimer = prefs[Keys.AUTO_OFF_MINUTES] ?: 0
            val validTimer = if (savedTimer in setOf(0, 5, 15, 30)) savedTimer else 0
            UserPreferences(
                hasCompletedOnboarding = prefs[Keys.HAS_COMPLETED_ONBOARDING] ?: false,
                lastBrightnessLevel = (prefs[Keys.LAST_BRIGHTNESS_LEVEL] ?: 1).coerceAtLeast(1),
                lastStrobeHz = (prefs[Keys.LAST_STROBE_HZ] ?: 6).coerceIn(1, 15),
                lastMode = parsedMode,
                holdToLightEnabled = prefs[Keys.HOLD_TO_LIGHT] ?: false,
                launchWithTorchOn = prefs[Keys.LAUNCH_WITH_TORCH_ON] ?: false,
                volumeKeyToggleEnabled = prefs[Keys.VOLUME_KEY_TOGGLE] ?: true,
                keepScreenOnForBeacons = prefs[Keys.KEEP_SCREEN_ON_BEACONS] ?: true,
                autoDimUiEnabled = prefs[Keys.AUTO_DIM_UI] ?: false,
                hapticsEnabled = prefs[Keys.HAPTICS_ENABLED] ?: true,
                autoOffMinutes = validTimer,
                customMorseText = prefs[Keys.CUSTOM_MORSE_TEXT] ?: "HELP",
                morseLoopEnabled = prefs[Keys.MORSE_LOOP_ENABLED] ?: true
            )
        }

    suspend fun setOnboardingCompleted(completed: Boolean) {
        context.torchPreferencesDataStore.edit { it[Keys.HAS_COMPLETED_ONBOARDING] = completed }
    }

    suspend fun setLastBrightnessLevel(level: Int) {
        context.torchPreferencesDataStore.edit { it[Keys.LAST_BRIGHTNESS_LEVEL] = level.coerceAtLeast(1) }
    }

    suspend fun setLastStrobeHz(hz: Int) {
        context.torchPreferencesDataStore.edit { it[Keys.LAST_STROBE_HZ] = hz.coerceIn(1, 15) }
    }

    suspend fun setLastMode(mode: TorchMode) {
        context.torchPreferencesDataStore.edit { it[Keys.LAST_MODE] = mode.name }
    }

    suspend fun setHoldToLightEnabled(enabled: Boolean) {
        context.torchPreferencesDataStore.edit { it[Keys.HOLD_TO_LIGHT] = enabled }
    }

    suspend fun setLaunchWithTorchOn(enabled: Boolean) {
        context.torchPreferencesDataStore.edit { it[Keys.LAUNCH_WITH_TORCH_ON] = enabled }
    }

    suspend fun setVolumeKeyToggleEnabled(enabled: Boolean) {
        context.torchPreferencesDataStore.edit { it[Keys.VOLUME_KEY_TOGGLE] = enabled }
    }

    suspend fun setKeepScreenOnForBeacons(enabled: Boolean) {
        context.torchPreferencesDataStore.edit { it[Keys.KEEP_SCREEN_ON_BEACONS] = enabled }
    }

    suspend fun setAutoDimUiEnabled(enabled: Boolean) {
        context.torchPreferencesDataStore.edit { it[Keys.AUTO_DIM_UI] = enabled }
    }

    suspend fun setHapticsEnabled(enabled: Boolean) {
        context.torchPreferencesDataStore.edit { it[Keys.HAPTICS_ENABLED] = enabled }
    }

    suspend fun setAutoOffMinutes(minutes: Int) {
        val valid = if (minutes in setOf(0, 5, 15, 30)) minutes else 0
        context.torchPreferencesDataStore.edit { it[Keys.AUTO_OFF_MINUTES] = valid }
    }

    suspend fun setCustomMorseText(text: String) {
        context.torchPreferencesDataStore.edit { it[Keys.CUSTOM_MORSE_TEXT] = MorseEncoder.sanitize(text) }
    }

    suspend fun setMorseLoopEnabled(enabled: Boolean) {
        context.torchPreferencesDataStore.edit { it[Keys.MORSE_LOOP_ENABLED] = enabled }
    }
}

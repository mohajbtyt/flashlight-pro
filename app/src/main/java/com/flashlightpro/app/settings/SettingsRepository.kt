package com.flashlightpro.app.settings

import android.content.Context
import android.content.SharedPreferences
import com.flashlightpro.app.torch.LightMode
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Stores preferences in [SharedPreferences]; writes are asynchronous. */
class SettingsRepository(context: Context) {
    private val prefs: SharedPreferences =
        context.getSharedPreferences("flashlight_settings", Context.MODE_PRIVATE)

    private val _settings = MutableStateFlow(read())
    val settings: StateFlow<AppSettings> = _settings.asStateFlow()

    fun update(transform: (AppSettings) -> AppSettings) {
        val updated = transform(_settings.value).sanitized()
        if (updated == _settings.value) return
        _settings.value = updated
        write(updated)
    }

    private fun read(): AppSettings {
        val defaults = AppSettings()
        return AppSettings(
            theme = enumOr(KEY_THEME, defaults.theme),
            haptics = prefs.getBoolean(KEY_HAPTICS, defaults.haptics),
            keepOnInBackground = prefs.getBoolean(KEY_KEEP_ON, defaults.keepOnInBackground),
            turnOnAtLaunch = prefs.getBoolean(KEY_AUTO_ON, defaults.turnOnAtLaunch),
            lastMode = enumOr<LightMode>(KEY_MODE, defaults.lastMode),
            torchStrength = prefs.getInt(KEY_STRENGTH, defaults.torchStrength),
            strobeHz = prefs.getInt(KEY_STROBE_HZ, defaults.strobeHz),
            screenBrightness = prefs.getFloat(KEY_SCREEN_BRIGHTNESS, defaults.screenBrightness),
            screenColor = enumOr(KEY_SCREEN_COLOR, defaults.screenColor),
        ).sanitized()
    }

    private inline fun <reified T : Enum<T>> enumOr(key: String, fallback: T): T {
        val name = prefs.getString(key, null) ?: return fallback
        return enumValues<T>().firstOrNull { it.name == name } ?: fallback
    }

    private fun write(value: AppSettings) {
        prefs.edit()
            .putString(KEY_THEME, value.theme.name)
            .putBoolean(KEY_HAPTICS, value.haptics)
            .putBoolean(KEY_KEEP_ON, value.keepOnInBackground)
            .putBoolean(KEY_AUTO_ON, value.turnOnAtLaunch)
            .putString(KEY_MODE, value.lastMode.name)
            .putInt(KEY_STRENGTH, value.torchStrength)
            .putInt(KEY_STROBE_HZ, value.strobeHz)
            .putFloat(KEY_SCREEN_BRIGHTNESS, value.screenBrightness)
            .putString(KEY_SCREEN_COLOR, value.screenColor.name)
            .apply()
    }

    private companion object {
        const val KEY_THEME = "theme"
        const val KEY_HAPTICS = "haptics"
        const val KEY_KEEP_ON = "keep_on_in_background"
        const val KEY_AUTO_ON = "turn_on_at_launch"
        const val KEY_MODE = "last_mode"
        const val KEY_STRENGTH = "torch_strength"
        const val KEY_STROBE_HZ = "strobe_hz"
        const val KEY_SCREEN_BRIGHTNESS = "screen_brightness"
        const val KEY_SCREEN_COLOR = "screen_color"
    }
}

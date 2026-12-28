package com.flashlightpro.app.settings

import com.flashlightpro.app.torch.LightMode
import com.flashlightpro.app.torch.TorchEngine

enum class ThemePreference { DARK, LIGHT, SYSTEM }

enum class ScreenColor { WHITE, WARM, RED }

data class AppSettings(
    val theme: ThemePreference = ThemePreference.DARK,
    val haptics: Boolean = true,
    val keepOnInBackground: Boolean = true,
    val turnOnAtLaunch: Boolean = false,
    val lastMode: LightMode = LightMode.TORCH,
    /** 0 means "use the device default". */
    val torchStrength: Int = 0,
    val strobeHz: Int = TorchEngine.DEFAULT_STROBE_HZ,
    val screenBrightness: Float = 1f,
    val screenColor: ScreenColor = ScreenColor.WHITE,
) {
    fun sanitized(): AppSettings = copy(
        torchStrength = torchStrength.coerceAtLeast(0),
        strobeHz = strobeHz.coerceIn(TorchEngine.MIN_STROBE_HZ, TorchEngine.MAX_STROBE_HZ),
        screenBrightness = if (screenBrightness.isNaN()) 1f else {
            screenBrightness.coerceIn(MIN_SCREEN_BRIGHTNESS, 1f)
        },
    )

    companion object {
        const val MIN_SCREEN_BRIGHTNESS = 0.05f
    }
}

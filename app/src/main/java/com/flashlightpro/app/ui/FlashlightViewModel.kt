package com.flashlightpro.app.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import com.flashlightpro.app.FlashLightApp
import com.flashlightpro.app.settings.AppSettings
import com.flashlightpro.app.settings.ScreenColor
import com.flashlightpro.app.settings.ThemePreference
import com.flashlightpro.app.torch.LightMode

/** Connects the UI to the flash engine and keeps preferences in step with it. */
class FlashlightViewModel(application: Application) : AndroidViewModel(application) {
    private val engine = (application as FlashLightApp).engine
    private val repository = (application as FlashLightApp).settings

    val torch = engine.state
    val settings = repository.settings

    fun toggle() = engine.toggle()

    fun turnOff() = engine.turnOff()

    fun selectMode(mode: LightMode) {
        engine.selectMode(mode)
        update { it.copy(lastMode = mode) }
    }

    fun turnOnAtLaunchIfEnabled() {
        if (!settings.value.turnOnAtLaunch || !torch.value.hasFlash) return
        selectMode(LightMode.TORCH)
        engine.turnOn()
    }

    fun onAppBackgrounded() = engine.onAppBackgrounded(settings.value.keepOnInBackground)

    fun setTorchStrength(value: Int) {
        engine.setStrength(value)
        update { it.copy(torchStrength = value) }
    }

    fun setStrobeHz(value: Int) {
        engine.setStrobeHz(value)
        update { it.copy(strobeHz = value) }
    }

    fun setScreenBrightness(value: Float) = update { it.copy(screenBrightness = value) }

    fun setScreenColor(value: ScreenColor) = update { it.copy(screenColor = value) }

    fun setTheme(value: ThemePreference) = update { it.copy(theme = value) }

    fun setHaptics(value: Boolean) = update { it.copy(haptics = value) }

    fun setKeepOnInBackground(value: Boolean) = update { it.copy(keepOnInBackground = value) }

    fun setTurnOnAtLaunch(value: Boolean) = update { it.copy(turnOnAtLaunch = value) }

    private fun update(transform: (AppSettings) -> AppSettings) = repository.update(transform)
}

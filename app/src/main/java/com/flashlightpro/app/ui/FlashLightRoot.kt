package com.flashlightpro.app.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.Crossfade
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalView
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.flashlightpro.app.torch.LightMode
import com.flashlightpro.app.ui.components.BrandBackground
import com.flashlightpro.app.ui.screens.MainScreen
import com.flashlightpro.app.ui.screens.ScreenLight
import com.flashlightpro.app.ui.screens.SettingsScreen

/** Three destinations, which is too few to justify a navigation library. */
@Composable
fun FlashLightRoot(viewModel: FlashlightViewModel) {
    val torch by viewModel.torch.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    var showSettings by rememberSaveable { mutableStateOf(false) }
    val view = LocalView.current

    val haptic = { if (settings.haptics) view.performClickHaptic() }

    if (torch.mode == LightMode.SCREEN && torch.isOn) {
        ScreenLight(
            brightness = settings.screenBrightness,
            color = settings.screenColor,
            onBrightnessChange = viewModel::setScreenBrightness,
            onColorChange = {
                haptic()
                viewModel.setScreenColor(it)
            },
            onClose = {
                haptic()
                viewModel.turnOff()
            },
        )
        return
    }

    BrandBackground {
        Crossfade(targetState = showSettings, label = "page") { settingsVisible ->
            if (settingsVisible) {
                BackHandler { showSettings = false }
                SettingsScreen(
                    settings = settings,
                    onBack = { showSettings = false },
                    onThemeChange = viewModel::setTheme,
                    onHapticsChange = {
                        viewModel.setHaptics(it)
                        if (it) view.performClickHaptic()
                    },
                    onKeepOnChange = viewModel::setKeepOnInBackground,
                    onAutoOnChange = viewModel::setTurnOnAtLaunch,
                )
            } else {
                MainScreen(
                    torch = torch,
                    settings = settings,
                    onPower = {
                        haptic()
                        viewModel.toggle()
                    },
                    onModeSelected = {
                        haptic()
                        viewModel.selectMode(it)
                    },
                    onStrengthChange = viewModel::setTorchStrength,
                    onStrobeHzChange = viewModel::setStrobeHz,
                    onScreenBrightnessChange = viewModel::setScreenBrightness,
                    onScreenColorChange = viewModel::setScreenColor,
                    onOpenSettings = { showSettings = true },
                )
            }
        }
    }
}

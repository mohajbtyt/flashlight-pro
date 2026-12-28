package com.flashlightpro.app

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.flashlightpro.app.settings.ThemePreference
import com.flashlightpro.app.ui.FlashLightRoot
import com.flashlightpro.app.ui.FlashlightViewModel
import com.flashlightpro.app.ui.theme.FlashLightTheme

class MainActivity : ComponentActivity() {
    private val viewModel: FlashlightViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        if (savedInstanceState == null) viewModel.turnOnAtLaunchIfEnabled()

        setContent {
            val settings by viewModel.settings.collectAsStateWithLifecycle()
            val dark = when (settings.theme) {
                ThemePreference.DARK -> true
                ThemePreference.LIGHT -> false
                ThemePreference.SYSTEM -> isSystemInDarkTheme()
            }
            DisposableEffect(dark) {
                val style = if (dark) {
                    SystemBarStyle.dark(Color.TRANSPARENT)
                } else {
                    SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
                }
                enableEdgeToEdge(statusBarStyle = style, navigationBarStyle = style)
                onDispose {}
            }
            FlashLightTheme(dark = dark) {
                FlashLightRoot(viewModel)
            }
        }
    }

    override fun onStop() {
        super.onStop()
        // Rotating the screen is not leaving the app.
        if (!isChangingConfigurations) viewModel.onAppBackgrounded()
    }
}

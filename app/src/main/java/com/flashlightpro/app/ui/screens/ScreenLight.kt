package com.flashlightpro.app.ui.screens

import android.app.Activity
import android.view.WindowManager
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.flashlightpro.app.R
import com.flashlightpro.app.settings.AppSettings
import com.flashlightpro.app.settings.ScreenColor
import com.flashlightpro.app.ui.components.LabeledSlider
import com.flashlightpro.app.ui.components.Panel
import com.flashlightpro.app.ui.theme.FlashLightTheme
import kotlin.math.roundToInt

/** Uses the display itself as the lamp. Tap anywhere to hide or show the controls. */
@Composable
fun ScreenLight(
    brightness: Float,
    color: ScreenColor,
    onBrightnessChange: (Float) -> Unit,
    onColorChange: (ScreenColor) -> Unit,
    onClose: () -> Unit,
) {
    var controlsVisible by rememberSaveable { mutableStateOf(true) }
    BackHandler(onBack = onClose)
    LampWindow(brightness)

    val surfaceDescription = stringResource(R.string.screen_light_surface)
    Box(
        Modifier
            .fillMaxSize()
            .background(color.toColor())
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
            ) { controlsVisible = !controlsVisible }
            .semantics { contentDescription = surfaceDescription },
    ) {
        AnimatedVisibility(
            visible = controlsVisible,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .fillMaxSize()
                .safeDrawingPadding(),
        ) {
            // Always dark so the controls stay readable on a white screen.
            FlashLightTheme(dark = true) {
                Box(
                    Modifier
                        .fillMaxSize()
                        .padding(20.dp),
                ) {
                    FilledIconButton(
                        onClick = onClose,
                        modifier = Modifier.align(Alignment.TopEnd),
                        colors = IconButtonDefaults.filledIconButtonColors(
                            containerColor = Color(0xCC0B1430),
                            contentColor = Color.White,
                        ),
                    ) {
                        Icon(painterResource(R.drawable.ic_close), stringResource(R.string.power_off))
                    }
                    Panel(
                        Modifier
                            .align(Alignment.BottomCenter)
                            .widthIn(max = 480.dp)
                            .fillMaxWidth(),
                    ) {
                        LabeledSlider(
                            label = stringResource(R.string.screen_brightness),
                            valueText = stringResource(R.string.percent, (brightness * 100).roundToInt()),
                            value = brightness,
                            onValueChange = onBrightnessChange,
                            valueRange = AppSettings.MIN_SCREEN_BRIGHTNESS..1f,
                        )
                        ColorChips(color, onColorChange, Modifier.align(Alignment.CenterHorizontally))
                    }
                }
            }
        }
    }
}

/**
 * Applies the chosen brightness to this window only, keeps the display awake and hides
 * the system bars. Everything is restored when the lamp closes; no permission is needed.
 */
@Composable
private fun LampWindow(brightness: Float) {
    val view = LocalView.current
    val window = (view.context as? Activity)?.window ?: return

    SideEffect {
        window.attributes = window.attributes.apply { screenBrightness = brightness }
    }
    DisposableEffect(window) {
        val insets = WindowCompat.getInsetsController(window, view)
        view.keepScreenOn = true
        insets.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        insets.hide(WindowInsetsCompat.Type.systemBars())
        onDispose {
            view.keepScreenOn = false
            insets.show(WindowInsetsCompat.Type.systemBars())
            window.attributes = window.attributes.apply {
                screenBrightness = WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE
            }
        }
    }
}

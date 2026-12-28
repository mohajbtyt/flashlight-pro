package com.flashlightpro.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.flashlightpro.app.R
import com.flashlightpro.app.settings.AppSettings
import com.flashlightpro.app.settings.ScreenColor
import com.flashlightpro.app.torch.LightMode
import com.flashlightpro.app.torch.SosPattern
import com.flashlightpro.app.torch.TorchEngine
import com.flashlightpro.app.torch.TorchState
import com.flashlightpro.app.ui.components.Hint
import com.flashlightpro.app.ui.components.LabeledSlider
import com.flashlightpro.app.ui.components.Panel
import kotlin.math.roundToInt

/** Controls that belong to the selected mode. */
@Composable
fun ModePanel(
    torch: TorchState,
    settings: AppSettings,
    onStrengthChange: (Int) -> Unit,
    onStrobeHzChange: (Int) -> Unit,
    onScreenBrightnessChange: (Float) -> Unit,
    onScreenColorChange: (ScreenColor) -> Unit,
) {
    Panel {
        when (torch.mode) {
            LightMode.TORCH -> {
                // Only offered when the hardware reports more than one brightness step.
                if (torch.hasFlash && torch.maxStrength > 1) {
                    val level = settings.torchStrength.takeIf { it > 0 } ?: torch.defaultStrength
                    val shown = level.coerceIn(1, torch.maxStrength)
                    LabeledSlider(
                        label = stringResource(R.string.brightness),
                        valueText = stringResource(R.string.level_of, shown, torch.maxStrength),
                        value = shown.toFloat(),
                        onValueChange = { onStrengthChange(it.roundToInt()) },
                        valueRange = 1f..torch.maxStrength.toFloat(),
                    )
                } else {
                    Text(stringResource(R.string.brightness), style = MaterialTheme.typography.titleMedium)
                    Hint(stringResource(R.string.brightness_fixed))
                }
            }

            LightMode.SOS -> {
                Text(stringResource(R.string.sos_title), style = MaterialTheme.typography.titleMedium)
                MorsePreview()
                Hint(stringResource(R.string.sos_body))
            }

            LightMode.STROBE -> {
                LabeledSlider(
                    label = stringResource(R.string.frequency),
                    valueText = stringResource(R.string.hertz, settings.strobeHz),
                    value = settings.strobeHz.toFloat(),
                    onValueChange = { onStrobeHzChange(it.roundToInt()) },
                    valueRange = TorchEngine.MIN_STROBE_HZ.toFloat()..TorchEngine.MAX_STROBE_HZ.toFloat(),
                )
                Hint(stringResource(R.string.strobe_warning))
            }

            LightMode.SCREEN -> {
                LabeledSlider(
                    label = stringResource(R.string.screen_brightness),
                    valueText = stringResource(R.string.percent, (settings.screenBrightness * 100).roundToInt()),
                    value = settings.screenBrightness,
                    onValueChange = onScreenBrightnessChange,
                    valueRange = AppSettings.MIN_SCREEN_BRIGHTNESS..1f,
                )
                ColorChips(settings.screenColor, onScreenColorChange)
            }
        }
    }
}

/** The SOS pattern drawn to scale: dot, dash and gap widths match the timing. */
@Composable
private fun MorsePreview() {
    val description = stringResource(R.string.sos_pattern_description)
    Row(
        Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp)
            .semantics { contentDescription = description },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        SosPattern.steps.dropLast(1).forEach { step ->
            val units = (step.durationMillis / SosPattern.UNIT_MILLIS).toFloat()
            Box(
                Modifier
                    .weight(units)
                    .height(8.dp)
                    .clip(CircleShape)
                    .background(if (step.on) MaterialTheme.colorScheme.primary else Color.Transparent),
            )
        }
    }
}

fun ScreenColor.toColor(): Color = when (this) {
    ScreenColor.WHITE -> Color.White
    ScreenColor.WARM -> Color(0xFFFFD3A1)
    ScreenColor.RED -> Color(0xFFFF2A1F)
}

@Composable
fun ColorChips(selected: ScreenColor, onSelect: (ScreenColor) -> Unit, modifier: Modifier = Modifier) {
    Row(
        modifier.selectableGroup(),
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ScreenColor.entries.forEach { option ->
            val name = stringResource(
                when (option) {
                    ScreenColor.WHITE -> R.string.color_white
                    ScreenColor.WARM -> R.string.color_warm
                    ScreenColor.RED -> R.string.color_red
                },
            )
            val ringColor = if (option == selected) MaterialTheme.colorScheme.primary else Color.Transparent
            Box(
                Modifier
                    .size(48.dp)
                    .border(3.dp, ringColor, CircleShape)
                    .padding(7.dp)
                    .clip(CircleShape)
                    .background(option.toColor())
                    .border(1.dp, MaterialTheme.colorScheme.outline, CircleShape)
                    .selectable(option == selected, role = Role.RadioButton) { onSelect(option) }
                    .semantics { contentDescription = name },
            )
        }
    }
}

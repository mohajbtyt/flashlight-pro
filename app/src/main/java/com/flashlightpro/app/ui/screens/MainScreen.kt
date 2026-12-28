package com.flashlightpro.app.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.min
import com.flashlightpro.app.R
import com.flashlightpro.app.settings.AppSettings
import com.flashlightpro.app.settings.ScreenColor
import com.flashlightpro.app.torch.LightMode
import com.flashlightpro.app.torch.TorchError
import com.flashlightpro.app.torch.TorchState
import com.flashlightpro.app.ui.components.ModeSelector
import com.flashlightpro.app.ui.components.PowerButton
import com.flashlightpro.app.ui.theme.LocalBrandColors

@Composable
fun MainScreen(
    torch: TorchState,
    settings: AppSettings,
    onPower: () -> Unit,
    onModeSelected: (LightMode) -> Unit,
    onStrengthChange: (Int) -> Unit,
    onStrobeHzChange: (Int) -> Unit,
    onScreenBrightnessChange: (Float) -> Unit,
    onScreenColorChange: (ScreenColor) -> Unit,
    onOpenSettings: () -> Unit,
) {
    val needsFlash = torch.mode != LightMode.SCREEN
    val enabled = torch.hasFlash || !needsFlash

    val power: @Composable (Dp) -> Unit = { diameter ->
        PowerButton(
            isOn = torch.isOn,
            enabled = enabled,
            description = stringResource(if (torch.isOn) R.string.power_off else R.string.power_on),
            diameter = diameter,
            onClick = onPower,
        )
    }
    val controls: @Composable () -> Unit = {
        if (!torch.hasFlash) Notice(stringResource(R.string.no_flash_title), stringResource(R.string.no_flash_body))
        torch.error?.let { Notice(stringResource(R.string.error_title), errorText(it)) }
        ModeSelector(torch.mode, onModeSelected)
        // Flash controls would be dead weight on a device that has no flash.
        if (enabled) {
            ModePanel(
                torch = torch,
                settings = settings,
                onStrengthChange = onStrengthChange,
                onStrobeHzChange = onStrobeHzChange,
                onScreenBrightnessChange = onScreenBrightnessChange,
                onScreenColorChange = onScreenColorChange,
            )
        }
    }

    Column(
        Modifier
            .fillMaxSize()
            .safeDrawingPadding()
            .padding(horizontal = 20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Header(onOpenSettings)
        BoxWithConstraints(
            Modifier
                .fillMaxWidth()
                .weight(1f),
        ) {
            if (maxWidth > maxHeight) {
                // Landscape: button on the left, controls on the right.
                val diameter = min(maxWidth * 0.36f, maxHeight * 0.76f)
                Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(20.dp)) {
                    Column(
                        Modifier
                            .weight(1f)
                            .fillMaxHeight(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                    ) {
                        power(diameter)
                        Status(torch, settings)
                    }
                    Column(
                        Modifier
                            .weight(1.2f)
                            .fillMaxHeight()
                            .verticalScroll(rememberScrollState())
                            .padding(bottom = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) { controls() }
                }
            } else {
                val diameter = min(min(maxWidth * 0.86f, maxHeight * 0.46f), 340.dp)
                Column(
                    Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(bottom = 16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Spacer(Modifier.size(4.dp))
                    power(diameter)
                    Status(torch, settings)
                    Spacer(Modifier.size(20.dp))
                    Column(
                        Modifier
                            .widthIn(max = 520.dp)
                            .fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) { controls() }
                }
            }
        }
    }
}

@Composable
private fun Header(onOpenSettings: () -> Unit) {
    val brand = LocalBrandColors.current
    Row(
        Modifier
            .fillMaxWidth()
            .padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Image(
            painterResource(R.drawable.ic_logo),
            contentDescription = null,
            modifier = Modifier
                .size(40.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(Brush.linearGradient(listOf(brand.accentStart, brand.accentEnd)))
                .padding(6.dp),
        )
        Spacer(Modifier.width(12.dp))
        Text(
            stringResource(R.string.app_name),
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onBackground,
            modifier = Modifier.weight(1f),
        )
        IconButton(onClick = onOpenSettings) {
            Icon(
                painterResource(R.drawable.ic_settings),
                contentDescription = stringResource(R.string.settings),
                tint = MaterialTheme.colorScheme.onBackground,
            )
        }
    }
}

@Composable
private fun Status(torch: TorchState, settings: AppSettings) {
    Column(
        Modifier.semantics { liveRegion = LiveRegionMode.Polite },
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            stringResource(if (torch.isOn) R.string.status_on else R.string.status_off),
            style = MaterialTheme.typography.displaySmall,
            color = if (torch.isOn) {
                MaterialTheme.colorScheme.primary
            } else {
                MaterialTheme.colorScheme.onSurfaceVariant
            },
        )
        Text(
            when {
                !torch.isOn && !torch.hasFlash && torch.mode != LightMode.SCREEN ->
                    stringResource(R.string.status_unavailable)
                !torch.isOn -> stringResource(R.string.status_tap)
                torch.mode == LightMode.SOS -> stringResource(R.string.status_sos)
                torch.mode == LightMode.STROBE -> stringResource(R.string.status_strobe, settings.strobeHz)
                else -> stringResource(R.string.status_torch)
            },
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun Notice(title: String, body: String) {
    Surface(
        Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.errorContainer,
        contentColor = MaterialTheme.colorScheme.onErrorContainer,
    ) {
        Column(Modifier.padding(16.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            Text(body, style = MaterialTheme.typography.bodyMedium)
        }
    }
}

@Composable
private fun errorText(error: TorchError): String = stringResource(
    when (error) {
        TorchError.CAMERA_IN_USE -> R.string.error_in_use
        TorchError.CAMERA_DISABLED -> R.string.error_disabled
        TorchError.HARDWARE -> R.string.error_hardware
    },
)

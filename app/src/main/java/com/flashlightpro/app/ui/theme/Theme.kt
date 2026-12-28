package com.flashlightpro.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

/** Brand colors that Material's color scheme has no slot for. */
@Immutable
data class BrandColors(
    val backgroundTop: Color,
    val backgroundBottom: Color,
    val accentStart: Color,
    val accentEnd: Color,
    val buttonTop: Color,
    val buttonBottom: Color,
    val ring: Color,
)

private val DarkBrand = BrandColors(
    backgroundTop = Color(0xFF0C1838),
    backgroundBottom = Color(0xFF040814),
    accentStart = Color(0xFF22D3EE),
    accentEnd = Color(0xFF2563EB),
    buttonTop = Color(0xFF17264A),
    buttonBottom = Color(0xFF0A1226),
    ring = Color(0xFF25365F),
)

private val LightBrand = BrandColors(
    backgroundTop = Color(0xFFFDFEFF),
    backgroundBottom = Color(0xFFE6EDF9),
    accentStart = Color(0xFF0891B2),
    accentEnd = Color(0xFF1D4ED8),
    buttonTop = Color(0xFFFFFFFF),
    buttonBottom = Color(0xFFDCE5F5),
    ring = Color(0xFFC3D1EA),
)

val LocalBrandColors = staticCompositionLocalOf { DarkBrand }

private val DarkScheme = darkColorScheme(
    primary = Color(0xFF38BDF8),
    onPrimary = Color(0xFF031525),
    primaryContainer = Color(0xFF123B66),
    onPrimaryContainer = Color(0xFFD6F1FF),
    secondaryContainer = Color(0xFF143052),
    onSecondaryContainer = Color(0xFFD6F1FF),
    background = Color(0xFF050A18),
    onBackground = Color(0xFFEAF1FF),
    surface = Color(0xFF0B1430),
    onSurface = Color(0xFFEAF1FF),
    surfaceVariant = Color(0xFF172448),
    onSurfaceVariant = Color(0xFFA9B8D8),
    surfaceContainer = Color(0xFF0F1A38),
    surfaceContainerHighest = Color(0xFF1D2B52),
    outline = Color(0xFF53648C),
    outlineVariant = Color(0xFF233257),
    error = Color(0xFFFFB4AB),
    errorContainer = Color(0xFF4A1520),
    onErrorContainer = Color(0xFFFFDAD6),
)

private val LightScheme = lightColorScheme(
    primary = Color(0xFF1D4ED8),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFDBE7FF),
    onPrimaryContainer = Color(0xFF0B2470),
    secondaryContainer = Color(0xFFDBE7FF),
    onSecondaryContainer = Color(0xFF0B2470),
    background = Color(0xFFF4F7FC),
    onBackground = Color(0xFF0C1630),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF0C1630),
    surfaceVariant = Color(0xFFE4EBF7),
    onSurfaceVariant = Color(0xFF47567A),
    surfaceContainer = Color(0xFFFFFFFF),
    surfaceContainerHighest = Color(0xFFE4EBF7),
    outline = Color(0xFF75839F),
    outlineVariant = Color(0xFFD3DDEF),
    error = Color(0xFFBA1A1A),
    errorContainer = Color(0xFFFFDAD6),
    onErrorContainer = Color(0xFF410002),
)

private val AppTypography = Typography().let { base ->
    base.copy(
        displaySmall = TextStyle(fontSize = 34.sp, fontWeight = FontWeight.Bold, letterSpacing = 6.sp),
        titleLarge = base.titleLarge.copy(fontWeight = FontWeight.Bold, letterSpacing = 0.2.sp),
        titleMedium = base.titleMedium.copy(fontWeight = FontWeight.SemiBold),
        labelMedium = base.labelMedium.copy(fontWeight = FontWeight.SemiBold),
    )
}

@Composable
fun FlashLightTheme(dark: Boolean, content: @Composable () -> Unit) {
    CompositionLocalProvider(LocalBrandColors provides if (dark) DarkBrand else LightBrand) {
        MaterialTheme(
            colorScheme = if (dark) DarkScheme else LightScheme,
            typography = AppTypography,
            content = content,
        )
    }
}

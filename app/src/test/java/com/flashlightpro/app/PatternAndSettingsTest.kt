package com.flashlightpro.app

import com.flashlightpro.app.settings.AppSettings
import com.flashlightpro.app.torch.SosPattern
import com.flashlightpro.app.torch.TorchEngine
import org.junit.Assert.assertEquals
import org.junit.Test

class PatternAndSettingsTest {

    @Test
    fun sosIsThreeDotsThreeDashesThreeDots() {
        val symbols = SosPattern.steps.filter { it.on }
            .joinToString("") { if (it.durationMillis == SosPattern.UNIT_MILLIS) "." else "-" }
        assertEquals("...---...", symbols)
    }

    @Test
    fun sosAlternatesAndEndsWithAWordGap() {
        assertEquals(18, SosPattern.steps.size)
        SosPattern.steps.forEachIndexed { index, step -> assertEquals(index % 2 == 0, step.on) }
        assertEquals(7 * SosPattern.UNIT_MILLIS, SosPattern.steps.last().durationMillis)
    }

    @Test
    fun outOfRangeSettingsAreClamped() {
        val settings = AppSettings(strobeHz = 99, screenBrightness = 0f, torchStrength = -4).sanitized()
        assertEquals(TorchEngine.MAX_STROBE_HZ, settings.strobeHz)
        assertEquals(AppSettings.MIN_SCREEN_BRIGHTNESS, settings.screenBrightness)
        assertEquals(0, settings.torchStrength)
        assertEquals(1f, AppSettings(screenBrightness = Float.NaN).sanitized().screenBrightness)
    }
}

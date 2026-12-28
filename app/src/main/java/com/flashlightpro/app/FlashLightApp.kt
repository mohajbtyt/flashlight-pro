package com.flashlightpro.app

import android.app.Application
import android.os.SystemClock
import com.flashlightpro.app.settings.SettingsRepository
import com.flashlightpro.app.torch.CameraTorchHardware
import com.flashlightpro.app.torch.TorchEngine
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.SupervisorJob

/** Holds the two process-wide objects: preferences and the flash engine. */
class FlashLightApp : Application() {
    val settings by lazy { SettingsRepository(this) }

    @OptIn(ExperimentalCoroutinesApi::class)
    val engine by lazy {
        val saved = settings.settings.value
        TorchEngine(
            hardware = CameraTorchHardware(this),
            scope = CoroutineScope(SupervisorJob() + Dispatchers.Default.limitedParallelism(1)),
            clock = SystemClock::elapsedRealtime,
            initialMode = saved.lastMode,
            initialStrength = saved.torchStrength,
            initialStrobeHz = saved.strobeHz,
        )
    }
}

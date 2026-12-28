package com.flashlightpro.app.torch

/** Why the flash could not be driven. Mapped to a readable message by the UI. */
enum class TorchError { CAMERA_IN_USE, CAMERA_DISABLED, HARDWARE }

class TorchException(val error: TorchError, cause: Throwable? = null) : Exception(cause)

/** The only surface through which the app touches the camera flash. */
interface TorchHardware {
    val hasFlash: Boolean

    /** Number of brightness steps the flash supports; 1 means on/off only. */
    val maxStrength: Int

    /** The device's own default step, meaningful only when [maxStrength] > 1. */
    val defaultStrength: Int

    /** @param strength 1..[maxStrength], or 0 for the device default. */
    @Throws(TorchException::class)
    fun setTorch(on: Boolean, strength: Int = 0)

    /** Registers for torch state changes. Called once for the life of the process. */
    fun observe(listener: Listener)

    interface Listener {
        fun onTorchChanged(enabled: Boolean)
        fun onTorchUnavailable()
    }
}

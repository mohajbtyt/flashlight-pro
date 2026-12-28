package com.flashlightpro.app.torch

import android.content.Context
import android.content.pm.PackageManager
import android.hardware.camera2.CameraAccessException
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.util.Log

/**
 * [TorchHardware] backed by [CameraManager]'s torch API. That API opens no camera
 * and needs no runtime permission.
 */
class CameraTorchHardware(context: Context) : TorchHardware {
    private val manager: CameraManager? = context.getSystemService(CameraManager::class.java)
    private val featurePresent =
        context.packageManager.hasSystemFeature(PackageManager.FEATURE_CAMERA_FLASH)

    private var cameraId: String? = null
    private var lookupFailed = false

    override var maxStrength = 1
        private set
    override var defaultStrength = 1
        private set

    init {
        if (featurePresent) findFlashCamera()
    }

    // If the lookup itself failed (camera service busy or disabled), keep the controls
    // enabled and look again on the next use instead of claiming there is no flash.
    override val hasFlash: Boolean = featurePresent && manager != null &&
        (cameraId != null || lookupFailed)

    private fun findFlashCamera() {
        val manager = manager ?: return
        try {
            val flashCameras = manager.cameraIdList.filter { id ->
                manager.getCameraCharacteristics(id)
                    .get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
            }
            cameraId = flashCameras.firstOrNull { id ->
                manager.getCameraCharacteristics(id).get(CameraCharacteristics.LENS_FACING) ==
                    CameraCharacteristics.LENS_FACING_BACK
            } ?: flashCameras.firstOrNull()
            lookupFailed = false
            cameraId?.let { readStrengthRange(manager, it) }
        } catch (e: CameraAccessException) {
            lookupFailed = true
            Log.w(TAG, "Camera lookup failed", e)
        } catch (e: RuntimeException) {
            // Some vendor camera services throw unchecked exceptions here.
            lookupFailed = true
            Log.w(TAG, "Camera lookup failed", e)
        }
    }

    private fun readStrengthRange(manager: CameraManager, id: String) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return
        val characteristics = manager.getCameraCharacteristics(id)
        val max = characteristics.get(CameraCharacteristics.FLASH_INFO_STRENGTH_MAXIMUM_LEVEL) ?: 1
        maxStrength = max.coerceAtLeast(1)
        defaultStrength = (characteristics.get(CameraCharacteristics.FLASH_INFO_STRENGTH_DEFAULT_LEVEL) ?: 1)
            .coerceIn(1, maxStrength)
    }

    override fun setTorch(on: Boolean, strength: Int) {
        if (cameraId == null) findFlashCamera()
        val manager = manager ?: throw TorchException(TorchError.HARDWARE)
        val id = cameraId ?: throw TorchException(TorchError.HARDWARE)
        try {
            if (on && strength > 0 && maxStrength > 1 &&
                Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
            ) {
                manager.turnOnTorchWithStrengthLevel(id, strength.coerceAtMost(maxStrength))
            } else {
                manager.setTorchMode(id, on)
            }
        } catch (e: CameraAccessException) {
            val error = when (e.reason) {
                CameraAccessException.CAMERA_IN_USE,
                CameraAccessException.MAX_CAMERAS_IN_USE,
                -> TorchError.CAMERA_IN_USE
                CameraAccessException.CAMERA_DISABLED -> TorchError.CAMERA_DISABLED
                else -> TorchError.HARDWARE
            }
            throw TorchException(error, e)
        } catch (e: SecurityException) {
            throw TorchException(TorchError.CAMERA_DISABLED, e)
        } catch (e: RuntimeException) {
            throw TorchException(TorchError.HARDWARE, e)
        }
    }

    override fun observe(listener: TorchHardware.Listener) {
        val callback = object : CameraManager.TorchCallback() {
            override fun onTorchModeChanged(id: String, enabled: Boolean) {
                if (id == cameraId) listener.onTorchChanged(enabled)
            }

            override fun onTorchModeUnavailable(id: String) {
                if (id == cameraId) listener.onTorchUnavailable()
            }
        }
        // Registered with the application context for the life of the process.
        manager?.registerTorchCallback(callback, Handler(Looper.getMainLooper()))
    }

    private companion object {
        const val TAG = "FlashLightPro"
    }
}

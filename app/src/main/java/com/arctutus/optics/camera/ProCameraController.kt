package com.arctutus.optics.camera

import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraMetadata
import android.hardware.camera2.CaptureRequest
import android.util.Log
import androidx.camera.camera2.interop.CameraCaptureSessionInterop
import androidx.camera.camera2.interop.camera2Interop
import androidx.camera.camera2.interop.cameraCharacteristics
import androidx.camera.core.Camera
import androidx.camera.core.SessionConfig
import com.arctutus.optics.model.ProSettings
import com.arctutus.optics.model.WbMode

private const val TAG = "ProCameraController"

/**
 * Applies manual camera2 settings (ISO, shutter speed, white balance)
 * onto a CameraX [SessionConfig] via the CameraX 1.7+ `camera2Interop` API.
 */
object ProCameraController {

    /**
     * Inject session-level Camera2 options (exposure + white balance) into a
     * [SessionConfig.Builder]. Call before provider.bindToLifecycle().
     */
    fun applyToSessionConfig(builder: SessionConfig.Builder, settings: ProSettings) {
        builder.camera2Interop {
            applyExposure(this, settings)
            applyWhiteBalance(this, settings)
        }
    }

    private fun applyExposure(interop: CameraCaptureSessionInterop, settings: ProSettings) {
        if (settings.manualMode) {
            val iso = ProSettings.ISO_VALUES[settings.isoIndex.coerceIn(0, ProSettings.ISO_VALUES.lastIndex)]
            val shutter = ProSettings.SHUTTER_VALUES[settings.shutterIndex.coerceIn(0, ProSettings.SHUTTER_VALUES.lastIndex)]
            interop.setCaptureRequestOption(CaptureRequest.CONTROL_AE_MODE, CameraMetadata.CONTROL_AE_MODE_OFF)
            interop.setCaptureRequestOption(CaptureRequest.SENSOR_SENSITIVITY, iso)
            interop.setCaptureRequestOption(CaptureRequest.SENSOR_EXPOSURE_TIME, shutter)
        } else {
            interop.setCaptureRequestOption(CaptureRequest.CONTROL_AE_MODE, CameraMetadata.CONTROL_AE_MODE_ON)
        }
    }

    private fun applyWhiteBalance(interop: CameraCaptureSessionInterop, settings: ProSettings) {
        val awbMode = when (settings.wbMode) {
            WbMode.AUTO        -> CameraMetadata.CONTROL_AWB_MODE_AUTO
            WbMode.DAYLIGHT    -> CameraMetadata.CONTROL_AWB_MODE_DAYLIGHT
            WbMode.CLOUDY      -> CameraMetadata.CONTROL_AWB_MODE_CLOUDY_DAYLIGHT
            WbMode.SHADE       -> CameraMetadata.CONTROL_AWB_MODE_SHADE
            WbMode.TUNGSTEN    -> CameraMetadata.CONTROL_AWB_MODE_INCANDESCENT
            WbMode.FLUORESCENT -> CameraMetadata.CONTROL_AWB_MODE_FLUORESCENT
            WbMode.CUSTOM      -> CameraMetadata.CONTROL_AWB_MODE_AUTO // lock handled separately
        }
        interop.setCaptureRequestOption(CaptureRequest.CONTROL_AWB_MODE, awbMode)
    }

    /**
     * Queries hardware capabilities for the bound camera.
     * Returns a [CameraCapabilities] object for gating UI features.
     */
    fun queryCapabilities(camera: Camera): CameraCapabilities {
        return try {
            val characteristics = camera.cameraInfo.cameraCharacteristics
            val caps = characteristics.get(CameraCharacteristics.REQUEST_AVAILABLE_CAPABILITIES) ?: intArrayOf()
            CameraCapabilities(
                supportsManualSensor = caps.contains(CameraCharacteristics.REQUEST_AVAILABLE_CAPABILITIES_MANUAL_SENSOR)
            )
        } catch (e: Exception) {
            Log.w(TAG, "Failed to query capabilities: ${e.message}")
            CameraCapabilities()
        }
    }
}

data class CameraCapabilities(
    val supportsManualSensor: Boolean = false
)

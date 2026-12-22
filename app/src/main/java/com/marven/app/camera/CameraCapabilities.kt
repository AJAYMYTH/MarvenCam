package com.marven.app.camera

import android.content.Context
import android.graphics.ImageFormat
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.hardware.camera2.CameraMetadata
import android.os.Build
import android.util.Log
import android.util.Range
import android.util.Size
import androidx.annotation.OptIn
import androidx.camera.camera2.interop.Camera2CameraInfo
import androidx.camera.camera2.interop.ExperimentalCamera2Interop
import androidx.camera.core.CameraSelector
import com.marven.app.camera.extensions.ExtensionsController
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.roundToInt

@Singleton
class CameraCapabilities @Inject constructor(
    @ApplicationContext private val context: Context,
    private val extensionsController: ExtensionsController
) {
    private val TAG = "CameraCapabilities"

    data class LensInfo(
        val cameraId: String,
        val isFront: Boolean,
        val focalLengths: FloatArray,
        val zoomRatioRange: Range<Float>,
        val supportedResolutions: List<Size>,
        val hasFlash: Boolean,
        val hasOis: Boolean,
        val hasHdr: Boolean,
        val hasHighSpeedCapture: Boolean,
        val supportsRaw: Boolean = false,
        val isoRange: Range<Int> = Range(100, 3200),
        val exposureTimeRange: Range<Long> = Range(125_000L, 1_000_000_000L),
        val minFocusDistance: Float = 10.0f,
        val sensorWidthMm: Float = 4.0f
    )

    private var _lenses: List<LensInfo> = emptyList()
    val lenses: List<LensInfo> get() = _lenses

    fun setLensesForTesting(lenses: List<LensInfo>) {
        _lenses = lenses
    }

    suspend fun detectCapabilities() = withContext(Dispatchers.IO) {
        val cameraManager = context.getSystemService(Context.CAMERA_SERVICE) as? CameraManager ?: return@withContext
        val detected = mutableListOf<LensInfo>()

        try {
            for (id in cameraManager.cameraIdList) {
                val chars = cameraManager.getCameraCharacteristics(id)
                val facing = chars.get(CameraCharacteristics.LENS_FACING)
                val isFront = facing == CameraCharacteristics.LENS_FACING_FRONT

                val focalLengths = chars.get(CameraCharacteristics.LENS_INFO_AVAILABLE_FOCAL_LENGTHS) ?: floatArrayOf(26f)

                val zoomRange = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    chars.get(CameraCharacteristics.CONTROL_ZOOM_RATIO_RANGE) ?: Range(1f, 10f)
                } else {
                    val maxZoom = chars.get(CameraCharacteristics.SCALER_AVAILABLE_MAX_DIGITAL_ZOOM) ?: 10f
                    Range(1f, maxZoom)
                }

                val map = chars.get(CameraCharacteristics.SCALER_STREAM_CONFIGURATION_MAP)
                val resolutions = map?.getOutputSizes(ImageFormat.JPEG)?.toList() ?: emptyList()

                val hasFlash = chars.get(CameraCharacteristics.FLASH_INFO_AVAILABLE) ?: false

                val oisModes = chars.get(CameraCharacteristics.LENS_INFO_AVAILABLE_OPTICAL_STABILIZATION)
                val hasOis = oisModes?.contains(CameraMetadata.LENS_OPTICAL_STABILIZATION_MODE_ON) == true

                val capabilities = chars.get(CameraCharacteristics.REQUEST_AVAILABLE_CAPABILITIES) ?: intArrayOf()
                val hasHdr = capabilities.contains(CameraCharacteristics.REQUEST_AVAILABLE_CAPABILITIES_PRIVATE_REPROCESSING)
                val hasHighSpeed = map?.highSpeedVideoSizes?.isNotEmpty() == true
                val supportsRaw = capabilities.contains(CameraCharacteristics.REQUEST_AVAILABLE_CAPABILITIES_RAW)
                val isoRange = chars.get(CameraCharacteristics.SENSOR_INFO_SENSITIVITY_RANGE) ?: Range(100, 3200)
                val expRange = chars.get(CameraCharacteristics.SENSOR_INFO_EXPOSURE_TIME_RANGE) ?: Range(125_000L, 1_000_000_000L)
                val minFocus = chars.get(CameraCharacteristics.LENS_INFO_MINIMUM_FOCUS_DISTANCE) ?: 10.0f
                val sensorSize = chars.get(CameraCharacteristics.SENSOR_INFO_PHYSICAL_SIZE)
                val sensorWidthMm = sensorSize?.width ?: 4.0f

                detected.add(
                    LensInfo(
                        cameraId = id,
                        isFront = isFront,
                        focalLengths = focalLengths,
                        zoomRatioRange = zoomRange,
                        supportedResolutions = resolutions,
                        hasFlash = hasFlash,
                        hasOis = hasOis,
                        hasHdr = hasHdr,
                        hasHighSpeedCapture = hasHighSpeed,
                        supportsRaw = supportsRaw,
                        isoRange = isoRange,
                        exposureTimeRange = expRange,
                        minFocusDistance = minFocus,
                        sensorWidthMm = sensorWidthMm
                    )
                )
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error detecting camera capabilities", e)
        }
        _lenses = detected
    }

    /**
     * Builds zoom presets dynamically based on the hardware zoom range and available physical lenses.
     * Hides 0.5x if minZoom is not below 1.0 and no wider physical lens exists.
     */
    fun getAvailableLenses(
        isFront: Boolean,
        logicalMinZoom: Float = 1.0f,
        logicalMaxZoom: Float = 10.0f
    ): List<Float> {
        val matching = _lenses.filter { it.isFront == isFront }
        val derivedRatios = mutableSetOf<Float>()

        // 1.0x is always the default anchor
        derivedRatios.add(1.0f)

        // Ultra-wide check:
        // Available if logical camera minZoom < 1.0 OR physical lenses contain an ultra-wide
        val hasUltraWide = logicalMinZoom < 1.0f || matching.any { lens ->
            val minFocal = lens.focalLengths.minOrNull() ?: 26f
            minFocal < 22f || lens.zoomRatioRange.lower < 1.0f
        }

        if (hasUltraWide) {
            val uwRatio = if (logicalMinZoom < 1.0f) {
                (logicalMinZoom * 10f).roundToInt() / 10f
            } else {
                0.5f
            }
            if (uwRatio > 0f && uwRatio < 1.0f) {
                derivedRatios.add(uwRatio)
            }
        }

        // Telephoto presets (2.0x, 5.0x) based on max zoom range
        if (logicalMaxZoom >= 2.0f) {
            derivedRatios.add(2.0f)
        }
        if (logicalMaxZoom >= 5.0f) {
            derivedRatios.add(5.0f)
        }

        // Physical lens focal length relative presets
        val allFocalLengths = matching.flatMap { it.focalLengths.toList() }.sorted()
        if (allFocalLengths.isNotEmpty()) {
            val baseFocal = allFocalLengths.first()
            for (focal in allFocalLengths) {
                val ratio = (focal / baseFocal * 10f).roundToInt() / 10f
                if (ratio in logicalMinZoom..logicalMaxZoom && (ratio == 0.5f || ratio == 0.6f || ratio == 1.0f || ratio == 2.0f || ratio == 3.0f || ratio == 5.0f)) {
                    derivedRatios.add(ratio)
                }
            }
        }

        val result = derivedRatios.filter { it in logicalMinZoom..logicalMaxZoom }.sorted()
        return result.ifEmpty { listOf(1.0f) }
    }

    /**
     * Builds a CameraSelector for the specified facing.
     * If the logical camera has minZoomRatio < 1.0, the base selector is returned.
     * Otherwise, a CameraFilter is attached that selects the physical lens with the
     * largest field-of-view (sensor width / focal length) for this facing.
     */
    @OptIn(ExperimentalCamera2Interop::class)
    fun getWidestCameraSelector(lensFacing: Int, logicalMinZoom: Float = 1.0f): CameraSelector {
        val builder = CameraSelector.Builder().requireLensFacing(lensFacing)

        // If logical camera already has ultra-wide (< 1.0), use logical multi-camera
        if (logicalMinZoom < 1.0f) {
            return builder.build()
        }

        // Otherwise filter candidate camera infos for widest sensor width / focal length
        builder.addCameraFilter { cameraInfos ->
            if (cameraInfos.size <= 1) return@addCameraFilter cameraInfos
            val widest = cameraInfos.maxByOrNull { info ->
                try {
                    val c2Info = Camera2CameraInfo.from(info)
                    val focalLengths = c2Info.getCameraCharacteristic(CameraCharacteristics.LENS_INFO_AVAILABLE_FOCAL_LENGTHS)
                    val sensorSize = c2Info.getCameraCharacteristic(CameraCharacteristics.SENSOR_INFO_PHYSICAL_SIZE)
                    val minFocal = focalLengths?.minOrNull() ?: 26f
                    val sensorWidth = sensorSize?.width ?: 4.0f
                    sensorWidth / minFocal.coerceAtLeast(0.1f)
                } catch (e: Exception) {
                    0f
                }
            }
            if (widest != null) listOf(widest) else cameraInfos
        }

        return builder.build()
    }

    fun getLensInfo(isFront: Boolean): LensInfo? {
        return _lenses.firstOrNull { it.isFront == isFront } ?: _lenses.firstOrNull()
    }

    fun isRawSupported(isFront: Boolean): Boolean {
        return getLensInfo(isFront)?.supportsRaw == true
    }

    /**
     * Returns supported modes filtered by actual hardware and extension availability.
     * Portrait and Night modes check real CameraX extension support instead of hardcoding true.
     */
    fun getSupportedModes(): List<ModeAvailability> {
        val isBokehAvailable = extensionsController.isBokehSupported.value
        val isNightAvailable = extensionsController.isNightSupported.value
        val hasHighSpeed = _lenses.any { it.hasHighSpeedCapture }

        return CameraMode.ALL_MODES.map { mode ->
            val supported = when (mode) {
                is CameraMode.Photo, is CameraMode.Video -> true
                is CameraMode.Pro -> true
                is CameraMode.Portrait -> isBokehAvailable
                is CameraMode.Night -> isNightAvailable
                is CameraMode.SlowMotion -> hasHighSpeed
                is CameraMode.TimeLapse -> true
                else -> true
            }
            ModeAvailability(mode = mode, isHardwareSupported = supported)
        }
    }
}

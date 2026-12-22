package com.marven.app.camera.perf

import android.app.ActivityManager
import android.content.Context
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.os.Build
import android.util.Log
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class DeviceProfile @Inject constructor(
    @ApplicationContext private val context: Context
) {
    companion object {
        private const val TAG = "DeviceProfile"
    }

    enum class DeviceTier {
        LOW,
        MID,
        HIGH
    }

    data class ProfileData(
        val totalRamMb: Long,
        val isLowRamDevice: Boolean,
        val mediaPerformanceClass: Int,
        val cpuCoreCount: Int,
        val camera2HardwareLevel: Int, // CameraCharacteristics.INFO_SUPPORTED_HARDWARE_LEVEL_*
        val tier: DeviceTier
    ) {
        val camera2LevelString: String
            get() = when (camera2HardwareLevel) {
                CameraCharacteristics.INFO_SUPPORTED_HARDWARE_LEVEL_LEGACY -> "LEGACY"
                CameraCharacteristics.INFO_SUPPORTED_HARDWARE_LEVEL_LIMITED -> "LIMITED"
                CameraCharacteristics.INFO_SUPPORTED_HARDWARE_LEVEL_FULL -> "FULL"
                CameraCharacteristics.INFO_SUPPORTED_HARDWARE_LEVEL_3 -> "LEVEL_3"
                4 -> "EXTERNAL"
                else -> "UNKNOWN ($camera2HardwareLevel)"
            }
    }

    private var cachedProfile: ProfileData? = null

    val profile: ProfileData
        get() = cachedProfile ?: detectProfile().also { cachedProfile = it }

    private fun detectProfile(): ProfileData {
        val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
        val memInfo = ActivityManager.MemoryInfo()
        am?.getMemoryInfo(memInfo)
        val totalRamMb = memInfo.totalMem / (1024 * 1024)
        val isLowRam = am?.isLowRamDevice ?: false

        val mediaPerfClass = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            Build.VERSION.MEDIA_PERFORMANCE_CLASS
        } else {
            0
        }

        val cpuCores = Runtime.getRuntime().availableProcessors()

        val cameraManager = context.getSystemService(Context.CAMERA_SERVICE) as? CameraManager
        val hwLevel = try {
            val backCameraId = cameraManager?.cameraIdList?.firstOrNull { id ->
                val chars = cameraManager.getCameraCharacteristics(id)
                chars.get(CameraCharacteristics.LENS_FACING) == CameraCharacteristics.LENS_FACING_BACK
            }
            if (backCameraId != null) {
                cameraManager.getCameraCharacteristics(backCameraId)
                    .get(CameraCharacteristics.INFO_SUPPORTED_HARDWARE_LEVEL)
                    ?: CameraCharacteristics.INFO_SUPPORTED_HARDWARE_LEVEL_LEGACY
            } else {
                CameraCharacteristics.INFO_SUPPORTED_HARDWARE_LEVEL_LEGACY
            }
        } catch (e: Exception) {
            Log.w(TAG, "Failed to read camera2 hardware level", e)
            CameraCharacteristics.INFO_SUPPORTED_HARDWARE_LEVEL_LEGACY
        }

        // Determine starting guess tier based on device specifications
        val tier = when {
            isLowRam || totalRamMb < 3072 || cpuCores <= 4 ||
                hwLevel == CameraCharacteristics.INFO_SUPPORTED_HARDWARE_LEVEL_LEGACY -> DeviceTier.LOW
            totalRamMb >= 6144 && cpuCores >= 8 &&
                (hwLevel == CameraCharacteristics.INFO_SUPPORTED_HARDWARE_LEVEL_3 ||
                 hwLevel == CameraCharacteristics.INFO_SUPPORTED_HARDWARE_LEVEL_FULL) &&
                (mediaPerfClass >= Build.VERSION_CODES.TIRAMISU || Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) -> DeviceTier.HIGH
            else -> DeviceTier.MID
        }

        Log.i(TAG, "DeviceProfile detected: RAM=${totalRamMb}MB, isLowRam=$isLowRam, MPC=$mediaPerfClass, Cores=$cpuCores, HWLevel=$hwLevel, Tier=$tier")

        return ProfileData(
            totalRamMb = totalRamMb,
            isLowRamDevice = isLowRam,
            mediaPerformanceClass = mediaPerfClass,
            cpuCoreCount = cpuCores,
            camera2HardwareLevel = hwLevel,
            tier = tier
        )
    }
}

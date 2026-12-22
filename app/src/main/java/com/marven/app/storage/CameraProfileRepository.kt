package com.marven.app.storage

import com.marven.app.settings.AspectRatioOption
import com.marven.app.settings.GridType
import com.marven.app.settings.QualityPreset
import com.marven.app.settings.SettingsRepository
import com.marven.app.settings.VideoResolution
import com.marven.app.storage.db.CameraProfileDao
import com.marven.app.storage.db.CameraProfileEntity
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class CameraProfileRepository @Inject constructor(
    private val profileDao: CameraProfileDao,
    private val settingsRepository: SettingsRepository
) {
    fun getAllProfiles(): Flow<List<CameraProfileEntity>> = profileDao.getAllProfiles()

    suspend fun getProfileById(id: Long): CameraProfileEntity? = profileDao.getProfileById(id)

    suspend fun saveCurrentAsProfile(name: String, description: String = ""): Long {
        val currentSettings = settingsRepository.cameraSettings.first()
        val entity = CameraProfileEntity(
            name = name.trim().ifEmpty { "My Profile" },
            description = description.trim(),
            photoQuality = currentSettings.photoQuality.name,
            videoResolution = currentSettings.videoResolution.name,
            videoFps = currentSettings.videoFps,
            aspectRatio = currentSettings.aspectRatio.name,
            gridEnabled = currentSettings.gridEnabled,
            gridType = currentSettings.gridType.name,
            levelEnabled = currentSettings.levelEnabled,
            hdrAuto = currentSettings.hdrAuto,
            stabilizationEnabled = currentSettings.stabilizationEnabled,
            watermarkEnabled = currentSettings.watermarkEnabled,
            watermarkIncludeLogo = currentSettings.watermarkIncludeLogo
        )
        return profileDao.insertProfile(entity)
    }

    suspend fun insertProfile(profile: CameraProfileEntity): Long = profileDao.insertProfile(profile)

    suspend fun updateProfile(profile: CameraProfileEntity) = profileDao.updateProfile(profile)

    suspend fun deleteProfile(profile: CameraProfileEntity) = profileDao.deleteProfile(profile)

    suspend fun deleteProfileById(id: Long) = profileDao.deleteProfileById(id)

    suspend fun applyProfile(profile: CameraProfileEntity) {
        val quality = runCatching { QualityPreset.valueOf(profile.photoQuality) }.getOrDefault(QualityPreset.HIGH)
        val videoRes = runCatching { VideoResolution.valueOf(profile.videoResolution) }.getOrDefault(VideoResolution.FHD_1080P)
        val aspect = runCatching { AspectRatioOption.valueOf(profile.aspectRatio) }.getOrDefault(AspectRatioOption.RATIO_4_3)
        val grid = runCatching { GridType.valueOf(profile.gridType) }.getOrDefault(GridType.RULE_OF_THIRDS)

        settingsRepository.updatePhotoQuality(quality)
        settingsRepository.updateVideoResolution(videoRes)
        settingsRepository.updateVideoFps(profile.videoFps)
        settingsRepository.updateAspectRatio(aspect)
        settingsRepository.updateGrid(profile.gridEnabled)
        settingsRepository.updateGridType(grid)
        settingsRepository.updateLevel(profile.levelEnabled)
        settingsRepository.updateHdrAuto(profile.hdrAuto)
        settingsRepository.updateStabilization(profile.stabilizationEnabled)
        settingsRepository.updateWatermarkEnabled(profile.watermarkEnabled)
        settingsRepository.updateWatermarkIncludeLogo(profile.watermarkIncludeLogo)
    }

    suspend fun seedDefaultProfilesIfEmpty() {
        val current = profileDao.getAllProfiles().first()
        if (current.isEmpty()) {
            val defaults = listOf(
                CameraProfileEntity(
                    name = "Landscape Scenic",
                    description = "16:9 widescreen, Golden Ratio phi guides, Auto HDR & horizon level",
                    photoQuality = "HIGH",
                    videoResolution = "UHD_4K",
                    videoFps = 30,
                    aspectRatio = "RATIO_16_9",
                    gridEnabled = true,
                    gridType = "GOLDEN_RATIO",
                    levelEnabled = true,
                    hdrAuto = true,
                    stabilizationEnabled = true,
                    watermarkEnabled = false
                ),
                CameraProfileEntity(
                    name = "Action & Sports",
                    description = "60 FPS, EIS stabilization locked, 4:3 high-speed composition",
                    photoQuality = "HIGH",
                    videoResolution = "FHD_1080P",
                    videoFps = 60,
                    aspectRatio = "RATIO_4_3",
                    gridEnabled = true,
                    gridType = "DIAGONAL",
                    levelEnabled = false,
                    hdrAuto = true,
                    stabilizationEnabled = true,
                    watermarkEnabled = false
                ),
                CameraProfileEntity(
                    name = "Studio Portrait",
                    description = "Rule of Thirds grid, high sharpness, custom watermark badge",
                    photoQuality = "HIGH",
                    videoResolution = "FHD_1080P",
                    videoFps = 30,
                    aspectRatio = "RATIO_4_3",
                    gridEnabled = true,
                    gridType = "RULE_OF_THIRDS",
                    levelEnabled = false,
                    hdrAuto = true,
                    stabilizationEnabled = true,
                    watermarkEnabled = true,
                    watermarkIncludeLogo = true
                )
            )
            for (p in defaults) {
                profileDao.insertProfile(p)
            }
        }
    }
}

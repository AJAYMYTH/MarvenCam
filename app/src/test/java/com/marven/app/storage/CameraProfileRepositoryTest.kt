package com.marven.app.storage

import com.marven.app.settings.AspectRatioOption
import com.marven.app.settings.CameraSettings
import com.marven.app.settings.GridType
import com.marven.app.settings.QualityPreset
import com.marven.app.settings.SettingsRepository
import com.marven.app.settings.VideoResolution
import com.marven.app.storage.db.CameraProfileDao
import com.marven.app.storage.db.CameraProfileEntity
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test

class CameraProfileRepositoryTest {

    private lateinit var profileDao: CameraProfileDao
    private lateinit var settingsRepository: SettingsRepository
    private lateinit var repository: CameraProfileRepository

    @Before
    fun setup() {
        profileDao = mockk(relaxed = true)
        settingsRepository = mockk(relaxed = true)
        repository = CameraProfileRepository(profileDao, settingsRepository)
    }

    @Test
    fun testSaveCurrentAsProfile() = runBlocking {
        val currentSettings = CameraSettings(
            photoQuality = QualityPreset.HIGH,
            videoResolution = VideoResolution.UHD_4K,
            videoFps = 60,
            aspectRatio = AspectRatioOption.RATIO_16_9,
            gridEnabled = true,
            gridType = GridType.GOLDEN_RATIO,
            watermarkEnabled = true,
            watermarkIncludeLogo = true
        )
        every { settingsRepository.cameraSettings } returns flowOf(currentSettings)
        coEvery { profileDao.insertProfile(any()) } returns 101L

        val id = repository.saveCurrentAsProfile("Action 4K", "For high speed action")
        assertEquals(101L, id)

        coVerify {
            profileDao.insertProfile(match {
                it.name == "Action 4K" &&
                it.videoResolution == "UHD_4K" &&
                it.videoFps == 60 &&
                it.aspectRatio == "RATIO_16_9" &&
                it.gridType == "GOLDEN_RATIO" &&
                it.watermarkIncludeLogo
            })
        }
    }

    @Test
    fun testApplyProfileUpdatesSettings() = runBlocking {
        val profile = CameraProfileEntity(
            id = 1L,
            name = "Landscape Scenic",
            photoQuality = "HIGH",
            videoResolution = "UHD_4K",
            videoFps = 30,
            aspectRatio = "RATIO_16_9",
            gridEnabled = true,
            gridType = "GOLDEN_RATIO",
            levelEnabled = true,
            hdrAuto = true,
            stabilizationEnabled = true,
            watermarkEnabled = false,
            watermarkIncludeLogo = false
        )

        repository.applyProfile(profile)

        coVerify {
            settingsRepository.updatePhotoQuality(QualityPreset.HIGH)
            settingsRepository.updateVideoResolution(VideoResolution.UHD_4K)
            settingsRepository.updateVideoFps(30)
            settingsRepository.updateAspectRatio(AspectRatioOption.RATIO_16_9)
            settingsRepository.updateGrid(true)
            settingsRepository.updateGridType(GridType.GOLDEN_RATIO)
            settingsRepository.updateLevel(true)
            settingsRepository.updateHdrAuto(true)
            settingsRepository.updateStabilization(true)
            settingsRepository.updateWatermarkEnabled(false)
            settingsRepository.updateWatermarkIncludeLogo(false)
        }
    }

    @Test
    fun testDeleteProfile() = runBlocking {
        repository.deleteProfileById(5L)
        coVerify { profileDao.deleteProfileById(5L) }
    }
}

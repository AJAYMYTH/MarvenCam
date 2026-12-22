package com.marven.app.settings

import com.marven.app.storage.StorageMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CameraSettingsTest {

    @Test
    fun testDefaultSettings() {
        val settings = CameraSettings()
        assertEquals(QualityPreset.HIGH, settings.photoQuality)
        assertEquals(VideoResolution.FHD_1080P, settings.videoResolution)
        assertEquals(30, settings.videoFps)
        assertFalse(settings.gridEnabled)
        assertEquals(GridType.RULE_OF_THIRDS, settings.gridType)
        assertFalse(settings.levelEnabled)
        assertTrue(settings.shutterSound)
        assertTrue(settings.mirrorFrontCamera)
        assertTrue(settings.hdrAuto)
        assertEquals(StorageMode.EXISTING_GALLERY, settings.storageMode)
        assertEquals("MarvenCam", settings.storageFolderName)
        assertTrue(settings.showInSystemGallery)
        assertEquals(com.marven.app.capture.watermark.WatermarkPosition.BOTTOM_LEFT, settings.watermarkPosition)
        assertFalse(settings.watermarkIncludeLogo)
        assertFalse(settings.labSkyEnhancement)
        assertFalse(settings.labAstrophotography)
        assertFalse(settings.labMotionBlur)
        assertFalse(settings.labSuperResolution)
    }

    @Test
    fun testGridTypeValues() {
        assertEquals("Rule of Thirds", GridType.RULE_OF_THIRDS.label)
        assertEquals("Golden Ratio (Phi)", GridType.GOLDEN_RATIO.label)
        assertEquals("Diagonals", GridType.DIAGONAL.label)
    }

    @Test
    fun testCopySettings() {
        val original = CameraSettings()
        val modified = original.copy(
            gridEnabled = true,
            gridType = GridType.GOLDEN_RATIO,
            stabilizationEnabled = false
        )
        assertTrue(modified.gridEnabled)
        assertEquals(GridType.GOLDEN_RATIO, modified.gridType)
        assertFalse(modified.stabilizationEnabled)
    }
}
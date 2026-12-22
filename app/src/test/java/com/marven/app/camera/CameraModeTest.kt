package com.marven.app.camera

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CameraModeTest {

    @Test
    fun testAllModesDefined() {
        val modes = CameraMode.ALL_MODES
        assertEquals(10, modes.size)
        assertTrue(modes.contains(CameraMode.Photo))
        assertTrue(modes.contains(CameraMode.Video))
        assertTrue(modes.contains(CameraMode.Portrait))
        assertTrue(modes.contains(CameraMode.Night))
        assertTrue(modes.contains(CameraMode.Pro))
        assertTrue(modes.contains(CameraMode.SlowMotion))
        assertTrue(modes.contains(CameraMode.TimeLapse))
        assertTrue(modes.contains(CameraMode.Document))
        assertTrue(modes.contains(CameraMode.Panorama))
        assertTrue(modes.contains(CameraMode.LongExposure))
    }

    @Test
    fun testModeTitles() {
        assertEquals("PHOTO", CameraMode.Photo.title)
        assertEquals("VIDEO", CameraMode.Video.title)
        assertEquals("PORTRAIT", CameraMode.Portrait.title)
        assertEquals("NIGHT", CameraMode.Night.title)
        assertEquals("PRO", CameraMode.Pro.title)
        assertEquals("SLOW-MO", CameraMode.SlowMotion.title)
        assertEquals("TIME-LAPSE", CameraMode.TimeLapse.title)
        assertEquals("DOCUMENT", CameraMode.Document.title)
        assertEquals("PANORAMA", CameraMode.Panorama.title)
        assertEquals("LONG EXP", CameraMode.LongExposure.title)
    }
}
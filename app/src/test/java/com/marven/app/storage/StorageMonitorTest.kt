package com.marven.app.storage

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class StorageMonitorTest {

    @Test
    fun testStorageStatusNormalFormatting() {
        val status = StorageStatus(
            availableBytes = 5L * 1024 * 1024 * 1024, // 5 GB
            totalBytes = 64L * 1024 * 1024 * 1024, // 64 GB
            remainingPhotos = 1000,
            remainingVideoMinutes = 33,
            isLowStorage = false
        )

        assertEquals("5.0 GB", status.availableFormatted)
        assertEquals("64.0 GB", status.totalFormatted)
        assertEquals(1000, status.remainingPhotos)
        assertEquals(33, status.remainingVideoMinutes)
        assertFalse(status.isLowStorage)
    }

    @Test
    fun testStorageStatusLowStorageDetection() {
        val status = StorageStatus(
            availableBytes = 250L * 1024 * 1024, // 250 MB
            totalBytes = 32L * 1024 * 1024 * 1024,
            remainingPhotos = 50,
            remainingVideoMinutes = 1,
            isLowStorage = true
        )

        assertEquals("250 MB", status.availableFormatted)
        assertTrue(status.isLowStorage)
    }

    @Test
    fun testStorageEstimationsConstants() {
        assertEquals(5L * 1024 * 1024, StorageMonitor.ESTIMATED_PHOTO_BYTES)
        assertEquals(150L * 1024 * 1024, StorageMonitor.ESTIMATED_VIDEO_BYTES_PER_MINUTE)
        assertEquals(500L * 1024 * 1024, StorageMonitor.LOW_STORAGE_THRESHOLD_BYTES)
    }
}

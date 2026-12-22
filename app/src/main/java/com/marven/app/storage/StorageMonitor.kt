package com.marven.app.storage

import android.content.Context
import android.os.Environment
import android.os.StatFs
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton

data class StorageStatus(
    val availableBytes: Long = 0L,
    val totalBytes: Long = 0L,
    val remainingPhotos: Int = 0,
    val remainingVideoMinutes: Int = 0,
    val isLowStorage: Boolean = false
) {
    val availableFormatted: String
        get() = when {
            availableBytes >= 1024L * 1024L * 1024L -> String.format(Locale.US, "%.1f GB", availableBytes.toDouble() / (1024L * 1024L * 1024L))
            availableBytes >= 1024L * 1024L -> "${availableBytes / (1024L * 1024L)} MB"
            else -> "${availableBytes / 1024L} KB"
        }

    val totalFormatted: String
        get() = when {
            totalBytes >= 1024L * 1024L * 1024L -> String.format(Locale.US, "%.1f GB", totalBytes.toDouble() / (1024L * 1024L * 1024L))
            totalBytes >= 1024L * 1024L -> "${totalBytes / (1024L * 1024L)} MB"
            else -> "${totalBytes / 1024L} KB"
        }
}

@Singleton
class StorageMonitor @Inject constructor(
    @ApplicationContext private val context: Context
) {
    companion object {
        // Average photo size ~ 5 MB (high quality JPEG)
        const val ESTIMATED_PHOTO_BYTES: Long = 5L * 1024 * 1024
        // Average 1080p 30fps video ~ 150 MB / min
        const val ESTIMATED_VIDEO_BYTES_PER_MINUTE: Long = 150L * 1024 * 1024
        // Low storage threshold (500 MB)
        const val LOW_STORAGE_THRESHOLD_BYTES: Long = 500L * 1024 * 1024
    }

    fun getStorageStatus(): StorageStatus {
        return try {
            val targetDir = context.getExternalFilesDir(Environment.DIRECTORY_PICTURES)
                ?: Environment.getExternalStorageDirectory()
                ?: context.filesDir

            val stat = StatFs(targetDir.path)
            val availableBytes = stat.availableBlocksLong * stat.blockSizeLong
            val totalBytes = stat.blockCountLong * stat.blockSizeLong
            val photos = if (ESTIMATED_PHOTO_BYTES > 0) (availableBytes / ESTIMATED_PHOTO_BYTES).toInt() else 0
            val videoMin = if (ESTIMATED_VIDEO_BYTES_PER_MINUTE > 0) (availableBytes / ESTIMATED_VIDEO_BYTES_PER_MINUTE).toInt() else 0
            val isLow = availableBytes < LOW_STORAGE_THRESHOLD_BYTES

            StorageStatus(
                availableBytes = availableBytes,
                totalBytes = totalBytes,
                remainingPhotos = photos,
                remainingVideoMinutes = videoMin,
                isLowStorage = isLow
            )
        } catch (e: Exception) {
            StorageStatus(
                availableBytes = 5L * 1024 * 1024 * 1024,
                totalBytes = 64L * 1024 * 1024 * 1024,
                remainingPhotos = 1000,
                remainingVideoMinutes = 30,
                isLowStorage = false
            )
        }
    }
}

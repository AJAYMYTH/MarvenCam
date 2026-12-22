package com.marven.app.storage

import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.camera.core.ImageCapture
import androidx.camera.video.MediaStoreOutputOptions
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class MediaManager @Inject constructor(
    @ApplicationContext private val context: Context
) {
    private val fileNameFormat = "yyyyMMdd_HHmmss"

    fun createPhotoOutputFileOptions(
        storageSettings: StorageSettings,
        isRaw: Boolean = false
    ): ImageCapture.OutputFileOptions {
        val ext = if (isRaw) "dng" else "jpg"
        val mime = if (isRaw) "image/x-adobe-dng" else "image/jpeg"
        val fileName = "IMG_${SimpleDateFormat(fileNameFormat, Locale.US).format(Date())}.$ext"

        return if (storageSettings.mode == StorageMode.SEPARATE_GALLERY) {
            val customDir = File(context.getExternalFilesDir(Environment.DIRECTORY_PICTURES), storageSettings.folderName)
            if (!customDir.exists()) {
                customDir.mkdirs()
            }
            val noMediaFile = File(customDir, ".nomedia")
            if (!storageSettings.showInSystemGallery) {
                if (!noMediaFile.exists()) {
                    runCatching { noMediaFile.createNewFile() }
                }
            } else if (noMediaFile.exists()) {
                runCatching { noMediaFile.delete() }
            }
            val photoFile = File(customDir, fileName)
            ImageCapture.OutputFileOptions.Builder(photoFile).build()
        } else {
            val contentValues = ContentValues().apply {
                put(MediaStore.MediaColumns.DISPLAY_NAME, fileName)
                put(MediaStore.MediaColumns.MIME_TYPE, mime)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    put(MediaStore.Images.Media.RELATIVE_PATH, "DCIM/${storageSettings.folderName}")
                }
            }
            ImageCapture.OutputFileOptions.Builder(
                context.contentResolver,
                MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
                contentValues
            ).build()
        }
    }

    fun createVideoOutputOptions(storageSettings: StorageSettings): MediaStoreOutputOptions {
        val fileName = "VID_${SimpleDateFormat(fileNameFormat, Locale.US).format(Date())}.mp4"
        val contentValues = ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, fileName)
            put(MediaStore.MediaColumns.MIME_TYPE, "video/mp4")
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                put(MediaStore.Video.Media.RELATIVE_PATH, "DCIM/${storageSettings.folderName}")
            }
        }
        return MediaStoreOutputOptions.Builder(
            context.contentResolver,
            MediaStore.Video.Media.EXTERNAL_CONTENT_URI
        ).setContentValues(contentValues).build()
    }
}
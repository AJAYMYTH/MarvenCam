package com.marven.app.capture

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.location.Location
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.util.Log
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.core.content.ContextCompat
import android.media.ExifInterface
import com.marven.app.camera.CameraCapabilities
import com.marven.app.settings.AspectRatioOption
import com.marven.app.storage.MediaManager
import com.marven.app.storage.StorageMode
import com.marven.app.storage.StorageSettings
import com.marven.app.storage.db.MediaDao
import com.marven.app.storage.db.MediaEntity
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

@Singleton
class PhotoCapture @Inject constructor(
    @ApplicationContext private val context: Context,
    private val mediaManager: MediaManager,
    private val mediaDao: MediaDao,
    private val watermarkController: com.marven.app.capture.watermark.WatermarkController,
    private val cameraCapabilities: CameraCapabilities,
    private val skinProcessor: com.marven.app.camera.skin.SkinProcessor,
    private val documentScannerHelper: DocumentScannerHelper = DocumentScannerHelper()
) {
    private val TAG = "PhotoCapture"

    /**
     * Captures a photo with optional RAW, watermark, skin tone processing, and GPS EXIF tagging.
     *
     * @param locationEnabled When true, the last known location is written to EXIF GPS tags.
     */
    suspend fun takePhoto(
        imageCapture: ImageCapture,
        storageSettings: StorageSettings,
        aspectRatio: AspectRatioOption = AspectRatioOption.RATIO_4_3,
        isRaw: Boolean = false,
        watermarkConfig: com.marven.app.capture.watermark.WatermarkConfig? = null,
        locationEnabled: Boolean = false,
        skinStats: com.marven.app.camera.skin.SkinStats? = null
    ): Uri = withContext(Dispatchers.IO) {
        // CameraX 1.4's ImageCapture is JPEG-only. Never give a JPEG stream a .dng
        // name; a Camera2/DngCreator session is required before enabling RAW output.
        val effectiveIsRaw = false
        if (isRaw) Log.w(TAG, "RAW requested but unavailable in the active capture pipeline; falling back to JPEG.")

        val outputOptions = mediaManager.createPhotoOutputFileOptions(storageSettings, effectiveIsRaw)

        val uri: Uri = suspendCancellableCoroutine { continuation ->
            imageCapture.takePicture(
                outputOptions,
                ContextCompat.getMainExecutor(context),
                object : ImageCapture.OnImageSavedCallback {
                    override fun onImageSaved(outputFileResults: ImageCapture.OutputFileResults) {
                        val defaultFileName = if (effectiveIsRaw) "photo.dng" else "photo.jpg"
                        val savedUri = outputFileResults.savedUri ?: Uri.fromFile(
                            File(context.getExternalFilesDir(null), defaultFileName)
                        )
                        Log.d(TAG, "Photo saved successfully: $savedUri")
                        continuation.resume(savedUri)
                    }

                    override fun onError(exception: ImageCaptureException) {
                        Log.e(TAG, "Photo capture error: ${exception.message}", exception)
                        continuation.resumeWithException(exception)
                    }
                }
            )
        }

        // Full-quality, texture-preserving skin tone processing off main thread
        if (!effectiveIsRaw && skinStats != null && skinStats.hasValidSkin) {
            skinProcessor.processPhoto(uri, skinStats)
        }

        if (!effectiveIsRaw && aspectRatio == AspectRatioOption.RATIO_1_1) {
            cropUriToSquare(uri)
        }

        if (!effectiveIsRaw && watermarkConfig != null && watermarkConfig.enabled) {
            applyWatermarkToUri(uri, watermarkConfig)
        }

        // Step 4 fix: Write GPS coordinates to EXIF when location tagging is enabled
        if (locationEnabled && !effectiveIsRaw) {
            writeGpsExif(uri)
        }

        if (storageSettings.mode == StorageMode.SEPARATE_GALLERY) {
            val path = uri.path ?: ""
            val file = File(path)
            val entity = MediaEntity(
                filePath = path,
                mediaType = "PHOTO",
                dateTaken = System.currentTimeMillis(),
                fileSize = file.length(),
                width = 0,
                height = 0
            )
            mediaDao.insert(entity)
        }

        uri
    }

    /**
     * Writes the last known GPS location to the photo's EXIF metadata.
     */
    @Suppress("MissingPermission")
    private fun writeGpsExif(uri: Uri) {
        try {
            val locationManager = context.getSystemService(Context.LOCATION_SERVICE) as? android.location.LocationManager
            val location: Location? = locationManager?.let { lm ->
                // Try GPS provider first, then network
                lm.getLastKnownLocation(android.location.LocationManager.GPS_PROVIDER)
                    ?: lm.getLastKnownLocation(android.location.LocationManager.NETWORK_PROVIDER)
            }

            if (location != null) {
                // Open EXIF from content URI via file descriptor
                context.contentResolver.openFileDescriptor(uri, "rw")?.use { pfd ->
                    val exif = ExifInterface(pfd.fileDescriptor)
                    val lat = location.latitude
                    val latRef = if (lat >= 0) "N" else "S"
                    val lon = location.longitude
                    val lonRef = if (lon >= 0) "E" else "W"

                    fun toDms(coordinate: Double): String {
                        val abs = Math.abs(coordinate)
                        val degrees = abs.toInt()
                        val remainder = (abs - degrees) * 60.0
                        val minutes = remainder.toInt()
                        val seconds = ((remainder - minutes) * 60.0 * 1000).toInt()
                        return "$degrees/1,$minutes/1,$seconds/1000"
                    }

                    exif.setAttribute(ExifInterface.TAG_GPS_LATITUDE, toDms(lat))
                    exif.setAttribute(ExifInterface.TAG_GPS_LATITUDE_REF, latRef)
                    exif.setAttribute(ExifInterface.TAG_GPS_LONGITUDE, toDms(lon))
                    exif.setAttribute(ExifInterface.TAG_GPS_LONGITUDE_REF, lonRef)
                    exif.saveAttributes()
                    Log.d(TAG, "GPS EXIF written: lat=${location.latitude}, lon=${location.longitude}")
                }
            } else {
                Log.w(TAG, "Location tag enabled but no last known location available")
            }
        } catch (e: Exception) {
            Log.e(TAG, "Failed to write GPS EXIF data", e)
        }
    }

    suspend fun saveBitmap(
        bitmap: Bitmap,
        storageSettings: StorageSettings,
        aspectRatio: AspectRatioOption = AspectRatioOption.RATIO_4_3
    ): Uri = withContext(Dispatchers.IO) {
        val finalBitmap = if (aspectRatio == AspectRatioOption.RATIO_1_1) {
            val size = minOf(bitmap.width, bitmap.height)
            val x = (bitmap.width - size) / 2
            val y = (bitmap.height - size) / 2
            Bitmap.createBitmap(bitmap, x, y, size, size)
        } else {
            bitmap
        }

        val fileName = "IMG_${SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())}.jpg"
        val savedUri: Uri

        if (storageSettings.mode == StorageMode.SEPARATE_GALLERY) {
            val customDir = File(context.getExternalFilesDir(Environment.DIRECTORY_PICTURES), storageSettings.folderName)
            if (!customDir.exists()) customDir.mkdirs()
            val file = File(customDir, fileName)
            FileOutputStream(file).use { out ->
                finalBitmap.compress(Bitmap.CompressFormat.JPEG, 95, out)
            }
            savedUri = Uri.fromFile(file)
            val entity = MediaEntity(
                filePath = file.absolutePath,
                mediaType = "PHOTO",
                dateTaken = System.currentTimeMillis(),
                fileSize = file.length(),
                width = finalBitmap.width,
                height = finalBitmap.height
            )
            mediaDao.insert(entity)
        } else {
            val contentValues = ContentValues().apply {
                put(MediaStore.MediaColumns.DISPLAY_NAME, fileName)
                put(MediaStore.MediaColumns.MIME_TYPE, "image/jpeg")
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    put(MediaStore.Images.Media.RELATIVE_PATH, "DCIM/${storageSettings.folderName}")
                }
            }
            val uri = context.contentResolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, contentValues)
                ?: throw IllegalStateException("Failed to insert MediaStore record")
            context.contentResolver.openOutputStream(uri)?.use { out ->
                finalBitmap.compress(Bitmap.CompressFormat.JPEG, 95, out)
            }
            savedUri = uri
        }

        if (finalBitmap !== bitmap) {
            finalBitmap.recycle()
        }
        savedUri
    }

    private fun cropUriToSquare(uri: Uri) {
        try {
            val bitmap: Bitmap? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                ImageDecoder.decodeBitmap(ImageDecoder.createSource(context.contentResolver, uri)) { decoder, _, _ ->
                    decoder.isMutableRequired = true
                }
            } else {
                context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it) }
            }
            if (bitmap != null) {
                val size = minOf(bitmap.width, bitmap.height)
                val x = (bitmap.width - size) / 2
                val y = (bitmap.height - size) / 2
                val cropped = Bitmap.createBitmap(bitmap, x, y, size, size)
                context.contentResolver.openOutputStream(uri, "rwt")?.use { out ->
                    cropped.compress(Bitmap.CompressFormat.JPEG, 95, out)
                }
                bitmap.recycle()
                cropped.recycle()
            }
        } catch (e: Exception) {
            Log.e(TAG, "Failed to crop uri to square: $uri", e)
        }
    }

    private fun applyWatermarkToUri(uri: Uri, config: com.marven.app.capture.watermark.WatermarkConfig) {
        try {
            val bitmap: Bitmap? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                ImageDecoder.decodeBitmap(ImageDecoder.createSource(context.contentResolver, uri)) { decoder, _, _ ->
                    decoder.isMutableRequired = true
                }
            } else {
                context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it) }
            }
            if (bitmap != null) {
                val watermarked = watermarkController.applyWatermark(bitmap, config)
                context.contentResolver.openOutputStream(uri, "rwt")?.use { out ->
                    watermarked.compress(Bitmap.CompressFormat.JPEG, 95, out)
                }
                bitmap.recycle()
                if (watermarked !== bitmap) {
                    watermarked.recycle()
                }
            }
        } catch (e: Exception) {
            Log.e(TAG, "Failed to apply watermark to uri: $uri", e)
        }
    }

    suspend fun applyDocumentProcessingToUri(
        uri: Uri,
        filter: DocumentFilter,
        autoRectify: Boolean = true
    ) = withContext(Dispatchers.IO) {
        try {
            val bitmap: Bitmap? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                ImageDecoder.decodeBitmap(ImageDecoder.createSource(context.contentResolver, uri)) { decoder, _, _ ->
                    decoder.isMutableRequired = true
                }
            } else {
                context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it) }
            }
            if (bitmap != null) {
                val processed = documentScannerHelper.processScannedDocument(bitmap, filter, autoRectify)
                context.contentResolver.openOutputStream(uri, "rwt")?.use { out ->
                    processed.compress(Bitmap.CompressFormat.JPEG, 95, out)
                }
                bitmap.recycle()
                if (processed !== bitmap) {
                    processed.recycle()
                }
                Log.d(TAG, "Document processing (rectify=$autoRectify, filter=${filter.label}) applied to $uri")
            }
        } catch (e: Exception) {
            Log.e(TAG, "Failed to apply document processing to uri: $uri", e)
        }
    }
}

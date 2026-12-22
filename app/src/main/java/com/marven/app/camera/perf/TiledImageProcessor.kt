package com.marven.app.camera.perf

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Rect
import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class TiledImageProcessor @Inject constructor(
    private val deviceProfile: DeviceProfile
) {
    companion object {
        private const val TAG = "TiledImageProcessor"
        const val DEFAULT_TILE_SIZE = 1024
        const val LOW_RAM_TILE_SIZE = 512
    }

    /**
     * Processes a bitmap at full quality off the main thread.
     * On low-RAM devices or very large bitmaps, uses tiled processing to avoid heap exhaustion.
     *
     * @param input The original full-resolution bitmap.
     * @param processTile Lambda that applies full-quality image enhancement on a tile bitmap.
     * @return The final processed bitmap (ARGB_8888 or matching config).
     */
    suspend fun process(
        input: Bitmap,
        processTile: suspend (tile: Bitmap, tileBounds: Rect) -> Bitmap
    ): Bitmap = withContext(Dispatchers.Default) {
        val width = input.width
        val height = input.height
        val isLowRam = deviceProfile.profile.isLowRamDevice
        val pixelCount = width.toLong() * height.toLong()

        // Use tiled processing if device is low-RAM or the image exceeds ~8 Megapixels on mid-tier
        val shouldTile = isLowRam || (deviceProfile.profile.tier == DeviceProfile.DeviceTier.LOW) || (pixelCount > 8_000_000L && isLowRam)

        if (!shouldTile) {
            Log.d(TAG, "Processing image directly in single pass (resolution: ${width}x${height})")
            return@withContext processTile(input, Rect(0, 0, width, height))
        }

        val tileSize = if (isLowRam) LOW_RAM_TILE_SIZE else DEFAULT_TILE_SIZE
        Log.i(TAG, "Using tiled processing for image ${width}x${height} with tile size $tileSize")

        val output = Bitmap.createBitmap(width, height, input.config ?: Bitmap.Config.ARGB_8888)
        val canvas = Canvas(output)
        val paint = Paint(Paint.FILTER_BITMAP_FLAG)

        for (y in 0 until height step tileSize) {
            val tileHeight = (tileSize).coerceAtMost(height - y)
            for (x in 0 until width step tileSize) {
                val tileWidth = (tileSize).coerceAtMost(width - x)
                val tileBounds = Rect(x, y, x + tileWidth, y + tileHeight)

                // Extract tile
                val tile = Bitmap.createBitmap(input, x, y, tileWidth, tileHeight)

                // Process tile at full quality
                val processedTile = processTile(tile, tileBounds)

                // Draw processed tile onto output canvas
                canvas.drawBitmap(processedTile, x.toFloat(), y.toFloat(), paint)

                // Recycle intermediate bitmaps if new instances were created
                if (processedTile !== tile) {
                    processedTile.recycle()
                }
                tile.recycle()
            }
        }

        output
    }
}

package com.marven.app.camera.skin

import androidx.camera.core.ImageProxy
import java.nio.ByteBuffer

/**
 * Direct YUV plane sampler. Samples 12x12 patches around landmark coordinates
 * directly from raw Y/U/V byte buffers respecting plane rowStride and pixelStride.
 *
 * Avoids any full-frame bitmap conversion or color space transcode during analysis.
 */
object YuvSampler {

    private const val PATCH_RADIUS = 6 // 12x12 patch (-6 until +6)

    data class YuvSample(
        val y: Int,
        val cb: Int,
        val cr: Int
    )

    /**
     * Samples 12x12 pixel patches centered at [centers] from the provided ImageProxy.
     * Computes continuous median Y, Cb, Cr statistics.
     */
    fun sampleCheeks(
        image: ImageProxy,
        centers: List<CoordinateMapper.BufferPoint>
    ): SkinStats {
        val planes = image.planes
        if (planes.size < 3) {
            return SkinStats.EMPTY
        }

        val yPlane = planes[0]
        val uPlane = planes[1]
        val vPlane = planes[2]

        val yBuffer = yPlane.buffer
        val uBuffer = uPlane.buffer
        val vBuffer = vPlane.buffer

        val yRowStride = yPlane.rowStride
        val yPixelStride = yPlane.pixelStride

        val uRowStride = uPlane.rowStride
        val uPixelStride = uPlane.pixelStride

        val vRowStride = vPlane.rowStride
        val vPixelStride = vPlane.pixelStride

        val width = image.width
        val height = image.height

        val ySamples = mutableListOf<Int>()
        val cbSamples = mutableListOf<Int>()
        val crSamples = mutableListOf<Int>()

        for (center in centers) {
            for (dy in -PATCH_RADIUS until PATCH_RADIUS) {
                val py = (center.y + dy).coerceIn(0, height - 1)
                for (dx in -PATCH_RADIUS until PATCH_RADIUS) {
                    val px = (center.x + dx).coerceIn(0, width - 1)

                    val yIndex = py * yRowStride + px * yPixelStride
                    val uvRow = py / 2
                    val uvCol = px / 2
                    val uIndex = uvRow * uRowStride + uvCol * uPixelStride
                    val vIndex = uvRow * vRowStride + uvCol * vPixelStride

                    if (yIndex in 0 until yBuffer.limit() &&
                        uIndex in 0 until uBuffer.limit() &&
                        vIndex in 0 until vBuffer.limit()
                    ) {
                        val yVal = yBuffer.get(yIndex).toInt() and 0xFF
                        val uVal = uBuffer.get(uIndex).toInt() and 0xFF
                        val vVal = vBuffer.get(vIndex).toInt() and 0xFF

                        ySamples.add(yVal)
                        cbSamples.add(uVal)
                        crSamples.add(vVal)
                    }
                }
            }
        }

        if (ySamples.isEmpty()) {
            return SkinStats.EMPTY
        }

        ySamples.sort()
        cbSamples.sort()
        crSamples.sort()

        val medianY = ySamples[ySamples.size / 2].toFloat()
        val medianCb = cbSamples[cbSamples.size / 2].toFloat()
        val medianCr = crSamples[crSamples.size / 2].toFloat()

        // Plausibility check for human skin YCbCr gamut (Cb ~ 77..135, Cr ~ 125..175)
        val isValidSkin = medianCb in 70f..140f && medianCr in 120f..180f

        return SkinStats(
            medianY = medianY,
            medianCb = medianCb,
            medianCr = medianCr,
            faceCount = 1,
            hasValidSkin = isValidSkin,
            timestampMs = System.currentTimeMillis()
        )
    }

    /**
     * Pure buffer sampler for JVM testing without Android ImageProxy mocks.
     */
    fun sampleFromBuffers(
        yBuffer: ByteBuffer,
        uBuffer: ByteBuffer,
        vBuffer: ByteBuffer,
        width: Int,
        height: Int,
        yRowStride: Int,
        yPixelStride: Int,
        uRowStride: Int,
        uPixelStride: Int,
        vRowStride: Int,
        vPixelStride: Int,
        centers: List<CoordinateMapper.BufferPoint>
    ): SkinStats {
        val ySamples = mutableListOf<Int>()
        val cbSamples = mutableListOf<Int>()
        val crSamples = mutableListOf<Int>()

        for (center in centers) {
            for (dy in -PATCH_RADIUS until PATCH_RADIUS) {
                val py = (center.y + dy).coerceIn(0, height - 1)
                for (dx in -PATCH_RADIUS until PATCH_RADIUS) {
                    val px = (center.x + dx).coerceIn(0, width - 1)

                    val yIndex = py * yRowStride + px * yPixelStride
                    val uvRow = py / 2
                    val uvCol = px / 2
                    val uIndex = uvRow * uRowStride + uvCol * uPixelStride
                    val vIndex = uvRow * vRowStride + uvCol * vPixelStride

                    if (yIndex in 0 until yBuffer.limit() &&
                        uIndex in 0 until uBuffer.limit() &&
                        vIndex in 0 until vBuffer.limit()
                    ) {
                        val yVal = yBuffer.get(yIndex).toInt() and 0xFF
                        val uVal = uBuffer.get(uIndex).toInt() and 0xFF
                        val vVal = vBuffer.get(vIndex).toInt() and 0xFF

                        ySamples.add(yVal)
                        cbSamples.add(uVal)
                        crSamples.add(vVal)
                    }
                }
            }
        }

        if (ySamples.isEmpty()) return SkinStats.EMPTY

        ySamples.sort()
        cbSamples.sort()
        crSamples.sort()

        val medianY = ySamples[ySamples.size / 2].toFloat()
        val medianCb = cbSamples[cbSamples.size / 2].toFloat()
        val medianCr = crSamples[crSamples.size / 2].toFloat()
        val isValidSkin = medianCb in 70f..140f && medianCr in 120f..180f

        return SkinStats(
            medianY = medianY,
            medianCb = medianCb,
            medianCr = medianCr,
            faceCount = 1,
            hasValidSkin = isValidSkin,
            timestampMs = System.currentTimeMillis()
        )
    }
}

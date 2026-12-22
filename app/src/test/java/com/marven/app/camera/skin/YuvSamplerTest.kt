package com.marven.app.camera.skin

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.nio.ByteBuffer

class YuvSamplerTest {

    @Test
    fun `sampleFromBuffers extracts median Y Cb Cr accurately`() {
        val width = 32
        val height = 32
        val yBuffer = ByteBuffer.allocate(width * height)
        val uBuffer = ByteBuffer.allocate((width / 2) * (height / 2))
        val vBuffer = ByteBuffer.allocate((width / 2) * (height / 2))

        // Fill with baseline skin tone values (Y=140, Cb=105, Cr=150)
        for (i in 0 until yBuffer.capacity()) {
            yBuffer.put(140.toByte())
        }
        for (i in 0 until uBuffer.capacity()) {
            uBuffer.put(105.toByte())
        }
        for (i in 0 until vBuffer.capacity()) {
            vBuffer.put(150.toByte())
        }
        yBuffer.flip()
        uBuffer.flip()
        vBuffer.flip()

        val center = CoordinateMapper.BufferPoint(16, 16)
        val stats = YuvSampler.sampleFromBuffers(
            yBuffer = yBuffer,
            uBuffer = uBuffer,
            vBuffer = vBuffer,
            width = width,
            height = height,
            yRowStride = width,
            yPixelStride = 1,
            uRowStride = width / 2,
            uPixelStride = 1,
            vRowStride = width / 2,
            vPixelStride = 1,
            centers = listOf(center)
        )

        assertEquals(140f, stats.medianY, 0.01f)
        assertEquals(105f, stats.medianCb, 0.01f)
        assertEquals(150f, stats.medianCr, 0.01f)
        assertTrue("Stats should be marked as valid skin", stats.hasValidSkin)
    }

    @Test
    fun `median calculation rejects specular highlights and shadows`() {
        val width = 32
        val height = 32
        val yBuffer = ByteBuffer.allocate(width * height)
        val uBuffer = ByteBuffer.allocate((width / 2) * (height / 2))
        val vBuffer = ByteBuffer.allocate((width / 2) * (height / 2))

        // Fill base: 140
        for (i in 0 until yBuffer.capacity()) {
            yBuffer.put(140.toByte())
        }
        for (i in 0 until uBuffer.capacity()) {
            uBuffer.put(105.toByte())
        }
        for (i in 0 until vBuffer.capacity()) {
            vBuffer.put(150.toByte())
        }

        // Inject 5 blown-out specular highlight pixels (255) around center (16, 16)
        yBuffer.put(16 * width + 16, 255.toByte())
        yBuffer.put(16 * width + 17, 255.toByte())
        yBuffer.put(16 * width + 18, 255.toByte())
        yBuffer.put(15 * width + 16, 255.toByte())
        yBuffer.put(17 * width + 16, 255.toByte())

        // Inject 3 dark shadow pixels (0)
        yBuffer.put(14 * width + 16, 0.toByte())
        yBuffer.put(14 * width + 17, 0.toByte())
        yBuffer.put(14 * width + 18, 0.toByte())

        yBuffer.flip()
        uBuffer.flip()
        vBuffer.flip()

        val center = CoordinateMapper.BufferPoint(16, 16)
        val stats = YuvSampler.sampleFromBuffers(
            yBuffer = yBuffer,
            uBuffer = uBuffer,
            vBuffer = vBuffer,
            width = width,
            height = height,
            yRowStride = width,
            yPixelStride = 1,
            uRowStride = width / 2,
            uPixelStride = 1,
            vRowStride = width / 2,
            vPixelStride = 1,
            centers = listOf(center)
        )

        // Median over 144 samples should reject isolated specular highlights and dark shadows
        assertEquals(140f, stats.medianY, 0.01f)
    }

    @Test
    fun `semi planar NV21 interleaved chroma strides handled correctly`() {
        val width = 32
        val height = 32
        val yBuffer = ByteBuffer.allocate(width * height)
        // In NV21, UV is interleaved in a single plane of size width * height / 2, pixelStride = 2
        val uvInterleaved = ByteBuffer.allocate(width * height / 2)

        for (i in 0 until yBuffer.capacity()) {
            yBuffer.put(130.toByte())
        }
        // Interleaved Cb (100) and Cr (145)
        for (i in 0 until uvInterleaved.capacity() step 2) {
            uvInterleaved.put(i, 100.toByte())     // Cb
            uvInterleaved.put(i + 1, 145.toByte()) // Cr
        }
        yBuffer.flip()

        val center = CoordinateMapper.BufferPoint(16, 16)
        // In Android CameraX ImageProxy with NV21, planes[1].buffer points to Cb (offset 0)
        // and planes[2].buffer points to Cr (offset 1), each with pixelStride = 2
        val uSlice = uvInterleaved.duplicate().apply { position(0) }.slice()
        val vSlice = uvInterleaved.duplicate().apply { position(1) }.slice()

        val stats = YuvSampler.sampleFromBuffers(
            yBuffer = yBuffer,
            uBuffer = uSlice,
            vBuffer = vSlice,
            width = width,
            height = height,
            yRowStride = width,
            yPixelStride = 1,
            uRowStride = width,
            uPixelStride = 2,
            vRowStride = width,
            vPixelStride = 2,
            centers = listOf(center)
        )

        assertEquals(130f, stats.medianY, 0.01f)
        assertEquals(100f, stats.medianCb, 0.01f)
        assertEquals(145f, stats.medianCr, 0.01f)
    }
}

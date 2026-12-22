package com.marven.app.camera.skin

import android.graphics.Rect
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CoordinateMapperTest {

    private val bufferWidth = 640
    private val bufferHeight = 480

    @Test
    fun `mapUprightToBuffer for 0 degrees rotation is identity`() {
        val pt = CoordinateMapper.mapUprightToBuffer(
            uprightX = 100f,
            uprightY = 150f,
            bufferWidth = bufferWidth,
            bufferHeight = bufferHeight,
            rotationDegrees = 0
        )
        assertEquals(100, pt.x)
        assertEquals(150, pt.y)
    }

    @Test
    fun `mapUprightToBuffer for 90 degrees rotation maps upright to buffer correctly`() {
        // Rotated 90 deg clockwise: upright width = bufferHeight (480), upright height = bufferWidth (640)
        // Upright top-left (0, 0) corresponds to bottom-left of raw buffer (x=0, y=479)
        val pTopLeft = CoordinateMapper.mapUprightToBuffer(
            uprightX = 0f,
            uprightY = 0f,
            bufferWidth = bufferWidth,
            bufferHeight = bufferHeight,
            rotationDegrees = 90
        )
        assertEquals(0, pTopLeft.x)
        assertEquals(479, pTopLeft.y)

        // Upright top-right (479, 0) corresponds to top-left of raw buffer (x=0, y=0)
        val pTopRight = CoordinateMapper.mapUprightToBuffer(
            uprightX = 479f,
            uprightY = 0f,
            bufferWidth = bufferWidth,
            bufferHeight = bufferHeight,
            rotationDegrees = 90
        )
        assertEquals(0, pTopRight.x)
        assertEquals(0, pTopRight.y)

        // Upright bottom-right (479, 639) corresponds to top-right of raw buffer (x=639, y=0)
        val pBottomRight = CoordinateMapper.mapUprightToBuffer(
            uprightX = 479f,
            uprightY = 639f,
            bufferWidth = bufferWidth,
            bufferHeight = bufferHeight,
            rotationDegrees = 90
        )
        assertEquals(639, pBottomRight.x)
        assertEquals(0, pBottomRight.y)
    }

    @Test
    fun `mapUprightToBuffer for 180 degrees rotation inverts both axes`() {
        val pt = CoordinateMapper.mapUprightToBuffer(
            uprightX = 100f,
            uprightY = 150f,
            bufferWidth = bufferWidth,
            bufferHeight = bufferHeight,
            rotationDegrees = 180
        )
        assertEquals(bufferWidth - 1 - 100, pt.x)
        assertEquals(bufferHeight - 1 - 150, pt.y)
    }

    @Test
    fun `mapUprightToBuffer for 270 degrees rotation maps upright to buffer correctly`() {
        // Rotated 270 deg clockwise (90 deg counter-clockwise): upright width = 480, upright height = 640
        // Upright top-left (0, 0) corresponds to top-right of raw buffer (x=639, y=0)
        val pTopLeft = CoordinateMapper.mapUprightToBuffer(
            uprightX = 0f,
            uprightY = 0f,
            bufferWidth = bufferWidth,
            bufferHeight = bufferHeight,
            rotationDegrees = 270
        )
        assertEquals(639, pTopLeft.x)
        assertEquals(0, pTopLeft.y)

        // Upright bottom-left (0, 639) corresponds to top-left of raw buffer (x=0, y=0)
        val pBottomLeft = CoordinateMapper.mapUprightToBuffer(
            uprightX = 0f,
            uprightY = 639f,
            bufferWidth = bufferWidth,
            bufferHeight = bufferHeight,
            rotationDegrees = 270
        )
        assertEquals(0, pBottomLeft.x)
        assertEquals(0, pBottomLeft.y)
    }

    @Test
    fun `mapUprightToBuffer clamps out of bounds values`() {
        val pt = CoordinateMapper.mapUprightToBuffer(
            uprightX = -50f,
            uprightY = 9999f,
            bufferWidth = bufferWidth,
            bufferHeight = bufferHeight,
            rotationDegrees = 0
        )
        assertEquals(0, pt.x)
        assertEquals(bufferHeight - 1, pt.y)
    }

    @Test
    fun `getUprightDimensions returns swapped dimensions for 90 and 270 degrees`() {
        val dims90 = CoordinateMapper.getUprightDimensions(640, 480, 90)
        assertEquals(480, dims90.first)
        assertEquals(640, dims90.second)

        val dims270 = CoordinateMapper.getUprightDimensions(640, 480, 270)
        assertEquals(480, dims270.first)
        assertEquals(640, dims270.second)

        val dims0 = CoordinateMapper.getUprightDimensions(640, 480, 0)
        assertEquals(640, dims0.first)
        assertEquals(480, dims0.second)
    }

    @Test
    fun `toNormalizedUprightRect produces normalized values`() {
        val normalized = CoordinateMapper.toNormalizedUprightRect(
            left = 100,
            top = 200,
            right = 300,
            bottom = 400,
            uprightWidth = 1000,
            uprightHeight = 1000
        )

        assertEquals(0.1f, normalized.left, 0.001f)
        assertEquals(0.2f, normalized.top, 0.001f)
        assertEquals(0.3f, normalized.right, 0.001f)
        assertEquals(0.4f, normalized.bottom, 0.001f)
        assertEquals(0.2f, normalized.width, 0.001f)
        assertEquals(0.2f, normalized.height, 0.001f)
    }
}

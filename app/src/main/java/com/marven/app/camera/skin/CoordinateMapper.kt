package com.marven.app.camera.skin

import android.graphics.PointF
import android.graphics.Rect
import android.graphics.RectF
import kotlin.math.roundToInt

/**
 * Maps coordinates between ML Kit upright image space and raw YUV image buffer coordinates.
 * Supports all 4 sensor rotations (0°, 90°, 180°, 270°).
 */
object CoordinateMapper {

    data class BufferPoint(val x: Int, val y: Int)

    /**
     * Maps an upright point (e.g. ML Kit landmark) back to raw buffer (x, y) coordinates.
     */
    fun mapUprightToBuffer(
        uprightX: Float,
        uprightY: Float,
        bufferWidth: Int,
        bufferHeight: Int,
        rotationDegrees: Int
    ): BufferPoint {
        val (bx, by) = when (rotationDegrees) {
            90 -> {
                val x = uprightY.roundToInt()
                val y = (bufferHeight - 1 - uprightX).roundToInt()
                x to y
            }
            180 -> {
                val x = (bufferWidth - 1 - uprightX).roundToInt()
                val y = (bufferHeight - 1 - uprightY).roundToInt()
                x to y
            }
            270 -> {
                val x = (bufferWidth - 1 - uprightY).roundToInt()
                val y = uprightX.roundToInt()
                x to y
            }
            0 -> {
                val x = uprightX.roundToInt()
                val y = uprightY.roundToInt()
                x to y
            }
            else -> {
                val x = uprightX.roundToInt()
                val y = uprightY.roundToInt()
                x to y
            }
        }

        return BufferPoint(
            x = bx.coerceIn(0, bufferWidth - 1),
            y = by.coerceIn(0, bufferHeight - 1)
        )
    }

    /**
     * Maps an upright bounding rect back to a bounding rect in buffer coordinates.
     */
    fun mapUprightRectToBuffer(
        uprightRect: Rect,
        bufferWidth: Int,
        bufferHeight: Int,
        rotationDegrees: Int
    ): Rect {
        val p1 = mapUprightToBuffer(uprightRect.left.toFloat(), uprightRect.top.toFloat(), bufferWidth, bufferHeight, rotationDegrees)
        val p2 = mapUprightToBuffer(uprightRect.right.toFloat(), uprightRect.top.toFloat(), bufferWidth, bufferHeight, rotationDegrees)
        val p3 = mapUprightToBuffer(uprightRect.right.toFloat(), uprightRect.bottom.toFloat(), bufferWidth, bufferHeight, rotationDegrees)
        val p4 = mapUprightToBuffer(uprightRect.left.toFloat(), uprightRect.bottom.toFloat(), bufferWidth, bufferHeight, rotationDegrees)

        val minX = minOf(p1.x, p2.x, p3.x, p4.x)
        val maxX = maxOf(p1.x, p2.x, p3.x, p4.x)
        val minY = minOf(p1.y, p2.y, p3.y, p4.y)
        val maxY = maxOf(p1.y, p2.y, p3.y, p4.y)

        return Rect(minX, minY, maxX, maxY)
    }

    /**
     * Returns normalized bounding rect [0..1] in upright coordinate space.
     */
    fun toNormalizedUprightRect(
        left: Int,
        top: Int,
        right: Int,
        bottom: Int,
        uprightWidth: Int,
        uprightHeight: Int
    ): NormalizedRect {
        if (uprightWidth <= 0 || uprightHeight <= 0) return NormalizedRect()
        return NormalizedRect(
            left = left.toFloat() / uprightWidth,
            top = top.toFloat() / uprightHeight,
            right = right.toFloat() / uprightWidth,
            bottom = bottom.toFloat() / uprightHeight
        )
    }

    /**
     * Overload accepting an android.graphics.Rect.
     */
    fun toNormalizedUprightRect(
        uprightRect: Rect,
        uprightWidth: Int,
        uprightHeight: Int
    ): NormalizedRect = toNormalizedUprightRect(
        left = uprightRect.left,
        top = uprightRect.top,
        right = uprightRect.right,
        bottom = uprightRect.bottom,
        uprightWidth = uprightWidth,
        uprightHeight = uprightHeight
    )

    /**
     * Computes the upright dimensions for a given buffer size and rotation.
     */
    fun getUprightDimensions(bufferWidth: Int, bufferHeight: Int, rotationDegrees: Int): Pair<Int, Int> {
        return if (rotationDegrees == 90 || rotationDegrees == 270) {
            Pair(bufferHeight, bufferWidth)
        } else {
            Pair(bufferWidth, bufferHeight)
        }
    }
}

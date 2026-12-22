package com.marven.app.ui.camera.pro

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.unit.dp
import com.marven.app.ui.theme.ProAccentAmber

@Composable
fun LuminanceHistogramView(
    histogram: FloatArray,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .size(width = 110.dp, height = 48.dp)
            .clip(RoundedCornerShape(6.dp))
            .background(Color.Black.copy(alpha = 0.65f))
            .border(1.dp, Color.White.copy(alpha = 0.25f), RoundedCornerShape(6.dp))
    ) {
        Canvas(modifier = Modifier.matchParentSize()) {
            if (histogram.isEmpty()) return@Canvas

            val w = size.width
            val h = size.height
            val numBins = histogram.size
            val binWidth = w / numBins.toFloat()

            val path = Path()
            path.moveTo(0f, h)

            for (i in 0 until numBins) {
                val x = i * binWidth
                val binHeight = (histogram[i] * h).coerceIn(0f, h)
                val y = h - binHeight
                path.lineTo(x, y)
            }

            path.lineTo(w, h)
            path.close()

            // Fill histogram area with translucent amber
            drawPath(
                path = path,
                color = ProAccentAmber.copy(alpha = 0.5f),
                style = Fill
            )

            // Draw grid line at 25%, 50%, 75%
            val lineAlpha = 0.15f
            drawLine(
                Color.White.copy(alpha = lineAlpha),
                Offset(w * 0.25f, 0f),
                Offset(w * 0.25f, h)
            )
            drawLine(
                Color.White.copy(alpha = lineAlpha),
                Offset(w * 0.5f, 0f),
                Offset(w * 0.5f, h)
            )
            drawLine(
                Color.White.copy(alpha = lineAlpha),
                Offset(w * 0.75f, 0f),
                Offset(w * 0.75f, h)
            )
        }
    }
}

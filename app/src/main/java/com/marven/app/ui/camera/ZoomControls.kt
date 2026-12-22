package com.marven.app.ui.camera

import com.marven.app.motion.MarvenAnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.marven.app.ui.theme.ProAccentAmber
import java.util.Locale

@Composable
fun ZoomControls(
    currentZoom: Float,
    availableLenses: List<Float>,
    onZoomSelect: (Float) -> Unit,
    modifier: Modifier = Modifier
) {
    var showContinuousSlider by remember { mutableStateOf(false) }

    val minZoom = availableLenses.minOrNull()?.coerceAtLeast(0.5f) ?: 1.0f
    val maxZoom = ((availableLenses.maxOrNull() ?: 5.0f) * 2.0f).coerceAtLeast(8.0f)

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier
    ) {
        // Continuous Zoom Slider (Expandable)
        MarvenAnimatedVisibility(
            visible = showContinuousSlider
        ) {
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(20.dp))
                    .background(Color.Black.copy(alpha = 0.65f))
                    .padding(horizontal = 14.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = String.format(Locale.US, "%.1fx", currentZoom),
                    color = ProAccentAmber,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.width(38.dp)
                )

                Slider(
                    value = currentZoom.coerceIn(minZoom, maxZoom),
                    onValueChange = { onZoomSelect(it) },
                    valueRange = minZoom..maxZoom,
                    modifier = Modifier.width(160.dp),
                    colors = SliderDefaults.colors(
                        thumbColor = ProAccentAmber,
                        activeTrackColor = ProAccentAmber,
                        inactiveTrackColor = Color.White.copy(alpha = 0.3f)
                    )
                )

                IconButton(
                    onClick = { showContinuousSlider = false },
                    modifier = Modifier.size(24.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = "Close Zoom Slider",
                        tint = Color.White.copy(alpha = 0.7f),
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }

        if (showContinuousSlider) {
            Spacer(Modifier.height(8.dp))
        }

        // Discrete Lens Presets Row
        Row(
            modifier = Modifier
                .clip(CircleShape)
                .background(Color.Black.copy(alpha = 0.45f))
                .padding(horizontal = 8.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            availableLenses.forEach { lensRatio ->
                val isSelected = kotlin.math.abs(currentZoom - lensRatio) < 0.15f
                val text = if (lensRatio == lensRatio.toInt().toFloat()) {
                    "${lensRatio.toInt()}x"
                } else {
                    String.format(Locale.US, "%.1fx", lensRatio)
                }

                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(if (isSelected) Color.White.copy(alpha = 0.25f) else Color.Transparent)
                        .clickable { onZoomSelect(lensRatio) }
                ) {
                    Text(
                        text = text,
                        color = if (isSelected) ProAccentAmber else Color.White,
                        fontSize = 12.sp,
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal
                    )
                }
            }

            // Quick Slider Toggle Button
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(if (showContinuousSlider) ProAccentAmber.copy(alpha = 0.3f) else Color.Transparent)
                    .clickable { showContinuousSlider = !showContinuousSlider }
            ) {
                Icon(
                    imageVector = Icons.Default.Tune,
                    contentDescription = "Fine Zoom Slider",
                    tint = if (showContinuousSlider) ProAccentAmber else Color.White.copy(alpha = 0.75f),
                    modifier = Modifier.size(16.dp)
                )
            }
        }
    }
}
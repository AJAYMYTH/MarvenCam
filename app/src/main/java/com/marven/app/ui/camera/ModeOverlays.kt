package com.marven.app.ui.camera

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bedtime
import androidx.compose.material.icons.filled.DocumentScanner
import androidx.compose.material.icons.filled.Portrait
import androidx.compose.material.icons.filled.Timelapse
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.marven.app.capture.DocumentFilter
import com.marven.app.capture.TimeLapseInterval
import com.marven.app.capture.TimeLapseSessionState
import com.marven.app.ui.theme.ProAccentAmber

import androidx.compose.foundation.clickable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.marven.app.editor.PortraitAperture

@Composable
fun PortraitModeOverlay(
    isBokehHardwareSupported: Boolean,
    currentAperture: PortraitAperture = PortraitAperture.F2_0,
    onApertureSelect: (PortraitAperture) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val haptic = LocalHapticFeedback.current
    var showAperturePicker by remember { mutableStateOf(false) }

    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(16.dp))
                .background(Color.Black.copy(alpha = 0.7f))
                .border(1.dp, Color.White.copy(alpha = 0.2f), RoundedCornerShape(16.dp))
                .clickable {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    showAperturePicker = !showAperturePicker
                }
                .padding(horizontal = 14.dp, vertical = 7.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Portrait,
                    contentDescription = null,
                    tint = ProAccentAmber,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = "PORTRAIT • ${currentAperture.label} BOKEH",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White
                )
            }
        }

        if (showAperturePicker) {
            Spacer(Modifier.height(8.dp))
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier
                    .clip(RoundedCornerShape(16.dp))
                    .background(Color.Black.copy(alpha = 0.75f))
                    .border(1.dp, Color.White.copy(alpha = 0.15f), RoundedCornerShape(16.dp))
                    .padding(horizontal = 10.dp, vertical = 6.dp)
            ) {
                PortraitAperture.entries.forEach { ap ->
                    val isSelected = ap == currentAperture
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(12.dp))
                            .background(if (isSelected) ProAccentAmber else Color.Transparent)
                            .clickable {
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                onApertureSelect(ap)
                                showAperturePicker = false
                            }
                            .padding(horizontal = 10.dp, vertical = 4.dp)
                    ) {
                        Text(
                            text = ap.label,
                            fontSize = 11.sp,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                            color = if (isSelected) Color.Black else Color.White
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun NightModeOverlay(
    isNightHardwareSupported: Boolean,
    isCapturing: Boolean = false,
    countdownSeconds: Int = 0,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .background(Color.Black.copy(alpha = 0.7f))
            .border(1.dp, if (isCapturing) Color(0xFFFFD54F) else Color.White.copy(alpha = 0.2f), RoundedCornerShape(16.dp))
            .padding(horizontal = 14.dp, vertical = 7.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = Icons.Default.Bedtime,
                contentDescription = null,
                tint = Color(0xFFFFD54F),
                modifier = Modifier.size(16.dp)
            )
            Text(
                text = if (isCapturing && countdownSeconds > 0) {
                    "HOLD STEADY • ${countdownSeconds}s"
                } else if (isCapturing) {
                    "PROCESSING NIGHT SHOT..."
                } else if (isNightHardwareSupported) {
                    "NIGHT SIGHT ACTIVE"
                } else {
                    "LOW LIGHT ENHANCED"
                },
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                color = if (isCapturing) Color(0xFFFFD54F) else Color.White
            )
        }
    }
}

@Composable
fun TimeLapseOverlay(
    sessionState: TimeLapseSessionState,
    onIntervalSelected: (TimeLapseInterval) -> Unit,
    modifier: Modifier = Modifier
) {
    val haptic = LocalHapticFeedback.current

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp))
            .background(Color.Black.copy(alpha = 0.85f))
            .padding(horizontal = 16.dp, vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Status Row
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Icon(
                    imageVector = Icons.Default.Timelapse,
                    contentDescription = null,
                    tint = ProAccentAmber,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = "${sessionState.selectedInterval.speedMultiplier}x Speed (${sessionState.selectedInterval.seconds}s cadence)",
                    color = ProAccentAmber,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold
                )
            }

            if (sessionState.isRecording) {
                Text(
                    text = "${sessionState.capturedFrames} frames • ${sessionState.resultantVideoSeconds}s video",
                    color = Color.White,
                    fontSize = 12.sp
                )
            }
        }

        Spacer(Modifier.height(8.dp))

        // Interval selection chips
        if (!sessionState.isRecording) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                TimeLapseInterval.entries.forEach { interval ->
                    FilterChip(
                        selected = sessionState.selectedInterval == interval,
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            onIntervalSelected(interval)
                        },
                        label = { Text(interval.label, fontSize = 11.sp) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = ProAccentAmber,
                            selectedLabelColor = Color.Black
                        )
                    )
                }
            }
        }
    }
}

@Composable
fun DocumentScannerGuide(
    currentFilter: DocumentFilter,
    onFilterSelect: (DocumentFilter) -> Unit,
    modifier: Modifier = Modifier
) {
    val haptic = LocalHapticFeedback.current

    Box(modifier = modifier.fillMaxSize()) {
        // Framing Guide Rectangle with Corner Reticles
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 32.dp, vertical = 100.dp)
        ) {
            val w = size.width
            val h = size.height
            val strokeWidth = 3.dp.toPx()
            val reticleLength = 36.dp.toPx()
            val reticleColor = ProAccentAmber

            // Top-Left
            drawLine(reticleColor, Offset(0f, 0f), Offset(reticleLength, 0f), strokeWidth, StrokeCap.Round)
            drawLine(reticleColor, Offset(0f, 0f), Offset(0f, reticleLength), strokeWidth, StrokeCap.Round)

            // Top-Right
            drawLine(reticleColor, Offset(w, 0f), Offset(w - reticleLength, 0f), strokeWidth, StrokeCap.Round)
            drawLine(reticleColor, Offset(w, 0f), Offset(w, reticleLength), strokeWidth, StrokeCap.Round)

            // Bottom-Left
            drawLine(reticleColor, Offset(0f, h), Offset(reticleLength, h), strokeWidth, StrokeCap.Round)
            drawLine(reticleColor, Offset(0f, h), Offset(0f, h - reticleLength), strokeWidth, StrokeCap.Round)

            // Bottom-Right
            drawLine(reticleColor, Offset(w, h), Offset(w - reticleLength, h), strokeWidth, StrokeCap.Round)
            drawLine(reticleColor, Offset(w, h), Offset(w, h - reticleLength), strokeWidth, StrokeCap.Round)
        }

        // Top Document Badge
        Box(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = 70.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(Color.Black.copy(alpha = 0.65f))
                .padding(horizontal = 14.dp, vertical = 6.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.DocumentScanner,
                    contentDescription = null,
                    tint = ProAccentAmber,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = "ALIGN DOCUMENT IN FRAME",
                    color = Color.White,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

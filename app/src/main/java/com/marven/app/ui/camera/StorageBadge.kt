package com.marven.app.ui.camera

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.SdCardAlert
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.marven.app.camera.CameraMode
import com.marven.app.motion.LocalMotionPreference
import com.marven.app.motion.mythAnimatedVisibility
import com.marven.app.storage.StorageStatus
import com.marven.app.ui.theme.ProAccentAmber
import com.marven.app.ui.theme.RecordingRed

@Composable
fun StorageBadge(
    storageStatus: StorageStatus,
    currentMode: CameraMode,
    onClick: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val isVideo = currentMode is CameraMode.Video ||
            currentMode is CameraMode.SlowMotion ||
            currentMode is CameraMode.TimeLapse

    val isLow = storageStatus.isLowStorage
    val bgColor by animateColorAsState(
        targetValue = if (isLow) RecordingRed.copy(alpha = 0.85f) else Color.Black.copy(alpha = 0.45f),
        label = "storageBg"
    )

    val labelText = if (isLow) {
        "Low Storage: ${storageStatus.availableFormatted}"
    } else if (isVideo) {
        "${storageStatus.remainingVideoMinutes}m video"
    } else {
        "${storageStatus.remainingPhotos} photos"
    }

    mythAnimatedVisibility(
        visible = true,
        modifier = modifier
    ) {
        Row(
            modifier = Modifier
                .clip(RoundedCornerShape(16.dp))
                .background(bgColor)
                .clickable(onClick = onClick)
                .padding(horizontal = 10.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(
                imageVector = if (isLow) Icons.Default.SdCardAlert else Icons.Default.Storage,
                contentDescription = "Storage Status",
                tint = if (isLow) Color.White else ProAccentAmber,
                modifier = Modifier.size(14.dp)
            )
            Text(
                text = labelText,
                color = Color.White,
                fontSize = 11.sp,
                fontWeight = if (isLow) FontWeight.Bold else FontWeight.Medium
            )
        }
    }
}

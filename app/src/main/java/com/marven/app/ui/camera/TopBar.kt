package com.marven.app.ui.camera

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Animation
import androidx.compose.material.icons.filled.AspectRatio
import androidx.compose.material.icons.filled.FlashAuto
import androidx.compose.material.icons.filled.FlashOff
import androidx.compose.material.icons.filled.FlashOn
import androidx.compose.material.icons.filled.HdrOn
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.TextButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.marven.app.camera.FlashMode
import com.marven.app.motion.MotionPreference
import com.marven.app.settings.AspectRatioOption
import com.marven.app.settings.TimerOption
import com.marven.app.ui.theme.ProAccentAmber

@Composable
@OptIn(ExperimentalFoundationApi::class)
fun TopBar(
    flashMode: FlashMode,
    aspectRatio: AspectRatioOption,
    timerOption: TimerOption = TimerOption.OFF,
    hdrEnabled: Boolean,
    isHdrSupported: Boolean = true,
    isMicListening: Boolean,
    motionPreference: MotionPreference,
    onFlashClick: () -> Unit,
    onAspectRatioClick: () -> Unit,
    onTimerClick: () -> Unit = {},
    onHdrClick: () -> Unit,
    onMotionClick: () -> Unit,
    onSetMotion: (MotionPreference) -> Unit,
    onQuickSettingsClick: () -> Unit,
    onSettingsClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    var showMotionPicker by remember { mutableStateOf(false) }
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Flash toggle
        IconButton(
            onClick = onFlashClick,
            modifier = Modifier
                .size(42.dp)
                .clip(CircleShape)
                .background(Color.Black.copy(alpha = 0.4f))
        ) {
            val icon = when (flashMode) {
                FlashMode.ON -> Icons.Default.FlashOn
                FlashMode.OFF -> Icons.Default.FlashOff
                FlashMode.AUTO -> Icons.Default.FlashAuto
            }
            Icon(
                imageVector = icon,
                contentDescription = "Flash: ${flashMode.name}",
                tint = if (flashMode == FlashMode.ON) ProAccentAmber else Color.White
            )
        }

        if (isHdrSupported) {
            IconButton(
                onClick = onHdrClick,
                modifier = Modifier.size(42.dp).clip(CircleShape).background(Color.Black.copy(alpha = 0.4f))
            ) {
                Icon(Icons.Default.HdrOn, contentDescription = "HDR: ${if (hdrEnabled) "Auto" else "Off"}", tint = if (hdrEnabled) ProAccentAmber else Color.White)
            }
        }

        // Aspect Ratio quick switcher (4:3 / 16:9 / 1:1)
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .height(38.dp)
                .clip(RoundedCornerShape(19.dp))
                .background(Color.Black.copy(alpha = 0.4f))
                .clickable(onClick = onAspectRatioClick)
                .padding(horizontal = 12.dp)
        ) {
            Text(
                text = aspectRatio.label,
                color = Color.White,
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold
            )
        }

        // Timer quick switcher (Off / 3s / 5s / 10s)
        IconButton(
            onClick = onTimerClick,
            modifier = Modifier
                .size(42.dp)
                .clip(CircleShape)
                .background(Color.Black.copy(alpha = 0.4f))
        ) {
            val isTimerActive = timerOption != TimerOption.OFF
            if (isTimerActive) {
                Text(
                    text = timerOption.label,
                    color = ProAccentAmber,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold
                )
            } else {
                Icon(
                    imageVector = Icons.Default.Timer,
                    contentDescription = "Timer: Off",
                    tint = Color.White
                )
            }
        }

        // Quick settings chevron
        IconButton(
            onClick = onQuickSettingsClick,
            modifier = Modifier
                .size(42.dp)
                .clip(CircleShape)
                .background(Color.Black.copy(alpha = 0.4f))
        ) {
            Icon(
                imageVector = Icons.Default.KeyboardArrowDown,
                contentDescription = "Quick Settings",
                tint = Color.White
            )
        }

        // Motion preference cycle button (Full / Reduced / Off)
        Box(
            modifier = Modifier
                .size(42.dp)
                .clip(CircleShape)
                .background(Color.Black.copy(alpha = 0.4f))
                .combinedClickable(onClick = onMotionClick, onLongClick = { showMotionPicker = true }),
            contentAlignment = Alignment.Center
        ) {
            val tint = when (motionPreference) {
                MotionPreference.FULL -> Color.White
                MotionPreference.REDUCED -> ProAccentAmber
                MotionPreference.OFF -> Color.Gray
            }
            Icon(
                imageVector = Icons.Default.Animation,
                contentDescription = "Motion: ${motionPreference.name}. Long press to choose.",
                tint = tint
            )
        }

        // Settings
        IconButton(
            onClick = onSettingsClick,
            modifier = Modifier
                .size(42.dp)
                .clip(CircleShape)
                .background(Color.Black.copy(alpha = 0.4f))
        ) {
            Icon(
                imageVector = Icons.Default.Settings,
                contentDescription = "Settings",
                tint = Color.White
            )
        }
    }
    if (isMicListening) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.size(42.dp).clip(CircleShape).background(ProAccentAmber)
        ) {
            Icon(Icons.Default.Mic, contentDescription = "Voice commands are listening", tint = Color.Black)
        }
    }
    if (showMotionPicker) {
        AlertDialog(
            onDismissRequest = { showMotionPicker = false },
            title = { Text("Motion & animations") },
            text = {
                Column {
                    MotionPreference.entries.forEach { preference ->
                        TextButton(onClick = { onSetMotion(preference); showMotionPicker = false }) {
                            Text(if (preference == motionPreference) "✓ ${preference.name.lowercase().replaceFirstChar { it.uppercase() }}" else preference.name.lowercase().replaceFirstChar { it.uppercase() })
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showMotionPicker = false }) { Text("Done") } }
        )
    }
}

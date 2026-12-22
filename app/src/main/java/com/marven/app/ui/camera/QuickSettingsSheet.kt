package com.marven.app.ui.camera

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.marven.app.camera.FlashMode
import com.marven.app.motion.MotionPreference
import com.marven.app.settings.CameraSettings

private data class QuickControl(val title: String, val value: String, val onClick: () -> Unit)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun QuickSettingsSheet(
    settings: CameraSettings,
    flashMode: FlashMode,
    motionPreference: MotionPreference,
    isHdrSupported: Boolean = true,
    onToggleHdr: () -> Unit,
    onCycleFlash: () -> Unit,
    onCycleTimer: () -> Unit,
    onToggleRaw: () -> Unit,
    onCycleVideoResolution: () -> Unit,
    onCycleFps: () -> Unit,
    onToggleStabilization: () -> Unit,
    onToggleGrid: () -> Unit,
    onToggleLevel: () -> Unit,
    onToggleWatermark: () -> Unit,
    onCycleMotion: () -> Unit,
    onDismiss: () -> Unit
) {
    val controls = buildList {
        if (isHdrSupported) {
            add(QuickControl("HDR", if (settings.hdrAuto) "Auto" else "Off", onToggleHdr))
        }
        add(QuickControl("Flash", flashMode.name, onCycleFlash))
        add(QuickControl("Timer", settings.timerOption.label, onCycleTimer))
        add(QuickControl("RAW", "JPEG", onToggleRaw))
        add(QuickControl("4K", settings.videoResolution.label, onCycleVideoResolution))
        add(QuickControl("FPS", "${settings.videoFps} fps", onCycleFps))
        add(QuickControl("Stabilize", if (settings.stabilizationEnabled) "On" else "Off", onToggleStabilization))
        add(QuickControl("Grid", if (settings.gridEnabled) "On" else "Off", onToggleGrid))
        add(QuickControl("Level", if (settings.levelEnabled) "On" else "Off", onToggleLevel))
        add(QuickControl("Watermark", if (settings.watermarkEnabled) "On" else "Off", onToggleWatermark))
        add(QuickControl("Motion", motionPreference.name.lowercase().replaceFirstChar { it.uppercase() }, onCycleMotion))
    }
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(),
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh
    ) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 12.dp)) {
            Text("Quick controls", style = MaterialTheme.typography.titleLarge)
            Text("Capture settings", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            LazyVerticalGrid(
                columns = GridCells.Fixed(4),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.padding(vertical = 20.dp)
            ) {
                items(controls, key = { it.title }) { control -> QuickControlTile(control) }
            }
        }
    }
}

@Composable
private fun QuickControlTile(control: QuickControl) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerHighest,
        shape = MaterialTheme.shapes.medium,
        modifier = Modifier.semantics { role = Role.Button }.clickable(onClick = control.onClick)
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(vertical = 14.dp, horizontal = 4.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(control.title, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
            Text(control.value, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
        }
    }
}

package com.marven.app.ui.camera

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.marven.app.camera.CameraMode
import com.marven.app.camera.ModeAvailability

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MoreModesSheet(
    modes: List<ModeAvailability>,
    onSelect: (CameraMode) -> Unit,
    onDismiss: () -> Unit
) {
    val secondary = modes.filter { it.isHardwareSupported && it.mode !in setOf(CameraMode.Photo, CameraMode.Portrait, CameraMode.Video, CameraMode.Pro) }
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState()) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 12.dp)) {
            Text("More modes", style = MaterialTheme.typography.titleLarge)
            LazyVerticalGrid(columns = GridCells.Fixed(2), modifier = Modifier.padding(top = 16.dp)) {
                items(secondary, key = { it.mode.title }) { availability ->
                    Text(
                        text = availability.mode.title,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier.fillMaxWidth().clickable { onSelect(availability.mode) }.padding(16.dp)
                    )
                }
            }
        }
    }
}

package com.marven.app.ui.camera

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.marven.app.camera.CameraMode
import com.marven.app.camera.ModeAvailability
import com.marven.app.motion.LocalMotionPreference
import com.marven.app.motion.MotionPreference
import com.marven.app.ui.theme.ProAccentAmber

@Composable
fun ModeCarousel(
    modes: List<ModeAvailability>,
    selectedMode: CameraMode,
    onModeSelect: (CameraMode) -> Unit,
    onMoreClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val listState = rememberLazyListState()
    val primaryModes = setOf(CameraMode.Photo, CameraMode.Portrait, CameraMode.Video, CameraMode.Pro)
    val supportedModes = modes.filter { it.isHardwareSupported && it.mode in primaryModes }
    val motion = LocalMotionPreference.current

    LaunchedEffect(selectedMode, motion) {
        val index = supportedModes.indexOfFirst { it.mode == selectedMode }
        if (index >= 0) {
            when (motion) {
                MotionPreference.OFF -> listState.scrollToItem(index)
                else -> listState.animateScrollToItem(index)
            }
        }
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 12.dp),
        contentAlignment = Alignment.Center
    ) {
        LazyRow(
            state = listState,
            contentPadding = PaddingValues(horizontal = 140.dp),
            horizontalArrangement = Arrangement.spacedBy(20.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            items(supportedModes) { item ->
                val isSelected = item.mode == selectedMode
                Text(
                    text = item.mode.title,
                    fontSize = if (isSelected) 14.sp else 13.sp,
                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                    color = if (isSelected) ProAccentAmber else Color.White.copy(alpha = 0.6f),
                    modifier = Modifier
                        .clickable { onModeSelect(item.mode) }
                        .padding(horizontal = 4.dp, vertical = 6.dp)
                )
            }
            item(key = "more-modes") {
                val isSecondarySelected = selectedMode !in primaryModes
                Text(
                    text = "More",
                    fontSize = if (isSecondarySelected) 14.sp else 13.sp,
                    fontWeight = if (isSecondarySelected) FontWeight.Bold else FontWeight.Medium,
                    color = if (isSecondarySelected) ProAccentAmber else Color.White.copy(alpha = 0.6f),
                    modifier = Modifier.clickable(onClick = onMoreClick).padding(horizontal = 4.dp, vertical = 6.dp)
                )
            }
        }
    }
}

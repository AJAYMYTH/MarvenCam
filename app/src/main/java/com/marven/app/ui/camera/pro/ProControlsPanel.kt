package com.marven.app.ui.camera.pro

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.marven.app.camera.pro.ProCameraState
import com.marven.app.camera.pro.WhiteBalanceMode
import com.marven.app.ui.theme.ProAccentAmber

enum class ProControlTab {
    ISO,
    SHUTTER,
    FOCUS,
    WHITE_BALANCE
}

@Composable
fun ProControlsPanel(
    state: ProCameraState,
    onSetIso: (Int) -> Unit,
    onSetIsoAuto: () -> Unit,
    onSetShutter: (Long) -> Unit,
    onSetShutterAuto: () -> Unit,
    onSetFocus: (Float) -> Unit,
    onSetFocusAuto: () -> Unit,
    onSetWhiteBalance: (WhiteBalanceMode) -> Unit,
    onToggleHistogram: () -> Unit,
    onToggleFocusPeaking: () -> Unit,
    onToggleZebra: () -> Unit,
    onToggleRaw: () -> Unit,
    onResetAll: () -> Unit,
    modifier: Modifier = Modifier
) {
    val haptic = LocalHapticFeedback.current
    var activeTab by remember { mutableStateOf<ProControlTab?>(ProControlTab.ISO) }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp))
            .background(Color.Black.copy(alpha = 0.85f))
            .padding(horizontal = 16.dp, vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // 1. Overlay Badges Row (HIST, PEAK, ZEBRA, RAW, RESET)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ProBadgeToggle(
                    label = "HIST",
                    isActive = state.overlays.histogramEnabled,
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        onToggleHistogram()
                    }
                )
                ProBadgeToggle(
                    label = "PEAK",
                    isActive = state.overlays.focusPeakingEnabled,
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        onToggleFocusPeaking()
                    }
                )
                ProBadgeToggle(
                    label = "ZEBRA",
                    isActive = state.overlays.zebraEnabled,
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        onToggleZebra()
                    }
                )
                if (state.isRawSupported) {
                    ProBadgeToggle(
                        label = "RAW",
                        isActive = state.isRawEnabled,
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            onToggleRaw()
                        }
                    )
                }
            }

            IconButton(
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    onResetAll()
                },
                modifier = Modifier.size(32.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Refresh,
                    contentDescription = "Reset to Auto",
                    tint = Color.LightGray,
                    modifier = Modifier.size(18.dp)
                )
            }
        }

        Spacer(Modifier.height(10.dp))

        // 2. Active Slider / Value Adjustment Row
        when (activeTab) {
            ProControlTab.ISO -> {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    FilterChip(
                        selected = state.iso.isAuto,
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            onSetIsoAuto()
                        },
                        label = { Text("AUTO", fontSize = 11.sp) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = ProAccentAmber,
                            selectedLabelColor = Color.Black
                        )
                    )
                    Spacer(Modifier.width(12.dp))
                    Text(
                        text = if (state.iso.isAuto) "ISO Auto" else "ISO ${state.iso.currentIso}",
                        color = if (state.iso.isAuto) Color.White else ProAccentAmber,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.width(72.dp)
                    )
                    Slider(
                        value = state.iso.currentIso.toFloat(),
                        onValueChange = { onSetIso(it.toInt()) },
                        valueRange = state.iso.range.first.toFloat()..state.iso.range.last.toFloat(),
                        modifier = Modifier.weight(1f),
                        colors = SliderDefaults.colors(
                            thumbColor = ProAccentAmber,
                            activeTrackColor = ProAccentAmber
                        )
                    )
                }
            }
            ProControlTab.SHUTTER -> {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    FilterChip(
                        selected = state.shutterSpeed.isAuto,
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            onSetShutterAuto()
                        },
                        label = { Text("AUTO", fontSize = 11.sp) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = ProAccentAmber,
                            selectedLabelColor = Color.Black
                        )
                    )
                    Spacer(Modifier.width(12.dp))
                    Text(
                        text = state.shutterSpeed.displayString,
                        color = if (state.shutterSpeed.isAuto) Color.White else ProAccentAmber,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.width(72.dp)
                    )
                    Slider(
                        value = state.shutterSpeed.currentExposureNs.toFloat(),
                        onValueChange = { onSetShutter(it.toLong()) },
                        valueRange = state.shutterSpeed.range.first.toFloat()..state.shutterSpeed.range.last.toFloat(),
                        modifier = Modifier.weight(1f),
                        colors = SliderDefaults.colors(
                            thumbColor = ProAccentAmber,
                            activeTrackColor = ProAccentAmber
                        )
                    )
                }
            }
            ProControlTab.FOCUS -> {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    FilterChip(
                        selected = state.manualFocus.isAuto,
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            onSetFocusAuto()
                        },
                        label = { Text("AF", fontSize = 11.sp) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = ProAccentAmber,
                            selectedLabelColor = Color.Black
                        )
                    )
                    Spacer(Modifier.width(4.dp))
                    FilterChip(
                        selected = !state.manualFocus.isAuto && state.manualFocus.focusDistance <= 0.05f,
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            onSetFocus(0.0f)
                        },
                        label = { Text("∞", fontSize = 11.sp) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = ProAccentAmber,
                            selectedLabelColor = Color.Black
                        )
                    )
                    Spacer(Modifier.width(4.dp))
                    FilterChip(
                        selected = !state.manualFocus.isAuto && state.manualFocus.focusDistance >= (state.manualFocus.maxFocusDistance.coerceAtLeast(1.0f) - 0.2f),
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            onSetFocus(state.manualFocus.maxFocusDistance.coerceAtLeast(1.0f))
                        },
                        label = { Text("Macro", fontSize = 11.sp) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = ProAccentAmber,
                            selectedLabelColor = Color.Black
                        )
                    )
                    Spacer(Modifier.width(6.dp))
                    val distanceText = if (state.manualFocus.isAuto) {
                        "Auto"
                    } else if (state.manualFocus.focusDistance <= 0.05f) {
                        "∞ Inf"
                    } else {
                        val meters = 1.0f / state.manualFocus.focusDistance
                        if (meters < 1.0f) "${(meters * 100).toInt()}cm" else String.format(java.util.Locale.US, "%.1fm", meters)
                    }
                    Text(
                        text = distanceText,
                        color = if (state.manualFocus.isAuto) Color.White else ProAccentAmber,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.width(54.dp)
                    )
                    Slider(
                        value = state.manualFocus.focusDistance,
                        onValueChange = { onSetFocus(it) },
                        valueRange = 0.0f..state.manualFocus.maxFocusDistance.coerceAtLeast(1.0f),
                        modifier = Modifier.weight(1f),
                        colors = SliderDefaults.colors(
                            thumbColor = ProAccentAmber,
                            activeTrackColor = ProAccentAmber
                        )
                    )
                }
            }
            ProControlTab.WHITE_BALANCE -> {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    WhiteBalanceMode.entries.forEach { wb ->
                        FilterChip(
                            selected = state.whiteBalance == wb,
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                onSetWhiteBalance(wb)
                            },
                            label = { Text(wb.label, fontSize = 11.sp) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = ProAccentAmber,
                                selectedLabelColor = Color.Black
                            )
                        )
                    }
                }
            }
            null -> {}
        }

        Spacer(Modifier.height(10.dp))

        // 3. Bottom Parameter Selector Chips (ISO | S | FOCUS | WB)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            ProTabButton(
                title = "ISO",
                subtitle = if (state.iso.isAuto) "AUTO" else "${state.iso.currentIso}",
                isSelected = activeTab == ProControlTab.ISO,
                onClick = { activeTab = if (activeTab == ProControlTab.ISO) null else ProControlTab.ISO }
            )
            ProTabButton(
                title = "S",
                subtitle = state.shutterSpeed.displayString,
                isSelected = activeTab == ProControlTab.SHUTTER,
                onClick = { activeTab = if (activeTab == ProControlTab.SHUTTER) null else ProControlTab.SHUTTER }
            )
            ProTabButton(
                title = "FOCUS",
                subtitle = if (state.manualFocus.isAuto) "AF" else "MF",
                isSelected = activeTab == ProControlTab.FOCUS,
                onClick = { activeTab = if (activeTab == ProControlTab.FOCUS) null else ProControlTab.FOCUS }
            )
            ProTabButton(
                title = "WB",
                subtitle = state.whiteBalance.name.take(4),
                isSelected = activeTab == ProControlTab.WHITE_BALANCE,
                onClick = { activeTab = if (activeTab == ProControlTab.WHITE_BALANCE) null else ProControlTab.WHITE_BALANCE }
            )
        }
    }
}

@Composable
private fun ProBadgeToggle(
    label: String,
    isActive: Boolean,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(4.dp))
            .background(if (isActive) ProAccentAmber else Color.DarkGray.copy(alpha = 0.5f))
            .border(1.dp, if (isActive) ProAccentAmber else Color.Gray, RoundedCornerShape(4.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 4.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold,
            color = if (isActive) Color.Black else Color.White
        )
    }
}

@Composable
private fun ProTabButton(
    title: String,
    subtitle: String,
    isSelected: Boolean,
    onClick: () -> Unit
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 6.dp)
    ) {
        Text(
            text = title,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            color = if (isSelected) ProAccentAmber else Color.White
        )
        Text(
            text = subtitle,
            fontSize = 10.sp,
            color = if (isSelected) ProAccentAmber else Color.Gray
        )
    }
}

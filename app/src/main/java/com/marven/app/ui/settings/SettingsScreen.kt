package com.marven.app.ui.settings

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Accessibility
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.NewReleases
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.QueryStats
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp

import androidx.compose.material.icons.filled.Science
import androidx.compose.material.icons.filled.Style

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    onNavigateToCameraSettings: () -> Unit,
    onNavigateToPhotoSettings: () -> Unit,
    onNavigateToVideoSettings: () -> Unit,
    onNavigateToProfiles: () -> Unit = {},
    onNavigateToAiSettings: () -> Unit,
    onNavigateToStorageSettings: () -> Unit,
    onNavigateToPrivacySettings: () -> Unit,
    onNavigateToAccessibility: () -> Unit,
    onNavigateToDiagnostics: () -> Unit,
    onNavigateToBenchmark: () -> Unit = {},
    onNavigateToLabs: () -> Unit = {},
    onNavigateToWhatsNew: () -> Unit,
    onNavigateToAbout: () -> Unit,
    onBack: () -> Unit
) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Settings") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface,
                    titleContentColor = MaterialTheme.colorScheme.onSurface
                )
            )
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            item {
                SettingsCategoryItem(
                    icon = Icons.Default.CameraAlt,
                    title = "Camera Controls",
                    subtitle = "Quality presets, front camera flip, shutter sound",
                    onClick = onNavigateToCameraSettings
                )
            }
            item {
                SettingsCategoryItem(
                    icon = Icons.Default.Tune,
                    title = "Photo & Viewfinder Guides",
                    subtitle = "Rule of thirds grid, horizon level, HDR, watermark",
                    onClick = onNavigateToPhotoSettings
                )
            }
            item {
                SettingsCategoryItem(
                    icon = Icons.Default.Videocam,
                    title = "Video Recording",
                    subtitle = "Resolutions, FPS, stabilization, recording cues",
                    onClick = onNavigateToVideoSettings
                )
            }
            item {
                SettingsCategoryItem(
                    icon = Icons.Default.Style,
                    title = "Camera Profiles",
                    subtitle = "Save, edit, load & delete custom capture presets",
                    onClick = onNavigateToProfiles
                )
            }
            item {
                SettingsCategoryItem(
                    icon = Icons.Default.AutoAwesome,
                    title = "AI & Smart Guidance",
                    subtitle = "Scene recognition, horizon snaps, framing hints",
                    onClick = onNavigateToAiSettings
                )
            }
            item {
                SettingsCategoryItem(
                    icon = Icons.Default.PhotoLibrary,
                    title = "Gallery & Storage",
                    subtitle = "System gallery vs private app storage",
                    onClick = onNavigateToStorageSettings
                )
            }
            item {
                SettingsCategoryItem(
                    icon = Icons.Default.Security,
                    title = "Privacy & Permissions",
                    subtitle = "GPS location tag, permissions audit, local processing",
                    onClick = onNavigateToPrivacySettings
                )
            }
            item {
                SettingsCategoryItem(
                    icon = Icons.Default.Accessibility,
                    title = "Accessibility & Motion",
                    subtitle = "Reduce animation, smooth experience for low-end devices",
                    onClick = onNavigateToAccessibility
                )
            }
            item {
                HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))
            }
            item {
                SettingsCategoryItem(
                    icon = Icons.Default.QueryStats,
                    title = "Hardware Diagnostics",
                    subtitle = "Sensor lenses, zoom ranges, extension capabilities",
                    onClick = onNavigateToDiagnostics
                )
            }
            item {
                SettingsCategoryItem(
                    icon = Icons.Default.Speed,
                    title = "Performance & Benchmark",
                    subtitle = "Live governor state, frame latency, memory telemetry",
                    onClick = onNavigateToBenchmark
                )
            }
            item {
                SettingsCategoryItem(
                    icon = Icons.Default.Science,
                    title = "Marven Labs",
                    subtitle = "Experimental sky AI, astrophotography, motion blur",
                    onClick = onNavigateToLabs
                )
            }
            item {
                SettingsCategoryItem(
                    icon = Icons.Default.NewReleases,
                    title = "What's New",
                    subtitle = "Version highlights and feature changelog",
                    onClick = onNavigateToWhatsNew
                )
            }
            item {
                SettingsCategoryItem(
                    icon = Icons.Default.Info,
                    title = "About MarvenCam",
                    subtitle = "Version 1.0.0, architecture and licenses",
                    onClick = onNavigateToAbout
                )
            }
        }
    }
}

@Composable
fun SettingsCategoryItem(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 20.dp, vertical = 16.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary
        )
        Spacer(Modifier.width(20.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
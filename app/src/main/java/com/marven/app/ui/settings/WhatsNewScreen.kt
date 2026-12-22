package com.marven.app.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MotionPhotosOn
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

private data class FeatureHighlight(val icon: ImageVector, val title: String, val description: String)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WhatsNewScreen(
    onBack: () -> Unit
) {
    val highlights = listOf(
        FeatureHighlight(
            icon = Icons.Default.Tune,
            title = "Zero-Stutter Mode Switching",
            description = "Smart UseCase reuse pipeline eliminates viewfinder freezing and black flashes when switching between Photo, Video, and Pro modes."
        ),
        FeatureHighlight(
            icon = Icons.Default.PhotoCamera,
            title = "Pro Viewfinder Overlays",
            description = "Live 64-bin luminance histogram, green focus peaking edge highlights, and zebra stripes warning for overexposed highlights."
        ),
        FeatureHighlight(
            icon = Icons.Default.Mic,
            title = "Voice Speech Camera Commands",
            description = "Hands-free voice shutter backed by Android SpeechRecognizer. Say 'take photo', 'start recording', 'stop recording', or 'switch camera'."
        ),
        FeatureHighlight(
            icon = Icons.Default.AutoAwesome,
            title = "Special Modes: Long Exposure & Panorama",
            description = "Simulated multi-frame light accumulation for silky water and light trails; panoramic multi-panel sweep with horizontal stitching."
        ),
        FeatureHighlight(
            icon = Icons.Default.MotionPhotosOn,
            title = "Universal Motion Preference Levels",
            description = "Select Full, Reduced, or Off animation levels. Instant UI responsiveness tailored for high refresh rates or battery-saver devices."
        )
    )

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("What's New") },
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
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item {
                Text("Version 1.0.0 Highlights", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                Text("Explore the latest architectural upgrades and creative camera tools.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }

            items(highlights) { item ->
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(modifier = Modifier.padding(16.dp), verticalAlignment = Alignment.Top) {
                        Icon(item.icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(end = 16.dp, top = 2.dp))
                        Column {
                            Text(item.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                            Spacer(Modifier.height(4.dp))
                            Text(item.description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        }
    }
}

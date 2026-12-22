package com.marven.app.editor

import android.net.Uri
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.RotateRight
import androidx.compose.material.icons.filled.Crop
import androidx.compose.material.icons.filled.Filter
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PhotoEditorScreen(
    onBack: () -> Unit,
    onSaved: (Uri) -> Unit,
    imageUri: Uri? = null,
    viewModel: PhotoEditorViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    LaunchedEffect(imageUri) {
        if (imageUri != null && uiState.originalBitmap == null) {
            viewModel.loadFromUri(imageUri)
        }
    }

    LaunchedEffect(uiState.savedSuccessUri) {
        uiState.savedSuccessUri?.let { savedUri ->
            onSaved(savedUri)
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Edit Photo") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    TextButton(onClick = { viewModel.reset() }) {
                        Text("Reset")
                    }
                    Button(
                        onClick = { viewModel.saveEditedImage() },
                        enabled = !uiState.isSaving && uiState.previewBitmap != null,
                        modifier = Modifier.padding(end = 8.dp)
                    ) {
                        if (uiState.isSaving) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                strokeWidth = 2.dp,
                                color = MaterialTheme.colorScheme.onPrimary
                            )
                        } else {
                            Text("Save")
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface,
                    titleContentColor = MaterialTheme.colorScheme.onSurface
                )
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .background(Color.Black)
        ) {
            // Main Image Canvas Viewport
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .padding(12.dp)
            ) {
                val bitmap = uiState.previewBitmap
                if (bitmap != null) {
                    Image(
                        bitmap = bitmap.asImageBitmap(),
                        contentDescription = "Edited Photo Preview",
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    CircularProgressIndicator(color = Color.White)
                }
            }

            // Bottom Editing Control Panel
            SurfaceBottomPanel(
                uiState = uiState,
                onSelectTab = { viewModel.selectTab(it) },
                onSelectFilter = { viewModel.setFilter(it) },
                onBrightnessChange = { viewModel.setBrightness(it) },
                onContrastChange = { viewModel.setContrast(it) },
                onSaturationChange = { viewModel.setSaturation(it) },
                onRotate = { viewModel.rotate90() },
                onSelectRatio = { viewModel.setAspectRatio(it) }
            )
        }
    }
}

@Composable
private fun SurfaceBottomPanel(
    uiState: PhotoEditorUiState,
    onSelectTab: (EditorTab) -> Unit,
    onSelectFilter: (PhotoFilter) -> Unit,
    onBrightnessChange: (Float) -> Unit,
    onContrastChange: (Float) -> Unit,
    onSaturationChange: (Float) -> Unit,
    onRotate: () -> Unit,
    onSelectRatio: (Float?) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
    ) {
        // Tab Content
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(130.dp)
                .padding(12.dp)
        ) {
            when (uiState.activeTab) {
                EditorTab.FILTERS -> {
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxSize()
                    ) {
                        items(PhotoFilter.values()) { filter ->
                            val isSelected = uiState.selectedFilter == filter
                            FilterChip(
                                selected = isSelected,
                                onClick = { onSelectFilter(filter) },
                                label = { Text(filter.label) }
                            )
                        }
                    }
                }
                EditorTab.ADJUST -> {
                    Column(
                        verticalArrangement = Arrangement.Center,
                        modifier = Modifier.fillMaxSize()
                    ) {
                        // Brightness slider
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("Brightness", style = MaterialTheme.typography.labelSmall, modifier = Modifier.width(70.dp))
                            Slider(
                                value = uiState.brightness,
                                onValueChange = onBrightnessChange,
                                valueRange = -60f..60f,
                                modifier = Modifier.weight(1f)
                            )
                        }
                        // Contrast slider
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("Contrast", style = MaterialTheme.typography.labelSmall, modifier = Modifier.width(70.dp))
                            Slider(
                                value = uiState.contrast,
                                onValueChange = onContrastChange,
                                valueRange = -60f..60f,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
                EditorTab.CROP_ROTATE -> {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceEvenly,
                        modifier = Modifier.fillMaxSize()
                    ) {
                        IconButton(onClick = onRotate) {
                            Icon(Icons.AutoMirrored.Filled.RotateRight, contentDescription = "Rotate 90°")
                        }
                        FilterChip(
                            selected = uiState.targetRatio == null,
                            onClick = { onSelectRatio(null) },
                            label = { Text("Original") }
                        )
                        FilterChip(
                            selected = uiState.targetRatio == 1.0f,
                            onClick = { onSelectRatio(1.0f) },
                            label = { Text("1:1") }
                        )
                        FilterChip(
                            selected = uiState.targetRatio == 4f / 3f,
                            onClick = { onSelectRatio(4f / 3f) },
                            label = { Text("4:3") }
                        )
                        FilterChip(
                            selected = uiState.targetRatio == 16f / 9f,
                            onClick = { onSelectRatio(16f / 9f) },
                            label = { Text("16:9") }
                        )
                    }
                }
            }
        }

        // Bottom Navigation Tabs
        TabRow(
            selectedTabIndex = uiState.activeTab.ordinal,
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh
        ) {
            Tab(
                selected = uiState.activeTab == EditorTab.FILTERS,
                onClick = { onSelectTab(EditorTab.FILTERS) },
                icon = { Icon(Icons.Default.Filter, contentDescription = "Filters") },
                text = { Text("Filters") }
            )
            Tab(
                selected = uiState.activeTab == EditorTab.ADJUST,
                onClick = { onSelectTab(EditorTab.ADJUST) },
                icon = { Icon(Icons.Default.Tune, contentDescription = "Adjust") },
                text = { Text("Adjust") }
            )
            Tab(
                selected = uiState.activeTab == EditorTab.CROP_ROTATE,
                onClick = { onSelectTab(EditorTab.CROP_ROTATE) },
                icon = { Icon(Icons.Default.Crop, contentDescription = "Crop & Rotate") },
                text = { Text("Crop/Rotate") }
            )
        }
    }
}

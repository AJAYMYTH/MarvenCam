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
import androidx.compose.material.icons.filled.Camera
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.marven.app.camera.CameraCapabilities
import com.marven.app.camera.extensions.ExtensionsController
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class CameraDiagnosticsViewModel @Inject constructor(
    private val cameraCapabilities: CameraCapabilities,
    private val extensionsController: ExtensionsController
) : ViewModel() {

    data class DiagnosticsState(
        val lenses: List<CameraCapabilities.LensInfo> = emptyList(),
        val backZoomRatios: List<Float> = emptyList(),
        val frontZoomRatios: List<Float> = emptyList(),
        val isBokehSupported: Boolean = false,
        val isNightSupported: Boolean = false
    )

    private val _state = MutableStateFlow(DiagnosticsState())
    val state: StateFlow<DiagnosticsState> = _state.asStateFlow()

    init {
        refresh()
    }

    fun refresh() {
        viewModelScope.launch {
            cameraCapabilities.detectCapabilities()
            _state.value = DiagnosticsState(
                lenses = cameraCapabilities.lenses,
                backZoomRatios = cameraCapabilities.getAvailableLenses(isFront = false),
                frontZoomRatios = cameraCapabilities.getAvailableLenses(isFront = true),
                isBokehSupported = extensionsController.isBokehSupported.value,
                isNightSupported = extensionsController.isNightSupported.value
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CameraDiagnosticsScreen(
    onBack: () -> Unit,
    viewModel: CameraDiagnosticsViewModel = hiltViewModel()
) {
    val state = viewModel.state.value

    LaunchedEffect(Unit) {
        viewModel.refresh()
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Hardware Diagnostics") },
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
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Extensions Card
            item {
                Card(
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh
                    ),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text("CameraX Extensions Support", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.height(8.dp))
                        ExtensionSupportRow("Portrait Mode (Bokeh)", state.isBokehSupported)
                        Spacer(Modifier.height(6.dp))
                        ExtensionSupportRow("Night Sight / Low Light", state.isNightSupported)
                    }
                }
            }

            // Dynamic Lenses
            item {
                Card(
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh
                    ),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text("Dynamic Lens Presets", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.height(8.dp))
                        Text("Back Camera Zoom Ratios: ${state.backZoomRatios.joinToString(", ") { "${it}x" }}", style = MaterialTheme.typography.bodyMedium)
                        Text("Front Camera Zoom Ratios: ${state.frontZoomRatios.joinToString(", ") { "${it}x" }}", style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }

            item {
                Text("Physical Sensor Characteristics (${state.lenses.size} detected)", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
            }

            items(state.lenses, key = { "${it.cameraId}_${it.isFront}" }) { lens ->
                Card(
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainer
                    ),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.Camera, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(end = 8.dp))
                            Text(
                                "Camera ${lens.cameraId} (${if (lens.isFront) "Front Selfie" else "Back Rear"})",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Spacer(Modifier.height(8.dp))
                        Text("Zoom Bounds: ${lens.zoomRatioRange.lower}x – ${lens.zoomRatioRange.upper}x", style = MaterialTheme.typography.bodySmall)
                        Text("Focal Lengths: ${lens.focalLengths.joinToString(", ") { "${it}mm" }}", style = MaterialTheme.typography.bodySmall)
                        Text("Optical Stabilization (OIS): ${if (lens.hasOis) "Available" else "Not supported"}", style = MaterialTheme.typography.bodySmall)
                        Text("High-Speed Capture (Slow-Mo): ${if (lens.hasHighSpeedCapture) "Supported (120/240fps)" else "Not supported"}", style = MaterialTheme.typography.bodySmall)
                        Text("RAW DNG Capability: ${if (lens.supportsRaw) "Supported" else "Standard JPEG"}", style = MaterialTheme.typography.bodySmall)
                        Text("Max Output Resolutions: ${lens.supportedResolutions.take(3).joinToString(", ") { "${it.width}x${it.height}" }}", style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }
    }
}

@Composable
private fun ExtensionSupportRow(name: String, supported: Boolean) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(name, style = MaterialTheme.typography.bodyMedium)
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                imageVector = if (supported) Icons.Default.CheckCircle else Icons.Default.Warning,
                contentDescription = null,
                tint = if (supported) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                modifier = Modifier.padding(end = 6.dp)
            )
            Text(
                if (supported) "Hardware Supported" else "Software Fallback",
                style = MaterialTheme.typography.labelSmall,
                color = if (supported) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline
            )
        }
    }
}

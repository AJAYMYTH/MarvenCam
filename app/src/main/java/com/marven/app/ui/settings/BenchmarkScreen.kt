package com.marven.app.ui.settings

import android.app.ActivityManager
import android.content.Context
import android.os.Debug
import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.marven.app.camera.CompositeImageAnalyzer
import com.marven.app.camera.perf.DeviceProfile
import com.marven.app.camera.perf.PerfGovernor
import com.marven.app.camera.skin.SkinStats
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.util.Locale
import javax.inject.Inject

@HiltViewModel
class BenchmarkViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    val deviceProfile: DeviceProfile,
    val governor: PerfGovernor,
    private val compositeImageAnalyzer: CompositeImageAnalyzer
) : ViewModel() {

    data class MemoryMetrics(
        val usedHeapMb: Long,
        val maxHeapMb: Long,
        val nativeAllocatedMb: Long,
        val totalDeviceRamMb: Long,
        val heapPercent: Float
    )

    data class BenchmarkState(
        val tier: DeviceProfile.DeviceTier,
        val isLowRam: Boolean,
        val cpuCores: Int,
        val mediaPerformanceClass: Int,
        val camera2Level: String,
        val governorState: PerfGovernor.GovernorState,
        val memoryMetrics: MemoryMetrics,
        val skinStats: SkinStats
    )

    private val _state = MutableStateFlow(createInitialState())
    val state: StateFlow<BenchmarkState> = _state.asStateFlow()

    init {
        // Live polling loop (every 600ms) for real-time benchmark telemetry
        viewModelScope.launch {
            while (isActive) {
                refreshMetrics()
                delay(600)
            }
        }
    }

    fun refreshMetrics() {
        val runtime = Runtime.getRuntime()
        val usedHeap = (runtime.totalMemory() - runtime.freeMemory()) / (1024 * 1024)
        val maxHeap = runtime.maxMemory() / (1024 * 1024)
        val nativeAlloc = Debug.getNativeHeapAllocatedSize() / (1024 * 1024)

        val memoryMetrics = MemoryMetrics(
            usedHeapMb = usedHeap,
            maxHeapMb = maxHeap,
            nativeAllocatedMb = nativeAlloc,
            totalDeviceRamMb = deviceProfile.profile.totalRamMb,
            heapPercent = (usedHeap.toFloat() / maxHeap.coerceAtLeast(1).toFloat()).coerceIn(0f, 1f)
        )

        _state.value = BenchmarkState(
            tier = deviceProfile.profile.tier,
            isLowRam = deviceProfile.profile.isLowRamDevice,
            cpuCores = deviceProfile.profile.cpuCoreCount,
            mediaPerformanceClass = deviceProfile.profile.mediaPerformanceClass,
            camera2Level = deviceProfile.profile.camera2LevelString,
            governorState = governor.state.value,
            memoryMetrics = memoryMetrics,
            skinStats = compositeImageAnalyzer.skinAnalyzer.skinStats.value
        )
    }

    private fun createInitialState(): BenchmarkState {
        val memory = MemoryMetrics(0, 512, 0, 4096, 0f)
        return BenchmarkState(
            tier = deviceProfile.profile.tier,
            isLowRam = deviceProfile.profile.isLowRamDevice,
            cpuCores = deviceProfile.profile.cpuCoreCount,
            mediaPerformanceClass = deviceProfile.profile.mediaPerformanceClass,
            camera2Level = deviceProfile.profile.camera2LevelString,
            governorState = governor.state.value,
            memoryMetrics = memory,
            skinStats = SkinStats.EMPTY
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BenchmarkScreen(
    onBack: () -> Unit,
    viewModel: BenchmarkViewModel = hiltViewModel()
) {
    val state by viewModel.state.collectAsState()

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Performance & Benchmark") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    IconButton(onClick = { viewModel.refreshMetrics() }) {
                        Icon(Icons.Default.Refresh, contentDescription = "Refresh Telemetry")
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
            // 1. Device Profile & Baseline Tier
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Default.PhoneAndroid, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Text("Device Profile (Starting Tier)", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        }

                        Spacer(Modifier.height(12.dp))

                        MetricRow("Hardware Tier", state.tier.name)
                        MetricRow("Total System RAM", "${state.memoryMetrics.totalDeviceRamMb} MB")
                        MetricRow("Low-RAM Device Flag", state.isLowRam.toString())
                        MetricRow("CPU Core Count", "${state.cpuCores} cores")
                        MetricRow("Media Perf Class", if (state.mediaPerformanceClass > 0) state.mediaPerformanceClass.toString() else "None (default)")
                        MetricRow("Camera2 Level", state.camera2Level)
                    }
                }
            }

            // 2. Real-Time PerfGovernor State
            item {
                val gov = state.governorState
                val emaMs = gov.emaFrameTimeMs
                val statusColor = when {
                    emaMs > PerfGovernor.DEGRADE_THRESHOLD_MS -> Color(0xFFE53935) // Red (Degraded)
                    emaMs > 16.0f -> Color(0xFFFB8C00)                            // Amber (Moderate)
                    else -> Color(0xFF43A047)                                      // Green (Optimal)
                }

                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(Icons.Default.Speed, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                Text("Live Perf Governor", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            }

                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(statusColor.copy(alpha = 0.2f))
                                    .padding(horizontal = 8.dp, vertical = 4.dp)
                            ) {
                                Text(
                                    text = if (emaMs > 24f) "DEGRADED" else "OPTIMAL",
                                    color = statusColor,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }

                        Spacer(Modifier.height(12.dp))

                        MetricRow("Analysis Frame Time (EMA)", String.format(Locale.US, "%.1f ms", gov.emaFrameTimeMs))
                        MetricRow("Frame Skip", "1 out of ${gov.analysisSkip} frames")
                        MetricRow("Analysis Stream Size", gov.analysisResolution.toString())
                        MetricRow("Smoothing Kernel Taps", "${gov.smoothingTaps} taps")
                    }
                }
            }

            // 3. System Memory & Heap Telemetry
            item {
                val mem = state.memoryMetrics
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Default.Memory, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Text("Memory & GC Safety", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        }

                        Spacer(Modifier.height(12.dp))

                        Text(
                            text = "Heap Utilization: ${mem.usedHeapMb} MB / ${mem.maxHeapMb} MB (${(mem.heapPercent * 100).toInt()}%)",
                            style = MaterialTheme.typography.bodyMedium
                        )
                        Spacer(Modifier.height(6.dp))
                        LinearProgressIndicator(
                            progress = { mem.heapPercent },
                            modifier = Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(4.dp))
                        )

                        Spacer(Modifier.height(10.dp))
                        MetricRow("Native Allocated", "${mem.nativeAllocatedMb} MB")
                    }
                }
            }

            // 4. Live Indian Skin Tone Telemetry
            item {
                val skin = state.skinStats
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Default.Tune, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Text("Live Skin Tone Analysis (Analysis Stream)", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        }

                        Spacer(Modifier.height(12.dp))

                        MetricRow("Faces Tracked", "${skin.faceCount}")
                        MetricRow("Skin Gamut Status", if (skin.hasValidSkin) "Valid Indian Gamut (Fitzpatrick III-V)" else "Searching / No Face")
                        MetricRow("Median Luma (Y)", String.format(Locale.US, "%.1f", skin.medianY))
                        MetricRow("Median Cb (Chroma Blue)", String.format(Locale.US, "%.1f", skin.medianCb))
                        MetricRow("Median Cr (Chroma Red)", String.format(Locale.US, "%.1f", skin.medianCr))
                    }
                }
            }
        }
    }
}

@Composable
private fun MetricRow(label: String, value: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(text = label, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium.copy(fontFamily = FontFamily.Monospace),
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}

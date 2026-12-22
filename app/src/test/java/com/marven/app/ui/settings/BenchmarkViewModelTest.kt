package com.marven.app.ui.settings

import android.content.Context
import com.marven.app.camera.CompositeImageAnalyzer
import com.marven.app.camera.perf.DeviceProfile
import com.marven.app.camera.perf.PerfGovernor
import com.marven.app.camera.skin.SkinAnalyzer
import com.marven.app.camera.skin.SkinStats
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class BenchmarkViewModelTest {

    private val testDispatcher = StandardTestDispatcher()
    private lateinit var context: Context
    private lateinit var deviceProfile: DeviceProfile
    private lateinit var governor: PerfGovernor
    private lateinit var compositeAnalyzer: CompositeImageAnalyzer

    @Before
    fun setup() {
        Dispatchers.setMain(testDispatcher)
        context = mockk(relaxed = true)
        deviceProfile = mockk(relaxed = true)
        governor = PerfGovernor(DeviceProfile.DeviceTier.HIGH)
        compositeAnalyzer = mockk(relaxed = true)

        val skinStatsFlow = MutableStateFlow(SkinStats.EMPTY)
        val skinAnalyzer = mockk<SkinAnalyzer>(relaxed = true)
        every { skinAnalyzer.skinStats } returns skinStatsFlow
        every { compositeAnalyzer.skinAnalyzer } returns skinAnalyzer

        val profileData = DeviceProfile.ProfileData(
            totalRamMb = 8192L,
            isLowRamDevice = false,
            mediaPerformanceClass = 33,
            cpuCoreCount = 8,
            camera2HardwareLevel = 3, // LEVEL_3
            tier = DeviceProfile.DeviceTier.HIGH
        )
        every { deviceProfile.profile } returns profileData
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `initial benchmark state correctly reflects device profile and governor baseline`() {
        val viewModel = BenchmarkViewModel(context, deviceProfile, governor, compositeAnalyzer)
        val state = viewModel.state.value

        assertEquals(DeviceProfile.DeviceTier.HIGH, state.tier)
        assertEquals(8, state.cpuCores)
        assertEquals(33, state.mediaPerformanceClass)
        assertEquals("LEVEL_3", state.camera2Level)
        assertEquals(false, state.isLowRam)

        assertNotNull(state.governorState)
        assertEquals(1, state.governorState.analysisSkip)
        assertEquals(7, state.governorState.smoothingTaps)
    }

    @Test
    fun `refreshMetrics updates memory and governor telemetry without crashing`() {
        val viewModel = BenchmarkViewModel(context, deviceProfile, governor, compositeAnalyzer)

        // Report high frame times to trigger degradation
        repeat(15) {
            governor.reportFrameTime(32.0f)
        }

        viewModel.refreshMetrics()
        val state = viewModel.state.value

        assertEquals(DeviceProfile.DeviceTier.HIGH, state.tier)
        assertNotNull(state.memoryMetrics)
        assertNotNull(state.governorState)
    }
}

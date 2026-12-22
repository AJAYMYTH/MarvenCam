package com.marven.app.camera.extensions

import android.content.Context
import android.util.Log
import androidx.camera.core.CameraSelector
import androidx.camera.extensions.ExtensionMode
import androidx.camera.extensions.ExtensionsManager
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.core.content.ContextCompat
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.suspendCancellableCoroutine
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.coroutines.resume

@Singleton
class ExtensionsController @Inject constructor(
    @ApplicationContext private val context: Context
) {
    private val TAG = "ExtensionsController"
    private var extensionsManager: ExtensionsManager? = null

    private val _isBokehSupported = MutableStateFlow(false)
    val isBokehSupported: StateFlow<Boolean> = _isBokehSupported.asStateFlow()

    private val _isNightSupported = MutableStateFlow(false)
    val isNightSupported: StateFlow<Boolean> = _isNightSupported.asStateFlow()

    private val _isHdrSupported = MutableStateFlow(false)
    val isHdrSupported: StateFlow<Boolean> = _isHdrSupported.asStateFlow()

    fun initializeAsync(provider: ProcessCameraProvider, onDone: () -> Unit = {}) {
        if (extensionsManager != null) {
            onDone()
            return
        }

        val future = ExtensionsManager.getInstanceAsync(context, provider)
        future.addListener({
            try {
                extensionsManager = future.get()
            } catch (e: Exception) {
                Log.e(TAG, "Failed to initialize ExtensionsManager", e)
            }
            onDone()
        }, ContextCompat.getMainExecutor(context))
    }

    fun updateCapabilities(selector: CameraSelector) {
        val manager = extensionsManager ?: return
        try {
            _isBokehSupported.value = manager.isExtensionAvailable(selector, ExtensionMode.BOKEH)
            _isNightSupported.value = manager.isExtensionAvailable(selector, ExtensionMode.NIGHT)
            _isHdrSupported.value = manager.isExtensionAvailable(selector, ExtensionMode.HDR)
            Log.d(TAG, "Extensions checked: Bokeh=${_isBokehSupported.value}, Night=${_isNightSupported.value}, Hdr=${_isHdrSupported.value}")
        } catch (e: Exception) {
            Log.w(TAG, "Error querying extension availability", e)
            _isBokehSupported.value = false
            _isNightSupported.value = false
            _isHdrSupported.value = false
        }
    }

    fun getExtensionCameraSelector(baseSelector: CameraSelector, mode: Int): CameraSelector {
        val manager = extensionsManager ?: return baseSelector
        return try {
            if (manager.isExtensionAvailable(baseSelector, mode)) {
                manager.getExtensionEnabledCameraSelector(baseSelector, mode)
            } else {
                baseSelector
            }
        } catch (e: Exception) {
            Log.w(TAG, "Failed to get extension camera selector for mode $mode", e)
            baseSelector
        }
    }

    fun isBokehAvailable(selector: CameraSelector): Boolean {
        return extensionsManager?.isExtensionAvailable(selector, ExtensionMode.BOKEH) == true
    }

    fun isNightAvailable(selector: CameraSelector): Boolean {
        return extensionsManager?.isExtensionAvailable(selector, ExtensionMode.NIGHT) == true
    }

    fun isHdrAvailable(selector: CameraSelector): Boolean {
        return extensionsManager?.isExtensionAvailable(selector, ExtensionMode.HDR) == true
    }
}

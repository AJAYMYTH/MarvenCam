package com.marven.app

import android.app.Application
import androidx.camera.camera2.Camera2Config
import androidx.camera.core.CameraXConfig
import androidx.camera.lifecycle.ProcessCameraProvider
import dagger.hilt.android.HiltAndroidApp

@HiltAndroidApp
class MarvenCamApplication : Application(), CameraXConfig.Provider {

    override fun getCameraXConfig(): CameraXConfig {
        return Camera2Config.defaultConfig()
    }

    override fun onCreate() {
        super.onCreate()
        // Pre-initialize CameraX provider asynchronously on background thread for instant app opening
        ProcessCameraProvider.getInstance(this)
    }
}
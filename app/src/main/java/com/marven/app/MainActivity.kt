package com.marven.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.marven.app.motion.LocalMotionPreference
import com.marven.app.motion.MotionViewModel
import com.marven.app.ui.camera.CameraViewModel
import com.marven.app.ui.components.PermissionHandler
import com.marven.app.ui.navigation.MarvenCamNavHost
import com.marven.app.ui.theme.MarvenCamTheme
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class MainActivity : ComponentActivity() {

    private val motionViewModel: MotionViewModel by viewModels()
    private val cameraViewModel: CameraViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)

        val isSecure = intent?.action in listOf(
            android.provider.MediaStore.ACTION_IMAGE_CAPTURE_SECURE,
            android.provider.MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA_SECURE
        )
        if (isSecure) {
            if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O_MR1) {
                setShowWhenLocked(true)
                setTurnScreenOn(true)
            } else {
                @Suppress("DEPRECATION")
                window.addFlags(
                    android.view.WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or
                    android.view.WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON
                )
            }
        }

        setContent {
            val motionPreference by motionViewModel.motionPreference.collectAsStateWithLifecycle()

            CompositionLocalProvider(LocalMotionPreference provides motionPreference) {
                MarvenCamTheme {
                    Surface(modifier = Modifier.fillMaxSize()) {
                        PermissionHandler(
                            onPermissionsResult = { cam, audio, location ->
                                cameraViewModel.onPermissionsUpdated(cam, audio, location)
                            }
                        ) {
                            MarvenCamNavHost()
                        }
                    }
                }
            }
        }
    }

    override fun onKeyDown(keyCode: Int, event: android.view.KeyEvent?): Boolean {
        if (keyCode == android.view.KeyEvent.KEYCODE_VOLUME_DOWN || keyCode == android.view.KeyEvent.KEYCODE_VOLUME_UP) {
            cameraViewModel.capture()
            return true
        }
        return super.onKeyDown(keyCode, event)
    }
}
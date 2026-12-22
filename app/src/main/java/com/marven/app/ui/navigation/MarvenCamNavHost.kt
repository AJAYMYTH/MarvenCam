package com.marven.app.ui.navigation

import androidx.compose.runtime.Composable
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.marven.app.ui.camera.CameraScreen
import com.marven.app.ui.gallery.GalleryScreen
import com.marven.app.ui.gallery.MediaDetailScreen
import com.marven.app.ui.settings.AboutScreen
import com.marven.app.ui.settings.AccessibilitySettingsScreen
import com.marven.app.ui.settings.AiSettingsScreen
import com.marven.app.ui.settings.CameraDiagnosticsScreen
import com.marven.app.ui.settings.CameraSettingsScreen
import com.marven.app.ui.settings.GalleryStorageSettingsScreen
import com.marven.app.ui.settings.PhotoSettingsScreen
import com.marven.app.ui.settings.PrivacySettingsScreen
import com.marven.app.ui.settings.SettingsScreen
import com.marven.app.ui.settings.VideoSettingsScreen
import com.marven.app.ui.settings.WhatsNewScreen

@Composable
fun MarvenCamNavHost(
    navController: NavHostController = rememberNavController()
) {
    NavHost(
        navController = navController,
        startDestination = "camera"
    ) {
        composable("camera") {
            CameraScreen(
                onNavigateToGallery = { navController.navigate("gallery") },
                onNavigateToSettings = { navController.navigate("settings") }
            )
        }

        composable("gallery") {
            GalleryScreen(
                onNavigateToDetail = { id -> navController.navigate("media/$id") },
                onBack = { navController.popBackStack() }
            )
        }

        composable(
            route = "media/{mediaId}",
            arguments = listOf(navArgument("mediaId") { type = NavType.LongType })
        ) { backStackEntry ->
            val mediaId = backStackEntry.arguments?.getLong("mediaId") ?: 0L
            MediaDetailScreen(
                mediaId = mediaId,
                onBack = { navController.popBackStack() },
                onEdit = { id -> navController.navigate("editor/$id") }
            )
        }

        composable(
            route = "editor/{mediaId}",
            arguments = listOf(navArgument("mediaId") { type = NavType.LongType })
        ) {
            com.marven.app.editor.PhotoEditorScreen(
                onBack = { navController.popBackStack() },
                onSaved = { navController.popBackStack() }
            )
        }

        composable("settings") {
            SettingsScreen(
                onNavigateToCameraSettings = { navController.navigate("settings/camera") },
                onNavigateToPhotoSettings = { navController.navigate("settings/photo") },
                onNavigateToVideoSettings = { navController.navigate("settings/video") },
                onNavigateToProfiles = { navController.navigate("settings/profiles") },
                onNavigateToAiSettings = { navController.navigate("settings/ai") },
                onNavigateToStorageSettings = { navController.navigate("settings/storage") },
                onNavigateToPrivacySettings = { navController.navigate("settings/privacy") },
                onNavigateToAccessibility = { navController.navigate("settings/accessibility") },
                onNavigateToDiagnostics = { navController.navigate("settings/diagnostics") },
                onNavigateToBenchmark = { navController.navigate("settings/benchmark") },
                onNavigateToLabs = { navController.navigate("settings/labs") },
                onNavigateToWhatsNew = { navController.navigate("settings/whats-new") },
                onNavigateToAbout = { navController.navigate("settings/about") },
                onBack = { navController.popBackStack() }
            )
        }

        composable("settings/camera") {
            CameraSettingsScreen(onBack = { navController.popBackStack() })
        }

        composable("settings/photo") {
            PhotoSettingsScreen(onBack = { navController.popBackStack() })
        }

        composable("settings/video") {
            VideoSettingsScreen(onBack = { navController.popBackStack() })
        }

        composable("settings/profiles") {
            com.marven.app.ui.settings.CameraProfilesScreen(onBack = { navController.popBackStack() })
        }

        composable("settings/ai") {
            AiSettingsScreen(onBack = { navController.popBackStack() })
        }

        composable("settings/storage") {
            GalleryStorageSettingsScreen(onBack = { navController.popBackStack() })
        }

        composable("settings/privacy") {
            PrivacySettingsScreen(onBack = { navController.popBackStack() })
        }

        composable("settings/accessibility") {
            AccessibilitySettingsScreen(onBack = { navController.popBackStack() })
        }

        composable("settings/diagnostics") {
            CameraDiagnosticsScreen(onBack = { navController.popBackStack() })
        }

        composable("settings/benchmark") {
            com.marven.app.ui.settings.BenchmarkScreen(onBack = { navController.popBackStack() })
        }

        composable("settings/labs") {
            com.marven.app.ui.settings.LabsSettingsScreen(onBack = { navController.popBackStack() })
        }

        composable("settings/whats-new") {
            WhatsNewScreen(onBack = { navController.popBackStack() })
        }

        composable("settings/about") {
            AboutScreen(onBack = { navController.popBackStack() })
        }
    }
}
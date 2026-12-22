package com.marven.app.settings

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import com.marven.app.storage.StorageMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class SettingsRepository @Inject constructor(
    private val dataStore: DataStore<Preferences>
) {
    companion object {
        private val PHOTO_QUALITY = stringPreferencesKey("photo_quality")
        private val VIDEO_RES = stringPreferencesKey("video_res")
        private val VIDEO_FPS = intPreferencesKey("video_fps")
        private val ASPECT_RATIO = stringPreferencesKey("aspect_ratio")
        private val GRID_ENABLED = booleanPreferencesKey("grid_enabled")
        private val GRID_TYPE = stringPreferencesKey("grid_type")
        private val LEVEL_ENABLED = booleanPreferencesKey("level_enabled")
        private val SHUTTER_SOUND = booleanPreferencesKey("shutter_sound")
        private val LOCATION_TAG = booleanPreferencesKey("location_tag")
        private val MIRROR_FRONT = booleanPreferencesKey("mirror_front")
        private val HDR_AUTO = booleanPreferencesKey("hdr_auto")
        private val STABILIZATION_ENABLED = booleanPreferencesKey("stabilization_enabled")
        private val STORAGE_MODE = stringPreferencesKey("storage_mode")
        private val STORAGE_FOLDER_NAME = stringPreferencesKey("storage_folder_name")
        private val SHOW_IN_SYSTEM_GALLERY = booleanPreferencesKey("show_in_system_gallery")
        private val AI_SCENE_DETECTION = booleanPreferencesKey("ai_scene_detection")
        private val AI_COMPOSITION_GUIDANCE = booleanPreferencesKey("ai_composition_guidance")
        private val TIMER_OPTION = stringPreferencesKey("timer_option")
        private val PALM_GESTURE = booleanPreferencesKey("palm_gesture")
        private val AUDIO_TRIGGER = booleanPreferencesKey("audio_trigger")
        private val FLOATING_SHUTTER = booleanPreferencesKey("floating_shutter")
        private val WATERMARK_ENABLED = booleanPreferencesKey("watermark_enabled")
        private val WATERMARK_CUSTOM_TEXT = stringPreferencesKey("watermark_custom_text")
        private val WATERMARK_INCLUDE_TIMESTAMP = booleanPreferencesKey("watermark_include_timestamp")
        private val WATERMARK_INCLUDE_EXIF = booleanPreferencesKey("watermark_include_exif")
        private val WATERMARK_INCLUDE_LOGO = booleanPreferencesKey("watermark_include_logo")
        private val WATERMARK_POSITION = stringPreferencesKey("watermark_position")
        private val LAB_SKY_ENHANCEMENT = booleanPreferencesKey("lab_sky_enhancement")
        private val LAB_ASTROPHOTOGRAPHY = booleanPreferencesKey("lab_astrophotography")
        private val LAB_MOTION_BLUR = booleanPreferencesKey("lab_motion_blur")
        private val LAB_SUPER_RESOLUTION = booleanPreferencesKey("lab_super_resolution")
    }

    val cameraSettings: Flow<CameraSettings> = dataStore.data
        .catch { if (it is IOException) emit(androidx.datastore.preferences.core.emptyPreferences()) else throw it }
        .map { prefs ->
            CameraSettings(
                photoQuality = prefs[PHOTO_QUALITY]?.let { runCatching { QualityPreset.valueOf(it) }.getOrNull() } ?: QualityPreset.HIGH,
                videoResolution = prefs[VIDEO_RES]?.let { runCatching { VideoResolution.valueOf(it) }.getOrNull() } ?: VideoResolution.FHD_1080P,
                videoFps = prefs[VIDEO_FPS] ?: 30,
                aspectRatio = prefs[ASPECT_RATIO]?.let { runCatching { AspectRatioOption.valueOf(it) }.getOrNull() } ?: AspectRatioOption.RATIO_4_3,
                gridEnabled = prefs[GRID_ENABLED] ?: false,
                gridType = prefs[GRID_TYPE]?.let { runCatching { GridType.valueOf(it) }.getOrNull() } ?: GridType.RULE_OF_THIRDS,
                levelEnabled = prefs[LEVEL_ENABLED] ?: false,
                shutterSound = prefs[SHUTTER_SOUND] ?: true,
                locationTag = prefs[LOCATION_TAG] ?: false,
                mirrorFrontCamera = prefs[MIRROR_FRONT] ?: true,
                hdrAuto = prefs[HDR_AUTO] ?: true,
                stabilizationEnabled = prefs[STABILIZATION_ENABLED] ?: true,
                storageMode = prefs[STORAGE_MODE]?.let { runCatching { StorageMode.valueOf(it) }.getOrNull() } ?: StorageMode.EXISTING_GALLERY,
                storageFolderName = prefs[STORAGE_FOLDER_NAME] ?: "MarvenCam",
                showInSystemGallery = prefs[SHOW_IN_SYSTEM_GALLERY] ?: true,
                aiSceneDetectionEnabled = prefs[AI_SCENE_DETECTION] ?: true,
                aiCompositionGuidanceEnabled = prefs[AI_COMPOSITION_GUIDANCE] ?: true,
                timerOption = prefs[TIMER_OPTION]?.let { runCatching { TimerOption.valueOf(it) }.getOrNull() } ?: TimerOption.OFF,
                palmGestureEnabled = prefs[PALM_GESTURE] ?: true,
                audioTriggerEnabled = prefs[AUDIO_TRIGGER] ?: false,
                floatingShutterEnabled = prefs[FLOATING_SHUTTER] ?: false,
                watermarkEnabled = prefs[WATERMARK_ENABLED] ?: false,
                watermarkCustomText = prefs[WATERMARK_CUSTOM_TEXT] ?: "",
                watermarkIncludeTimestamp = prefs[WATERMARK_INCLUDE_TIMESTAMP] ?: true,
                watermarkIncludeExif = prefs[WATERMARK_INCLUDE_EXIF] ?: true,
                watermarkIncludeLogo = prefs[WATERMARK_INCLUDE_LOGO] ?: false,
                watermarkPosition = prefs[WATERMARK_POSITION]?.let { runCatching { com.marven.app.capture.watermark.WatermarkPosition.valueOf(it) }.getOrNull() } ?: com.marven.app.capture.watermark.WatermarkPosition.BOTTOM_LEFT,
                labSkyEnhancement = prefs[LAB_SKY_ENHANCEMENT] ?: false,
                labAstrophotography = prefs[LAB_ASTROPHOTOGRAPHY] ?: false,
                labMotionBlur = prefs[LAB_MOTION_BLUR] ?: false,
                labSuperResolution = prefs[LAB_SUPER_RESOLUTION] ?: false
            )
        }

    suspend fun updateGrid(enabled: Boolean) = dataStore.edit { it[GRID_ENABLED] = enabled }
    suspend fun updateGridType(gridType: GridType) = dataStore.edit { it[GRID_TYPE] = gridType.name }
    suspend fun updateLevel(enabled: Boolean) = dataStore.edit { it[LEVEL_ENABLED] = enabled }
    suspend fun updateShutterSound(enabled: Boolean) = dataStore.edit { it[SHUTTER_SOUND] = enabled }
    suspend fun updateLocationTag(enabled: Boolean) = dataStore.edit { it[LOCATION_TAG] = enabled }
    suspend fun updateMirrorFront(enabled: Boolean) = dataStore.edit { it[MIRROR_FRONT] = enabled }
    suspend fun updateHdrAuto(enabled: Boolean) = dataStore.edit { it[HDR_AUTO] = enabled }
    suspend fun updateStabilization(enabled: Boolean) = dataStore.edit { it[STABILIZATION_ENABLED] = enabled }
    suspend fun updatePhotoQuality(quality: QualityPreset) = dataStore.edit { it[PHOTO_QUALITY] = quality.name }
    suspend fun updateVideoResolution(res: VideoResolution) = dataStore.edit { it[VIDEO_RES] = res.name }
    suspend fun updateVideoFps(fps: Int) = dataStore.edit { it[VIDEO_FPS] = fps }
    suspend fun updateAspectRatio(aspectRatio: AspectRatioOption) = dataStore.edit { it[ASPECT_RATIO] = aspectRatio.name }
    suspend fun updateStorageMode(mode: StorageMode) = dataStore.edit { it[STORAGE_MODE] = mode.name }
    suspend fun updateStorageFolderName(folder: String) = dataStore.edit { it[STORAGE_FOLDER_NAME] = folder }
    suspend fun updateShowInSystemGallery(show: Boolean) = dataStore.edit { it[SHOW_IN_SYSTEM_GALLERY] = show }
    suspend fun updateAiSceneDetection(enabled: Boolean) = dataStore.edit { it[AI_SCENE_DETECTION] = enabled }
    suspend fun updateAiCompositionGuidance(enabled: Boolean) = dataStore.edit { it[AI_COMPOSITION_GUIDANCE] = enabled }
    suspend fun updateTimerOption(option: TimerOption) = dataStore.edit { it[TIMER_OPTION] = option.name }
    suspend fun updatePalmGesture(enabled: Boolean) = dataStore.edit { it[PALM_GESTURE] = enabled }
    suspend fun updateAudioTrigger(enabled: Boolean) = dataStore.edit { it[AUDIO_TRIGGER] = enabled }
    suspend fun updateFloatingShutter(enabled: Boolean) = dataStore.edit { it[FLOATING_SHUTTER] = enabled }
    suspend fun updateWatermarkEnabled(enabled: Boolean) = dataStore.edit { it[WATERMARK_ENABLED] = enabled }
    suspend fun updateWatermarkCustomText(text: String) = dataStore.edit { it[WATERMARK_CUSTOM_TEXT] = text }
    suspend fun updateWatermarkIncludeTimestamp(enabled: Boolean) = dataStore.edit { it[WATERMARK_INCLUDE_TIMESTAMP] = enabled }
    suspend fun updateWatermarkIncludeExif(enabled: Boolean) = dataStore.edit { it[WATERMARK_INCLUDE_EXIF] = enabled }
    suspend fun updateWatermarkIncludeLogo(enabled: Boolean) = dataStore.edit { it[WATERMARK_INCLUDE_LOGO] = enabled }
    suspend fun updateWatermarkPosition(position: com.marven.app.capture.watermark.WatermarkPosition) = dataStore.edit { it[WATERMARK_POSITION] = position.name }
    suspend fun updateLabSkyEnhancement(enabled: Boolean) = dataStore.edit { it[LAB_SKY_ENHANCEMENT] = enabled }
    suspend fun updateLabAstrophotography(enabled: Boolean) = dataStore.edit { it[LAB_ASTROPHOTOGRAPHY] = enabled }
    suspend fun updateLabMotionBlur(enabled: Boolean) = dataStore.edit { it[LAB_MOTION_BLUR] = enabled }
    suspend fun updateLabSuperResolution(enabled: Boolean) = dataStore.edit { it[LAB_SUPER_RESOLUTION] = enabled }
}

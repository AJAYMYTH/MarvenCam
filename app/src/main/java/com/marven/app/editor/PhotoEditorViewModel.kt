package com.marven.app.editor

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.marven.app.settings.SettingsRepository
import com.marven.app.storage.StorageMode
import com.marven.app.storage.db.MediaDao
import com.marven.app.storage.db.MediaEntity
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import javax.inject.Inject

enum class EditorTab {
    FILTERS,
    ADJUST,
    CROP_ROTATE
}

data class PhotoEditorUiState(
    val originalBitmap: Bitmap? = null,
    val previewBitmap: Bitmap? = null,
    val rotationDegrees: Float = 0f,
    val selectedFilter: PhotoFilter = PhotoFilter.ORIGINAL,
    val brightness: Float = 0f,
    val contrast: Float = 0f,
    val saturation: Float = 0f,
    val targetRatio: Float? = null,
    val activeTab: EditorTab = EditorTab.FILTERS,
    val isSaving: Boolean = false,
    val savedSuccessUri: Uri? = null
)

@HiltViewModel
class PhotoEditorViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val mediaDao: MediaDao,
    private val settingsRepository: SettingsRepository,
    savedStateHandle: SavedStateHandle
) : ViewModel() {

    private val _uiState = MutableStateFlow(PhotoEditorUiState())
    val uiState: StateFlow<PhotoEditorUiState> = _uiState.asStateFlow()

    private val mediaId: Long? = savedStateHandle.get<Long>("mediaId")?.takeIf { it > 0 }

    init {
        loadMedia()
    }

    private fun loadMedia() {
        viewModelScope.launch(Dispatchers.IO) {
            val bitmap: Bitmap? = if (mediaId != null) {
                val entity = mediaDao.getMediaById(mediaId)
                if (entity != null) {
                    val file = File(entity.filePath)
                    if (file.exists()) {
                        BitmapFactory.decodeFile(file.absolutePath)
                    } else {
                        null
                    }
                } else {
                    null
                }
            } else {
                null
            }

            if (bitmap != null) {
                _uiState.update {
                    it.copy(
                        originalBitmap = bitmap,
                        previewBitmap = bitmap
                    )
                }
            }
        }
    }

    fun loadFromUri(uri: Uri) {
        viewModelScope.launch(Dispatchers.IO) {
            val bitmap = runCatching {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                    ImageDecoder.decodeBitmap(ImageDecoder.createSource(context.contentResolver, uri)) { decoder, _, _ ->
                        decoder.isMutableRequired = true
                    }
                } else {
                    context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it) }
                }
            }.getOrNull()

            if (bitmap != null) {
                _uiState.update {
                    it.copy(
                        originalBitmap = bitmap,
                        previewBitmap = bitmap
                    )
                }
            }
        }
    }

    fun selectTab(tab: EditorTab) {
        _uiState.update { it.copy(activeTab = tab) }
    }

    fun setFilter(filter: PhotoFilter) {
        _uiState.update { it.copy(selectedFilter = filter) }
        recomputePreview()
    }

    fun setBrightness(brightness: Float) {
        _uiState.update { it.copy(brightness = brightness) }
        recomputePreview()
    }

    fun setContrast(contrast: Float) {
        _uiState.update { it.copy(contrast = contrast) }
        recomputePreview()
    }

    fun setSaturation(saturation: Float) {
        _uiState.update { it.copy(saturation = saturation) }
        recomputePreview()
    }

    fun setAspectRatio(ratio: Float?) {
        _uiState.update { it.copy(targetRatio = ratio) }
        recomputePreview()
    }

    fun rotate90() {
        _uiState.update { it.copy(rotationDegrees = (it.rotationDegrees + 90f) % 360f) }
        recomputePreview()
    }

    fun reset() {
        val original = _uiState.value.originalBitmap
        _uiState.update {
            it.copy(
                previewBitmap = original,
                rotationDegrees = 0f,
                selectedFilter = PhotoFilter.ORIGINAL,
                brightness = 0f,
                contrast = 0f,
                saturation = 0f,
                targetRatio = null
            )
        }
    }

    private fun recomputePreview() {
        val state = _uiState.value
        val original = state.originalBitmap ?: return

        viewModelScope.launch(Dispatchers.Default) {
            var transformed = PhotoEditorHelper.rotateBitmap(original, state.rotationDegrees)
            transformed = PhotoEditorHelper.cropToRatio(transformed, state.targetRatio)
            val filtered = PhotoEditorHelper.applyColorMatrixFilter(
                source = transformed,
                filter = state.selectedFilter,
                brightness = state.brightness,
                contrast = state.contrast,
                saturation = state.saturation
            )
            _uiState.update { it.copy(previewBitmap = filtered) }
        }
    }

    fun saveEditedImage() {
        val state = _uiState.value
        val bitmapToSave = state.previewBitmap ?: return
        if (state.isSaving) return

        viewModelScope.launch {
            _uiState.update { it.copy(isSaving = true) }

            val savedUri = withContext(Dispatchers.IO) {
                val timeStamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
                val fileName = "EDIT_$timeStamp.jpg"
                val settings = settingsRepository.cameraSettings.first()

                if (settings.storageMode == StorageMode.SEPARATE_GALLERY) {
                    val customDir = File(context.getExternalFilesDir(Environment.DIRECTORY_PICTURES), "MarvenCam")
                    if (!customDir.exists()) customDir.mkdirs()
                    val file = File(customDir, fileName)
                    FileOutputStream(file).use { out ->
                        bitmapToSave.compress(Bitmap.CompressFormat.JPEG, 95, out)
                    }
                    val entity = MediaEntity(
                        filePath = file.absolutePath,
                        mediaType = "PHOTO",
                        dateTaken = System.currentTimeMillis(),
                        fileSize = file.length(),
                        width = bitmapToSave.width,
                        height = bitmapToSave.height
                    )
                    mediaDao.insert(entity)
                    Uri.fromFile(file)
                } else {
                    val contentValues = ContentValues().apply {
                        put(MediaStore.MediaColumns.DISPLAY_NAME, fileName)
                        put(MediaStore.MediaColumns.MIME_TYPE, "image/jpeg")
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                            put(MediaStore.Images.Media.RELATIVE_PATH, "DCIM/MarvenCam")
                        }
                    }
                    val uri = context.contentResolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, contentValues)
                    if (uri != null) {
                        context.contentResolver.openOutputStream(uri)?.use { out ->
                            bitmapToSave.compress(Bitmap.CompressFormat.JPEG, 95, out)
                        }
                    }
                    uri
                }
            }

            _uiState.update { it.copy(isSaving = false, savedSuccessUri = savedUri) }
        }
    }
}

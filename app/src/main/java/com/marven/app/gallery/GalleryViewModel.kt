package com.marven.app.gallery

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.marven.app.settings.SettingsRepository
import com.marven.app.storage.StorageSettings
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class GalleryViewModel @Inject constructor(
    private val galleryRepository: GalleryRepository,
    private val settingsRepository: SettingsRepository
) : ViewModel() {

    private val _mediaList = MutableStateFlow<List<MediaItem>>(emptyList())
    val mediaList: StateFlow<List<MediaItem>> = _mediaList.asStateFlow()

    private val _isLoading = MutableStateFlow(true)
    val isLoading: StateFlow<Boolean> = _isLoading.asStateFlow()

    init {
        loadMedia()
    }

    fun loadMedia() {
        viewModelScope.launch {
            _isLoading.value = true
            val settings = settingsRepository.cameraSettings.first()
            val storageSettings = StorageSettings(mode = settings.storageMode)
            galleryRepository.getMediaFlow(storageSettings).collect { list ->
                _mediaList.value = list
                _isLoading.value = false
            }
        }
    }

    fun deleteItem(item: MediaItem) {
        viewModelScope.launch {
            val settings = settingsRepository.cameraSettings.first()
            galleryRepository.delete(item, StorageSettings(mode = settings.storageMode))
            _mediaList.value = _mediaList.value.filter { it.id != item.id }
        }
    }
}
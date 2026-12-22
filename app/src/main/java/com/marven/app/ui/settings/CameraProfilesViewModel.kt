package com.marven.app.ui.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.marven.app.storage.CameraProfileRepository
import com.marven.app.storage.db.CameraProfileEntity
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class CameraProfilesViewModel @Inject constructor(
    private val profileRepository: CameraProfileRepository
) : ViewModel() {

    val profiles: StateFlow<List<CameraProfileEntity>> = profileRepository.getAllProfiles()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    init {
        viewModelScope.launch {
            profileRepository.seedDefaultProfilesIfEmpty()
        }
    }

    fun saveCurrentSettingsAsProfile(name: String, description: String = "") {
        viewModelScope.launch {
            profileRepository.saveCurrentAsProfile(name, description)
        }
    }

    fun updateProfile(profile: CameraProfileEntity) {
        viewModelScope.launch {
            profileRepository.updateProfile(profile)
        }
    }

    fun deleteProfile(id: Long) {
        viewModelScope.launch {
            profileRepository.deleteProfileById(id)
        }
    }

    fun applyProfile(profile: CameraProfileEntity, onApplied: () -> Unit = {}) {
        viewModelScope.launch {
            profileRepository.applyProfile(profile)
            onApplied()
        }
    }
}

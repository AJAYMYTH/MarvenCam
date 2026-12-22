package com.marven.app.motion

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class MotionViewModel @Inject constructor(
    private val repository: MotionPreferenceRepository
) : ViewModel() {

    init {
        viewModelScope.launch {
            repository.applyFirstLaunchDefault()
        }
    }

    val motionPreference: StateFlow<MotionPreference> = repository.motionPreference
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = MotionPreference.FULL
        )

    fun setMotionPreference(pref: MotionPreference) {
        viewModelScope.launch {
            repository.setMotionPreference(pref)
        }
    }

    fun cycleMotionPreference() {
        viewModelScope.launch {
            val current = motionPreference.value
            val next = when (current) {
                MotionPreference.FULL -> MotionPreference.REDUCED
                MotionPreference.REDUCED -> MotionPreference.OFF
                MotionPreference.OFF -> MotionPreference.FULL
            }
            repository.setMotionPreference(next)
        }
    }
}
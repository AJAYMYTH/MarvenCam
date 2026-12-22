package com.marven.app.motion

import android.app.ActivityManager
import android.content.Context
import android.provider.Settings
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class MotionPreferenceRepository @Inject constructor(
    private val dataStore: DataStore<Preferences>,
    @ApplicationContext private val context: Context
) {
    companion object {
        private val MOTION_KEY = stringPreferencesKey("motion_preference")
    }

    val motionPreference: Flow<MotionPreference> = dataStore.data
        .catch { exception ->
            if (exception is IOException) {
                emit(androidx.datastore.preferences.core.emptyPreferences())
            } else {
                throw exception
            }
        }
        .map { prefs ->
            prefs[MOTION_KEY]?.let {
                try {
                    MotionPreference.valueOf(it)
                } catch (e: IllegalArgumentException) {
                    MotionPreference.FULL
                }
            } ?: MotionPreference.FULL
        }

    suspend fun setMotionPreference(pref: MotionPreference) {
        dataStore.edit { prefs ->
            prefs[MOTION_KEY] = pref.name
        }
    }

    /**
     * Auto-detect low-end device or OS-level reduce-motion setting on first launch.
     */
    suspend fun applyFirstLaunchDefault() {
        val prefs = dataStore.data.first()
        if (prefs[MOTION_KEY] != null) return

        val activityManager = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
        val isLowRam = activityManager?.isLowRamDevice == true

        val animatorScale = try {
            Settings.Global.getFloat(
                context.contentResolver,
                Settings.Global.ANIMATOR_DURATION_SCALE,
                1.0f
            )
        } catch (e: Exception) {
            1.0f
        }

        if (isLowRam || animatorScale == 0f) {
            setMotionPreference(MotionPreference.REDUCED)
        }
    }
}
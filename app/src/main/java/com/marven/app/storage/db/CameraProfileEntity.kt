package com.marven.app.storage.db

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "camera_profiles")
data class CameraProfileEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val name: String,
    val description: String = "",
    val photoQuality: String = "HIGH",
    val videoResolution: String = "FHD_1080P",
    val videoFps: Int = 30,
    val aspectRatio: String = "RATIO_4_3",
    val gridEnabled: Boolean = false,
    val gridType: String = "RULE_OF_THIRDS",
    val levelEnabled: Boolean = false,
    val hdrAuto: Boolean = true,
    val stabilizationEnabled: Boolean = true,
    val watermarkEnabled: Boolean = false,
    val watermarkIncludeLogo: Boolean = false,
    val iso: Int = 0,
    val shutterSpeedNs: Long = 0L,
    val whiteBalance: String = "AUTO",
    val createdAt: Long = System.currentTimeMillis()
)

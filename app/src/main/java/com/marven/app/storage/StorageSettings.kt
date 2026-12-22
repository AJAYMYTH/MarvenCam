package com.marven.app.storage

enum class StorageMode {
    EXISTING_GALLERY,
    SEPARATE_GALLERY
}

data class StorageSettings(
    val mode: StorageMode = StorageMode.EXISTING_GALLERY,
    val saveLocation: String = "",
    val folderName: String = "MarvenCam",
    val showInSystemGallery: Boolean = true
)
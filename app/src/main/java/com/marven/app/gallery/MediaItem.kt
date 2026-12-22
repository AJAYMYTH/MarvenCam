package com.marven.app.gallery

import android.net.Uri

enum class MediaType {
    PHOTO,
    VIDEO
}

data class MediaItem(
    val id: Long,
    val uri: Uri,
    val type: MediaType,
    val dateAdded: Long,
    val size: Long,
    val displayName: String,
    val durationMs: Long? = null
)
package com.marven.app.gallery

import android.net.Uri
import com.marven.app.storage.StorageMode
import com.marven.app.storage.StorageSettings
import com.marven.app.storage.db.MediaDao
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class GalleryRepository @Inject constructor(
    private val mediaStoreRepository: MediaStoreRepository,
    private val mediaDao: MediaDao
) {
    fun getMediaFlow(storageSettings: StorageSettings): Flow<List<MediaItem>> {
        return if (storageSettings.mode == StorageMode.SEPARATE_GALLERY) {
            mediaDao.getAllMedia().map { entities ->
                entities.map { entity ->
                    val file = File(entity.filePath)
                    MediaItem(
                        id = entity.id,
                        uri = Uri.fromFile(file),
                        type = if (entity.mediaType == "VIDEO") MediaType.VIDEO else MediaType.PHOTO,
                        dateAdded = entity.dateTaken,
                        size = entity.fileSize,
                        displayName = file.name,
                        durationMs = entity.durationMs
                    )
                }
            }
        } else {
            flow {
                emit(mediaStoreRepository.getMedia(storageSettings.folderName))
            }
        }
    }

    suspend fun delete(item: MediaItem, storageSettings: StorageSettings) {
        if (storageSettings.mode == StorageMode.SEPARATE_GALLERY) {
            mediaDao.deleteById(item.id)
            val file = File(item.uri.path ?: "")
            if (file.exists()) file.delete()
        } else {
            mediaStoreRepository.deleteMedia(item.uri)
        }
    }

    suspend fun deleteByUri(uri: Uri, storageSettings: StorageSettings) {
        if (storageSettings.mode == StorageMode.SEPARATE_GALLERY) {
            val path = uri.path ?: ""
            val file = File(path)
            if (file.exists()) file.delete()
            mediaDao.getAllMedia().first().find { it.filePath == path }?.let {
                mediaDao.deleteById(it.id)
            }
        } else {
            mediaStoreRepository.deleteMedia(uri)
        }
    }
}
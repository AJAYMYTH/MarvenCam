package com.marven.app.storage.db

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "media_items")
data class MediaEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    @ColumnInfo(name = "file_path")
    val filePath: String,
    @ColumnInfo(name = "media_type")
    val mediaType: String, // "PHOTO" or "VIDEO"
    @ColumnInfo(name = "date_taken")
    val dateTaken: Long,
    @ColumnInfo(name = "file_size")
    val fileSize: Long,
    @ColumnInfo(name = "width")
    val width: Int,
    @ColumnInfo(name = "height")
    val height: Int,
    @ColumnInfo(name = "duration_ms")
    val durationMs: Long? = null
)
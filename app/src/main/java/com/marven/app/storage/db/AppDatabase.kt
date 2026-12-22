package com.marven.app.storage.db

import androidx.room.Database
import androidx.room.RoomDatabase

@Database(entities = [MediaEntity::class, CameraProfileEntity::class], version = 2, exportSchema = false)
abstract class AppDatabase : RoomDatabase() {
    abstract fun mediaDao(): MediaDao
    abstract fun cameraProfileDao(): CameraProfileDao
}
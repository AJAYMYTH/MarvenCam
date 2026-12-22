package com.marven.app.storage.db

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface CameraProfileDao {

    @Query("SELECT * FROM camera_profiles ORDER BY createdAt DESC")
    fun getAllProfiles(): Flow<List<CameraProfileEntity>>

    @Query("SELECT * FROM camera_profiles WHERE id = :id")
    suspend fun getProfileById(id: Long): CameraProfileEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertProfile(profile: CameraProfileEntity): Long

    @Update
    suspend fun updateProfile(profile: CameraProfileEntity)

    @Delete
    suspend fun deleteProfile(profile: CameraProfileEntity)

    @Query("DELETE FROM camera_profiles WHERE id = :id")
    suspend fun deleteProfileById(id: Long)
}

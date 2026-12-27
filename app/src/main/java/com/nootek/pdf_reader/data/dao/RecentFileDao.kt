package com.nootek.pdf_reader.data.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.nootek.pdf_reader.data.model.RecentFile
import kotlinx.coroutines.flow.Flow

@Dao
interface RecentFileDao {
    @Query("SELECT * FROM recent_files ORDER BY isStarred DESC, lastAccessed DESC")
    fun getAllRecentFiles(): Flow<List<RecentFile>>

    @Query("SELECT * FROM recent_files WHERE uri = :uri LIMIT 1")
    suspend fun getRecentFileByUri(uri: String): RecentFile?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertRecentFile(recentFile: RecentFile)

    @Query("UPDATE recent_files SET isStarred = :isStarred WHERE uri = :uri")
    suspend fun setStarred(uri: String, isStarred: Boolean)

    @Query("UPDATE recent_files SET lastAccessed = :lastAccessed WHERE uri = :uri")
    suspend fun updateLastAccessed(uri: String, lastAccessed: Long)

    @Delete
    suspend fun deleteRecentFile(recentFile: RecentFile)

    @Query("DELETE FROM recent_files WHERE isStarred = 0")
    suspend fun deleteUnstarredRecentFiles()

    @Query("DELETE FROM recent_files")
    suspend fun deleteAllRecentFiles()
}

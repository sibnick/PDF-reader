package com.nootek.pdf_reader.data.model

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "recent_files")
data class RecentFile(
    @PrimaryKey val uri: String,
    val fileName: String,
    val lastAccessed: Long = System.currentTimeMillis(),
    val currentPage: Int = 0,
    val totalPages: Int = 0,
    val thumbnailUri: String? = null,
    val isStarred: Boolean = false
)

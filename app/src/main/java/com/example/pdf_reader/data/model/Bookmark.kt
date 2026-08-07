package com.example.pdf_reader.data.model

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "bookmarks")
data class Bookmark(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val fileUri: String,
    val pageNumber: Int,
    val note: String? = null,
    val createdAt: Long = System.currentTimeMillis()
)

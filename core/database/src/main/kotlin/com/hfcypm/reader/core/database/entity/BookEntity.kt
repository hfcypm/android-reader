package com.hfcypm.reader.core.database.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "books")
data class BookEntity(
    @PrimaryKey val id: String,
    val title: String,
    val author: String,
    val summary: String,
    val category: String,
    val coverColor: Long,
    val rating: Double,
    val progress: Int,
    val totalMinutes: Int,
    val isFavorite: Boolean,
    val sortOrder: Int,
    val format: String = "精选",
    val localPath: String = "",
    val isInBookshelf: Boolean = true,
    val chapterCount: Int = 0,
    val wordCount: Int = 0,
    val importedAt: Long = 0L,
    val lastReadChapter: Int = 0,
    val shelfOrder: Int = 0,
)

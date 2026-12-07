package com.hfcypm.reader.core.database

import androidx.room.Database
import androidx.room.RoomDatabase
import com.hfcypm.reader.core.database.dao.BookDao
import com.hfcypm.reader.core.database.entity.BookEntity

@Database(entities = [BookEntity::class], version = 3, exportSchema = true)
abstract class ReaderDatabase : RoomDatabase() {
    abstract fun bookDao(): BookDao
}

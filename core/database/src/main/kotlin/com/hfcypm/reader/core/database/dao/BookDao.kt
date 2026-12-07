package com.hfcypm.reader.core.database.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import com.hfcypm.reader.core.database.entity.BookEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface BookDao {
    @Query("SELECT * FROM books WHERE isInBookshelf = 1 ORDER BY shelfOrder ASC, importedAt DESC, sortOrder ASC")
    fun observeBooks(): Flow<List<BookEntity>>

    @Query("SELECT * FROM books WHERE id = :bookId LIMIT 1")
    fun observeBook(bookId: String): Flow<BookEntity?>

    @Query("SELECT * FROM books WHERE id = :bookId LIMIT 1")
    suspend fun getBook(bookId: String): BookEntity?

    @Query("SELECT COUNT(*) FROM books")
    suspend fun count(): Int

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertAll(books: List<BookEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(book: BookEntity)

    @Query("UPDATE books SET isFavorite = :favorite WHERE id = :bookId")
    suspend fun setFavorite(bookId: String, favorite: Boolean)

    @Query("UPDATE books SET isInBookshelf = :inBookshelf WHERE id = :bookId")
    suspend fun setInBookshelf(bookId: String, inBookshelf: Boolean)

    @Query(
        "SELECT COALESCE(MAX(shelfOrder), -1) + 1 FROM books " +
            "WHERE isInBookshelf = 1 AND id != :bookId",
    )
    suspend fun nextShelfOrder(bookId: String): Int

    @Query("UPDATE books SET shelfOrder = :order WHERE id = :bookId")
    suspend fun setShelfOrder(bookId: String, order: Int)

    @Transaction
    suspend fun addToShelf(bookId: String) {
        val nextOrder = nextShelfOrder(bookId)
        setShelfOrder(bookId, nextOrder)
        setInBookshelf(bookId, true)
    }

    @Transaction
    suspend fun updateShelfOrders(bookIds: List<String>) {
        bookIds.forEachIndexed { index, id -> setShelfOrder(id, index) }
    }

    @Query("DELETE FROM books WHERE id = :bookId AND isInBookshelf = 0")
    suspend fun deleteUnshelvedBook(bookId: String)

    @Query(
        "UPDATE books SET progress = :progress, lastReadChapter = :chapterIndex " +
            "WHERE id = :bookId",
    )
    suspend fun updateReadingProgress(bookId: String, progress: Int, chapterIndex: Int)

    @Transaction
    suspend fun seedIfEmpty(catalog: List<BookEntity>) {
        if (count() == 0) insertAll(catalog)
    }
}

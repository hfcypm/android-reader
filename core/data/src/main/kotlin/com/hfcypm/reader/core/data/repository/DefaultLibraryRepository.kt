package com.hfcypm.reader.core.data.repository

import com.hfcypm.reader.core.data.catalog.SeedBooks
import com.hfcypm.reader.core.database.dao.BookDao
import com.hfcypm.reader.core.database.entity.BookEntity
import com.hfcypm.reader.core.domain.repository.LibraryRepository
import com.hfcypm.reader.core.model.Book
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject

class DefaultLibraryRepository @Inject constructor(
    private val bookDao: BookDao,
) : LibraryRepository {
    override fun observeBooks(): Flow<List<Book>> = bookDao.observeBooks().map { entities ->
        entities.map(BookEntity::toDomain)
    }

    override suspend fun setFavorite(bookId: String, favorite: Boolean) {
        bookDao.setFavorite(bookId, favorite)
    }

    suspend fun seedIfEmpty() = bookDao.seedIfEmpty(SeedBooks.all)
}

private fun BookEntity.toDomain() = Book(
    id, title, author, summary, category, coverColor, rating, progress, totalMinutes, isFavorite,
)

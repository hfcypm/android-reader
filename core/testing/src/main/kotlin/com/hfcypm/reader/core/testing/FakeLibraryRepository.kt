package com.hfcypm.reader.core.testing

import com.hfcypm.reader.core.domain.repository.LibraryRepository
import com.hfcypm.reader.core.model.Book
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow

class FakeLibraryRepository(initial: List<Book> = emptyList()) : LibraryRepository {
    val books = MutableStateFlow(initial)
    override fun observeBooks(): Flow<List<Book>> = books
    override suspend fun setFavorite(bookId: String, favorite: Boolean) {
        books.value = books.value.map { if (it.id == bookId) it.copy(isFavorite = favorite) else it }
    }
}

fun testBook(id: String = "book-1", favorite: Boolean = false) = Book(
    id = id,
    title = "测试书籍",
    author = "作者",
    summary = "一本用于验证状态流转的书。",
    category = "小说",
    coverColor = 0xFF3F5968,
    rating = 9.0,
    progress = 42,
    totalMinutes = 300,
    isFavorite = favorite,
)

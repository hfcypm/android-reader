package com.hfcypm.reader.core.testing

import com.hfcypm.reader.core.common.result.AppError
import com.hfcypm.reader.core.common.result.AppResult
import com.hfcypm.reader.core.domain.repository.LibraryRepository
import com.hfcypm.reader.core.model.Book
import com.hfcypm.reader.core.model.BookChapter
import com.hfcypm.reader.core.model.BookImportProgress
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map

class FakeLibraryRepository(initial: List<Book> = emptyList()) : LibraryRepository {
    val books = MutableStateFlow(initial)
    val chapters = mutableMapOf<String, List<BookChapter>>()
    var importResult: AppResult<Book>? = null
    val importProgress = mutableListOf<BookImportProgress>()

    override fun observeBooks(): Flow<List<Book>> = books.map { list ->
        list.filter { it.isInBookshelf }
            .sortedWith(compareBy<Book> { it.shelfOrder }.thenByDescending { it.importedAt })
    }
    override fun observeBook(bookId: String): Flow<Book?> = books.map { list -> list.firstOrNull { it.id == bookId } }

    override suspend fun setFavorite(bookId: String, favorite: Boolean) {
        books.value = books.value.map { if (it.id == bookId) it.copy(isFavorite = favorite) else it }
    }

    override suspend fun importBook(
        source: String,
        onProgress: (BookImportProgress) -> Unit,
    ): AppResult<Book> {
        val progress = BookImportProgress(100, "导入完成")
        importProgress += progress
        onProgress(progress)
        return importResult ?: AppResult.Failure(AppError("TEST_IMPORT", "No fake import configured"))
    }

    override suspend fun addToBookshelf(bookId: String) {
        val nextOrder = books.value.filter { it.isInBookshelf && it.id != bookId }
            .maxOfOrNull { it.shelfOrder }?.plus(1) ?: 0
        books.value = books.value.map {
            if (it.id == bookId) it.copy(isInBookshelf = true, shelfOrder = nextOrder) else it
        }
    }

    override suspend fun removeFromBookshelf(bookId: String) {
        books.value = books.value.map { if (it.id == bookId) it.copy(isInBookshelf = false) else it }
    }

    override suspend fun reorderBookshelf(bookIds: List<String>) {
        val order = bookIds.withIndex().associate { it.value to it.index }
        books.value = books.value.map { book ->
            order[book.id]?.let { book.copy(shelfOrder = it) } ?: book
        }
    }

    override suspend fun discardImport(bookId: String) {
        books.value = books.value.filterNot { it.id == bookId && !it.isInBookshelf }
        chapters.remove(bookId)
    }

    override suspend fun loadChapters(bookId: String): AppResult<List<BookChapter>> =
        chapters[bookId]?.let { AppResult.Success(it) }
            ?: AppResult.Failure(AppError("NOT_FOUND", "No chapters for $bookId"))

    override suspend fun updateReadingProgress(bookId: String, progress: Int, chapterIndex: Int) {
        books.value = books.value.map {
            if (it.id == bookId) it.copy(progress = progress, lastReadChapter = chapterIndex) else it
        }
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

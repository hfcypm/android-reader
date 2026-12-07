package com.hfcypm.reader.core.domain.usecase

import com.hfcypm.reader.core.common.result.AppResult
import com.hfcypm.reader.core.domain.repository.LibraryRepository
import com.hfcypm.reader.core.domain.repository.ProfileRepository
import com.hfcypm.reader.core.model.Book
import com.hfcypm.reader.core.model.BookChapter
import com.hfcypm.reader.core.model.BookImportProgress
import kotlinx.coroutines.flow.Flow
import javax.inject.Inject

class ObserveLibraryUseCase @Inject constructor(private val repository: LibraryRepository) {
    operator fun invoke() = repository.observeBooks()
}

class ObserveBookUseCase @Inject constructor(private val repository: LibraryRepository) {
    operator fun invoke(bookId: String): Flow<Book?> = repository.observeBook(bookId)
}

class ToggleFavoriteUseCase @Inject constructor(private val repository: LibraryRepository) {
    suspend operator fun invoke(book: Book) {
        require(book.id.isNotBlank()) { "Book id must not be blank" }
        repository.setFavorite(book.id, !book.isFavorite)
    }
}

class ImportBookUseCase @Inject constructor(private val repository: LibraryRepository) {
    suspend operator fun invoke(
        source: String,
        onProgress: (BookImportProgress) -> Unit,
    ): AppResult<Book> {
        require(source.isNotBlank()) { "Book source must not be blank" }
        return repository.importBook(source, onProgress)
    }
}

class AddBookToBookshelfUseCase @Inject constructor(private val repository: LibraryRepository) {
    suspend operator fun invoke(bookId: String) {
        require(bookId.isNotBlank()) { "Book id must not be blank" }
        repository.addToBookshelf(bookId)
    }
}

class RemoveBookFromBookshelfUseCase @Inject constructor(private val repository: LibraryRepository) {
    suspend operator fun invoke(bookId: String) = repository.removeFromBookshelf(bookId)
}

class DiscardImportedBookUseCase @Inject constructor(private val repository: LibraryRepository) {
    suspend operator fun invoke(bookId: String) {
        require(bookId.isNotBlank()) { "Book id must not be blank" }
        repository.discardImport(bookId)
    }
}

class ReorderBookshelfUseCase @Inject constructor(private val repository: LibraryRepository) {
    suspend operator fun invoke(bookIds: List<String>) = repository.reorderBookshelf(bookIds)
}

class LoadBookChaptersUseCase @Inject constructor(private val repository: LibraryRepository) {
    suspend operator fun invoke(bookId: String): AppResult<List<BookChapter>> =
        repository.loadChapters(bookId)
}

class UpdateReadingProgressUseCase @Inject constructor(private val repository: LibraryRepository) {
    suspend operator fun invoke(bookId: String, progress: Int, chapterIndex: Int) {
        require(bookId.isNotBlank()) { "Book id must not be blank" }
        repository.updateReadingProgress(bookId, progress.coerceIn(0, 100), chapterIndex.coerceAtLeast(0))
    }
}

class UpdateDailyGoalUseCase @Inject constructor(private val repository: ProfileRepository) {
    suspend operator fun invoke(minutes: Int) {
        require(minutes in MIN_GOAL..MAX_GOAL) { "Daily goal must be between $MIN_GOAL and $MAX_GOAL" }
        repository.updateDailyGoal(minutes)
    }

    companion object {
        const val MIN_GOAL = 10
        const val MAX_GOAL = 180
    }
}

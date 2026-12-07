package com.hfcypm.reader.core.domain.repository

import com.hfcypm.reader.core.common.result.AppResult
import com.hfcypm.reader.core.model.Book
import com.hfcypm.reader.core.model.BookChapter
import com.hfcypm.reader.core.model.BookImportProgress
import com.hfcypm.reader.core.model.ReaderPageMode
import com.hfcypm.reader.core.model.ReaderPageTheme
import com.hfcypm.reader.core.model.ReaderProfile
import com.hfcypm.reader.core.model.ReaderSettings
import com.hfcypm.reader.core.model.ThemeMode
import kotlinx.coroutines.flow.Flow

/** Feature modules depend on these contracts only; implementations live in :core:data. */
interface LibraryRepository {
    /** Only books explicitly added to the shelf are exposed to Home and Mine. */
    fun observeBooks(): Flow<List<Book>>
    fun observeBook(bookId: String): Flow<Book?>
    suspend fun setFavorite(bookId: String, favorite: Boolean)

    /**
     * Copies a Storage Access Framework document into app-private storage, parses it
     * into normalized chapters, and stores it as an import that is not yet on the shelf.
     */
    suspend fun importBook(
        source: String,
        onProgress: (BookImportProgress) -> Unit = {},
    ): AppResult<Book>

    suspend fun addToBookshelf(bookId: String)
    suspend fun removeFromBookshelf(bookId: String)
    suspend fun reorderBookshelf(bookIds: List<String>)

    /** Removes an imported book that the user explicitly chose not to keep. */
    suspend fun discardImport(bookId: String)
    suspend fun loadChapters(bookId: String): AppResult<List<BookChapter>>
    suspend fun updateReadingProgress(bookId: String, progress: Int, chapterIndex: Int)
}

interface ProfileRepository {
    fun observeProfile(): Flow<ReaderProfile>
    suspend fun updateNickname(nickname: String)
    suspend fun updateDailyGoal(minutes: Int)
}

interface SettingsRepository {
    val settings: Flow<ReaderSettings>
    suspend fun setThemeMode(mode: ThemeMode)
    suspend fun setReaderFontSize(size: Int)
    suspend fun setReaderPageTheme(theme: ReaderPageTheme)
    suspend fun setReaderPageMode(mode: ReaderPageMode)
}

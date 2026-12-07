package com.hfcypm.reader.feature.bookshelf

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.hfcypm.reader.core.domain.usecase.AddBookToBookshelfUseCase
import com.hfcypm.reader.core.domain.usecase.ObserveLibraryUseCase
import com.hfcypm.reader.core.domain.usecase.RemoveBookFromBookshelfUseCase
import com.hfcypm.reader.core.domain.usecase.ReorderBookshelfUseCase
import com.hfcypm.reader.core.model.Book
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class BookshelfUiState(
    val books: List<Book> = emptyList(),
    val isLoading: Boolean = true,
)

@HiltViewModel
class BookshelfViewModel @Inject constructor(
    observeLibrary: ObserveLibraryUseCase,
    private val addBookToBookshelfUseCase: AddBookToBookshelfUseCase,
    private val removeBookFromBookshelfUseCase: RemoveBookFromBookshelfUseCase,
    private val reorderBookshelfUseCase: ReorderBookshelfUseCase,
) : ViewModel() {
    val uiState: StateFlow<BookshelfUiState> = observeLibrary()
        .map { BookshelfUiState(books = it, isLoading = false) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), BookshelfUiState())

    fun remove(book: Book) = viewModelScope.launch {
        removeBookFromBookshelfUseCase(book.id)
    }

    fun restore(book: Book) = viewModelScope.launch {
        addBookToBookshelfUseCase(book.id)
    }

    fun persistOrder(bookIds: List<String>) = viewModelScope.launch {
        if (bookIds.isNotEmpty()) reorderBookshelfUseCase(bookIds)
    }
}

package com.hfcypm.reader.feature.home

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.hfcypm.reader.core.domain.usecase.AddBookToBookshelfUseCase
import com.hfcypm.reader.core.domain.usecase.LoadBookChaptersUseCase
import com.hfcypm.reader.core.domain.usecase.ObserveBookUseCase
import com.hfcypm.reader.core.domain.usecase.RemoveBookFromBookshelfUseCase
import com.hfcypm.reader.core.domain.usecase.ToggleFavoriteUseCase
import com.hfcypm.reader.core.model.Book
import com.hfcypm.reader.core.model.BookChapter
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class BookDetailUiState(
    val book: Book? = null,
    val chapters: List<BookChapter> = emptyList(),
    val isLoading: Boolean = true,
    val message: String? = null,
) 

@HiltViewModel
class BookDetailViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val observeBookUseCase: ObserveBookUseCase,
    private val loadBookChaptersUseCase: LoadBookChaptersUseCase,
    private val toggleFavoriteUseCase: ToggleFavoriteUseCase,
    private val addBookToBookshelfUseCase: AddBookToBookshelfUseCase,
    private val removeBookFromBookshelfUseCase: RemoveBookFromBookshelfUseCase,
) : ViewModel() {
    private val bookId: String = checkNotNull(savedStateHandle[BookDetailActivity.EXTRA_BOOK_ID])
    private var chaptersRequested = false
    private val _uiState = MutableStateFlow(BookDetailUiState())
    val uiState: StateFlow<BookDetailUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            observeBookUseCase(bookId).collect { book ->
                _uiState.update { it.copy(book = book, isLoading = false) }
                if (book != null && !chaptersRequested) {
                    chaptersRequested = true
                    loadChapters()
                }
            }
        }
    }

    private fun loadChapters() {
        viewModelScope.launch {
            val result = loadBookChaptersUseCase(bookId)
            if (result is com.hfcypm.reader.core.common.result.AppResult.Success) {
                _uiState.update { it.copy(chapters = result.data) }
            }
        }
    }

    fun toggleFavorite() {
        val book = _uiState.value.book ?: return
        viewModelScope.launch { toggleFavoriteUseCase(book) }
    }

    fun addToBookshelf() {
        viewModelScope.launch {
            addBookToBookshelfUseCase(bookId)
            _uiState.update { it.copy(message = "已加入书架") }
        }
    }

    fun removeFromBookshelf() {
        viewModelScope.launch {
            removeBookFromBookshelfUseCase(bookId)
            _uiState.update { it.copy(message = "已移出书架") }
        }
    }

    fun consumeMessage() = _uiState.update { it.copy(message = null) }
}

package com.hfcypm.reader.feature.home

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.hfcypm.reader.core.common.result.AppResult
import com.hfcypm.reader.core.domain.repository.SettingsRepository
import com.hfcypm.reader.core.domain.usecase.LoadBookChaptersUseCase
import com.hfcypm.reader.core.domain.usecase.ObserveBookUseCase
import com.hfcypm.reader.core.domain.usecase.UpdateReadingProgressUseCase
import com.hfcypm.reader.core.model.Book
import com.hfcypm.reader.core.model.BookChapter
import com.hfcypm.reader.core.model.ReaderPageMode
import com.hfcypm.reader.core.model.ReaderPageTheme
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject
import kotlin.math.roundToInt

data class ReaderUiState(
    val book: Book? = null,
    val chapters: List<BookChapter> = emptyList(),
    val currentChapterIndex: Int = 0,
    val isLoading: Boolean = true,
    val error: String? = null,
    val fontSize: Int = 18,
    val pageTheme: ReaderPageTheme = ReaderPageTheme.PAPER,
    val pageMode: ReaderPageMode = ReaderPageMode.SIMULATION,
) {
    val currentChapter: BookChapter? get() = chapters.getOrNull(currentChapterIndex)
    val overallProgress: Int
        get() = if (chapters.isEmpty()) 0 else ((currentChapterIndex + 1) * 100f / chapters.size).roundToInt()
}

@HiltViewModel
class ReaderViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val observeBookUseCase: ObserveBookUseCase,
    private val loadBookChaptersUseCase: LoadBookChaptersUseCase,
    private val updateReadingProgressUseCase: UpdateReadingProgressUseCase,
    private val settingsRepository: SettingsRepository,
) : ViewModel() {
    private val bookId: String = checkNotNull(savedStateHandle[ReaderActivity.EXTRA_BOOK_ID])
    private var initializedPosition = false
    private val _uiState = MutableStateFlow(ReaderUiState())
    val uiState: StateFlow<ReaderUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            observeBookUseCase(bookId).collect { book ->
                _uiState.update { it.copy(book = book) }
                if (book != null && !initializedPosition) {
                    initializedPosition = true
                    _uiState.update { it.copy(currentChapterIndex = book.lastReadChapter.coerceAtLeast(0)) }
                }
            }
        }
        viewModelScope.launch {
            settingsRepository.settings.collect { settings ->
                _uiState.update {
                    it.copy(
                        fontSize = settings.readerFontSize,
                        pageTheme = settings.readerPageTheme,
                        pageMode = settings.readerPageMode,
                    )
                }
            }
        }
        viewModelScope.launch {
            when (val result = loadBookChaptersUseCase(bookId)) {
                is AppResult.Success -> _uiState.update {
                    val chapter = it.currentChapterIndex.coerceIn(0, result.data.lastIndex.coerceAtLeast(0))
                    it.copy(chapters = result.data, currentChapterIndex = chapter, isLoading = false, error = null)
                }
                is AppResult.Failure -> _uiState.update {
                    it.copy(isLoading = false, error = result.error.message)
                }
            }
        }
    }

    fun selectChapter(index: Int) {
        if (index !in _uiState.value.chapters.indices) return
        _uiState.update { it.copy(currentChapterIndex = index) }
        saveProgress()
    }

    fun nextChapter() = selectChapter(_uiState.value.currentChapterIndex + 1)

    fun previousChapter() = selectChapter(_uiState.value.currentChapterIndex - 1)

    fun onScrollFraction(fraction: Float) {
        val state = _uiState.value
        if (state.chapters.isEmpty()) return
        val chapterProgress = (state.currentChapterIndex + fraction.coerceIn(0f, 1f)) / state.chapters.size
        val progress = (chapterProgress * 100).roundToInt().coerceIn(0, 100)
        _uiState.update { it.copy(book = it.book?.copy(progress = progress)) }
    }

    fun onPageFraction(chapterIndex: Int, fraction: Float) {
        val state = _uiState.value
        if (state.chapters.isEmpty()) return
        val safeChapter = chapterIndex.coerceIn(0, state.chapters.lastIndex)
        val chapterProgress = (safeChapter + fraction.coerceIn(0f, 1f)) / state.chapters.size
        val progress = (chapterProgress * 100).roundToInt().coerceIn(0, 100)
        _uiState.update { it.copy(book = it.book?.copy(progress = progress)) }
    }

    fun saveProgress() {
        val state = _uiState.value
        val book = state.book ?: return
        viewModelScope.launch {
            updateReadingProgressUseCase(book.id, book.progress, state.currentChapterIndex)
        }
    }

    fun changeFontSize(delta: Int) {
        val target = (_uiState.value.fontSize + delta).coerceIn(15, 28)
        viewModelScope.launch { settingsRepository.setReaderFontSize(target) }
    }

    fun setPageTheme(theme: ReaderPageTheme) {
        viewModelScope.launch { settingsRepository.setReaderPageTheme(theme) }
    }

    fun setPageMode(mode: ReaderPageMode) {
        viewModelScope.launch { settingsRepository.setReaderPageMode(mode) }
    }
}

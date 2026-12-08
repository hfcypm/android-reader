package com.hfcypm.reader.feature.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.hfcypm.reader.core.common.result.AppResult
import com.hfcypm.reader.core.domain.usecase.AddBookToBookshelfUseCase
import com.hfcypm.reader.core.domain.usecase.DiscardImportedBookUseCase
import com.hfcypm.reader.core.domain.usecase.ImportBookUseCase
import com.hfcypm.reader.core.domain.usecase.ObserveLibraryUseCase
import com.hfcypm.reader.core.domain.usecase.ToggleFavoriteUseCase
import com.hfcypm.reader.core.model.Book
import com.hfcypm.reader.core.model.BookImportProgress
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

enum class ImportStatus { IDLE, IMPORTING, SUCCESS, ERROR }

data class HomeImportState(
    val status: ImportStatus = ImportStatus.IDLE,
    val dialogVisible: Boolean = false,
    val fileName: String = "",
    val progress: Int = 0,
    val message: String = "",
    val importedBook: Book? = null,
    val errorMessage: String = "",
) {
    val isImporting: Boolean get() = status == ImportStatus.IMPORTING
}

data class HomeUiState(
    val isLoading: Boolean = true,
    val books: List<Book> = emptyList(),
    val categories: List<String> = listOf("全部", "小说", "散文", "社科"),
    val selectedCategory: String = "全部",
    val continueBook: Book? = null,
    val import: HomeImportState = HomeImportState(),
)

@HiltViewModel
class HomeViewModel @Inject constructor(
    observeLibrary: ObserveLibraryUseCase,
    private val toggleFavoriteUseCase: ToggleFavoriteUseCase,
    private val importBookUseCase: ImportBookUseCase,
    private val addBookToBookshelfUseCase: AddBookToBookshelfUseCase,
    private val discardImportedBookUseCase: DiscardImportedBookUseCase,
) : ViewModel() {
    private val selectedCategory = MutableStateFlow("全部")
    private val importState = MutableStateFlow(HomeImportState())

    val uiState: StateFlow<HomeUiState> = combine(
        observeLibrary(),
        selectedCategory,
        importState,
    ) { books, category, import ->
        val hasLocalBooks = books.any { it.isLocal }
        val categories = buildList {
            addAll(listOf("全部", "小说", "散文", "社科", "科幻"))
            books.map { it.category }
                .filter { it !in this && it != Book.LOCAL_CATEGORY && it.isNotBlank() }
                .forEach { add(it) }
            if (hasLocalBooks) add(Book.LOCAL_CATEGORY)
        }
        val visible = when (category) {
            "全部" -> books
            else -> books.filter { it.category == category }
        }
        HomeUiState(
            isLoading = false,
            books = visible,
            categories = categories,
            selectedCategory = category,
            continueBook = books.firstOrNull { it.progress in 1..99 }
                ?: books.firstOrNull { it.progress == 0 }
                ?: books.firstOrNull(),
            import = import,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), HomeUiState())

    fun selectCategory(category: String) {
        selectedCategory.value = category
    }

    fun toggleFavorite(book: Book) = viewModelScope.launch { toggleFavoriteUseCase(book) }

    fun importBook(source: String, fileName: String) {
        if (importState.value.isImporting) return
        val previousImport = importState.value.importedBook
        viewModelScope.launch {
            if (previousImport != null) discardImportedBookUseCase(previousImport.id)
            importState.value = HomeImportState(
                status = ImportStatus.IMPORTING,
                dialogVisible = true,
                fileName = fileName,
                progress = 1,
                message = "正在连接文件…",
            )
            when (val result = importBookUseCase(source, ::onImportProgress)) {
                is AppResult.Success -> {
                    importState.update {
                        it.copy(
                            status = ImportStatus.SUCCESS,
                            dialogVisible = true,
                            progress = 100,
                            message = "导入成功",
                            importedBook = result.data,
                            errorMessage = "",
                        )
                    }
                }
                is AppResult.Failure -> {
                    importState.update {
                        it.copy(
                            status = ImportStatus.ERROR,
                            dialogVisible = true,
                            errorMessage = result.error.message,
                            message = "导入失败",
                        )
                    }
                }
            }
        }
    }

    private fun onImportProgress(progress: BookImportProgress) {
        importState.update {
            it.copy(
                progress = progress.percent.coerceIn(0, 100),
                message = progress.message,
            )
        }
    }

    fun setImportDialogVisible(visible: Boolean) {
        importState.update { state ->
            if (!visible && state.status == ImportStatus.IMPORTING) {
                state.copy(dialogVisible = false)
            } else if (!visible) {
                HomeImportState()
            } else {
                state.copy(dialogVisible = true)
            }
        }
    }

    fun addImportedBookToShelf(onAdded: (Book) -> Unit = {}) {
        val book = importState.value.importedBook ?: return
        viewModelScope.launch {
            addBookToBookshelfUseCase(book.id)
            selectedCategory.value = "全部"
            importState.value = HomeImportState()
            onAdded(book)
        }
    }

    fun discardImportedBook() {
        val book = importState.value.importedBook
        if (book == null) {
            importState.value = HomeImportState()
            return
        }
        viewModelScope.launch {
            discardImportedBookUseCase(book.id)
            importState.update { current ->
                if (current.importedBook?.id == book.id) HomeImportState() else current
            }
        }
    }
}

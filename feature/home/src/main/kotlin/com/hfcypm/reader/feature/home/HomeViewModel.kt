package com.hfcypm.reader.feature.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.hfcypm.reader.core.domain.usecase.ObserveLibraryUseCase
import com.hfcypm.reader.core.domain.usecase.ToggleFavoriteUseCase
import com.hfcypm.reader.core.model.Book
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class HomeUiState(
    val books: List<Book> = emptyList(),
    val categories: List<String> = listOf("全部", "小说", "散文", "社科"),
    val selectedCategory: String = "全部",
    val continueBook: Book? = null,
)

@HiltViewModel
class HomeViewModel @Inject constructor(
    observeLibrary: ObserveLibraryUseCase,
    private val toggleFavoriteUseCase: ToggleFavoriteUseCase,
) : ViewModel() {
    private val selectedCategory = MutableStateFlow(HomeUiState().selectedCategory)

    val uiState: StateFlow<HomeUiState> = combine(observeLibrary(), selectedCategory) { books, category ->
        val visible = if (category == "全部") books else books.filter { it.category == category }
        HomeUiState(
            books = visible,
            selectedCategory = category,
            continueBook = books.firstOrNull { it.progress in 1..99 }
                ?: books.firstOrNull { it.progress == 0 }
                ?: books.firstOrNull(),
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), HomeUiState())

    fun selectCategory(category: String) {
        selectedCategory.value = category
    }

    fun toggleFavorite(book: Book) = viewModelScope.launch { toggleFavoriteUseCase(book) }
}

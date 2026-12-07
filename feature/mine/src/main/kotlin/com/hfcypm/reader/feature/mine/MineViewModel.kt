package com.hfcypm.reader.feature.mine

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.hfcypm.reader.core.domain.repository.LibraryRepository
import com.hfcypm.reader.core.domain.repository.ProfileRepository
import com.hfcypm.reader.core.domain.repository.SettingsRepository
import com.hfcypm.reader.core.domain.usecase.UpdateDailyGoalUseCase
import com.hfcypm.reader.core.model.Book
import com.hfcypm.reader.core.model.ReaderProfile
import com.hfcypm.reader.core.model.ReaderSettings
import com.hfcypm.reader.core.model.ThemeMode
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class MineUiState(
    val books: List<Book> = emptyList(),
    val profile: ReaderProfile = ReaderProfile(),
    val settings: ReaderSettings = ReaderSettings(),
) {
    val readMinutes: Int get() = books.sumOf { it.totalMinutes * it.progress / 100 }
    val finishedCount: Int get() = books.count { it.isFinished }
    val favoriteCount: Int get() = books.count { it.isFavorite }
}

@HiltViewModel
class MineViewModel @Inject constructor(
    libraryRepository: LibraryRepository,
    private val profileRepository: ProfileRepository,
    private val settingsRepository: SettingsRepository,
    private val updateDailyGoal: UpdateDailyGoalUseCase,
) : ViewModel() {
    val uiState: StateFlow<MineUiState> = combine(
        libraryRepository.observeBooks(),
        profileRepository.observeProfile(),
        settingsRepository.settings,
    ) { books, profile, settings -> MineUiState(books, profile, settings) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), MineUiState())

    fun setTheme(mode: ThemeMode) = viewModelScope.launch { settingsRepository.setThemeMode(mode) }
    fun updateNickname(name: String) = viewModelScope.launch { profileRepository.updateNickname(name) }
    fun setDailyGoal(minutes: Int) = viewModelScope.launch { updateDailyGoal(minutes) }
}

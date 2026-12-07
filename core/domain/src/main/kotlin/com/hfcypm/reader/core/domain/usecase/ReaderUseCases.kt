package com.hfcypm.reader.core.domain.usecase

import com.hfcypm.reader.core.domain.repository.LibraryRepository
import com.hfcypm.reader.core.domain.repository.ProfileRepository
import com.hfcypm.reader.core.model.Book
import javax.inject.Inject

class ObserveLibraryUseCase @Inject constructor(private val repository: LibraryRepository) {
    operator fun invoke() = repository.observeBooks()
}

class ToggleFavoriteUseCase @Inject constructor(private val repository: LibraryRepository) {
    suspend operator fun invoke(book: Book) {
        require(book.id.isNotBlank()) { "Book id must not be blank" }
        repository.setFavorite(book.id, !book.isFavorite)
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

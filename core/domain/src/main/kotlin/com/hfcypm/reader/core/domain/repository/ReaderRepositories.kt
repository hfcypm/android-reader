package com.hfcypm.reader.core.domain.repository

import com.hfcypm.reader.core.model.Book
import com.hfcypm.reader.core.model.ReaderProfile
import com.hfcypm.reader.core.model.ReaderSettings
import kotlinx.coroutines.flow.Flow

/** Feature modules depend on these contracts only; implementations live in :core:data. */
interface LibraryRepository {
    fun observeBooks(): Flow<List<Book>>
    suspend fun setFavorite(bookId: String, favorite: Boolean)
}

interface ProfileRepository {
    fun observeProfile(): Flow<ReaderProfile>
    suspend fun updateNickname(nickname: String)
    suspend fun updateDailyGoal(minutes: Int)
}

interface SettingsRepository {
    val settings: Flow<ReaderSettings>
    suspend fun setThemeMode(mode: com.hfcypm.reader.core.model.ThemeMode)
}

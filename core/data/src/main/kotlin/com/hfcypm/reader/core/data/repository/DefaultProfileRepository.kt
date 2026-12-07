package com.hfcypm.reader.core.data.repository

import com.hfcypm.reader.core.datastore.ReaderPreferencesDataSource
import com.hfcypm.reader.core.domain.repository.ProfileRepository
import com.hfcypm.reader.core.model.ReaderProfile
import kotlinx.coroutines.flow.Flow
import javax.inject.Inject

class DefaultProfileRepository @Inject constructor(
    private val preferences: ReaderPreferencesDataSource,
) : ProfileRepository {
    override fun observeProfile(): Flow<ReaderProfile> = preferences.profile
    override suspend fun updateNickname(nickname: String) = preferences.updateNickname(nickname)
    override suspend fun updateDailyGoal(minutes: Int) = preferences.updateDailyGoal(minutes)
}

package com.hfcypm.reader.core.data.repository

import com.hfcypm.reader.core.datastore.ReaderPreferencesDataSource
import com.hfcypm.reader.core.domain.repository.SettingsRepository
import com.hfcypm.reader.core.model.ReaderPageMode
import com.hfcypm.reader.core.model.ReaderPageTheme
import com.hfcypm.reader.core.model.ReaderSettings
import com.hfcypm.reader.core.model.ThemeMode
import kotlinx.coroutines.flow.Flow
import javax.inject.Inject

class DefaultSettingsRepository @Inject constructor(
    private val preferences: ReaderPreferencesDataSource,
) : SettingsRepository {
    override val settings: Flow<ReaderSettings> = preferences.settings
    override suspend fun setThemeMode(mode: ThemeMode) = preferences.setThemeMode(mode)
    override suspend fun setReaderFontSize(size: Int) = preferences.setReaderFontSize(size)
    override suspend fun setReaderPageTheme(theme: ReaderPageTheme) = preferences.setReaderPageTheme(theme)
    override suspend fun setReaderPageMode(mode: ReaderPageMode) = preferences.setReaderPageMode(mode)
}

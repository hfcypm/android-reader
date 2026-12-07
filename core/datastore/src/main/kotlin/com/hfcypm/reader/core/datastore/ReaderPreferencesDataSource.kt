package com.hfcypm.reader.core.datastore

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.hfcypm.reader.core.model.ReaderPageMode
import com.hfcypm.reader.core.model.ReaderPageTheme
import com.hfcypm.reader.core.model.ReaderProfile
import com.hfcypm.reader.core.model.ReaderSettings
import com.hfcypm.reader.core.model.ThemeMode
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

private val Context.readerDataStore: DataStore<Preferences> by preferencesDataStore(name = "reader_preferences")

@Singleton
class ReaderPreferencesDataSource @Inject constructor(
    @ApplicationContext context: Context,
) {
    private val store = context.readerDataStore

    val settings: Flow<ReaderSettings> = store.data.map { prefs ->
        ReaderSettings(
            themeMode = prefs[KEY_THEME]?.let(ThemeMode::valueOf) ?: ThemeMode.SYSTEM,
            dailyGoalMinutes = prefs[KEY_GOAL] ?: 30,
            readerFontSize = (prefs[KEY_READER_FONT_SIZE] ?: 18).coerceIn(15, 28),
            readerPageTheme = prefs[KEY_READER_PAGE_THEME]
                ?.let { runCatching { ReaderPageTheme.valueOf(it) }.getOrNull() }
                ?: ReaderPageTheme.PAPER,
            readerPageMode = prefs[KEY_READER_PAGE_MODE]
                ?.let { runCatching { ReaderPageMode.valueOf(it) }.getOrNull() }
                ?: ReaderPageMode.SIMULATION,
        )
    }

    val profile: Flow<ReaderProfile> = store.data.map { prefs ->
        ReaderProfile(
            nickname = prefs[KEY_NICKNAME].orEmpty().ifBlank { "拾页人" },
            motto = prefs[KEY_MOTTOO].orEmpty().ifBlank { "在书里，遇见更大的世界" },
            dailyGoalMinutes = prefs[KEY_GOAL] ?: 30,
        )
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        store.edit { it[KEY_THEME] = mode.name }
    }

    suspend fun updateNickname(nickname: String) {
        val normalized = nickname.trim().take(20)
        if (normalized.isNotEmpty()) store.edit { it[KEY_NICKNAME] = normalized }
    }

    suspend fun updateDailyGoal(minutes: Int) {
        if (minutes in 10..180) store.edit { it[KEY_GOAL] = minutes }
    }

    suspend fun setReaderFontSize(size: Int) {
        store.edit { it[KEY_READER_FONT_SIZE] = size.coerceIn(15, 28) }
    }

    suspend fun setReaderPageTheme(theme: ReaderPageTheme) {
        store.edit { it[KEY_READER_PAGE_THEME] = theme.name }
    }

    suspend fun setReaderPageMode(mode: ReaderPageMode) {
        store.edit { it[KEY_READER_PAGE_MODE] = mode.name }
    }

    private companion object {
        val KEY_THEME = stringPreferencesKey("theme_mode")
        val KEY_NICKNAME = stringPreferencesKey("nickname")
        val KEY_MOTTOO = stringPreferencesKey("motto")
        val KEY_GOAL = intPreferencesKey("daily_goal")
        val KEY_READER_FONT_SIZE = intPreferencesKey("reader_font_size")
        val KEY_READER_PAGE_THEME = stringPreferencesKey("reader_page_theme")
        val KEY_READER_PAGE_MODE = stringPreferencesKey("reader_page_mode")
    }
}

package com.hfcypm.reader.core.data.di

import com.hfcypm.reader.core.common.dispatcher.DefaultDispatcher
import com.hfcypm.reader.core.common.dispatcher.IoDispatcher
import com.hfcypm.reader.core.data.repository.DefaultLibraryRepository
import com.hfcypm.reader.core.data.repository.DefaultProfileRepository
import com.hfcypm.reader.core.data.repository.DefaultSettingsRepository
import com.hfcypm.reader.core.domain.repository.LibraryRepository
import com.hfcypm.reader.core.domain.repository.ProfileRepository
import com.hfcypm.reader.core.domain.repository.SettingsRepository
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object DispatcherModule {
    @Provides @IoDispatcher fun ioDispatcher(): CoroutineDispatcher = Dispatchers.IO
    @Provides @DefaultDispatcher fun defaultDispatcher(): CoroutineDispatcher = Dispatchers.Default
}

@Module
@InstallIn(SingletonComponent::class)
abstract class DataModule {
    @Binds abstract fun libraryRepository(impl: DefaultLibraryRepository): LibraryRepository
    @Binds abstract fun profileRepository(impl: DefaultProfileRepository): ProfileRepository
    @Binds abstract fun settingsRepository(impl: DefaultSettingsRepository): SettingsRepository
}

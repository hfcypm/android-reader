package com.hfcypm.reader

import android.app.Application
import com.hfcypm.reader.core.data.repository.DefaultLibraryRepository
import dagger.hilt.android.HiltAndroidApp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltAndroidApp
class ReaderApplication : Application() {
    @Inject lateinit var libraryRepository: DefaultLibraryRepository

    override fun onCreate() {
        super.onCreate()
        applicationScope.launch { libraryRepository.seedIfEmpty() }
    }
}

private val applicationScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

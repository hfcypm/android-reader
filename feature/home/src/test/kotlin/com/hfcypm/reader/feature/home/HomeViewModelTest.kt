package com.hfcypm.reader.feature.home

import com.hfcypm.reader.core.domain.usecase.ObserveLibraryUseCase
import com.hfcypm.reader.core.domain.usecase.ToggleFavoriteUseCase
import com.hfcypm.reader.core.testing.FakeLibraryRepository
import com.hfcypm.reader.core.testing.testBook
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class HomeViewModelTest {
    private val dispatcher = StandardTestDispatcher()

    @Before fun setUp() = Dispatchers.setMain(dispatcher)
    @After fun tearDown() = Dispatchers.resetMain()

    @Test
    fun `filter and favorite update observable state`() = runTest(dispatcher) {
        val repository = FakeLibraryRepository(
            listOf(testBook(), testBook("book-2").copy(category = "散文")),
        )
        val viewModel = HomeViewModel(ObserveLibraryUseCase(repository), ToggleFavoriteUseCase(repository))
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.uiState.collect {} }
        advanceUntilIdle()
        val state = viewModel.uiState.value
        assertEquals(2, state.books.size)
        assertEquals("book-1", state.continueBook?.id)

        viewModel.selectCategory("散文")
        advanceUntilIdle()
        assertEquals(listOf("book-2"), viewModel.uiState.value.books.map { it.id })

        viewModel.toggleFavorite(testBook("book-2"))
        advanceUntilIdle()
        assertEquals(true, repository.books.value.last().isFavorite)
    }

    @Test
    fun `empty library has no continue book`() = runTest(dispatcher) {
        val repository = FakeLibraryRepository()
        val viewModel = HomeViewModel(ObserveLibraryUseCase(repository), ToggleFavoriteUseCase(repository))
        assertNull(viewModel.uiState.value.continueBook)
    }
}

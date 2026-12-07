package com.hfcypm.reader.feature.bookshelf

import com.hfcypm.reader.core.domain.usecase.AddBookToBookshelfUseCase
import com.hfcypm.reader.core.domain.usecase.ObserveLibraryUseCase
import com.hfcypm.reader.core.domain.usecase.RemoveBookFromBookshelfUseCase
import com.hfcypm.reader.core.domain.usecase.ReorderBookshelfUseCase
import com.hfcypm.reader.core.testing.FakeLibraryRepository
import com.hfcypm.reader.core.testing.testBook
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class BookshelfViewModelTest {
    private val dispatcher = StandardTestDispatcher()

    @Before fun setUp() = Dispatchers.setMain(dispatcher)
    @After fun tearDown() = Dispatchers.resetMain()

    @Test
    fun `only shelved books are exposed in saved order`() = runTest(dispatcher) {
        val repository = FakeLibraryRepository(
            listOf(
                testBook("third").copy(shelfOrder = 2),
                testBook("first").copy(shelfOrder = 0),
                testBook("not-on-shelf").copy(isInBookshelf = false),
                testBook("second").copy(shelfOrder = 1),
            ),
        )
        val viewModel = createViewModel(repository)
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.uiState.collect {} }
        advanceUntilIdle()

        assertEquals(listOf("first", "second", "third"), viewModel.uiState.value.books.map { it.id })
        assertFalse(viewModel.uiState.value.isLoading)
    }

    @Test
    fun `reorder remove and undo update the shelf`() = runTest(dispatcher) {
        val repository = FakeLibraryRepository(
            listOf(
                testBook("one").copy(shelfOrder = 0),
                testBook("two").copy(shelfOrder = 1),
                testBook("three").copy(shelfOrder = 2),
            ),
        )
        val viewModel = createViewModel(repository)
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.uiState.collect {} }
        advanceUntilIdle()

        viewModel.persistOrder(listOf("three", "one", "two"))
        advanceUntilIdle()
        assertEquals(listOf("three", "one", "two"), viewModel.uiState.value.books.map { it.id })

        viewModel.remove(viewModel.uiState.value.books.first { it.id == "one" })
        advanceUntilIdle()
        assertEquals(listOf("three", "two"), viewModel.uiState.value.books.map { it.id })
        assertFalse(repository.books.value.first { it.id == "one" }.isInBookshelf)

        viewModel.restore(testBook("one"))
        advanceUntilIdle()
        assertEquals(listOf("three", "two", "one"), viewModel.uiState.value.books.map { it.id })
        assertTrue(repository.books.value.first { it.id == "one" }.isInBookshelf)
    }

    private fun createViewModel(repository: FakeLibraryRepository) = BookshelfViewModel(
        observeLibrary = ObserveLibraryUseCase(repository),
        addBookToBookshelfUseCase = AddBookToBookshelfUseCase(repository),
        removeBookFromBookshelfUseCase = RemoveBookFromBookshelfUseCase(repository),
        reorderBookshelfUseCase = ReorderBookshelfUseCase(repository),
    )
}

package com.hfcypm.reader.feature.home

import com.hfcypm.reader.core.common.result.AppResult
import com.hfcypm.reader.core.domain.usecase.AddBookToBookshelfUseCase
import com.hfcypm.reader.core.domain.usecase.DiscardImportedBookUseCase
import com.hfcypm.reader.core.domain.usecase.ImportBookUseCase
import com.hfcypm.reader.core.domain.usecase.ObserveLibraryUseCase
import com.hfcypm.reader.core.domain.usecase.ToggleFavoriteUseCase
import com.hfcypm.reader.core.model.Book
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
import org.junit.Assert.assertTrue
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
        val viewModel = createViewModel(repository)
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
    fun `empty category can return to all without losing continue reading`() = runTest(dispatcher) {
        val repository = FakeLibraryRepository(listOf(testBook().copy(category = "小说")))
        val viewModel = createViewModel(repository)
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.uiState.collect {} }
        advanceUntilIdle()

        viewModel.selectCategory("科幻")
        advanceUntilIdle()
        assertTrue(viewModel.uiState.value.books.isEmpty())
        assertEquals("book-1", viewModel.uiState.value.continueBook?.id)

        viewModel.selectCategory("全部")
        advanceUntilIdle()
        assertEquals(listOf("book-1"), viewModel.uiState.value.books.map { it.id })
    }

    @Test
    fun `empty library has no continue book`() = runTest(dispatcher) {
        val repository = FakeLibraryRepository()
        val viewModel = createViewModel(repository)
        assertNull(viewModel.uiState.value.continueBook)
        assertTrue(viewModel.uiState.value.isLoading)
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.uiState.collect {} }
        advanceUntilIdle()
        assertEquals(false, viewModel.uiState.value.isLoading)
        assertTrue(viewModel.uiState.value.books.isEmpty())
    }

    @Test
    fun `successful import exposes book and adding it opens shelf`() = runTest(dispatcher) {
        val repository = FakeLibraryRepository()
        val imported = testBook("local-1").copy(
            category = Book.LOCAL_CATEGORY,
            format = "EPUB",
            localPath = "/tmp/book.epub",
            isInBookshelf = false,
        )
        repository.importResult = AppResult.Success(imported)
        repository.books.value = listOf(imported)
        val viewModel = createViewModel(repository)
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.uiState.collect {} }

        viewModel.importBook("content://book.epub", "book.epub")
        advanceUntilIdle()
        assertEquals(ImportStatus.SUCCESS, viewModel.uiState.value.import.status)
        assertEquals("book.epub", viewModel.uiState.value.import.fileName)

        var opened: Book? = null
        viewModel.addImportedBookToShelf { opened = it }
        advanceUntilIdle()
        assertEquals("local-1", opened?.id)
        assertTrue(repository.books.value.single { it.id == "local-1" }.isInBookshelf)
        assertEquals(ImportStatus.IDLE, viewModel.uiState.value.import.status)
    }

    @Test
    fun `discarding a pending import removes it from local library`() = runTest(dispatcher) {
        val repository = FakeLibraryRepository()
        val imported = testBook("local-2").copy(
            category = Book.LOCAL_CATEGORY,
            localPath = "/tmp/book.txt",
            isInBookshelf = false,
        )
        repository.importResult = AppResult.Success(imported)
        repository.books.value = listOf(imported)
        val viewModel = createViewModel(repository)
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.uiState.collect {} }

        viewModel.importBook("content://book.txt", "book.txt")
        advanceUntilIdle()
        viewModel.discardImportedBook()
        advanceUntilIdle()

        assertTrue(repository.books.value.isEmpty())
        assertEquals(ImportStatus.IDLE, viewModel.uiState.value.import.status)
    }

    private fun createViewModel(repository: FakeLibraryRepository) = HomeViewModel(
        observeLibrary = ObserveLibraryUseCase(repository),
        toggleFavoriteUseCase = ToggleFavoriteUseCase(repository),
        importBookUseCase = ImportBookUseCase(repository),
        addBookToBookshelfUseCase = AddBookToBookshelfUseCase(repository),
        discardImportedBookUseCase = DiscardImportedBookUseCase(repository),
    )
}

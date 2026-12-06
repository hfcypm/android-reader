package com.hfcypm.reader.core.domain.usecase

import com.hfcypm.reader.core.testing.FakeLibraryRepository
import com.hfcypm.reader.core.testing.testBook
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFailsWith
import org.junit.Test

class ReaderUseCasesTest {
    @Test
    fun `favorite use case toggles current state`() = runTest {
        val repository = FakeLibraryRepository(listOf(testBook()))
        ToggleFavoriteUseCase(repository)(testBook())
        assertEquals(true, repository.books.value.single().isFavorite)
    }

    @Test
    fun `blank book id is rejected`() = runTest {
        val useCase = ToggleFavoriteUseCase(FakeLibraryRepository())
        assertFailsWith<IllegalArgumentException> { useCase(testBook(id = " ")) }
    }
}

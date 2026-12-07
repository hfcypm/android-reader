package com.hfcypm.reader.feature.mine

import com.hfcypm.reader.core.testing.testBook
import org.junit.Assert.assertEquals
import org.junit.Test

class MineUiStateTest {
    @Test
    fun `statistics derive from bookshelf`() {
        val state = MineUiState(books = listOf(
            testBook(favorite = true),
            testBook("finished").copy(progress = 100, totalMinutes = 200),
        ))
        assertEquals(326, state.readMinutes)
        assertEquals(1, state.finishedCount)
        assertEquals(1, state.favoriteCount)
    }
}

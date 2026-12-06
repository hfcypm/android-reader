package com.hfcypm.reader.core.common

import com.hfcypm.reader.core.common.result.AppError
import com.hfcypm.reader.core.common.result.AppResult
import org.junit.Assert.assertEquals
import org.junit.Test

class AppResultTest {
    @Test
    fun `map transforms success and preserves failure`() {
        assertEquals(AppResult.Success(6), AppResult.Success(2).map { it * 3 })
        val failure = AppResult.Failure(AppError("E", "e"))
        assertEquals(failure, failure.map { it.toString() })
    }
}

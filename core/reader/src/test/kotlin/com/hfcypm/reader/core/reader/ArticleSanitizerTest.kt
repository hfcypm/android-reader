package com.hfcypm.reader.core.reader

import com.hfcypm.reader.core.common.result.AppResult
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ArticleSanitizerTest {
    private val sanitizer = ArticleSanitizer()

    @Test
    fun `strips markup and scripts`() {
        val html = "<h1>Title</h1><script>alert(1)</script><p>${"A readable article ".repeat(10)}</p>"
        val result = sanitizer.extract(html) as AppResult.Success
        assertTrue(result.data.startsWith("Title"))
        assertEquals("Title ${"A readable article ".repeat(10).trim()}", result.data)
    }

    @Test
    fun `rejects empty pages`() {
        assertTrue(sanitizer.extract("<p>Too short</p>") is AppResult.Failure)
    }
}

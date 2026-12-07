package com.hfcypm.reader.feature.home

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.hfcypm.reader.core.model.ReaderPageTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class ReaderPaginatorTest {
    private val context: Context = ApplicationProvider.getApplicationContext()

    @Test
    fun `long chapter is split into readable ordered pages`() {
        val content = buildString {
            repeat(180) { index ->
                append("第${index + 1}段　")
                append("山色入户，书页在灯下慢慢展开。".repeat(4))
                append("\n\n")
            }
        }
        val style = ReaderPageStyle(
            resources = context.resources,
            width = 1080,
            height = 2200,
            fontSizeSp = 18,
            pageTheme = ReaderPageTheme.PAPER,
        )

        val pages = ReaderPaginator.paginate(2, "第二章 山居", content, style)

        assertTrue("expected multiple pages, got ${pages.size}", pages.size > 2)
        assertEquals(0, pages.first().pageInChapter)
        assertEquals(pages.lastIndex, pages.last().pageInChapter)
        assertTrue(pages.all { it.pageCount == pages.size && it.chapterIndex == 2 })
        assertTrue(pages.all { it.body.isNotBlank() })
        assertTrue(pages.first().isFirstPage)
        assertEquals("第二章 山居", pages.first().chapterTitle)
    }

    @Test
    fun `empty chapter still produces a page`() {
        val style = ReaderPageStyle(context.resources, 1080, 2200, 18, ReaderPageTheme.NIGHT)
        val pages = ReaderPaginator.paginate(0, "空章", "", style)
        assertEquals(1, pages.size)
        assertTrue(pages.single().body.isNotBlank())
    }
}

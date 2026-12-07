package com.hfcypm.reader.feature.home

import android.content.Context
import android.view.MotionEvent
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class PageTurnViewTest {
    private val context: Context = ApplicationProvider.getApplicationContext()

    @Test
    fun `center tap asks the reader to toggle immersive chrome`() {
        val pager = PageTurnView(context)
        pager.layout(0, 0, 1080, 2200)
        pager.setPages(listOf(samplePage()))
        var centerTaps = 0
        pager.onCenterTap = { centerTaps++ }

        pager.onTouchEvent(MotionEvent.obtain(0, 0, MotionEvent.ACTION_DOWN, 540f, 1100f, 0))
        pager.onTouchEvent(MotionEvent.obtain(0, 80, MotionEvent.ACTION_UP, 540f, 1100f, 0))

        assertEquals(1, centerTaps)
    }

    @Test
    fun `pages are retained and clamped when supplied`() {
        val pager = PageTurnView(context)
        pager.layout(0, 0, 1080, 2200)
        pager.setPages(listOf(samplePage(), samplePage().copy(pageInChapter = 1), samplePage().copy(pageInChapter = 2)), 9)

        assertEquals(3, pager.pageCount())
        assertEquals(2, pager.currentPageIndex())
    }

    private fun samplePage() = ReaderPage(
        chapterIndex = 0,
        chapterTitle = "第一章",
        body = "正文",
        isFirstPage = true,
        pageInChapter = 0,
        pageCount = 1,
    )
}
